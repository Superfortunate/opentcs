package org.opentcs.adapter.stm32fxx.netty.telegram.request;

import org.opentcs.adapter.stm32fxx.STM32FXXAdapterConstants;
import org.opentcs.data.model.Point;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.adapter.network.TelegramUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SetVehiclePositionRequest extends Request {
    private static final Logger LOG = LoggerFactory.getLogger(SetVehiclePositionRequest.class);
    private final Point currentPoint;

    public SetVehiclePositionRequest(Point currentPoint, int angle) {
        super(STM32FXXAdapterConstants.STM32FXX_TELEGRAM_LENGTH);
        this.currentPoint = currentPoint;

        this.rawContent[0] = 'S';
        this.rawContent[1] = 1;
        int currentPointX = (int) Math.abs(this.currentPoint.getPosition().getX() / 10);
        int currentPointY = (int) Math.abs(this.currentPoint.getPosition().getY() / 10);
        int pointName = Integer.parseInt(currentPoint.getName());
        this.rawContent[2] = (byte) ((currentPointX >> 16) & 0x7f);
        this.rawContent[3] = (byte) ((currentPointX >> 8) & 0xff);
        this.rawContent[4] = (byte) (currentPointX & 0xff);
        if (this.currentPoint.getPosition().getX() < 0) {
            this.rawContent[2] |= 0x80;
        }
        this.rawContent[5] = (byte) ((currentPointY >> 16) & 0x7f);
        this.rawContent[6] = (byte) ((currentPointY >> 8) & 0xff);
        this.rawContent[7] = (byte) (currentPointY & 0xff);
        if (this.currentPoint.getPosition().getY() < 0) {
            this.rawContent[5] |= 0x80;
        }

        // 如果车辆有方向角，则设置方向角(0 ~ 360) ，没有方向角默认为0
        angle = ((angle % 360) + 360) % 360;
        LOG.info("angle is {}", angle);
        this.rawContent[8] = (byte) ((angle >> 8) & 0xff);
        this.rawContent[9] = (byte) (angle & 0xff);
        this.rawContent[10] = (byte) ((pointName >> 8) & 0xff);
        this.rawContent[11] = (byte) (pointName & 0xff);

        this.rawContent[23] = TelegramUtils.getCheckSum(this.rawContent);
    }

    public Point getCurrentPoint() {
        return currentPoint;
    }
}
