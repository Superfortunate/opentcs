package org.opentcs.adapter.example;

import com.google.inject.assistedinject.Assisted;
import io.netty.channel.ChannelHandler;
import io.netty.handler.codec.FixedLengthFrameDecoder;
import io.netty.handler.timeout.IdleStateHandler;
import org.opentcs.components.kernel.services.PlantModelService;
import org.opentcs.customizations.kernel.KernelExecutor;
import org.opentcs.data.model.Point;
import org.opentcs.data.model.Vehicle;
import org.opentcs.data.order.DriveOrder;
import org.opentcs.drivers.vehicle.AdapterCommand;
import org.opentcs.drivers.vehicle.MovementCommand;
import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.drivers.vehicle.management.VehicleProcessModelTO;
import org.opentcs.drivers.vehicle.network.*;
import org.opentcs.adapter.example.commands.SetVehiclePositionCommand;
import org.opentcs.adapter.example.commands.WithdrawOrderCommand;
import org.opentcs.adapter.example.netty.handler.ExampleEncodeDecodeHandler;
import org.opentcs.adapter.example.netty.telegram.request.*;
import org.opentcs.adapter.example.netty.telegram.response.HeartBeatResponse;
import org.opentcs.adapter.example.netty.telegram.response.SendFreePointCheckResponse;
import org.opentcs.adapter.example.netty.telegram.response.SendStepCheckResponse;
import org.opentcs.adapter.network.TelegramUtils;
import org.opentcs.adapter.network.VehicleClient;
import org.opentcs.util.ExplainedBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.inject.Inject;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

import static com.google.common.util.concurrent.Uninterruptibles.sleepUninterruptibly;
import static java.util.Objects.requireNonNull;

/**
 * @author jos
 * @date 2022/4/9 09:44:30
 * @description wifi车辆通信适配器
 */

