package org.opentcs.adapter.stm32fxx.netty.telegram.response;

import org.opentcs.data.model.Triple;
import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;
import org.opentcs.adapter.network.TelegramUtils;
import org.opentcs.adapter.stm32fxx.STM32FXXAdapterConstants;
import org.opentcs.adapter.stm32fxx.netty.telegram.request.HeartBeatRequest;

@Deprecated
public class HeartBeatResponse extends Response {
    private final int responseType;
    private final int XPosition;
    private final int YPosition;
    private final int angle;
    private final int state;
    private final int errorCode;
    private final int energyLevel;
    private final int speed;
    private final int lidar;
    private final int camera;
    private final int direction;

    private final boolean isCorrect;
    private final Triple position;

    public HeartBeatResponse(byte[] telegramData) {
        super(telegramData);
        this.isCorrect = (telegramData.length == STM32FXXAdapterConstants.STM32FXX_TELEGRAM_LENGTH)
                && (telegramData[0] == 65)
                && (telegramData[2] == 84)
                && TelegramUtils.checkResponse(telegramData);
        this.responseType = telegramData[1];
        this.XPosition = ((telegramData[3] & 0x80) != 0 ? -10 : 10) * (((telegramData[3] & 0x7f) << 16) + ((telegramData[4] & 0xff) << 8) + (telegramData[5] & 0xff));
        this.YPosition = ((telegramData[6] & 0x80) != 0 ? -10 : 10) * (((telegramData[6] & 0x7f) << 16) + ((telegramData[7] & 0xff) << 8) + (telegramData[8] & 0xff));
        this.angle = ((telegramData[9] & 0xff) << 8) + telegramData[10];
        this.state = telegramData[11];
        this.errorCode = telegramData[12];
        this.energyLevel = (telegramData[13] & 0xff);
        this.speed = (telegramData[14] & 0xff);
        this.lidar = telegramData[15];
        this.camera = telegramData[16];
        this.direction = telegramData[17];
        this.position = new Triple(this.XPosition, this.YPosition, 0);
    }

    @Override
    public boolean isCorrectResponse() {
        return isCorrect;
    }

    @Override
    public void handle(VehicleCommAdapter vehicleCommAdapter) {
    }

    public int getResponseType() {
        return responseType;
    }

    public int getXPosition() {
        return XPosition;
    }

    public int getYPosition() {
        return YPosition;
    }

    public int getAngle() {
        return angle;
    }

    public int getState() {
        return state;
    }

    public int getErrorCode() {
        return errorCode;
    }

    public int getEnergyLevel() {
        return energyLevel;
    }

    public int getSpeed() {
        return speed;
    }

    public int getLidar() {
        return lidar;
    }

    public int getCamera() {
        return camera;
    }

    public int getDirection() {
        return direction;
    }

    public Triple getPosition() {
        return position;
    }

    @Override
    public boolean requestEquals(Request request) {
        return (request instanceof HeartBeatRequest);
    }

    @Override
    public String toString() {
        return "HeartBeatResponse{" +
                "responseType=" + responseType +
                ", XPosition=" + XPosition +
                ", YPosition=" + YPosition +
                ", angle=" + angle +
                ", state=" + state +
                ", errorCode=" + errorCode +
                ", energyLevel=" + energyLevel +
                ", speed=" + speed +
                ", lidar=" + lidar +
                ", camera=" + camera +
                ", direction=" + direction +
                ", isCorrect=" + isCorrect +
                ", position=" + position +
                '}';
    }
}
