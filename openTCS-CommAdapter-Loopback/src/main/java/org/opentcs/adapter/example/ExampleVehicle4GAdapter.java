package org.opentcs.adapter.example;

import com.google.inject.Inject;
import com.google.inject.assistedinject.Assisted;
import io.netty.channel.ChannelHandler;
import org.opentcs.components.kernel.services.PlantModelService;
import org.opentcs.data.model.GPSPosition;
import org.opentcs.data.model.Point;
import org.opentcs.data.model.Vehicle;
import org.opentcs.data.order.DriveOrder;
import org.opentcs.drivers.vehicle.AdapterCommand;
import org.opentcs.drivers.vehicle.MovementCommand;
import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.adapter.example.commands.SetVehiclePositionCommand;
import org.opentcs.adapter.example.commands.WithdrawOrderCommand;
import org.opentcs.drivers.vehicle.management.VehicleProcessModelTO;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;
import org.opentcs.drivers.vehicle.network.ServerChannelManager;
import org.opentcs.drivers.vehicle.network.VehicleListener;
import org.opentcs.adapter.example.netty.telegram.request.*;
import org.opentcs.adapter.example.netty.telegram.response.*;
import org.opentcs.adapter.network.TelegramUtils;
import org.opentcs.util.CyclicTask;
import org.opentcs.util.ExplainedBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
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
public class ExampleVehicle4GAdapter implements VehicleCommAdapter, PropertyChangeListener, VehicleListener {
    private static final Logger LOG = LoggerFactory.getLogger(ExampleVehicle4GAdapter.class);
    private final ConcurrentLinkedQueue<MovementCommand> commandQueue = new ConcurrentLinkedQueue<>();
    private final ConcurrentLinkedQueue<MovementCommand> sentQueue = new ConcurrentLinkedQueue<>();
    private final ConcurrentLinkedQueue<AdapterCommand> adapterCommandQueue = new ConcurrentLinkedQueue<>();
    private final ConcurrentLinkedQueue<Response> receiveQueue = new ConcurrentLinkedQueue<>();
    private final ServerChannelManager channelManager;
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
    private AtomicBoolean enabled;
    private volatile Response lastReceiveResponse;

    @Inject
    public ExampleVehicle4GAdapter(@Assisted Vehicle vehicle, PlantModelService plantModelService, ServerChannelManager channelManager) {
        this.vehicle = requireNonNull(vehicle, "vehicle");
        this.plantModelService = requireNonNull(plantModelService, "plantModelService");
        this.channelManager = requireNonNull(channelManager, "serverChannelManager");
        this.processModel = new ExampleProcessModel(vehicle);
        this.commandQueueCapacity = 128;
        this.sentQueueCapacity = 128;
        this.adapterCommandQueueCapacity = 16;
        this.receiveQueueCapacity = 16;
        this.isConnected = new AtomicBoolean(false);
        this.driveOrder = null;
        this.sendCyclicTask = null;
        this.initialized = false;
        this.enabled = new AtomicBoolean(false);
    }

    @Override
    public synchronized void initialize() {
        if (isInitialized()) {
            return;
        }
        if (!channelManager.isInitialized()) {
            channelManager.initialize();
        }
        initialized = true;
    }

    @Override
    public synchronized boolean isInitialized() {
        return initialized;
    }

    @Override
    public synchronized void terminate() {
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
        getProcessModel().setVehicleState(Vehicle.State.OFFLINE);
        getProcessModel().setCommAdapterConnected(false);
        channelManager.register(getProcessModel().getAuthKey(), getName(), this);
        sendCyclicTask = new AdapterCyclicTask(500);
        Thread simThread = new Thread(sendCyclicTask, "4G-simulationTask-" + getName());
        simThread.start();
        enabled.compareAndSet(false, true);
        LOG.info("vehicle {} is enabled but not connected", getName());
    }

    @Override
    public void disable() {
        if (!isEnabled()) {
            return;
        }
        enabled.compareAndSet(true, false);
        channelManager.unregister(getProcessModel().getAuthKey());
        sendCyclicTask.terminate();
        sendCyclicTask = null;
        getProcessModel().setVehicleState(Vehicle.State.UNKNOWN);
        getProcessModel().setVehiclePosition(null);
        getProcessModel().setCommAdapterConnected(false);
        getProcessModel().setCommAdapterEnabled(false);
        LOG.info("vehicle {} is disabled", getName());
    }

    @Override
    public boolean isEnabled() {
        return enabled.get();
    }

    @Nonnull
    @Override
    public ExampleProcessModel getProcessModel() {
        return processModel;
    }

