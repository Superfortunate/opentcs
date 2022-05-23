package org.opentcs.adapter.stm32fxx;

import com.google.inject.assistedinject.Assisted;
import io.netty.handler.codec.FixedLengthFrameDecoder;
import io.netty.handler.timeout.IdleStateHandler;
import org.opentcs.adapter.network.TelegramUtils;
import org.opentcs.adapter.network.VehicleClient;
import org.opentcs.adapter.stm32fxx.command.SetVehiclePositionCommand;
import org.opentcs.adapter.stm32fxx.command.WithdrawOrderCommand;
import org.opentcs.adapter.stm32fxx.netty.handler.ByteToResponseHandler;
import org.opentcs.adapter.stm32fxx.netty.handler.EncodeDecodeHandler;
import org.opentcs.adapter.stm32fxx.netty.telegram.request.*;
import org.opentcs.adapter.stm32fxx.netty.telegram.response.CheckMapInfoResponse;
import org.opentcs.adapter.stm32fxx.netty.telegram.response.VehicleHeartBeatResponse;
import org.opentcs.components.kernel.services.PlantModelService;
import org.opentcs.customizations.kernel.KernelExecutor;
import org.opentcs.data.model.Path;
import org.opentcs.data.model.Point;
import org.opentcs.data.model.Vehicle;
import org.opentcs.data.order.DriveOrder;
import org.opentcs.drivers.vehicle.AdapterCommand;
import org.opentcs.drivers.vehicle.MovementCommand;
import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.drivers.vehicle.management.VehicleProcessModelTO;
import org.opentcs.drivers.vehicle.network.ClientChannelManager;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;
import org.opentcs.drivers.vehicle.network.VehicleListener;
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
import static org.opentcs.adapter.utils.AdapterUtils.getStringHash;

/**
 * @author jos
 * @date 2022/4/11 09:45:47
 * @description 电线激光雷达车的Wifi版适配器
 */

public class STM32FXXWifiCommAdapter implements VehicleCommAdapter, PropertyChangeListener, VehicleListener {
    private static final Logger LOG = LoggerFactory.getLogger(STM32FXXWifiCommAdapter.class);
    private final ClientChannelManager channelManager;
    private final STM32FXXProcessModel processModel;
    private final ScheduledThreadPoolExecutor kernelExecutor;
    private final PlantModelService plantModelService;
    private final Vehicle vehicle;
    private final AtomicBoolean enabled;
    private final AtomicBoolean isConnected;
    private LinkedBlockingQueue<MovementCommand> receiveCommandQueue;
    private LinkedBlockingQueue<MovementCommand> sentCommandQueue;
    private LinkedBlockingQueue<Response> receiveResponseQueue;
    private LinkedBlockingQueue<AdapterCommand> adapterCommandQueue;
    private boolean initialized;
    private volatile Response lastReceiveResponse;
    private DriveOrder driveOrder;
    private ScheduledFuture<?> cyclicTaskFuture;
    private boolean isCheckMap;
    private boolean isSendMap;
    private boolean isHasOrder;
    private String mapName;
    private List<Path> wallList;

    @Inject
    public STM32FXXWifiCommAdapter(ClientChannelManager channelManager, @KernelExecutor ScheduledThreadPoolExecutor kernelExecutor, PlantModelService plantModelService, @Assisted Vehicle vehicle) {
        this.channelManager = requireNonNull(channelManager, "ClientChannelManager");
        this.kernelExecutor = requireNonNull(kernelExecutor, "kernelExecutor");
        this.plantModelService = requireNonNull(plantModelService, "plantModelService");
        this.vehicle = requireNonNull(vehicle, "vehicle");
        this.processModel = new STM32FXXProcessModel(vehicle);
        this.enabled = new AtomicBoolean(false);
        this.isConnected = new AtomicBoolean(false);
        this.initialized = false;
    }

    @Override
    public void propertyChange(PropertyChangeEvent evt) {

    }

    @Override
    public void initialize() {
        if (isInitialized()) {
            return;
        }
        this.receiveCommandQueue = new LinkedBlockingQueue<>(128);
        this.sentCommandQueue = new LinkedBlockingQueue<>(128);
        this.adapterCommandQueue = new LinkedBlockingQueue<>(16);
        this.receiveResponseQueue = new LinkedBlockingQueue<>(16);
        this.initialized = true;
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
        this.receiveResponseQueue.clear();
        this.receiveCommandQueue = null;
        this.sentCommandQueue = null;
        this.adapterCommandQueue = null;
        this.receiveResponseQueue = null;
        initialized = false;
    }

