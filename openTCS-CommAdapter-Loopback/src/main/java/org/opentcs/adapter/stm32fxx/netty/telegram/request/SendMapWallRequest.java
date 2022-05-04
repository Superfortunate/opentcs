package org.opentcs.adapter.stm32fxx.netty.telegram.request;

import org.opentcs.adapter.stm32fxx.STM32FXXAdapterConstants;
import org.opentcs.data.model.Point;
import org.opentcs.data.model.Triple;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.adapter.network.TelegramUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SendMapWallRequest extends Request {
    private static final Logger LOG = LoggerFactory.getLogger(SendMapWallRequest.class);
    private final Triple firstPointPosition;
    private final Triple secondPointPosition;

    public SendMapWallRequest(Point firstPoint, Point secondPoint) {
        this(firstPoint.getPosition(), secondPoint.getPosition());
    }

    public SendMapWallRequest(Triple firstPointPosition, Triple secondPointPosition) {
        super(STM32FXXAdapterConstants.STM32FXX_TELEGRAM_LENGTH);
        this.firstPointPosition = firstPointPosition.clone();
        this.secondPointPosition = secondPointPosition.clone();

        this.rawContent[0] = 'U';
        this.rawContent[1] = 2;

        int firstPointX = Math.toIntExact(firstPointPosition.getX() / 10);
        int firstPointY = Math.toIntExact(firstPointPosition.getY() / 10);
        this.rawContent[2] = (byte) ((firstPointX >> 24) & 0xff);
        this.rawContent[3] = (byte) ((firstPointX >> 16) & 0xff);
        this.rawContent[4] = (byte) ((firstPointX >> 8) & 0xff);
        this.rawContent[5] = (byte) (firstPointX & 0xff);
        this.rawContent[6] = (byte) ((firstPointY >> 24) & 0xff);
        this.rawContent[7] = (byte) ((firstPointY >> 16) & 0xff);
        this.rawContent[8] = (byte) ((firstPointY >> 8) & 0xff);
        this.rawContent[9] = (byte) (firstPointY & 0xff);

        int secondPointX = Math.toIntExact(secondPointPosition.getX() / 10);
        int secondPointY = Math.toIntExact(secondPointPosition.getY() / 10);
        this.rawContent[10] = (byte) ((secondPointX >> 24) & 0xff);
        this.rawContent[11] = (byte) ((secondPointX >> 16) & 0xff);
        this.rawContent[12] = (byte) ((secondPointX >> 8) & 0xff);
        this.rawContent[13] = (byte) (secondPointX & 0xff);
        this.rawContent[14] = (byte) ((secondPointY >> 24) & 0xff);
        this.rawContent[15] = (byte) ((secondPointY >> 16) & 0xff);
        this.rawContent[16] = (byte) ((secondPointY >> 8) & 0xff);
        this.rawContent[17] = (byte) (secondPointY & 0xff);

        // 墙壁的斜率
        if (firstPointPosition.getX() == secondPointPosition.getX()) {
            this.rawContent[20] = 0x27;
            this.rawContent[21] = 0x10;
        }

        this.rawContent[23] = TelegramUtils.getCheckSum(this.rawContent);
        // LOG.info("wall is {}", this.rawContent);
    }
}