    @Nonnull
    @Override
    public VehicleProcessModelTO createTransferableProcessModel() {
        return new VehicleProcessModelTO().setCommAdapterConnected(getProcessModel().isCommAdapterConnected()).setCommAdapterEnabled(getProcessModel().isCommAdapterEnabled()).setEnergyLevel(getProcessModel().getVehicleEnergyLevel()).setVehicleState(getProcessModel().getVehicleState()).setVehiclePosition(getProcessModel().getVehiclePosition()).setVehicleName(getName()).setOrientationAngle(getProcessModel().getVehicleOrientationAngle()).setErrorCode(getProcessModel().getErrorCode());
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
        this.driveOrder = requireNonNull(currentDriveOrder, "driverOrder");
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
        if (isConnected.compareAndSet(false, true)) {
            LOG.info("vehicle {} is connected successful", getName());
            getProcessModel().setCommAdapterConnected(true);
            getProcessModel().setVehicleState(Vehicle.State.IDLE);
        }
    }

    @Override
    public void onDisconnect() {
        if (isConnected.compareAndSet(true, false)) {
            LOG.info("vehicle {} is disconnected", getName());
            getProcessModel().setCommAdapterConnected(false);
            getProcessModel().setVehicleState(Vehicle.State.OFFLINE);
        }
    }

    @Override
    public void receivedResponse(Response response) {
        if (!receiveQueue.isEmpty() && Arrays.equals(lastReceiveResponse.getRawContent(), response.getRawContent())) {
            LOG.info("vehicle {} receive same response and will reject it", getName());
            return;
        }
        if (receiveQueue.size() >= receiveQueueCapacity) {
            receiveQueue.poll();
        }
        if (!receiveQueue.add(response)) {
            LOG.error("vehicle {} receive queue add receive data error!", getName());
        } else {
            lastReceiveResponse = response;
        }
    }

    @Override
    public List<ChannelHandler> getHandlerList(Object param) {
        return null;
    }

    private class AdapterCyclicTask extends CyclicTask {
        private int dealNumber;
        private boolean isNeedFree;
        private boolean isQueryOrder;

        public AdapterCyclicTask() {
            this(500);
        }

        public AdapterCyclicTask(long tSleep) {
            super(tSleep);
            this.isQueryOrder = false;
        }

