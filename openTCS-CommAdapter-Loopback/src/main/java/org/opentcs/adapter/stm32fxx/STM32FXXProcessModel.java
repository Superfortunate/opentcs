package org.opentcs.adapter.stm32fxx;

import org.opentcs.data.model.Vehicle;
import org.opentcs.drivers.vehicle.VehicleProcessModel;

import javax.annotation.Nonnull;
import java.util.Map;

public class STM32FXXProcessModel extends VehicleProcessModel {
    private final String ip;
    private final int port;
    private final String authKey;
    private boolean singleStepModeEnabled;
    private int operatingTime;
    private int speed;
    private int errorCode;
    private int throttleControl;
    private int lidar;
    private int camera;

    public STM32FXXProcessModel(@Nonnull Vehicle attachedVehicle) {
        super(attachedVehicle);
        Map<String, String> properties = attachedVehicle.getProperties();
        this.ip = properties.getOrDefault("ip", "127.0.0.1");
        this.port = Integer.parseInt(properties.getOrDefault("port", "4005"));
        this.authKey = properties.getOrDefault("auth", "777");
        this.singleStepModeEnabled = false;
        this.operatingTime = 2000;
        this.speed = 2;
        this.errorCode = 0;
        this.throttleControl = 0;
        this.lidar = 0;
        this.camera = 0;
    }


    public String getIp() {
        return ip;
    }

    public int getPort() {
        return port;
    }

    public String getAuthKey() {
        return authKey;
    }

    public synchronized boolean isSingleStepModeEnabled() {
        return singleStepModeEnabled;
    }

    public synchronized void setSingleStepModeEnabled(boolean singleStepModeEnabled) {
        boolean oldValue = this.singleStepModeEnabled;
        this.singleStepModeEnabled = singleStepModeEnabled;
        getPropertyChangeSupport().firePropertyChange(Attribute.SINGLE_STEP_MODE.name(), oldValue, singleStepModeEnabled);
    }

    public synchronized int getOperatingTime() {
        return operatingTime;
    }

    public synchronized void setOperatingTime(int operatingTime) {
        int oldValue = this.operatingTime;
        this.operatingTime = operatingTime;
        getPropertyChangeSupport().firePropertyChange(Attribute.OPERATING_TIME.name(), oldValue, operatingTime);
    }

    public synchronized int getErrorCode() {
        return errorCode;
    }

    public synchronized void setErrorCode(int errorCode) {
        int oldValue = this.errorCode;
        this.errorCode = errorCode;
        getPropertyChangeSupport().firePropertyChange(Attribute.VEHICLE_ERROR.name(), oldValue, errorCode);
    }

    public synchronized int getSpeed() {
        return speed;
    }

    public synchronized void setSpeed(int speed) {
        int oldValue = this.speed;
        this.speed = speed;
        getPropertyChangeSupport().firePropertyChange(Attribute.VEHICLE_SPEED.name(), oldValue, speed);
    }

    public synchronized int getThrottleControl() {
        return throttleControl;
    }

    public synchronized void setThrottleControl(int throttleControl) {
        int oldValue = this.throttleControl;
        this.throttleControl = throttleControl;
        getPropertyChangeSupport().firePropertyChange(Attribute.VEHICLE_THROTTLE.name(), oldValue, throttleControl);
    }

    public synchronized int getLidar() {
        return lidar;
    }

    public synchronized void setLidar(int lidar) {
        int oldValue = this.lidar;
        this.lidar = lidar;
        getPropertyChangeSupport().firePropertyChange(Attribute.VEHICLE_LIDAR.name(), oldValue, lidar);
    }

    public synchronized int getCamera() {
        return camera;
    }

    public synchronized void setCamera(int camera) {
        int oldValue = this.camera;
        this.camera = camera;
        getPropertyChangeSupport().firePropertyChange(Attribute.VEHICLE_CAMERA.name(), oldValue, camera);
    }

    public enum Attribute {
        /**
         * Indicates a change of the vehicle's single step mode setting.
         */
        SINGLE_STEP_MODE,
        /**
         * Indicates a change of the vehicle's default operating time.
         */
        OPERATING_TIME,
        /**
         * Indicates a change of the vehicle's maximum deceleration.
         */
        DECELERATION,
        /**
         * Indicates a change of the vehicle's paused setting.
         */
        VEHICLE_PAUSED,
        /**
         * Indicates vehicle's current speed.
         */
        VEHICLE_SPEED,
        /**
         * Indicates vehicle error set the code
         */
        VEHICLE_ERROR,
        /**
         * Indicates vehicle throttle size
         */
        VEHICLE_THROTTLE,
        /**
         * Indicates vehicle camera switch
         */
        VEHICLE_LIDAR,
        /**
         * Indicates vehicle lidar switch
         */
        VEHICLE_CAMERA,
    }
}
