package org.opentcs.drivers.vehicle.models;

import org.opentcs.drivers.vehicle.management.VehicleProcessModelTO;

public class STM32FXXProcessModelTO extends VehicleProcessModelTO {
    private String ip;
    private int port;
    private boolean singleStepModeEnabled;
    private int operatingTime;
    private int speed;
    private int throttleControl;
    private int lidar;
    private int camera;

    public String getIp() {
        return ip;
    }

    public STM32FXXProcessModelTO setIp(String ip) {
        this.ip = ip;
        return this;
    }

    public int getPort() {
        return port;
    }

    public STM32FXXProcessModelTO setPort(int port) {
        this.port = port;
        return this;
    }

    public boolean isSingleStepModeEnabled() {
        return singleStepModeEnabled;
    }

    public STM32FXXProcessModelTO setSingleStepModeEnabled(boolean singleStepModeEnabled) {
        this.singleStepModeEnabled = singleStepModeEnabled;
        return this;
    }

    public int getOperatingTime() {
        return operatingTime;
    }

    public STM32FXXProcessModelTO setOperatingTime(int operatingTime) {
        this.operatingTime = operatingTime;
        return this;
    }

    public int getSpeed() {
        return speed;
    }

    public STM32FXXProcessModelTO setSpeed(int speed) {
        this.speed = speed;
        return this;
    }

    public int getThrottleControl() {
        return throttleControl;
    }

    public STM32FXXProcessModelTO setThrottleControl(int throttleControl) {
        this.throttleControl = throttleControl;
        return this;
    }

    public int getLidar() {
        return lidar;
    }

    public STM32FXXProcessModelTO setLidar(int lidar) {
        this.lidar = lidar;
        return this;
    }

    public int getCamera() {
        return camera;
    }

    public STM32FXXProcessModelTO setCamera(int camera) {
        this.camera = camera;
        return this;
    }
}