    @Override
    public synchronized void enable() {
        if (!enabled.compareAndSet(false, true)) {
            return;
        }
        this.isConnected.set(false);
        getProcessModel().setCommAdapterEnabled(true);
        getProcessModel().setVehicleState(Vehicle.State.OFFLINE);
        getProcessModel().setCommAdapterConnected(false);
        this.mapName = plantModelService.getModelName();
        this.wallList = new ArrayList<>(
                plantModelService
                        .fetchObjects(Path.class, path -> "wall".equals(path.getProperty("type"))));
        channelManager.register(vehicle.getName(),
                this,
                getProcessModel().getIp(),
                getProcessModel().getPort());
        this.cyclicTaskFuture = kernelExecutor.scheduleWithFixedDelay(new AdapterCyclicTask(),
                200,
                2000,
                TimeUnit.MILLISECONDS);
        LOG.info("vehicle {} is enabled", vehicle.getName());
    }

    @Override
    public synchronized void disable() {
        if (!enabled.compareAndSet(true, false)) {
            return;
        }
        this.cyclicTaskFuture.cancel(false);
        this.cyclicTaskFuture = null;
        this.mapName = null;
        this.wallList = null;
        channelManager.unregister(vehicle.getName());
        getProcessModel().setVehicleState(Vehicle.State.UNKNOWN);
        getProcessModel().setCommAdapterConnected(false);
        getProcessModel().setCommAdapterEnabled(false);
        this.isConnected.set(false);
        LOG.info("vehicle {} is disabled", vehicle.getName());
    }

    @Override
    public boolean isEnabled() {
        return enabled.get();
    }

    @Nonnull
    @Override
    public STM32FXXProcessModel getProcessModel() {
        return processModel;
    }

    @Nonnull
    @Override
    public VehicleProcessModelTO createTransferableProcessModel() {
        return VehicleCommAdapter.super.createTransferableProcessModel();
    }

    @Override
    public int getCommandQueueCapacity() {
        return this.receiveCommandQueue.remainingCapacity();
    }

    @Nonnull
    @Override
    public Queue<MovementCommand> getCommandQueue() {
        return this.receiveCommandQueue;
    }

    @Override
    public int getSentQueueCapacity() {
        return this.sentCommandQueue.remainingCapacity();
    }

    @Nonnull
    @Override
    public Queue<MovementCommand> getSentQueue() {
        return this.sentCommandQueue;
    }

    @Override
    public String getRechargeOperation() {
        return STM32FXXAdapterConstants.RECHARGE_OPERATION;
    }

