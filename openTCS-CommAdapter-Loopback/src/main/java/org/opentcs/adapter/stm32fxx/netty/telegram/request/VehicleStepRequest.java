package org.opentcs.adapter.stm32fxx.netty.telegram.request;

import org.opentcs.adapter.stm32fxx.STM32FXXAdapterConstants;
import org.opentcs.data.model.Path;
import org.opentcs.data.model.Point;
import org.opentcs.drivers.vehicle.MovementCommand;
import org.opentcs.drivers.vehicle.network.Request;

/**
 * @author jos
 * @date 2022/4/21 10:36:40
 * @description 车辆执行步骤发送类
 */

public class VehicleStepRequest extends Request {

    public VehicleStepRequest(MovementCommand cmd) {
        super(STM32FXXAdapterConstants.STM32FXX_TELEGRAM_LENGTH);
        Path path = cmd.getStep().getPath();
        Point destinationPoint = cmd.getStep().getDestinationPoint();
        int pointName = Integer.parseInt(destinationPoint.getName());
        long x = destinationPoint.getPosition().getX() / 10;
        long y = destinationPoint.getPosition().getY() / 10;
        long absX = Math.abs(x);
        long absY = Math.abs(y);
        this.rawContent[0] = 'n';
        this.rawContent[1] = (byte) ((pointName >> 8) & 0xff);
        this.rawContent[2] = (byte) (pointName & 0xff);
        this.rawContent[3] = (byte) ((x < 0 ? 128: 0) + ((absX >> 16) & 0x7f));
        this.rawContent[4] = (byte) ((absX >> 8) & 0xff);
        this.rawContent[5] = (byte) (absX & 0xff);
        this.rawContent[6] = (byte) ((y < 0 ? 128: 0) + ((absY >> 16) & 0x7f));
        this.rawContent[7] = (byte) ((absY >> 8) & 0xff);
        this.rawContent[8] = (byte) (absY & 0xff);
    }
}
