package org.opentcs.adapter.charge;

import org.opentcs.data.model.Vehicle;
import org.opentcs.data.notification.UserNotification;
import org.opentcs.drivers.vehicle.VehicleProcessModel;

import javax.annotation.Nonnull;
import java.util.Map;

/**
 * @author jos
 * @date 2022/10/8 11:02:31
 * @description 充电车实时数据类
 */

public class ChargeProcessModel extends VehicleProcessModel {
    private static final int vehicleErrorFlag = 251658240;
    private final String rechargeOperation;
    private final String loadOperation;
    private final String unloadOperation;
    private final String authKey;
    private final String ip;
    private final int port;
    private boolean singleStepModeEnabled;
    private int operatingTime;
    private int speed;
    private int errorCode;
    private int throttleControl;
    private int lidar;
    private int camera;

    public ChargeProcessModel(@Nonnull Vehicle attachedVehicle) {
        super(attachedVehicle);
        Map<String, String> properties = attachedVehicle.getProperties();
        this.rechargeOperation = ChargeAdapterConstants.EXAMPLE_RECHARGE_OPERATION;
        this.loadOperation = ChargeAdapterConstants.EXAMPLE_LOAD_OPERATION;
        this.unloadOperation = ChargeAdapterConstants.EXAMPLE_UNLOAD_OPERATION;
        this.authKey = properties.getOrDefault("auth", "default");
        this.ip = properties.getOrDefault("ip", "127.0.0.1");
        this.port = Integer.parseInt(properties.getOrDefault("port", "4005"));
        this.operatingTime = 2000;
        this.speed = 2;
        this.errorCode = 0;
        this.throttleControl = 0;
        this.lidar = 0;
        this.camera = 0;
    }

    public String getRechargeOperation() {
        return rechargeOperation;
    }

    public String getLoadOperation() {
        return loadOperation;
    }

    public String getUnloadOperation() {
        return unloadOperation;
    }

    public String getAuthKey() {
        return authKey;
    }

    public String getIp() {
        return ip;
    }

    public int getPort() {
        return port;
    }

    public boolean isSingleStepModeEnabled() {
        return singleStepModeEnabled;
    }

    public int getOperatingTime() {
        return operatingTime;
    }

    public int getSpeed() {
        return speed;
    }

    public int getErrorCode() {
        return errorCode;
    }

    public int getThrottleControl() {
        return throttleControl;
    }

    public int getLidar() {
        return lidar;
    }

    public int getCamera() {
        return camera;
    }

    public synchronized void setSingleStepModeEnabled(boolean singleStepModeEnabled) {
        this.singleStepModeEnabled = singleStepModeEnabled;
    }

    public synchronized void setOperatingTime(int operatingTime) {
        this.operatingTime = operatingTime;
    }

    public synchronized void setSpeed(int speed) {
        if (this.speed == speed) {
            return;
        }
        int oldValue = this.speed;
        this.speed = speed;
        getPropertyChangeSupport().firePropertyChange(ChargeProcessModel.Attribute.EXAMPLE_SPEED.name(),
                oldValue,
                speed);
    }

    public synchronized void setErrorCode(int errorCode) {
        if (this.errorCode == errorCode) {
            return;
        }
        int oldValue = this.errorCode;
        this.errorCode = errorCode;
        getPropertyChangeSupport().firePropertyChange(ChargeProcessModel.Attribute.EXAMPLE_ERROR.name(),
                oldValue,
                errorCode);
    }

    public synchronized void setThrottleControl(int throttleControl) {
        this.throttleControl = throttleControl;
    }

    public synchronized void setLidar(int lidar) {
        this.lidar = lidar;
    }

    public synchronized void setCamera(int camera) {
        this.camera = camera;
    }

    @Override
    public void setVehicleState(@Nonnull Vehicle.State newState) {
        if (super.getVehicleState() == newState) {
            return;
        }
        if (Vehicle.State.ERROR.equals(newState)) {
            publishUserNotification(new UserNotification(getName(),
                    String.format("0x%07x", errorCode + vehicleErrorFlag),
                    UserNotification.Level.IMPORTANT));
        }
        super.setVehicleState(newState);
    }

    public enum Attribute {
        /**
         * 车辆速度信息
         */
        EXAMPLE_SPEED,
        /**
         * 车辆错误信息
         */
        EXAMPLE_ERROR,
    }
}