    @Override
    public synchronized boolean enqueueCommand(@Nonnull MovementCommand newCommand) {
        try {
            if (this.receiveCommandQueue.offer(newCommand)) {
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
        this.adapterCommandQueue.offer(new WithdrawOrderCommand());
    }

    @Nonnull
    @Override
    public ExplainedBoolean canProcess(@Nonnull List<String> operations) {
        Objects.requireNonNull(operations, "operations");
        return new ExplainedBoolean(true, "this vehicle can do everything");
    }

    @Override
    public void processMessage(@Nullable Object message) {
        if (!(message instanceof String)) {
            return;
        }
        String messageStr = ((String) message).trim();
        if (messageStr.isEmpty()) {
            return;
        }
        String[] strArrays = messageStr.split(":");
        if ("setPosition".equals(strArrays[0]) && strArrays.length == 3) {
            Point point = plantModelService.fetchObject(Point.class, strArrays[1]);
            Integer angle = Integer.valueOf(strArrays[2]);
            adapterCommandQueue.offer(new SetVehiclePositionCommand(vehicle, point, angle));
        }
    }

    @Override
    public DriveOrder getCurrentDriveOrder() {
        return this.driveOrder;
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
    public void onConnect() {
        if (isConnected.compareAndSet(false, true)) {
            LOG.info("adapter is connected to vehicle {}", vehicle.getName());
            getProcessModel().setCommAdapterConnected(true);
            getProcessModel().setVehicleState(Vehicle.State.IDLE);
        }
    }

    @Override
    public void onDisconnect() {
        if (isConnected.compareAndSet(true, false)) {
            getProcessModel().setCommAdapterConnected(false);
            getProcessModel().setVehicleState(Vehicle.State.OFFLINE);
        }
        if (!isEnabled()) {
            return;
        }
        LOG.debug("vehicle {} is disconnect, and will reconnect after 5 seconds",
                vehicle.getName());
        kernelExecutor.schedule(() -> channelManager.connect(vehicle.getName()),
                5,
                TimeUnit.SECONDS);
    }

    @Override
    public void receivedResponse(Response response) {
        if (lastReceiveResponse != null && Arrays.equals(lastReceiveResponse.getRawContent(), response.getRawContent())) {
            return;
        }
        try {
            this.receiveResponseQueue.offer(response);
            lastReceiveResponse = response;
        } catch (Exception ignore) {

        }
    }

    @Override
    public List<?> getHandlerList(Object param) {
        VehicleClient client = (VehicleClient) param;
        return Arrays.asList(new IdleStateHandler(12, 4, 0, TimeUnit.SECONDS),
                new FixedLengthFrameDecoder(STM32FXXAdapterConstants.STM32FXX_TELEGRAM_LENGTH),
                new ByteToResponseHandler(vehicle.getName()),
                new EncodeDecodeHandler(vehicle.getName(), client));
    }

    private class AdapterCyclicTask implements Runnable {

        @Override
        public void run() {
            try {

                handleReceiveResponse();

                // 若是连接断开
                if (!isConnected.get()) {
                    return;
                }

                // handleCheckMap();
                //
                // handleSendMap();

                handleAdapterCommand();

                // 发送心跳帧，测试通信
                // channelManager.sendTelegramWithoutFuture(vehicle.getName(),
                //         new HeartBeatRequest(STM32FXXAdapterConstants.STM32FXX_TELEGRAM_LENGTH, isHasOrder));
                channelManager.sendTelegramWithoutFuture(vehicle.getName(),
                        new VehicleHeartBeatRequest());
                sleepUninterruptibly(100, TimeUnit.MILLISECONDS);

                handleOrderCommand();

            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        // 获取车辆发送过来的数据
        private void handleReceiveResponse() {
            for (int i = 0; i < 16 && !receiveResponseQueue.isEmpty(); i++) {
                Response response = receiveResponseQueue.poll();
                // if (response instanceof HeartBeatResponse) {
                //     processHeartBeat((HeartBeatResponse) response);
                // }
                if (response instanceof VehicleHeartBeatResponse) {
                    processVehicleHeartBeat((VehicleHeartBeatResponse) response);
                } else {
                    LOG.debug("receive unknown response {}", response.getRawContent());
                }
            }
        }

        // 处理心跳包
        // private void processHeartBeat(HeartBeatResponse response) {
        //     if (response.getState() == 0) {
        //         // 收到心跳包显示车辆的状态异常
        //         LOG.error("vehicle {} is in error, and error code is {}",
        //                 vehicle.getName(),
        //                 response.getErrorCode());
        //     } else if (response.getResponseType() == 2) {
        //         // 主动收到的车辆发来的数据，表示车辆到达一个新的点
        //         Point lastPoint = plantModelService.fetchObject(Point.class,
        //                 getProcessModel().getVehiclePosition());
        //         if (Objects.nonNull(lastPoint) &&
        //                 isArrive(lastPoint.getPosition(), response.getPosition())) {
        //             MovementCommand cmd = sentCommandQueue.peek();
        //             if (cmd != null) {
        //                 Point dest = cmd.getStep().getDestinationPoint();
        //                 if (sentCommandQueue.size() > 1) {
        //                     LOG.debug("vehicle {} sent queue poll cmd {} with response type 2",
        //                             vehicle.getName(),
        //                             cmd);
        //                     synchronized (STM32FXXWifiCommAdapter.this) {
        //                         getProcessModel().commandExecuted(cmd);
        //                         sentCommandQueue.poll();
        //                     }
        //                 }
        //             } else {
        //                 Point currentVehiclePoint =
        //                         findPoint(plantModelService.fetchObjects(Point.class), response.getPosition());
        //                 if (Objects.nonNull(currentVehiclePoint)) {
        //                     getProcessModel().setVehiclePosition(currentVehiclePoint.getName());
        //                 }
        //             }
        //         }
        //     } else if (response.getResponseType() == 4) {
        //         // 主动收到车辆发来的数据，表示车辆开始执行操作
        //         LOG.debug("vehicle {} starts to execute the operation", vehicle.getName());
        //     } else if (response.getResponseType() == 5) {
        //         // 主动收到车辆发来的数据，表示车辆结束执行操作
        //         LOG.debug("vehicle {}'s operation is finished", vehicle.getName());
        //         MovementCommand cmd = sentCommandQueue.peek();
        //         LOG.info("vehicle {} sent queue poll cmd {} with response type 5",
        //                 vehicle.getName(),
        //                 cmd);
        //         if (cmd != null) {
        //             synchronized (STM32FXXWifiCommAdapter.this) {
        //                 getProcessModel().commandExecuted(cmd);
        //                 sentCommandQueue.poll();
        //             }
        //         }
        //     }
        //     if (!Vehicle.State.OFFLINE.equals(getProcessModel().getVehicleState())) {
        //         getProcessModel().setVehicleState(TelegramUtils.transformVehicleState(response.getState()));
        //     }
        //     getProcessModel().setVehicleOrientationAngle(response.getAngle());
        //     getProcessModel().setVehicleEnergyLevel(response.getEnergyLevel());
        //     getProcessModel().setSpeed(response.getSpeed());
        //     getProcessModel().setLidar(response.getLidar());
        //     getProcessModel().setCamera(response.getCamera());
        //     isHasOrder = !sentCommandQueue.isEmpty();
        // }

        // 处理心跳包新版
        private void processVehicleHeartBeat(VehicleHeartBeatResponse response) {
            String currentPointName = String.valueOf(response.getPointName());
            Point currentPoint = plantModelService.fetchObject(Point.class, currentPointName);
            if (Objects.nonNull(currentPoint)) {
                getProcessModel().setVehiclePosition(currentPointName);
            }
            getProcessModel().setVehicleState(TelegramUtils.parsingExampleVehicleState(response.getStatus()));
            MovementCommand cmd = sentCommandQueue.peek();
            if (Objects.nonNull(cmd) && currentPointName.equals(cmd.getStep().getDestinationPoint().getName())) {
                LOG.debug("vehicle {} execute the command {} successful", vehicle.getName(), cmd);
                synchronized (STM32FXXWifiCommAdapter.this) {
                    sentCommandQueue.poll();
                    getProcessModel().commandExecuted(cmd);
                }
            }
        }

        // 确认车辆中的地图数据
        private void handleCheckMap() {
            if (isCheckMap) {
                return;
            }
            LOG.debug("start check vehicle {} map data", vehicle.getName());
            CheckMapInfoResponse checkResponse = (CheckMapInfoResponse) sendRequest(new CheckMapInfoRequest());
            if (checkResponse == null) {
                LOG.error("vehicle {} check map data failed", vehicle.getName());
                return;
            }
            isCheckMap = true;
            isSendMap = (checkResponse.getMapNameHash() == getStringHash(mapName)) && (checkResponse.getMapWallNum() == wallList.size());

            LOG.debug("end check vehicle {} map data", vehicle.getName());
        }

        // 发送地图数据
        private void handleSendMap() {

            if (isSendMap) {
                LOG.debug("vehicle {} don't need to send map", vehicle.getName());
                return;
            }

            LOG.debug("start send vehicle {} current map data", vehicle.getName());
            Response mapInfoResponse = sendRequest(new SendMapInfoRequest(mapName, wallList.size()));

            if (mapInfoResponse == null) {
                LOG.error("send map data failure");
                return;
            }

            for (Path wall : wallList) {
                Point src = plantModelService.fetchObject(Point.class, wall.getSourcePoint());
                Point dest = plantModelService.fetchObject(Point.class, wall.getDestinationPoint());
                Response mapWallResponse = sendRequest(new SendMapWallRequest(src, dest));
                if (mapWallResponse == null) {
                    LOG.error("send map data failure");
                    return;
                }
            }

            Response mapEndResponse =
                    sendRequest(new SendMapEndRequest());
            if (mapEndResponse == null) {
                LOG.error("vehicle {} send map data failure", vehicle.getName());
                return;
            }
            LOG.debug("vehicle {} send map data finish", vehicle.getName());
            isSendMap = true;

        }

        // 处理后端发送过来的命令
        private void handleAdapterCommand() {
            while (!adapterCommandQueue.isEmpty()) {
                AdapterCommand cmd = adapterCommandQueue.poll();
                if (cmd instanceof SetVehiclePositionCommand) {
                    // 有任务不能设置位置
                    if (isHasOrder) {
                        continue;
                    }
                    LOG.debug("adapter start to send position vehicle {}", vehicle.getName());
                    SetVehiclePositionCommand tempCmd = (SetVehiclePositionCommand) cmd;
                    Response response = sendRequest(
                            new SetVehiclePositionRequest(tempCmd.getPoint(), tempCmd.getAngle()));

                    if (response != null) {
                        LOG.info("set vehicle {} position to {} successfully",
                                vehicle.getName(),
                                tempCmd.getPoint().getName());
                        getProcessModel().setVehiclePosition(tempCmd.getPoint().getName());
                    } else {
                        LOG.error("set {} position failed", vehicle.getName());
                    }
                } else if (cmd instanceof WithdrawOrderCommand) {
                    if (!isHasOrder) {
                        LOG.debug("vehicle {} have no order", vehicle.getName());
                        continue;
                    }
                    LOG.debug("adapter start to send withdrawn order command to vehicle {}",
                            vehicle.getName());
                    Response response = sendRequest(new WithdrawOrderRequest());
                    if (response != null) {
                        LOG.debug("withdraw vehicle {} order successfully", vehicle.getName());
                    } else {
                        LOG.error("withdraw vehicle {} order failed", vehicle.getName());
                    }
                } else {
                    LOG.error("vehicle {} can't execute other command", vehicle.getName());
                }
            }
        }

        // 发送订单命令
        private void handleOrderCommand() {
            // TODO: 发送订单处理
            while (!receiveCommandQueue.isEmpty()) {
                MovementCommand curCmd = receiveCommandQueue.poll();
                if (curCmd != null) {
                    LOG.debug("vehicle {} start to send step {}, [x, y, z] = {}",
                            vehicle.getName(),
                            curCmd.getStep().getDestinationPoint().getName(),
                            curCmd.getStep().getDestinationPoint().getPosition());

                    // Response nextStepResponse = sendRequest(new SendNextStepRequest(
                    //         curCmd,
                    //         receiveCommandQueue.isEmpty(),
                    //         sentCommandQueue.isEmpty()));

                    Response nextStepResponse = sendRequest(new VehicleStepRequest(curCmd));

                    if (nextStepResponse == null) {
                        LOG.error("vehicle {} send command [src = {}, dest = {}, operation = {}] failed",
                                vehicle.getName(),
                                curCmd.getStep().getPath().getSourcePoint().getName(),
                                curCmd.getStep().getDestinationPoint().getName(),
                                curCmd.getOperation());

                        synchronized (STM32FXXWifiCommAdapter.this) {
                            getProcessModel().commandFailed(curCmd);
                            return;
                        }
                    } else {
                        LOG.debug("vehicle {} send command [src = {}, dest = {}, operation = {}] successful",
                                vehicle.getName(),
                                (curCmd.getStep().getPath() == null ? null : curCmd.getStep().getPath().getSourcePoint().getName()),
                                curCmd.getStep().getDestinationPoint().getName(),
                                curCmd.getOperation());

                        synchronized (STM32FXXWifiCommAdapter.this) {
                            sentCommandQueue.add(curCmd);
                            getProcessModel().commandSent(curCmd);
                        }
                    }
                }
            }

        }

        // 向车辆发送数据
        private Response sendRequest(Request request) {
            for (int i = 0; i < 3; i++) {
                sleepUninterruptibly(100, TimeUnit.MILLISECONDS);
                try {
                    Future<Object> future = channelManager.sendTelegram(null, request);
                    if (future != null) {
                        Object result = future.get(4, TimeUnit.SECONDS);
                        if (future.isDone() && (result instanceof Response)) {
                            Response tempResponse = (Response) result;
                            if (tempResponse.isCorrectResponse() && tempResponse.requestEquals(request)) {
                                return tempResponse;
                            }
                            LOG.debug("vehicle {} receive error telegram {}", vehicle.getName(), tempResponse.getRawContent());
                        } else {
                            LOG.error(((RuntimeException) result).getMessage());
                        }
                    }
                } catch (Exception e) {
                    LOG.debug("vehicle {} send telegram {} failed with {}: {}", vehicle.getName(), request.getRawContent(), e.getClass().getSimpleName(), e.getMessage());
                }
            }
            return null;
        }

    }

}
