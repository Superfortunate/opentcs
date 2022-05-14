package org.opentcs.adapter.example.netty.telegram.request;

import org.opentcs.data.model.Point;
import org.opentcs.data.model.Triple;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.adapter.example.ExampleAdapterConstants;

public class SendFreePointRequest extends Request {
    private final int pointName;
    private final Triple position;

    public SendFreePointRequest(Point freePoint) {
        super(ExampleAdapterConstants.EXAMPLE_TELEGRAM_LENGTH);
        this.pointName = Integer.parseInt(freePoint.getName());
        this.position = freePoint.getPosition();
        this.rawContent[0] = 'f';
        this.rawContent[1] = (byte) ((this.pointName >> 8) & 0xff);
        this.rawContent[2] = (byte) (this.pointName & 0xff);
        long x = position.getX() / 10;
        long y = position.getY() / 10;
        long absX = Math.abs(x);
        long absY = Math.abs(y);
        this.rawContent[3] = (byte) ((x < 0 ? 128: 0) + ((absX >> 16) & 0x7f));
        this.rawContent[4] = (byte) ((absX >> 8) & 0xff);
        this.rawContent[5] = (byte) (absX & 0xff);
        this.rawContent[6] = (byte) ((y < 0 ? 128: 0) + ((absY >> 16) & 0x7f));
        this.rawContent[7] = (byte) ((absY >> 8) & 0xff);
        this.rawContent[8] = (byte) (absY & 0xff);
        updateCheckCode();
    }

    public int getPointName() {
        return pointName;
    }

    public Triple getPosition() {
        return position;
    }
}
