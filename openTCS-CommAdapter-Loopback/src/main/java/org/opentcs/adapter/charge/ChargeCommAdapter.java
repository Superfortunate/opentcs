package org.opentcs.adapter.charge;

import com.google.inject.assistedinject.Assisted;
import org.opentcs.adapter.common.ResourceCache;
import org.opentcs.adapter.example.commands.SetVehiclePositionCommand;
import org.opentcs.adapter.example.commands.WithdrawOrderCommand;
import org.opentcs.adapter.example.netty.handler.ExampleByteToResponseHandler;
import org.opentcs.adapter.example.netty.handler.ExampleEncodeDecodeHandler;
import org.opentcs.adapter.example.netty.telegram.request.*;
import org.opentcs.adapter.example.netty.telegram.response.*;
import org.opentcs.adapter.network.TelegramUtils;
import org.opentcs.adapter.network.VehicleClient;
import org.opentcs.components.kernel.services.PlantModelService;
import org.opentcs.customizations.kernel.KernelExecutor;
import org.opentcs.data.model.Point;
import org.opentcs.data.model.Triple;
import org.opentcs.data.model.Vehicle;
import org.opentcs.data.notification.UserNotification;
import org.opentcs.data.order.DriveOrder;
import org.opentcs.data.order.Route;
import org.opentcs.drivers.vehicle.*;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;
import org.opentcs.drivers.vehicle.network.ServerChannelManager;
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
import java.util.stream.Collectors;

import static java.util.Objects.requireNonNull;

/**
 * @author jos
 * @date 2022/10/8 10:52:56
 * @description 充电车适配器
 */

