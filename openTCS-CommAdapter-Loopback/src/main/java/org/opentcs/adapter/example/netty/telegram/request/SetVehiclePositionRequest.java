package org.opentcs.adapter.example.netty.telegram.request;

import org.opentcs.data.model.Point;
import org.opentcs.data.model.Triple;
import org.opentcs.adapter.example.ExampleAdapterConstants;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.adapter.network.TelegramUtils;

public class SetVehiclePositionRequest extends Request {
    private final Point currentPoint;
    private final int pointName;
    private final Triple position;

    public SetVehiclePositionRequest(Point point) {
        super(ExampleAdapterConstants.EXAMPLE_TELEGRAM_LENGTH);
        this.currentPoint = point;
        this.pointName = TelegramUtils.StringToInt(point.getName());
        this.position = point.getPosition();
        long x = this.position.getX() / 10;
        long y = this.position.getY() / 10;
        this.rawContent[0] = 'c';
        this.rawContent[1] = (byte) ((this.pointName >> 8) & 0xff);
        this.rawContent[2] = (byte) (this.pointName & 0xff);

        // new version
        this.rawContent[3] = (byte) ((x < 0 ? 128: 0) + ((x >> 16) & 0x7f));
        this.rawContent[4] = (byte) ((x >> 8) & 0xff);
        this.rawContent[5] = (byte) (x & 0xff);
        this.rawContent[6] = (byte) ((y < 0 ? 128: 0) + ((y >> 16) & 0x7f));
        this.rawContent[7] = (byte) ((y >> 8) & 0xff);
        this.rawContent[8] = (byte) (y & 0xff);
    }

    @Override
    public String toString() {
        return "SetVehiclePositionRequest{" +
                "currentPoint=" + currentPoint +
                ", pointName=" + pointName +
                ", position=" + position +
                '}';
    }
}
