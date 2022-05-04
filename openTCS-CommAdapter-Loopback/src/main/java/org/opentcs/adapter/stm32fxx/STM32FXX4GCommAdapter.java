package org.opentcs.adapter.stm32fxx;

import com.google.inject.assistedinject.Assisted;
import org.opentcs.customizations.kernel.KernelExecutor;
import org.opentcs.data.model.Vehicle;
import org.opentcs.data.order.DriveOrder;
import org.opentcs.drivers.vehicle.AdapterCommand;
import org.opentcs.drivers.vehicle.MovementCommand;
import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.drivers.vehicle.VehicleProcessModel;
import org.opentcs.drivers.vehicle.management.VehicleProcessModelTO;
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
import java.util.List;
import java.util.Queue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.atomic.AtomicBoolean;

import static java.util.Objects.requireNonNull;

/**
 * @author jos
 * @date 2022/4/11 09:48:10
 * @description 电线激光雷达车的4G版适配器
 */

public class STM32FXX4GCommAdapter implements
                                   VehicleCommAdapter,
                                   PropertyChangeListener,
                                   VehicleListener {

    private static final Logger LOG = LoggerFactory.getLogger(STM32FXX4GCommAdapter.class);
    private final ServerChannelManager channelManager;
    private final ScheduledThreadPoolExecutor kernelExecutor;
    private final STM32FXXProcessModel processModel;
    private final Vehicle vehicle;
    private final AtomicBoolean isConnected;
    private final AtomicBoolean enabled;
    private LinkedBlockingQueue<MovementCommand> receiveCommandQueue;
    private LinkedBlockingQueue<MovementCommand> sentCommandQueue;
    private LinkedBlockingQueue<AdapterCommand> adapterCommandQueue;
    private LinkedBlockingQueue<Response> receiveResponseQueue;
    private DriveOrder driveOrder;
    private boolean initialized;
    private volatile boolean hasNewCommand;
    private volatile Response lastReceiveResponse;
    private ScheduledFuture<?> cyclicTaskFuture;

    @Inject
    public STM32FXX4GCommAdapter(ServerChannelManager channelManager,
                                 @KernelExecutor ScheduledThreadPoolExecutor kernelExecutor,
                                 @Assisted Vehicle vehicle) {
        this.channelManager = requireNonNull(channelManager, "channelManager");
        this.kernelExecutor = requireNonNull(kernelExecutor, "kernelExecutor");
        this.vehicle = requireNonNull(vehicle, "vehicle");
        this.processModel = new STM32FXXProcessModel(vehicle);
        this.enabled = new AtomicBoolean(false);
        this.isConnected = new AtomicBoolean(false);
        this.initialized = false;
        this.driveOrder = null;
        this.hasNewCommand = false;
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
        if (!enabled.compareAndSet(false, true)) {
            return;
        }
    }

    @Override
    public void disable() {
        if (!enabled.compareAndSet(true, false)) {
            return;
        }
    }

    @Override
    public boolean isEnabled() {
        return false;
    }

    @Nonnull
    @Override
    public VehicleProcessModel getProcessModel() {
        return null;
    }

    @Nonnull
    @Override
    public VehicleProcessModelTO createTransferableProcessModel() {
        return VehicleCommAdapter.super.createTransferableProcessModel();
    }

    @Override
    public int getCommandQueueCapacity() {
        return 0;
    }

    @Nonnull
    @Override
    public Queue<MovementCommand> getCommandQueue() {
        return null;
    }

    @Override
    public int getSentQueueCapacity() {
        return 0;
    }

    @Nonnull
    @Override
    public Queue<MovementCommand> getSentQueue() {
        return null;
    }

    @Override
    public String getRechargeOperation() {
        return null;
    }

    @Override
    public boolean enqueueCommand(@Nonnull MovementCommand newCommand) {
        return false;
    }

    @Override
    public void clearCommandQueue() {

    }

    @Nonnull
    @Override
    public ExplainedBoolean canProcess(@Nonnull List<String> operations) {
        return null;
    }

    @Override
    public void processMessage(@Nullable Object message) {

    }

    @Override
    public DriveOrder getCurrentDriveOrder() {
        return null;
    }

    @Override
    public void setCurrentDriveOrder(DriveOrder currentDriveOrder) {

    }

    @Override
    public void abortCurrentDriveOrder() {

    }

    @Override
    public void onConnect() {

    }

    @Override
    public void onDisconnect() {

    }

    @Override
    public void receivedResponse(Response response) {

    }

    @Override
    public List<?> getHandlerList(Object param) {
        return null;
    }
}
