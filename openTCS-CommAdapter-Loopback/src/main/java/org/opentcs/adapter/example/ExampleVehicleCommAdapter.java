package org.opentcs.adapter.example;

import com.google.inject.assistedinject.Assisted;
import io.netty.channel.ChannelHandler;
import io.netty.handler.codec.FixedLengthFrameDecoder;
import io.netty.handler.timeout.IdleStateHandler;
import org.opentcs.components.kernel.services.PlantModelService;
import org.opentcs.data.model.Point;
import org.opentcs.data.model.Vehicle;
import org.opentcs.data.order.DriveOrder;
import org.opentcs.drivers.vehicle.AdapterCommand;
import org.opentcs.drivers.vehicle.MovementCommand;
import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.adapter.example.commands.SetVehiclePositionCommand;
import org.opentcs.adapter.example.commands.WithdrawOrderCommand;
import org.opentcs.drivers.vehicle.management.VehicleProcessModelTO;
import org.opentcs.drivers.vehicle.network.ClientChannelManager;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;
import org.opentcs.drivers.vehicle.network.VehicleListener;
import org.opentcs.adapter.example.netty.handler.ExampleByteToResponseHandler;
import org.opentcs.adapter.example.netty.telegram.request.*;
import org.opentcs.adapter.example.netty.telegram.response.*;
import org.opentcs.adapter.network.TelegramUtils;
import org.opentcs.util.CyclicTask;
import org.opentcs.util.ExplainedBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.inject.Inject;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Queue;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

import static com.google.common.util.concurrent.Uninterruptibles.sleepUninterruptibly;
import static java.util.Objects.requireNonNull;

@Deprecated
public class ExampleVehicleCommAdapter implements VehicleCommAdapter, PropertyChangeListener, VehicleListener {
    private static final Logger LOG = LoggerFactory.getLogger(ExampleVehicleCommAdapter.class);
    private final ConcurrentLinkedQueue<MovementCommand> commandQueue = new ConcurrentLinkedQueue<>();
    private final ConcurrentLinkedQueue<MovementCommand> sentQueue = new ConcurrentLinkedQueue<>();
    private final ConcurrentLinkedQueue<AdapterCommand> adapterCommandQueue = new ConcurrentLinkedQueue<>();
    private final ConcurrentLinkedQueue<Response> receiveQueue = new ConcurrentLinkedQueue<>();
    private final ClientChannelManager channelManager;
    private final ExampleProcessModel processModel;
    private final PlantModelService plantModelService;
    private final Vehicle vehicle;
    private final int commandQueueCapacity;
    private final int sentQueueCapacity;
    private final int adapterCommandQueueCapacity;
    private final int receiveQueueCapacity;
    private final AtomicBoolean isConnected;
    private DriveOrder driveOrder;
    private CyclicTask sendCyclicTask;
    private boolean initialized;
    private boolean enabled;
    private boolean isHasOrder;
    private volatile Response lastReceiveResponse;

    @Inject
    public ExampleVehicleCommAdapter(@Assisted Vehicle vehicle,
                                     PlantModelService plantModelService,
                                     ClientChannelManager vehicleChannelManager) {
        this.vehicle = requireNonNull(vehicle, "vehicle");
        this.plantModelService = requireNonNull(plantModelService, "plantModelService");
        this.channelManager = requireNonNull(vehicleChannelManager, "vehicleChannelManager");
        this.processModel = new ExampleProcessModel(vehicle);
        this.commandQueueCapacity = 128;
        this.sentQueueCapacity = 128;
        this.adapterCommandQueueCapacity = 16;
        this.receiveQueueCapacity = 16;
        this.isConnected = new AtomicBoolean(false);
        this.driveOrder = null;
        this.sendCyclicTask = null;
        this.initialized = false;
        this.enabled = false;
    }

    @Override
    public void initialize() {
        if (isInitialized()) {
            return;
        }
        if (!channelManager.isInitialized()) {
            channelManager.initialize();
        }
        initialized = true;
    }

    @Override
    public boolean isInitialized() {
        return initialized;
    }

    @Override
    public void terminate() {
        if (!isInitialized()) {
            return;
        }
        initialized = false;
    }

