package org.opentcs.adapter.stm32fxx.netty.telegram.response;

import org.opentcs.data.model.Triple;
import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;
import org.opentcs.adapter.stm32fxx.STM32FXXAdapterConstants;
import org.opentcs.adapter.stm32fxx.netty.telegram.request.VehicleHeartBeatRequest;

/**
 * @author jos
 * @date 2022/4/21 09:57:33
 * @description 新版的车辆心跳包接收
 */

public class VehicleHeartBeatResponse extends Response {

    private boolean isCorrect;
    private int pointName;
    private int xPosition;
    private int yPosition;
    private Triple position;
    private int status;

    public VehicleHeartBeatResponse(byte[] telegramData) {
        super(telegramData);
        this.isCorrect =
                (telegramData.length == STM32FXXAdapterConstants.STM32FXX_TELEGRAM_LENGTH) &&
                        (this.rawContent[0] == 'a');
        this.pointName = ((this.rawContent[1] & 0xff) << 8) | (this.rawContent[2] & 0xff);
        this.xPosition = (((this.rawContent[3] & 0x7f) << 16) |
                ((this.rawContent[4] & 0xff) << 8) |
                (this.rawContent[5] & 0xff)) * 10;
        this.yPosition = (((this.rawContent[6] & 0x7f) << 16) |
                ((this.rawContent[7] & 0xff) << 8) |
                (this.rawContent[8] & 0xff)) * 10;
        if ((this.rawContent[3] & 0x80) != 0) {
            this.xPosition = -this.xPosition;
        }
        if ((this.rawContent[6] & 0x80) != 0) {
            this.yPosition = -this.yPosition;
        }
        this.position = new Triple(this.xPosition, this.yPosition, 0);
        this.status = this.rawContent[10] & 0xff;
    }

    @Override
    public void handle(VehicleCommAdapter vehicleCommAdapter) {

    }

    @Override
    public boolean requestEquals(Request request) {
        return (request instanceof VehicleHeartBeatRequest);
    }

    @Override
    public boolean isCorrectResponse() {
        return isCorrect;
    }

    public int getPointName() {
        return pointName;
    }

    public Triple getPosition() {
        return position;
    }

    public int getStatus() {
        return status;
    }
}