        @Override
        protected void runActualTask() {
            dealNumber = 0;
            isNeedFree = false;

            while (!receiveQueue.isEmpty() && dealNumber++ < 16) {
                Response resp = receiveQueue.poll();
                if (resp instanceof HeartBeatResponse) {
                    processingHeartBeat((HeartBeatResponse) resp);
                } else if (resp instanceof VehiclePositionResponse) {
                    processingVehiclePosition((VehiclePositionResponse) resp);
                } else if (resp instanceof QueryCurrentOrderResponse) {
                    isQueryOrder = true;
                }
            }

            if (!isConnected.get()) {
                LOG.debug("vehicle {} is disconnected, and wait the vehicle connected", getName());
                return;
            }

            if (isNeedFree) {
                LOG.debug("vehicle {} starts to send free points info", getName());
                List<Point> pointList = plantModelService.fetchObjects(Point.class).stream().filter(point -> point.getProperty("free") != null).collect(Collectors.toList());
                for (int i = 0, size = pointList.size(); i < size; i++) {
                    LOG.debug("the {} free point name = {}, position = {}", i, pointList.get(i).getName(), pointList.get(i).getPosition());
                    SendFreePointResponse resp = (SendFreePointResponse) sendRequest(new SendFreePointRequest(pointList.get(i)), 3);
                    if (resp == null) {
                        LOG.error("vehicle {} send free point error", getName());
                        return;
                    }
                }
                SendFreePointCheckResponse resp = (SendFreePointCheckResponse) sendRequest(new SendFreePointCheckRequest(), 3);
                if (resp == null || resp.getFreePointNum() != pointList.size()) {
                    LOG.error("vehicle {} check free points info error", getName());
                    return;
                }
                LOG.info("vehicle {} has sent free points info finished", getName());
            }

            channelManager.sendTelegramWithoutFuture(getProcessModel().getAuthKey(), new HeartBeatRequest());

            if (sentQueue.isEmpty()) {
                dealNumber = 0;
                while (!adapterCommandQueue.isEmpty() && dealNumber++ < 16) {
                    AdapterCommand executeCmd = adapterCommandQueue.poll();
                    if (executeCmd instanceof WithdrawOrderCommand) {
                        WithdrawOrderResponse resp = (WithdrawOrderResponse) sendRequest(new WithdrawOrderRequest(), 3);
                        isQueryOrder = false;
                        if (resp == null) {
                            LOG.error("vehicle {} withdraw order failed", getName());
                            return;
                        } else {
                            LOG.info("vehicle {} withdraw order successful", getName());
                        }
                    } else if (executeCmd instanceof SetVehiclePositionCommand) {
                        LOG.info("adapter start to set position vehicle {}", getName());
                        Point point = ((SetVehiclePositionCommand) executeCmd).getPoint();
                        SetVehiclePositionResponse resp = (SetVehiclePositionResponse) sendRequest(new SetVehiclePositionRequest(point), 3);
                        if (resp != null) {
                            LOG.debug("set {} position to {} successfully",
                                    getName(),
                                    point.getName());
                            getProcessModel().setVehiclePosition(point.getName());
                        } else {
                            LOG.error("set {} position failed", getName());
                            return;
                        }
                    } else {
                        LOG.info("vehicle {} execute other command", getName());
                    }
                }

                while (!commandQueue.isEmpty() && isQueryOrder) {
                    MovementCommand cmd = commandQueue.poll();
                    SendStepResponse resp = (SendStepResponse) sendRequest(new SendStepRequest(cmd), 3);
                    if (resp == null) {
                        LOG.error("vehicle {} send command [src = {}, dest = {}, operation = {}] failed",
                                getName(),
                                cmd.getStep().getPath().getSourcePoint().getName(),
                                cmd.getStep().getDestinationPoint().getName(),
                                cmd.getOperation());

                        synchronized (ExampleVehicle4GAdapter.this) {
                            getProcessModel().commandFailed(cmd);
                            return;
                        }
                    } else {
                        LOG.debug("vehicle {} send command [src = {}, dest = {}, operation = {}] " +
                                        "successful",
                                getName(),
                                (cmd.getStep().getPath() == null ? null : cmd.getStep().getPath().getSourcePoint().getName()),
                                cmd.getStep().getDestinationPoint().getName(),
                                cmd.getOperation());
                        sentQueue.add(cmd);
                        if (commandQueue.isEmpty()) {
                            SendStepCheckResponse checkResponse =
                                    (SendStepCheckResponse) sendRequest(new SendStepCheckRequest(isQueryOrder), 3);
                            isQueryOrder = !cmd
                                    .getStep()
                                    .getDestinationPoint()
                                    .getName()
                                    .equals(cmd.getRoute().getFinalDestinationPoint().getName());
                            if (checkResponse == null || checkResponse.getStepNum() != sentQueue.size()) {
                                LOG.error("vehicle {} send step check error", getName());
                                synchronized (ExampleVehicle4GAdapter.this) {
                                    getProcessModel().commandFailed(cmd);
                                    return;
                                }
                            }
                        }
                        synchronized (ExampleVehicle4GAdapter.this) {
                            getProcessModel().commandSent(cmd);
                        }
                    }
                }
            }

        }

        private void processingHeartBeat(HeartBeatResponse resp) {
            getProcessModel().setVehiclePosition(String.valueOf(resp.getPointName()));
            getProcessModel().setVehicleState(TelegramUtils.parsingExampleVehicleState(resp.getStatus()));
            getProcessModel().setVehicleEnergyLevel(resp.getElectricity());
            getProcessModel().setErrorCode(resp.getErrorCode());
            isNeedFree = isNeedFree || (resp.getModel() == 2);
            LOG.debug("receive heart beat is {}", resp.toString());
            MovementCommand cmd = sentQueue.peek();
            if (cmd != null && cmd.getStep().getDestinationPoint().getName().equals(getProcessModel().getVehiclePosition())) {
                LOG.info("vehicle {} execute the command {} successful", getName(), cmd);
                synchronized (ExampleVehicle4GAdapter.this) {
                    sentQueue.poll();
                    getProcessModel().commandExecuted(cmd);
                }
            }
        }

        private void processingVehiclePosition(VehiclePositionResponse resp) {
            getProcessModel().publishGPSPosition(new GPSPosition(resp.getLng(), resp.getLat()));
        }

        private Response sendRequest(Request request, int tryTime) {
            for (int i = 0; i < tryTime; i++) {
                sleepUninterruptibly(50, TimeUnit.MILLISECONDS);
                Future<Object> promise = channelManager.sendTelegram(getProcessModel().getAuthKey(), request);
                if (promise != null) {
                    try {
                        Object result = promise.get(2, TimeUnit.SECONDS);
                        if (promise.isDone() && (result instanceof Response)) {
                            Response temp = (Response) result;
                            if (temp.isCorrectResponse() && temp.requestEquals(request)) {
                                //LOG.info("vehicle {} receive correct telegram {}", getName(),
                                // temp.getRawContent());
                                return temp;
                            } else {
                                LOG.error("vehicle {} receive error telegram {}", getName(), temp.getRawContent());
                            }
                        } else {
                            LOG.error(((RuntimeException) result).getMessage());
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