public class ChargeCommAdapter implements
                               VehicleCommAdapter,
                               PropertyChangeListener,
                               VehicleListener {

    private static final Logger LOG = LoggerFactory.getLogger(ChargeCommAdapter.class);
    private static final Integer RECEIVE_COMMAND_QUEUE_CAPACITY = 16;
    private static final Integer SENT_COMMAND_QUEUE_CAPACITY = 64;
    private static final Integer ADAPTER_COMMAND_QUEUE_CAPACITY = 16;
    private static final Integer RECEIVE_RESPONSE_QUEUE_CAPACITY = 16;

    private final ServerChannelManager channelManager;

    private final ChargeProcessModel processModel;

    private final Vehicle vehicle;

    private final PlantModelService plantModelService;

    private final ScheduledThreadPoolExecutor kernelExecutor;

    private final ResourceCache resourceCache;

    private BlockingQueue<MovementCommand> receiveCommandQueue;

    private BlockingQueue<MovementCommand> sentCommandQueue;

    private BlockingQueue<AdapterCommand> adapterCommandQueue;

    private BlockingQueue<Response> receiveResponseQueue;

    private final AtomicBoolean enabled;

    private final AtomicBoolean isConnected;

    private boolean initialized;

    private DriveOrder driveOrder;

    private volatile Response lastReceiveResponse;

    private ScheduledFuture<?> cyclicTaskFuture;

    @Inject
    public ChargeCommAdapter(ServerChannelManager channelManager,
                             @Assisted Vehicle vehicle,
                             PlantModelService plantModelService,
                             ResourceCache resourceCache,
                             @KernelExecutor ScheduledThreadPoolExecutor kernelExecutor) {
        this.channelManager = requireNonNull(channelManager, "channelManager");
        this.vehicle = requireNonNull(vehicle, "vehicle");
        this.plantModelService = requireNonNull(plantModelService, "plantModelService");
        this.kernelExecutor = requireNonNull(kernelExecutor, "kernelExecutor");
        this.resourceCache = requireNonNull(resourceCache, "resourceCache");
        this.processModel = new ChargeProcessModel(vehicle);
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
        this.receiveCommandQueue = new ArrayBlockingQueue<>(RECEIVE_COMMAND_QUEUE_CAPACITY);
        this.sentCommandQueue = new ArrayBlockingQueue<>(SENT_COMMAND_QUEUE_CAPACITY);
        this.adapterCommandQueue = new ArrayBlockingQueue<>(ADAPTER_COMMAND_QUEUE_CAPACITY);
        this.receiveResponseQueue = new ArrayBlockingQueue<>(RECEIVE_RESPONSE_QUEUE_CAPACITY);
        this.resourceCache.occupyResource("3");
        initialized = true;
        LOG.debug("ChargeCommAdapter with vehicle {} initialize", vehicle.getName());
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
        LOG.debug("ChargeCommAdapter with vehicle {} terminate", vehicle.getName());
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
            channelManager.register(getProcessModel().getAuthKey(), vehicle.getName(), this);
            // TODO 使用线程池，启用线程
            this.cyclicTaskFuture = kernelExecutor.scheduleWithFixedDelay(
                    new AdapterCyclicTask(),
                    200,
                    2000,
                    TimeUnit.MILLISECONDS);
            LOG.info("vehicle {} is enabled", vehicle.getName());
        }
    }

    @Override
    public synchronized void disable() {
        if (enabled.compareAndSet(true, false)) {
            this.cyclicTaskFuture.cancel(false);
            this.cyclicTaskFuture = null;
            channelManager.unregister(getProcessModel().getAuthKey());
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
    public ChargeProcessModel getProcessModel() {
        return processModel;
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
                LOG.debug("vehicle {} enqueue command {}", vehicle.getName(), newCommand);
                getProcessModel().commandEnqueued(newCommand);
                return true;
            }
        } catch (Exception ignored) {

        }
        return false;
    }

    @Override
    public synchronized void clearCommandQueue() {
        if (!this.sentCommandQueue.isEmpty()) {
            this.adapterCommandQueue.offer(new WithdrawOrderCommand());
        }
        this.receiveCommandQueue.clear();
        this.sentCommandQueue.clear();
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
        LOG.debug("vehicle {} receive message [{}]", vehicle.getName(), messageStr);
        String[] strArrays = messageStr.split(":");
        if (strArrays.length == 2 && "setPosition".equals(strArrays[0])) {
            Point point = plantModelService.fetchObject(Point.class, strArrays[1]);
            adapterCommandQueue.offer(new SetVehiclePositionCommand(vehicle, point));
        }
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
        if (isEnabled() && isConnected.compareAndSet(false, true)) {
            LOG.debug("vehicle {} is connected successful", vehicle.getName());
            getProcessModel().setCommAdapterConnected(true);
            getProcessModel().setVehicleState(Vehicle.State.IDLE);
            getProcessModel().publishUserNotification(new UserNotification(
                    vehicle.getName(),
                    "online",
                    UserNotification.Level.INFORMATIONAL));
        }
    }

    @Override
    public void onDisconnect() {
        if (isEnabled() && isConnected.compareAndSet(true, false)) {
            LOG.debug("vehicle {} is disconnected", vehicle.getName());
            getProcessModel().setCommAdapterConnected(false);
            getProcessModel().setVehicleState(Vehicle.State.OFFLINE);
            getProcessModel().publishUserNotification(new UserNotification(
                    vehicle.getName(),
                    "0x0000001",
                    UserNotification.Level.IMPORTANT));
        }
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
    public List<?> getHandlerList(Object param) {
        VehicleClient client = (VehicleClient) param;
        return Arrays.asList(new ExampleByteToResponseHandler(vehicle.getName()),
                new ExampleEncodeDecodeHandler(vehicle.getName(), client));
    }

    private class AdapterCyclicTask implements Runnable {

        // 是否需要发送释放点
        private boolean isNeedFree;
        // 车辆确认开关，只有按下开关才能发送后面的订单
        private boolean isSwitchConfirm;
        // 发送的任务是否是连续任务
        private boolean isContinuousTask;

        @Override
        public void run() {

            isNeedFree = false;

            // 没有确认按钮的车辆，设置
            isSwitchConfirm = true;

            try {
                // 处理接收到的车辆通讯的信息
                handleReceiveResponse();

                // 和车辆断连
                if (!isConnected.get()) {
                    LOG.debug("vehicle {} is disconnected, and wait the vehicle connected", vehicle.getName());
                    return;
                }

                // 给车辆发送时放点
                sendVehicleFreePoints();

                channelManager.sendDelayTelegramWithoutFuture(getProcessModel().getAuthKey(), new HeartBeatRequest());

                // 给车辆发送命令
                sendAdapterCommandsToVehicle();

                // 发送订单所要经过的点的信息
                sendOrderCommand();

            } catch (Exception e) {
                StringBuffer sb = new StringBuffer();
                for (StackTraceElement stackTraceElement : e.getStackTrace()) { // 打印异常的信息
                    sb.append(stackTraceElement.toString()).append('\n');
                }
                LOG.debug("vehicle {} failed with {}:\n {}",
                        vehicle.getName(),
                        e.getClass().getSimpleName(),
                        sb);
            }
        }

        private void handleReceiveResponse() {
            Response response = receiveResponseQueue.poll();
            if (response instanceof HeartBeatResponse) { // 心跳包处理
                processingHeartBeatResponse((HeartBeatResponse) response);
            } else if (response instanceof VehiclePositionResponse) {

            } else if (response instanceof QueryCurrentOrderResponse) { // 人工确认发送订单
                if (sentCommandQueue.isEmpty()) { // 只有车辆没有执行订单时，才能人工确认发送
                    isSwitchConfirm = true;
                    isContinuousTask = false;
                    // 回复
                    channelManager.sendDelayTelegramWithoutFuture(
                            getProcessModel().getAuthKey(),
                            new ConfirmOrderCallbackRequest());
                } else {
                    getProcessModel().publishUserNotification(new UserNotification(
                            vehicle.getName(),
                            "0x0000010",
                            UserNotification.Level.IMPORTANT));
                }
            }
        }

        private void processingHeartBeatResponse(HeartBeatResponse response) {
            String prePointName = getProcessModel().getVehiclePosition();
            String currentPointName = String.valueOf(response.getPointName());
            Point currentPoint = plantModelService.fetchObject(Point.class, currentPointName);
            Vehicle.State currentVehicleState = // 当前车辆状态
                    TelegramUtils.parsingExampleVehicleState(response.getStatus());
            if (Objects.nonNull(currentPoint)) { // 当前点存在
                getProcessModel().setVehiclePosition(currentPoint.getName());
            }
            getProcessModel().setErrorCode(response.getErrorCode());
            getProcessModel().setVehicleState(currentVehicleState);
            getProcessModel().setVehicleEnergyLevel(response.getElectricity());
            isNeedFree = isNeedFree || (response.getModel() == 2);
            LOG.debug("current vehicle {} state is {}, and receive heart beat is {}",
                    vehicle.getName(), currentVehicleState.name(), response);


            // 遥控状态撤销订单
            if (Vehicle.State.REMOTE.equals(getProcessModel().getVehicleState())
                    && (!receiveCommandQueue.isEmpty() || !sentCommandQueue.isEmpty())) {
                synchronized (ChargeCommAdapter.this) {
                    MovementCommand cmd = sentCommandQueue.poll();
                    while ((cmd == null || cmd.getProperties().containsKey("virtual")) && !sentCommandQueue.isEmpty()) {
                        cmd = sentCommandQueue.poll();
                    }
                    if (cmd == null) {
                        cmd = receiveCommandQueue.poll();
                    }
                    getProcessModel().commandFailed(cmd);
                }
                getProcessModel().publishUserNotification(new UserNotification(
                        vehicle.getName(),
                        "0x0000006",
                        UserNotification.Level.IMPORTANT
                ));
                sentCommandQueue.clear();
                receiveCommandQueue.clear();
                adapterCommandQueue.offer(new WithdrawOrderCommand());
            }
            // 到达某个点的标志
            else if (response.getModel() == 4 && !sentCommandQueue.isEmpty()) {
                Iterator<MovementCommand> cmdIterator = sentCommandQueue.iterator();
                MovementCommand cmd = null, tempCmd = null;
                while (cmdIterator.hasNext()) {
                    tempCmd = cmdIterator.next();
                    if (Objects.equals(currentPointName,
                            tempCmd.getStep().getDestinationPoint().getName())
                            && !tempCmd.getProperties().containsKey("virtual")) {
                        cmd = tempCmd;
                        break;
                    }
                }

                if (cmd == null) {
                    LOG.debug("vehicle {} can't find right command", vehicle.getName());
                    return; //
                }

                while (!sentCommandQueue.isEmpty()) {
                    tempCmd = sentCommandQueue.peek();
                    LOG.debug("vehicle {} execute the command {} successful",
                            vehicle.getName(),
                            tempCmd);
                    if (tempCmd.getProperties().containsKey("virtual")) {
                        sentCommandQueue.poll();
                        continue;
                    }
                    synchronized (ChargeCommAdapter.this) {
                        sentCommandQueue.poll();
                        getProcessModel().commandExecuted(tempCmd);
                    }
                    if (tempCmd == cmd) {
                        break;
                    }
                }
            }

        }

        private void sendVehicleFreePoints() {
            if (!isNeedFree) {
                return;
            }
            LOG.debug("vehicle {} starts to send free points info", vehicle.getName());
            List<Point> freePointList = plantModelService
                    .fetchObjects(Point.class)
                    .stream()
                    .filter(point -> point.getProperty("free") != null)
                    .collect(Collectors.toList());
            LOG.debug("free point number is {}", freePointList.size());
            for (Point freePoint : freePointList) {
                Response response = sendRequest(new SendFreePointRequest(freePoint));
                if (Objects.isNull(response)) {
                    LOG.error("vehicle {} send free point error", vehicle.getName());
                    getProcessModel().publishUserNotification(new UserNotification(
                            vehicle.getName(),
                            "0x0000002",
                            UserNotification.Level.IMPORTANT
                    ));
                    return;
                }
            }
            SendFreePointCheckResponse response =
                    (SendFreePointCheckResponse) sendRequest(new SendFreePointCheckRequest());
            if (response == null || response.getFreePointNum() != freePointList.size()) {
                LOG.error("vehicle {} check free points info error", vehicle.getName());
                getProcessModel().publishUserNotification(new UserNotification(
                        vehicle.getName(),
                        "0x0000003",
                        UserNotification.Level.IMPORTANT
                ));
                return;
            }
            LOG.debug("vehicle {} has sent free points info finished", vehicle.getName());
        }

        private void sendAdapterCommandsToVehicle() {
            while (!adapterCommandQueue.isEmpty()) {
                AdapterCommand executeCommand = adapterCommandQueue.poll();
                if (executeCommand instanceof WithdrawOrderCommand) { // 撤回任务
                    isSwitchConfirm = false;
                    isContinuousTask = false;
                    Response response = sendRequest(new WithdrawOrderRequest());
                    LOG.debug("vehicle {} withdraw order result {}", vehicle.getName(),
                            Objects.nonNull(response));
                } else if (executeCommand instanceof SetVehiclePositionCommand) { // 设置车辆位置
                    // 有执行的订单时，不允许设置位置
                    if (!sentCommandQueue.isEmpty() || !receiveCommandQueue.isEmpty()) {
                        LOG.warn("can't set vehicle {} position while it execute task",
                                vehicle.getName());
                        continue;
                    }
                    Point point = ((SetVehiclePositionCommand) executeCommand).getPoint();
                    LOG.debug("set vehicle {} to position {}", vehicle.getName(), point.getName());
                    channelManager.sendDelayTelegramWithoutFuture(
                            getProcessModel().getAuthKey(),
                            new SetVehiclePositionRequest(point));
                } else { // 其他位置任务
                    LOG.warn("vehicle {} can't execute unknown command", vehicle.getName());
                }
            }
        }

        private void sendOrderCommand() {
            if (!checkEnableSendOrderCommand()) { // 不符合发送任务的条件，则返回
                return;
            }

            boolean isPauseSendStep = false; // 是否暂停此次发送
            boolean isObstacleAvoidance = false; // 上一个步骤是否是绕障

            int countSuccessCmd = 0;

            while (!receiveCommandQueue.isEmpty()
                    && sentCommandQueue.remainingCapacity() > 0
                    && isSwitchConfirm
                    && !isPauseSendStep) {
                MovementCommand cmd = receiveCommandQueue.poll();
                Point destPoint = cmd.getStep().getDestinationPoint();
                Response response = null;

                if (resourceCache.contains(destPoint.getName())) { // 映射为虚拟的点
                    HashMap<String, String> newProperties = new HashMap<>(cmd.getProperties());
                    newProperties.put("virtual", destPoint.getName());
                    List<Point> virtualPoints = getVirtualPoints(destPoint);
                    Route.Step curStep = cmd.getStep();
                    for (Point tempPoint : virtualPoints) {
                        Route.Step newStep = new Route.Step(curStep.getPath(),
                                curStep.getSourcePoint(),
                                tempPoint,
                                curStep.getVehicleOrientation(),
                                curStep.getRouteIndex());
                        MovementCommand newCmd = new MovementCommand(newStep,
                                cmd.getOperation(),
                                cmd.getOpLocation(),
                                cmd.isFinalMovement(),
                                cmd.getFinalDestinationLocation(),
                                cmd.getFinalDestination(),
                                cmd.getFinalOperation(),
                                newProperties);
                        LOG.debug("add virtual command [{}]", newCmd);
                        response = sendRequest(new SendStepRequest(newCmd, 2));
                        if (response == null) {
                            break;
                        }
                        countSuccessCmd++;
                        sentCommandQueue.offer(newCmd);
                    }
                    isObstacleAvoidance = true;
                } else {
                    countSuccessCmd++;
                    response = sendRequest(new SendStepRequest(cmd, (isObstacleAvoidance ? 2 : 0)));
                    isObstacleAvoidance = false;
                }

                synchronized (ChargeCommAdapter.this) {
                    if (response == null) {
                        LOG.error("vehicle {} send command [src = {}, dest = {}, operation = {}] failed",
                                vehicle.getName(),
                                cmd.getStep().getPath().getSourcePoint().getName(),
                                cmd.getStep().getDestinationPoint().getName(),
                                cmd.getOperation());
                        adapterCommandQueue.offer(new WithdrawOrderCommand());
                        getProcessModel().commandFailed(cmd);
                        getProcessModel().publishUserNotification(new UserNotification(
                                vehicle.getName(),
                                "0x0000004",
                                UserNotification.Level.IMPORTANT));
                        return;
                    }
                    sentCommandQueue.add(cmd);
                    getProcessModel().commandSent(cmd);
                }

                isPauseSendStep = receiveCommandQueue.isEmpty() || sentCommandQueue.remainingCapacity() <= 0;

                if (isPauseSendStep) {
                    if (sentCommandQueue.isEmpty()) {
                        continue;
                    }
                    SendStepCheckResponse checkResponse =
                            (SendStepCheckResponse) sendRequest(new SendStepCheckRequest(isContinuousTask));
                    synchronized (ChargeCommAdapter.this) {
                        if (checkResponse == null || checkResponse.getStepNum() != countSuccessCmd) {
                            LOG.error("vehicle {} send step check error", vehicle.getName());
                            adapterCommandQueue.offer(new WithdrawOrderCommand());
                            getProcessModel().commandFailed(cmd);
                            getProcessModel().publishUserNotification(new UserNotification(
                                    vehicle.getName(),
                                    "0x0000005",
                                    UserNotification.Level.IMPORTANT));
                            return;
                        }
                    }
                    if (cmd.isFinalMovement()) {
                        LOG.info("{} send final task movement and set isSwitchConfirm to false",
                                vehicle.getName());
                        isSwitchConfirm = false;
                        isContinuousTask = false;
                    } else {
                        isContinuousTask = true; // 后面的子任务和这个子任务是同一个任务
                    }
                }

            }

        }

        private boolean checkEnableSendOrderCommand() {
            if (receiveCommandQueue.isEmpty()               //是否有任务
                    || !isSwitchConfirm                     // 是否按确认开关
                    || !sentCommandQueue.isEmpty()          // 是否上次的发送订单没执行完
                    || !Vehicle.State.IDLE.equals(getProcessModel().getVehicleState())) { // 是否空闲
                LOG.debug("receiveCommandQueue empty is {}," +
                                " sentCommandQueue empty is {}," +
                                " isSwitchConfirm is {}," +
                                " current vehicle state is {}," +
                                " can't send order to vehicle {}",
                        receiveCommandQueue.isEmpty(),
                        sentCommandQueue.isEmpty(),
                        isSwitchConfirm,
                        getProcessModel().getVehicleState(),
                        vehicle.getName());
                return false;
            }
            return true;
        }

        private List<Point> getVirtualPoints(Point point) {
            List<Point> resultList = new ArrayList<>();
            String virtualStr = point.getProperty("virtual");
            if (!Objects.isNull(virtualStr)) {
                try {
                    String[] splitStr = virtualStr.trim().split(";");
                    for (String str : splitStr) {
                        String[] subStr = str.split(",");
                        long x = Long.parseLong(subStr[1]);
                        long y = Long.parseLong(subStr[2]);
                        Triple triple = new Triple(x, y, 0);
                        Point newPoint = point.withPosition(triple);
                        newPoint.setName(subStr[0]);
                        LOG.debug("add virtual point [{}]", point);
                        resultList.add(newPoint);
                    }
                } catch (Exception ignored) {
                    LOG.error("get point virtual positions error");
                }
            }
            return resultList;
        }

        private Response sendRequest(Request request) {
            if (!isConnected.get()) {
                return null;
            }
            for (int i = 0; i < 3; i++) {
                try {
                    Thread.sleep(50);
                    Future<Object> future = channelManager.sendTelegram(getProcessModel().getAuthKey(), request);
                    if (future != null) {
                        Object result = future.get(8, TimeUnit.SECONDS);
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
                    StringBuffer sb = new StringBuffer();
                    for (StackTraceElement stackTraceElement : e.getStackTrace()) { // 打印异常的信息
                        sb.append(stackTraceElement.toString()).append('\n');
                    }
                    LOG.debug("vehicle {} send telegram {} failed with {}:\n {}",
                            vehicle.getName(),
                            request.getRawContent(),
                            e.getClass().getSimpleName(),
                            sb);
                }
            }
            return null;
        }
    }
}
