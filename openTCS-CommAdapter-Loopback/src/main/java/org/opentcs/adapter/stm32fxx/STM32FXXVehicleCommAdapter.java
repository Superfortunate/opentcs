package org.opentcs.adapter.stm32fxx;

import com.google.inject.assistedinject.Assisted;
import io.netty.channel.ChannelHandler;
import io.netty.handler.codec.FixedLengthFrameDecoder;
import io.netty.handler.timeout.IdleStateHandler;
import org.opentcs.adapter.utils.AdapterUtils;
import org.opentcs.components.kernel.services.PlantModelService;
import org.opentcs.customizations.kernel.KernelExecutor;
import org.opentcs.data.model.Path;
import org.opentcs.data.model.Point;
import org.opentcs.data.model.Vehicle;
import org.opentcs.data.order.DriveOrder;
import org.opentcs.drivers.vehicle.AdapterCommand;
import org.opentcs.drivers.vehicle.MovementCommand;
import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.adapter.example.commands.SetVehiclePositionCommand;
import org.opentcs.drivers.vehicle.management.VehicleProcessModelTO;
import org.opentcs.drivers.vehicle.models.STM32FXXProcessModelTO;
import org.opentcs.drivers.vehicle.network.ClientChannelManager;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;
import org.opentcs.drivers.vehicle.network.VehicleListener;
import org.opentcs.adapter.network.TelegramUtils;
import org.opentcs.adapter.stm32fxx.netty.handler.ByteToResponseHandler;
import org.opentcs.adapter.stm32fxx.netty.telegram.request.*;
import org.opentcs.adapter.stm32fxx.netty.telegram.response.*;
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
public class STM32FXXVehicleCommAdapter implements
        VehicleCommAdapter,
        PropertyChangeListener,
        VehicleListener {
    private static final Logger LOG = LoggerFactory.getLogger(STM32FXXVehicleCommAdapter.class);
    private static final int telegramLength = STM32FXXAdapterConstants.STM32FXX_TELEGRAM_LENGTH;
    private final ConcurrentLinkedQueue<MovementCommand> commandQueue = new ConcurrentLinkedQueue<>();
    private final ConcurrentLinkedQueue<MovementCommand> sentQueue = new ConcurrentLinkedQueue<>();
    private final ConcurrentLinkedQueue<Response> receiveQueue = new ConcurrentLinkedQueue<>();
    private final ConcurrentLinkedQueue<AdapterCommand> adapterCommandQueue = new ConcurrentLinkedQueue<>();
    private final ClientChannelManager channelManager;
    private final STM32FXXProcessModel processModel;
    private final ScheduledThreadPoolExecutor kernelExecutor;
    private final PlantModelService plantModelService;
    private final int commandQueueCapacity;
    private final int receiveQueueCapacity;
    private final int sentQueueCapacity;
    private final int adapterCommandQueueCapacity;
    private final Vehicle vehicle;
    private final AtomicBoolean isConnected;
    private CyclicTask sendCyclicTask;
    private boolean initialized;
    private boolean enabled;
    private volatile Response lastReceiveResponse;
    private DriveOrder driveOrder;
    private boolean isCheckMap;
    private boolean isSendMap;
    private boolean isHasOrder;
    private String mapName;
    private List<Path> wallList;

    @Inject
    public STM32FXXVehicleCommAdapter(@Assisted Vehicle vehicle,
                                      @KernelExecutor ScheduledThreadPoolExecutor kernelExecutor,
                                      PlantModelService plantModelService,
                                      ClientChannelManager vehicleChannelManager) {
        this.vehicle = requireNonNull(vehicle, "vehicle");
        this.processModel = new STM32FXXProcessModel(vehicle);
        this.kernelExecutor = requireNonNull(kernelExecutor, "kernelExecutor");
        this.plantModelService = requireNonNull(plantModelService, "plantModelService");
        this.channelManager = requireNonNull(vehicleChannelManager, "vehicleChannelManager");
        this.commandQueueCapacity = 128;
        this.sentQueueCapacity = 128;
        this.receiveQueueCapacity = 16;
        this.adapterCommandQueueCapacity = 16;
        this.isConnected = new AtomicBoolean(false);
        this.initialized = false;
        this.enabled = false;
        this.mapName = plantModelService.getModelName();
        this.wallList = plantModelService
                .fetchObjects(Path.class)
                .stream()
                .filter(path -> (path.getProperties().containsKey("type") && path.getProperties().get("type").equals("wall")))
                .collect(Collectors.toList());
    }

    @Override
    public void initialize() {
        if (initialized) {
            LOG.info("vehicle {} is already initialized", getName());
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
        if (!initialized) {
            LOG.info("vehicle {} is already terminate", getName());
            return;
        }

        initialized = false;
    }

    @Override
    public synchronized void enable() {
        if (enabled) {
            LOG.info("vehicle {} is already enabled", getName());
            return;
        }
        isCheckMap = false;
        isSendMap = false;
        isHasOrder = false;
        isConnected.set(false);
        getProcessModel().setVehiclePosition(null);
        getProcessModel().setCommAdapterEnabled(true);
        channelManager.register(getName(), this, getProcessModel().getIp(), getProcessModel().getPort());
        sendCyclicTask = new SendDataCyclicTask(1000);
        Thread simThread = new Thread(sendCyclicTask, getName() + "-stm32fxx-simulationTask");
        simThread.start();
        enabled = true;
        LOG.info("vehicle {} is enabled", getName());
    }

    @Override
    public synchronized void disable() {
        if (!enabled) {
            LOG.info("vehicle {} is already disabled", getName());
            return;
        }
        channelManager.unregister(getName());
        sendCyclicTask.terminate();
        sendCyclicTask = null;
        enabled = false;
        getProcessModel().setCommAdapterEnabled(false);
        LOG.info("vehicle {} is disabled", getName());
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Nonnull
    @Override
    public STM32FXXProcessModel getProcessModel() {
        return processModel;
    }

    @Nonnull
    @Override
    public VehicleProcessModelTO createTransferableProcessModel() {
        return new STM32FXXProcessModelTO()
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
        return STM32FXXAdapterConstants.RECHARGE_OPERATION;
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
    public void propertyChange(PropertyChangeEvent evt) {

    }

    public String getName() {
        return vehicle.getName();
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
        if (getProcessModel().isCommAdapterConnected()) {
            getProcessModel().setCommAdapterConnected(false);
            getProcessModel().setVehicleState(Vehicle.State.OFFLINE);
        }
        if (!isEnabled()) {
            return;
        }
        LOG.debug("vehicle {} is disconnect, and will reconnect after 5 seconds", getName());
        // TODO 重连车辆
        kernelExecutor.schedule(() -> channelManager.connect(getName()), 5, TimeUnit.SECONDS);
    }

    @Override
    public void receivedResponse(Response response) {
        if (receiveQueue.size() >= receiveQueueCapacity) {
            LOG.warn("vehicle {} receive queue is fully", getName());
            return;
        }
        if (lastReceiveResponse != null && Arrays.equals(lastReceiveResponse.getRawContent(), response.getRawContent())) {
            //LOG.info("vehicle {} receive same response and will reject it", getName());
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
        return Arrays.asList(new IdleStateHandler(12, 4, 0, TimeUnit.SECONDS),
                new FixedLengthFrameDecoder(STM32FXXAdapterConstants.STM32FXX_TELEGRAM_LENGTH),
                new ByteToResponseHandler(getName()));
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

    private class SendDataCyclicTask extends CyclicTask {
        // 每次循环最大的处理收到数据和收到命令的数量
        private int dealNumber;

        public SendDataCyclicTask(long tSleep) {
            super(tSleep);
        }

        @Override
        protected void runActualTask() {
            dealNumber = 0;
            // TODO: 将收到的数据进行处理
            while (!receiveQueue.isEmpty() && dealNumber++ < 16) {
                Response resp = receiveQueue.poll();
                // TODO: 处理心跳包
                if (resp instanceof HeartBeatResponse) {
                    processHeartBeat((HeartBeatResponse) resp);
                }
            }

            if (!isConnected.get()) {
                if (getProcessModel().getVehicleState() != Vehicle.State.OFFLINE) {
                    getProcessModel().setVehicleState(Vehicle.State.OFFLINE);
                }
                LOG.error("vehicle {} is disconnected", getName());
                return;
            }

            // TODO: 确认地图
            if (!isCheckMap) {
                //LOG.info("start check vehicle {} store map data", getName());
                CheckMapInfoResponse checkResponse = (CheckMapInfoResponse) sendRequest(new CheckMapInfoRequest(), 3);
                if (checkResponse == null) {
                    LOG.error("vehicle {} check map data failed", getName());
                    return;
                }
                boolean result = (checkResponse.getMapNameHash() == AdapterUtils.getStringHash(mapName))
                        && (checkResponse.getMapWallNum() == wallList.size());
                isCheckMap = true;
                isSendMap = result;
            }

            // TODO: 发送地图
            if (!isSendMap) {
                LOG.info("start send vehicle {} current map data", getName());
                SendMapInfoResponse mapInfoResponse = (SendMapInfoResponse) sendRequest(new SendMapInfoRequest(mapName, wallList.size()), 3);
                if (mapInfoResponse == null) {
                    LOG.error("send map data failure");
                    return;
                }
                for (Path wall : wallList) {
                    Point src = plantModelService.fetchObject(Point.class, wall.getSourcePoint());
                    Point dest = plantModelService.fetchObject(Point.class, wall.getDestinationPoint());
                    SendMapWallResponse mapWallResponse = (SendMapWallResponse) sendRequest(new SendMapWallRequest(src, dest), 3);
                    if (mapWallResponse == null) {
                        LOG.error("send map data failure");
                        return;
                    }
                }
                SendMapEndResponse mapEndResponse = (SendMapEndResponse) sendRequest(new SendMapEndRequest(), 3);
                if (mapEndResponse == null) {
                    LOG.error("send map data failure");
                    return;
                }
                LOG.info("vehicle {} send map data finish", getName());
                isSendMap = true;
            }

            // TODO: 发送心跳帧
            channelManager.sendTelegramWithoutFuture(getName(), new HeartBeatRequest(isHasOrder));
            sleepUninterruptibly(100, TimeUnit.MILLISECONDS);

            if (!isHasOrder) {
                dealNumber = 0;
                // TODO: 处理发过来其他命令
                while (!adapterCommandQueue.isEmpty() && dealNumber++ < 16) {
                    AdapterCommand cmd = adapterCommandQueue.poll();
                    if (cmd instanceof SetVehiclePositionCommand) {
                        LOG.info("adapter start to send position vehicle {}", getName());
                        Point point = ((SetVehiclePositionCommand) cmd).getPoint();
                        SetVehiclePositionResponse response = (SetVehiclePositionResponse) sendRequest(
                                new SetVehiclePositionRequest(point, 90), 3);

                        if (response != null) {
                            LOG.info("set {} position to {} successfully", getName(), point.getName());
                            getProcessModel().setVehiclePosition(point.getName());
                        } else {
                            LOG.error("set {} position failed", getName());
                        }
                    } else {
                        LOG.info("vehicle {} execute other command", getName());
                    }
                }

                // TODO: 发送订单处理
                while (!commandQueue.isEmpty()) {
                    MovementCommand curCmd = commandQueue.poll();
                    if (curCmd != null) {
                        LOG.info("vehicle {} start to send step {}, [x, y, z] = {}",
                                getName(),
                                curCmd.getStep().getDestinationPoint().getName(),
                                curCmd.getStep().getDestinationPoint().getPosition());

                        SendNextStepResponse nextStepResponse = (SendNextStepResponse) sendRequest(new SendNextStepRequest(
                                curCmd,
                                commandQueue.isEmpty(),
                                sentQueue.isEmpty()), 3);
                        if (nextStepResponse == null) {
                            LOG.error("vehicle {} send command [src = {}, dest = {}, operation = {}] failed",
                                    getName(),
                                    curCmd.getStep().getPath().getSourcePoint().getName(),
                                    curCmd.getStep().getDestinationPoint().getName(),
                                    curCmd.getOperation());

                            synchronized (STM32FXXVehicleCommAdapter.this) {
                                getProcessModel().commandFailed(curCmd);
                                return;
                            }
                        } else {
                            LOG.info("vehicle {} send command [src = {}, dest = {}, operation = {}] successful",
                                    getName(),
                                    (curCmd.getStep().getPath() == null ? null : curCmd.getStep().getPath().getSourcePoint().getName()),
                                    curCmd.getStep().getDestinationPoint().getName(),
                                    curCmd.getOperation());

                            sentQueue.add(curCmd);
                            synchronized (STM32FXXVehicleCommAdapter.this) {
                                getProcessModel().commandSent(curCmd);
                            }
                        }
                    }
                }
            }

            isHasOrder = !sentQueue.isEmpty();
        }

        // 处理心跳包
        private void processHeartBeat(HeartBeatResponse resp) {
            LOG.info("vehicle {} receive heart beat response is {}", getName(), resp);
            if (resp.getState() == 0) {
                // 收到心跳包显示车辆的状态异常
                if (resp.getErrorCode() != 0) {
                    LOG.error("vehicle {} is in error, and error code is {}", getName(), resp.getErrorCode());
                } else {
                    LOG.error("vehicle {} is in unknown", getName());
                    // getProcessModel().setVehicleState(Vehicle.State.UNKNOWN);
                }
            } else if (resp.getResponseType() == 2) {
                // 主动收到的车辆发来的数据，表示车辆到达一个新的点
                Point lastPoint = plantModelService.fetchObject(Point.class, getProcessModel().getVehiclePosition());
                if (lastPoint != null && !AdapterUtils.isArrive(lastPoint.getPosition(), resp.getPosition())) {
                    LOG.info("last point is {} [{}], resp point is [{}]", lastPoint.getName(), lastPoint.getPosition(), resp.getPosition());
                    MovementCommand cmd = sentQueue.peek();
                    if (cmd != null) {
                        Point dest = cmd.getStep().getDestinationPoint();
                        getProcessModel().setVehiclePosition(dest.getName());
                        /*-- sentQueue的大小大于1，代表当前步骤并不是车辆执行订单的最后一个点，没有任何操作 --*/
                        if (sentQueue.size() > 1) {
                            synchronized (STM32FXXVehicleCommAdapter.this) {
                                getProcessModel().commandExecuted(cmd);
                                sentQueue.poll();
                                LOG.info("vehicle {} sent queue poll cmd {} with response type 2", getName(), cmd);
                            }
                        }
                    } else {
                        Point currentPoint = AdapterUtils.findPoint(plantModelService.fetchObjects(Point.class), resp.getPosition());
                        if (currentPoint != null) {
                            getProcessModel().setVehiclePosition(currentPoint.getName());
                        }
                    }
                }
            } else if (resp.getResponseType() == 4) {
                // 主动收到车辆发来的数据，表示车辆开始执行操作
                LOG.info("vehicle {} starts to execute the operation", getName());
            } else if (resp.getResponseType() == 5) {
                // 主动收到车辆发来的数据，表示车辆结束执行操作
                LOG.info("vehicle {}'s operation is finished", getName());
                MovementCommand cmd = sentQueue.peek();
                /*-- 只有收到类型为5的心跳包才能确定这车辆执行订单的最后一步已经完成。 --*/
                if (cmd != null) {
                    synchronized (STM32FXXVehicleCommAdapter.this) {
                        getProcessModel().commandExecuted(cmd);
                        sentQueue.poll();
                        LOG.info("vehicle {} sent queue poll cmd {} with response type 5", getName(), cmd);
                    }
                }
            }
            if (!Vehicle.State.OFFLINE.equals(getProcessModel().getVehicleState())) {
                getProcessModel().setVehicleState(TelegramUtils.transformVehicleState(resp.getState()));
            }
            getProcessModel().setVehicleOrientationAngle(resp.getAngle());
            getProcessModel().setVehicleEnergyLevel(resp.getEnergyLevel());
            getProcessModel().setSpeed(resp.getSpeed());
            getProcessModel().setLidar(resp.getLidar());
            getProcessModel().setCamera(resp.getCamera());
            isHasOrder = !sentQueue.isEmpty();
        }

        // 发送函数
        private Response sendRequest(Request request, int tryTime) {
            for (int i = 0; i < tryTime; i++) {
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
                    } catch (InterruptedException | TimeoutException e) {
                        LOG.warn("vehicle {} send telegram {} failed with unexpect interrupt or timeout", getName(), request.getRawContent());
                    } catch (ExecutionException e) {
                        LOG.warn("vehicle {} send telegram {} failed with {}", getName(), request.getRawContent(), e.getMessage());
                        return null;
                    }
                }
                sleepUninterruptibly(100, TimeUnit.MILLISECONDS);
            }
            return null;
        }
    }
}
