package org.opentcs.adapter.stm32fxx.netty.telegram.request;

import org.opentcs.adapter.utils.AdapterUtils;
import org.opentcs.adapter.stm32fxx.STM32FXXAdapterConstants;
import org.opentcs.data.model.Path;
import org.opentcs.data.model.Point;
import org.opentcs.data.order.Route;
import org.opentcs.drivers.vehicle.MovementCommand;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.adapter.network.TelegramUtils;


public class SendNextStepRequest extends Request {
    private final Path path;
    private final Point sourcePoint;
    private final Point destinationPoint;
    private final boolean isFinalStep;

    public SendNextStepRequest(MovementCommand cmd,
                               boolean isFinalStep,
                               boolean isFirstStep) {
        super(STM32FXXAdapterConstants.STM32FXX_TELEGRAM_LENGTH);
        Route.Step step = cmd.getStep();
        this.path = step.getPath();
        this.sourcePoint = step.getSourcePoint();
        this.destinationPoint = step.getDestinationPoint();
        this.isFinalStep = isFinalStep;

        this.rawContent[0] = 'P';
        this.rawContent[1] = (byte) (isFinalStep ? 2 : 1);

        int nextStepPositionX = (int) Math.abs(this.destinationPoint.getPosition().getX() / 10);
        int nextStepPositionY = (int) Math.abs(this.destinationPoint.getPosition().getY() / 10);
        this.rawContent[2] = (byte) ((nextStepPositionX >> 16) & 0x7f);
        this.rawContent[3] = (byte) ((nextStepPositionX >> 8) & 0xff);
        this.rawContent[4] = (byte) (nextStepPositionX & 0xff);
        if (this.destinationPoint.getPosition().getX() < 0) {
            this.rawContent[2] |= 0x80;
        }
        this.rawContent[5] = (byte) ((nextStepPositionY >> 16) & 0x7f);
        this.rawContent[6] = (byte) ((nextStepPositionY >> 8) & 0xff);
        this.rawContent[7] = (byte) (nextStepPositionY & 0xff);
        if (this.destinationPoint.getPosition().getY() < 0) {
            this.rawContent[5] |= 0x80;
        }
        this.rawContent[11] = (byte) (isFirstStep ? 1 : 0);
        if (!cmd.isWithoutOperation()) {
            this.rawContent[12] = (byte) AdapterUtils.transformOperationStringToInt(cmd.getOperation());
        }

        this.rawContent[23] = TelegramUtils.getCheckSum(this.rawContent);
    }

    public Path getPath() {
        return path;
    }

    public Point getSourcePoint() {
        return sourcePoint;
    }

    public Point getDestinationPoint() {
        return destinationPoint;
    }

    public boolean isFinalStep() {
        return isFinalStep;
    }
}