public class ExampleWifiCommAdapter implements
                                   VehicleCommAdapter,
                                   PropertyChangeListener,
                                   VehicleListener {
    private static final Logger LOG = LoggerFactory.getLogger(ExampleWifiCommAdapter.class);
    private static final Integer RECEIVE_COMMAND_QUEUE_CAPACITY = 8;
    private static final Integer SENT_COMMAND_QUEUE_CAPACITY = 16;
    private static final Integer ADAPTER_COMMAND_QUEUE_CAPACITY = 16;
    private static final Integer RECEIVE_RESPONSE_QUEUE_CAPACITY = 16;
    private final ClientChannelManager channelManager;
    private final PlantModelService plantModelService;
    private final ScheduledThreadPoolExecutor kernelExecutor;
    private final ExampleProcessModel processModel;
    private final Vehicle vehicle;
    private final AtomicBoolean isConnected;
    private final AtomicBoolean enabled;
    private LinkedBlockingQueue<MovementCommand> receiveCommandQueue;
    private LinkedBlockingQueue<MovementCommand> sentCommandQueue;
    private LinkedBlockingQueue<AdapterCommand> adapterCommandQueue;
    private LinkedBlockingQueue<Response> receiveResponseQueue;
    private DriveOrder driveOrder;
    private boolean initialized;
    private volatile Response lastReceiveResponse;
    private ScheduledFuture<?> cyclicTaskFuture;

    @Inject
    public ExampleWifiCommAdapter(ClientChannelManager channelManager,
                                  PlantModelService plantModelService,
                                  @KernelExecutor ScheduledThreadPoolExecutor kernelExecutor,
                                  @Assisted Vehicle vehicle) {
        this.channelManager = requireNonNull(channelManager, "channelManager");
        this.plantModelService = requireNonNull(plantModelService, "plantModelService");
        this.kernelExecutor = requireNonNull(kernelExecutor, "kernelExecutor");
        this.vehicle = requireNonNull(vehicle, "vehicle");
        this.processModel = new ExampleProcessModel(vehicle);
        this.isConnected = new AtomicBoolean(false);
        this.enabled = new AtomicBoolean(false);
    }

    @Override
    public void propertyChange(PropertyChangeEvent evt) {

    }

    @Override
    public void initialize() {
        if (isInitialized()) {
            return;
        }
        this.receiveCommandQueue = new LinkedBlockingQueue<>(RECEIVE_COMMAND_QUEUE_CAPACITY);
        this.sentCommandQueue = new LinkedBlockingQueue<>(SENT_COMMAND_QUEUE_CAPACITY);
        this.adapterCommandQueue = new LinkedBlockingQueue<>(ADAPTER_COMMAND_QUEUE_CAPACITY);
        this.receiveResponseQueue = new LinkedBlockingQueue<>(RECEIVE_RESPONSE_QUEUE_CAPACITY);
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
        disable();
        this.receiveCommandQueue.clear();
        this.sentCommandQueue.clear();
        this.adapterCommandQueue.clear();
        this.receiveCommandQueue.clear();
        this.receiveCommandQueue = null;
        this.sentCommandQueue = null;
        this.adapterCommandQueue = null;
        this.receiveResponseQueue = null;
        initialized = false;
    }

    @Override
    public synchronized void enable() {
        if (enabled.compareAndSet(false, true)) {
            this.isConnected.set(false);
            if (vehicle.getCurrentPosition() != null) {
                getProcessModel().setVehiclePosition(vehicle.getCurrentPosition().getName());
            }
            getProcessModel().setCommAdapterEnabled(true);
            getProcessModel().setVehicleState(Vehicle.State.OFFLINE);
            getProcessModel().setCommAdapterConnected(false);
            channelManager.register(vehicle.getName(),
                    this,
                    getProcessModel().getIp(),
                    getProcessModel().getPort());
            this.cyclicTaskFuture = kernelExecutor.scheduleWithFixedDelay(new AdapterCyclicTask(),
                    200,
                    1000,
                    TimeUnit.MILLISECONDS);
            LOG.info("vehicle {} is enabled", vehicle.getName());
        }

    }

    @Override
    public synchronized void disable() {
        if (enabled.compareAndSet(true,false)) {
            // TODO 去除线程池里的线程
            this.cyclicTaskFuture.cancel(false);
            this.cyclicTaskFuture = null;
            channelManager.unregister(vehicle.getName());
            getProcessModel().setVehicleState(Vehicle.State.UNKNOWN);
            getProcessModel().setCommAdapterConnected(false);
            getProcessModel().setCommAdapterEnabled(false);
            this.isConnected.set(false);
            LOG.info("vehicle {} is disabled", vehicle.getName());
        }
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
        return VehicleCommAdapter.super.createTransferableProcessModel();
    }

    @Override
    public int getCommandQueueCapacity() {
        return RECEIVE_COMMAND_QUEUE_CAPACITY;
    }

    @Nonnull
    @Override
    public Queue<MovementCommand> getCommandQueue() {
        return this.receiveCommandQueue;
    }

    @Override
    public int getSentQueueCapacity() {
        return SENT_COMMAND_QUEUE_CAPACITY;
    }

    @Nonnull
    @Override
    public Queue<MovementCommand> getSentQueue() {
        return this.sentCommandQueue;
    }

    @Override
    public String getRechargeOperation() {
        return getProcessModel().getRechargeOperation();
    }

    @Override
    public synchronized boolean enqueueCommand(@Nonnull MovementCommand newCommand) {
        try {
            if (this.receiveCommandQueue.offer(newCommand)) {
                LOG.debug("vehicle {} enqueue command {}", vehicle.getName(), newCommand.toString());
                getProcessModel().commandEnqueued(newCommand);
                return true;
            }
        } catch (Exception ignored) {

        }
        return false;
    }

    @Override
    public synchronized void clearCommandQueue() {
        this.sentCommandQueue.clear();
        this.receiveCommandQueue.clear();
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
    public synchronized DriveOrder getCurrentDriveOrder() {
        return this.driveOrder;
    }

    @Override
    public synchronized void setCurrentDriveOrder(DriveOrder currentDriveOrder) {
        this.driveOrder = currentDriveOrder;
    }

    @Override
    public synchronized void abortCurrentDriveOrder() {
        this.driveOrder = null;
    }

    @Override
    public void onConnect() {
        if (isConnected.compareAndSet(false, true)) {
            LOG.debug("vehicle {} is connected successful", vehicle.getName());
            getProcessModel().setCommAdapterConnected(true);
            getProcessModel().setVehicleState(Vehicle.State.IDLE);
        }
    }

    @Override
    public void onDisconnect() {
        if (isConnected.compareAndSet(true, false)) {
            LOG.debug("vehicle {} is disconnected", vehicle.getName());
            getProcessModel().setCommAdapterConnected(false);
            getProcessModel().setVehicleState(Vehicle.State.OFFLINE);
        }
        if (!isEnabled()) {
            return;
        }
        LOG.debug("vehicle {} will try connect 5s later", vehicle.getName());
        kernelExecutor.schedule(() -> channelManager.connect(vehicle.getName()), 5, TimeUnit.SECONDS);
    }

    @Override
    public void receivedResponse(Response response) {
        requireNonNull(response, "response");
        if (lastReceiveResponse != null &&
                Arrays.equals(lastReceiveResponse.getRawContent(), response.getRawContent())) {
            return;
        }
        try {
            this.receiveResponseQueue.offer(response);
            lastReceiveResponse = response;
        } catch (Exception ignore) {

        }
    }

    @Override
    public List<ChannelHandler> getHandlerList(Object param) {
        requireNonNull(param, "param");
        VehicleClient client = (VehicleClient) param;
        return Arrays.asList(new IdleStateHandler(12, 4, 0, TimeUnit.SECONDS),
                new FixedLengthFrameDecoder(ExampleAdapterConstants.EXAMPLE_TELEGRAM_LENGTH),
                new ExampleEncodeDecodeHandler(vehicle.getName(), client));
    }

    private class AdapterCyclicTask implements Runnable {

        private boolean isNeedFree;
        // 车辆确认开关，只有按下开关才能发送后面的订单
        private boolean isSwitchConfirm;

        @Override
        public void run() {

            isNeedFree = false;

            try {

                handleReceiveResponse();

                handleSendFreePoints();

                // 发送心跳包
                channelManager.sendTelegramWithoutFuture(getProcessModel().getName(), new HeartBeatRequest());

                handleAdapterCommand();

                handleOrderCommand();

            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        private void handleReceiveResponse() {
            for (int i = 0; i < 16 && 0 < receiveResponseQueue.size(); i ++) {
                Response response = receiveResponseQueue.poll();
                if (response instanceof HeartBeatResponse) {
                    processingHeartBeatResponse((HeartBeatResponse) response);
                }
            }
        }

        // 给车辆发送释放点信息
        private void handleSendFreePoints() {
            if (!isNeedFree) {
                return;
            }
            LOG.debug("vehicle {} starts to send free points info", vehicle.getName());
            Set<Point> freePointSet = plantModelService
                    .fetchObjects(Point.class, (point) -> Objects.nonNull(point.getProperty("free")));
            for (Point freePoint : freePointSet) {
                Response response = sendRequest(new SendFreePointRequest(freePoint));
                if (Objects.isNull(response)) {
                    LOG.error("vehicle {} send free point error", vehicle.getName());
                    return;
                }
            }
            SendFreePointCheckResponse response = (SendFreePointCheckResponse) sendRequest(new SendFreePointCheckRequest());
            if (response == null || response.getFreePointNum() != freePointSet.size()) {
                LOG.error("vehicle {} check free points info error", vehicle.getName());
            }
            LOG.debug("vehicle {} has sent free points info finished", vehicle.getName());
        }

        // 处理车辆的心跳信息包
        private void processingHeartBeatResponse(HeartBeatResponse response) {
            String currentPointName = String.valueOf(response.getPointName());
            Point currentPoint = plantModelService.fetchObject(Point.class, currentPointName);
            if (Objects.nonNull(currentPoint)) {
                getProcessModel().setVehiclePosition(currentPoint.getName());
            }
            getProcessModel().setVehicleState(TelegramUtils.parsingExampleVehicleState(response.getStatus()));
            getProcessModel().setVehicleEnergyLevel(response.getElectricity());
            isNeedFree = isNeedFree || (response.getModel() == 2);
            MovementCommand cmd = sentCommandQueue.peek();
            if (Objects.nonNull(cmd) && currentPointName.equals(cmd.getStep().getDestinationPoint().getName())) {
                LOG.debug("vehicle {} execute the command {} successful", vehicle.getName(), cmd);
                synchronized (ExampleWifiCommAdapter.this) {
                    sentCommandQueue.poll();
                    getProcessModel().commandExecuted(cmd);
                }
            }
        }

        // 向车辆发送下达的命令
        private void handleAdapterCommand() {
            while (!adapterCommandQueue.isEmpty()) {
                AdapterCommand executeCommand = adapterCommandQueue.poll();
                if (executeCommand instanceof WithdrawOrderCommand) {
                    Response response = sendRequest(new WithdrawOrderRequest());
                    isSwitchConfirm = false;
                    LOG.debug("vehicle {} withdraw order result {}", vehicle.getName(),
                            Objects.nonNull(response));
                } else if (executeCommand instanceof SetVehiclePositionCommand) {
                    // 有执行的订单时，不允许设置位置
                    if (!sentCommandQueue.isEmpty() || !receiveCommandQueue.isEmpty()) {
                        continue;
                    }
                    Point point = ((SetVehiclePositionCommand) executeCommand).getPoint();
                    Response response = sendRequest(new SetVehiclePositionRequest(point));
                    LOG.debug("set vehicle {} to position {}, and result is {}",
                            vehicle.getName(),
                            point.getName(),
                            Objects.nonNull(response));
                    getProcessModel().setVehiclePosition(
                            Objects.nonNull(response) ? point.getName() : null);
                } else {
                    LOG.error("vehicle {} can't execute unknown command", vehicle.getName());
                }
            }
        }

        private void handleOrderCommand() {
            while (!receiveCommandQueue.isEmpty() && isSwitchConfirm) {
                MovementCommand cmd = receiveCommandQueue.poll();
                Response response = sendRequest(new SendStepRequest(cmd));

                synchronized (ExampleWifiCommAdapter.this) {
                    if (response == null) {
                        getProcessModel().commandFailed(cmd);
                        return;
                    }
                    sentCommandQueue.offer(cmd);
                    getProcessModel().commandSent(cmd);
                }

                if (cmd.isFinalMovement()) {
                    SendStepCheckResponse checkResponse = (SendStepCheckResponse) sendRequest(new SendStepCheckRequest());
                    synchronized (ExampleWifiCommAdapter.this) {
                        if (checkResponse == null || checkResponse.getStepNum() != sentCommandQueue.size()) {
                            LOG.error("vehicle {} send step check error", vehicle.getName());
                            getProcessModel().commandFailed(cmd);
                            return;
                        }
                    }
                }
            }
        }

        // 向车辆发送数据
        private Response sendRequest(Request request) {
            for (int i = 0; i < 3; i++) {
                try {
                    Thread.sleep(50);
                    Future<Object> future = channelManager.sendTelegram(null, request);
                    if (future != null) {
                        Object result = future.get(4, TimeUnit.SECONDS);
                        if (future.isDone() && (result instanceof Response)) {
                            Response tempResponse = (Response) result;
                            if (tempResponse.isCorrectResponse() && tempResponse.requestEquals(request)) {
                                return tempResponse;
                            }
                            LOG.debug("vehicle {} receive error telegram {}", vehicle.getName(),
                                    tempResponse.getRawContent());
                        } else {
                            LOG.error(((RuntimeException) result).getMessage());
                        }
                    }
                } catch (Exception e) {
                    LOG.debug("vehicle {} send telegram {} failed with {}: {}",
                            vehicle.getName(),
                            request.getRawContent(),
                            e.getClass().getSimpleName(),
                            e.getMessage());
                }
                sleepUninterruptibly(100, TimeUnit.MILLISECONDS);
            }
            return null;
        }
    }
}
