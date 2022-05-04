package org.opentcs.adapter.example.netty.telegram.response;

import com.google.common.base.MoreObjects;
import org.opentcs.data.model.Triple;
import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;
import org.opentcs.adapter.example.ExampleAdapterConstants;
import org.opentcs.adapter.example.netty.telegram.request.HeartBeatRequest;

public class HeartBeatResponse extends Response {
    private final boolean isCorrect;
    private final int pointName;
    private int xPosition;
    private int yPosition;
    private final Triple position;
    private final int model;
    private final int status;
    private final int errorCode;
    private final int electricity;

    public HeartBeatResponse(byte[] telegramData) {
        super(telegramData);
        this.isCorrect = (this.rawContent.length == ExampleAdapterConstants.EXAMPLE_TELEGRAM_LENGTH)
                && (this.rawContent[0] == 'a');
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
        this.model = this.rawContent[9] & 0xff;
        this.status = this.rawContent[10] & 0xff;
        this.electricity = this.rawContent[11] & 0xff;
        this.errorCode = ((this.rawContent[12] & 0xff) << 16) |
                ((this.rawContent[13] & 0xff) << 8) |
                (this.rawContent[14] & 0xff);
    }

    @Override
    public void handle(VehicleCommAdapter vehicleCommAdapter) {

    }

    @Override
    public boolean requestEquals(Request request) {
        return (request instanceof HeartBeatRequest);
    }

    @Override
    public boolean isCorrectResponse() {
        return isCorrect;
    }

    public int getxPosition() {
        return xPosition;
    }

    public int getyPosition() {
        return yPosition;
    }

    public Triple getPosition() {
        return position;
    }

    public int getModel() {
        return model;
    }

    public int getStatus() {
        return status;
    }

    public int getErrorCode() {
        return errorCode;
    }

    public int getElectricity() {
        return electricity;
    }

    public int getPointName() {
        return pointName;
    }

    @Override
    public String toString() {
        return MoreObjects.toStringHelper(this)
                .add("isCorrect", isCorrect)
                .add("pointName", pointName)
                .add("xPosition", xPosition)
                .add("yPosition", yPosition)
                .add("position", position)
                .add("model", model)
                .add("status", status)
                .add("errorCode", errorCode)
                .add("electricity", electricity)
                .toString();
    }
}