    @Override
    public void enable() {
        if (isEnabled()) {
            return;
        }
        isConnected.set(false);
        getProcessModel().setVehiclePosition(null);
        getProcessModel().setCommAdapterEnabled(true);
        getProcessModel().setCommAdapterConnected(true);
        channelManager.register(getName(), this, getProcessModel().getIp(), getProcessModel().getPort());
        sendCyclicTask = new SendDataCyclicTask(1000);
        Thread simThread = new Thread(sendCyclicTask, getName() + "-example-simulationtask");
        simThread.start();
        enabled = true;
        LOG.info("vehicle {} is enabled", getName());
    }

    @Override
    public void disable() {
        if (!isEnabled()) {
            return;
        }
        channelManager.unregister(getName());
        sendCyclicTask.terminate();
        sendCyclicTask = null;
        enabled = false;
        getProcessModel().setCommAdapterConnected(false);
        getProcessModel().setCommAdapterEnabled(false);
        LOG.info("vehicle {} is disabled", getName());
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Nonnull
    @Override
    public ExampleProcessModel getProcessModel() {
        return processModel;
    }

    @Nonnull
    @Override
    public VehicleProcessModelTO createTransferableProcessModel() {
        return new VehicleProcessModelTO()
                .setCommAdapterConnected(getProcessModel().isCommAdapterConnected())
                .setCommAdapterEnabled(getProcessModel().isCommAdapterEnabled())
                .setEnergyLevel(getProcessModel().getVehicleEnergyLevel())
                .setVehicleState(getProcessModel().getVehicleState())
                .setVehiclePosition(getProcessModel().getVehiclePosition())
                .setVehicleName(getName())
                .setOrientationAngle(getProcessModel().getVehicleOrientationAngle())
                .setErrorCode(getProcessModel().getErrorCode());
    }

    @Override
    public int getCommandQueueCapacity() {
        return commandQueueCapacity;
    }

    @Nonnull
    @Override
    public Queue<MovementCommand> getCommandQueue() {
        return commandQueue;
    }

    @Override
    public int getSentQueueCapacity() {
        return sentQueueCapacity;
    }

    @Nonnull
    @Override
    public Queue<MovementCommand> getSentQueue() {
        return sentQueue;
    }

    @Override
    public String getRechargeOperation() {
        return processModel.getRechargeOperation();
    }

    @Override
    public boolean enqueueCommand(@Nonnull MovementCommand newCommand) {
        boolean result = (commandQueue.size() < commandQueueCapacity && commandQueue.add(newCommand));
        if (result) {
            getProcessModel().commandEnqueued(newCommand);
            LOG.info("vehicle {} enqueue command successfully", getName());
        } else {
            LOG.error("vehicle {} enqueue command successfully", getName());
        }
        return result;
    }

    @Override
    public void clearCommandQueue() {
        commandQueue.clear();
        sentQueue.clear();
        //LOG.info("vehicle {} start to withdraw the order", getName());
        adapterCommandQueue.add(new WithdrawOrderCommand());
    }

    @Nonnull
    @Override
    public ExplainedBoolean canProcess(@Nonnull List<String> operations) {
        Objects.requireNonNull(operations, "operations");
        return new ExplainedBoolean(true, "thie vehicle can do everything");
    }

    @Override
    public void processMessage(@Nullable Object message) {

    }

    @Override
    public void execute(@Nonnull AdapterCommand command) {
        if (adapterCommandQueue.size() >= adapterCommandQueueCapacity) {
            LOG.warn("vehicle {} adapter command queue is fully, and will drop this command", getName());
        }

        if (!adapterCommandQueue.add(command)) {
            LOG.error("vehicle {} adapter command queue add command error!", getName());
        }
    }

    @Override
    public DriveOrder getCurrentDriveOrder() {
        return driveOrder;
    }

    @Override
    public void setCurrentDriveOrder(DriveOrder currentDriveOrder) {
        this.driveOrder = currentDriveOrder;
    }

    @Override
    public void abortCurrentDriveOrder() {
        this.driveOrder = null;
    }

    public String getName() {
        return vehicle.getName();
    }

    @Override
    public void propertyChange(PropertyChangeEvent propertyChangeEvent) {

    }

    @Override
    public void onConnect() {
        isConnected.compareAndSet(false, true);
        LOG.info("isConnected is {}", isConnected.get());
        getProcessModel().setCommAdapterConnected(true);
        getProcessModel().setVehicleState(Vehicle.State.IDLE);
    }

    @Override
    public void onDisconnect() {
        isConnected.compareAndSet(true, false);
        getProcessModel().setCommAdapterConnected(false);
        getProcessModel().setVehicleState(Vehicle.State.OFFLINE);
        if (!isEnabled()) {
            return;
        }
        LOG.info("vehicle {} is disconnect, and will reconnect after 5 seconds", getName());
    }

    @Override
    public void receivedResponse(Response response) {
        if (receiveQueue.size() >= receiveQueueCapacity) {
            LOG.warn("vehicle {} receive queue is fully", getName());
            return;
        }
        if (!receiveQueue.isEmpty() && Arrays.equals(lastReceiveResponse.getRawContent(), response.getRawContent())) {
            LOG.info("vehicle {} receive same response and will reject it", getName());
            return;
        }
        if (!receiveQueue.add(response)) {
            LOG.error("vehicle {} receive queue add receive data error!", getName());
        } else {
            lastReceiveResponse = response;
        }
    }

    @Override
    public List<ChannelHandler> getHandlerList(Object param) {
        return Arrays.asList(new IdleStateHandler(10, 2, 0, TimeUnit.SECONDS),
                new FixedLengthFrameDecoder(ExampleAdapterConstants.EXAMPLE_TELEGRAM_LENGTH),
                new ExampleByteToResponseHandler(getName()));
    }

    private class SendDataCyclicTask extends CyclicTask {
        private int dealNumber;
        private boolean isNeedFree;

        public SendDataCyclicTask() {
            this(500);
        }

        public SendDataCyclicTask(long tSleep) {
            super(tSleep);
        }

        @Override
        protected void runActualTask() {
            dealNumber = 0;
            isNeedFree = false;
            /*-- 处理收到的车辆主动发来的帧 --*/
            while (!receiveQueue.isEmpty() && dealNumber++ < 8) {
                Response resp = receiveQueue.poll();
                if (resp instanceof HeartBeatResponse) {
                    HeartBeatResponse heartBeatResponse = (HeartBeatResponse) resp;
                    getProcessModel().setVehiclePosition(String.valueOf(heartBeatResponse.getPointName()));
                    getProcessModel().setVehicleState(TelegramUtils.parsingExampleVehicleState(heartBeatResponse.getStatus()));
                    getProcessModel().setVehicleEnergyLevel(heartBeatResponse.getElectricity());
                    if (heartBeatResponse.getErrorCode() != 0) {
                        getProcessModel().setErrorCode(heartBeatResponse.getErrorCode());
                    }
                    isNeedFree = (heartBeatResponse.getModel() == 2);
                    if (!sentQueue.isEmpty() && sentQueue.peek().getStep().getDestinationPoint().getName().equals(getProcessModel().getVehiclePosition())) {
                        MovementCommand cmd = sentQueue.poll();
                        LOG.info("vehicle {} execute the command {}", getName(), cmd);
                        synchronized (ExampleVehicleCommAdapter.this) {
                            getProcessModel().commandExecuted(cmd);
                        }
                    }
                }
            }

            if (!isConnected.get()) {
                LOG.error("vehicle {} is disconnected", getName());
                return;
            }

            /*-- 发送释放点 --*/
            if (isNeedFree) {
                LOG.info("vehicle {} starts to send free points info", getName());
                List<Point> points = plantModelService.fetchObjects(Point.class)
                        .stream()
                        .filter(point -> point.getProperty("free") != null)
                        .collect(Collectors.toList());
                for (int i = 0, size = points.size(); i < size; i++) {
                    SendFreePointResponse resp = (SendFreePointResponse) sendRequest(new SendFreePointRequest(points.get(i)), 3);
                    if (resp == null) {
                        LOG.error("vehicle {} send free point error", getName());
                        return;
                    }
                }
                SendFreePointCheckResponse resp = (SendFreePointCheckResponse) sendRequest(new SendFreePointCheckRequest(), 3);
                if (resp == null || resp.getFreePointNum() != points.size()) {
                    LOG.error("vehicle {} check free points info error", getName());
                    return;
                }
                LOG.info("vehicle {} has sent free points info finished", getName());
            }

            channelManager.sendTelegramWithoutFuture(getName(), new HeartBeatRequest());
            sleepUninterruptibly(100, TimeUnit.MILLISECONDS);

            /*-- 没有订单 --*/
            if (!isHasOrder) {
                /*-- 处理发过来的命令 --*/
                dealNumber = 0;
                while (!adapterCommandQueue.isEmpty() && dealNumber++ < 8) {
                    AdapterCommand cmd = adapterCommandQueue.poll();
                    if (cmd instanceof SetVehiclePositionCommand) {
                        LOG.info("adapter start to set position vehicle {}", getName());
                        Point point = ((SetVehiclePositionCommand) cmd).getPoint();
                        SetVehiclePositionResponse resp = (SetVehiclePositionResponse) sendRequest(new SetVehiclePositionRequest(point), 3);
                        if (resp != null) {
                            LOG.info("set {} position to {} successfully", getName(), point.getName());
                            getProcessModel().setVehiclePosition(point.getName());
                        } else {
                            LOG.error("set {} position failed", getName());
                        }
                    } else if (cmd instanceof WithdrawOrderCommand) {
                        //LOG.info("vehicle {} start to execute withdraw order command", getName());
                        WithdrawOrderResponse resp = (WithdrawOrderResponse) sendRequest(new WithdrawOrderRequest(), 3);
                        if (resp == null) {
                            LOG.error("vehicle {} withdraw order failed", getName());
                        } else {
                            LOG.info("vehicle {} withdraw order successful", getName());
                        }
                    } else {
                        LOG.info("vehicle {} execute other command", getName());
                    }
                }

                /*-- 执行订单的步骤 --*/
                while (!commandQueue.isEmpty()) {
                    MovementCommand cmd = commandQueue.poll();
                    SendStepResponse resp = (SendStepResponse) sendRequest(new SendStepRequest(cmd), 3);
                    if (resp == null) {
                        LOG.error("vehicle {} send command [src = {}, dest = {}, operation = {}] failed",
                                getName(),
                                cmd.getStep().getPath().getSourcePoint().getName(),
                                cmd.getStep().getDestinationPoint().getName(),
                                cmd.getOperation());

                        synchronized (ExampleVehicleCommAdapter.this) {
                            getProcessModel().commandFailed(cmd);
                            return;
                        }
                    } else {
                        LOG.info("vehicle {} send command [src = {}, dest = {}, operation = {}] successful",
                                getName(),
                                (cmd.getStep().getPath() == null ? null : cmd.getStep().getPath().getSourcePoint().getName()),
                                cmd.getStep().getDestinationPoint().getName(),
                                cmd.getOperation());
                        sentQueue.add(cmd);
                        if (commandQueue.isEmpty()) {
                            SendStepCheckResponse checkResponse = (SendStepCheckResponse) sendRequest(new SendStepCheckRequest(), 3);
                            if (checkResponse == null || checkResponse.getStepNum() != sentQueue.size()) {
                                LOG.error("vehicle {} send step check error", getName());
                                synchronized (ExampleVehicleCommAdapter.this) {
                                    getProcessModel().commandFailed(cmd);
                                    return;
                                }
                            }
                        }
                        synchronized (ExampleVehicleCommAdapter.this) {
                            getProcessModel().commandSent(cmd);
                        }
                    }
                }
            }
            isHasOrder = !sentQueue.isEmpty();
        }

        /*-- 发送函数 --*/
        private Response sendRequest(Request request, int tryTime) {
            for (int i = 0; i < tryTime; i++) {
                sleepUninterruptibly(50, TimeUnit.MILLISECONDS);
                Future<Object> promise = channelManager.sendTelegram(getName(), request);
                if (promise != null) {
                    try {
                        // 尝试在2秒内获得结果
                        Object result = promise.get(2, TimeUnit.SECONDS);
                        if (promise.isDone() && result instanceof Response) {
                            Response temp = (Response) result;
                            if (temp.isCorrectResponse() && temp.requestEquals(request)) {
                                LOG.info("vehicle {} receive correct telegram {}", getName(), temp.getRawContent());
                                return temp;
                            } else {
                                LOG.error("vehicle {} receive error telegram {}", getName(), temp.getRawContent());
                            }
                        } else {
                            LOG.error("vehicle {} did not receive any data until timeout", getName());
                        }
                    } catch (TimeoutException e) {
                        LOG.warn("vehicle {} send telegram {} failed with get response timeout", getName(), request.getRawContent());
                    } catch (InterruptedException e) {
                        LOG.warn("vehicle {} send telegram {} failed with unexpect interrupt", getName(), request.getRawContent());
                    } catch (ExecutionException e) {
                        LOG.warn("vehicle {} send telegram {} failed with {}", getName(), request.getRawContent(), e.getMessage());
                        return null;
                    }
                }
            }
            return null;
        }

    }

}
