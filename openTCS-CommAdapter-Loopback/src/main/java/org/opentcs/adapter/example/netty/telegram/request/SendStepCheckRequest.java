package org.opentcs.adapter.example.netty.telegram.request;

import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.adapter.example.ExampleAdapterConstants;

public class SendStepCheckRequest extends Request {

    public SendStepCheckRequest() {
        this(false);
    }

    public SendStepCheckRequest(boolean isContinuousTask) {
        super(ExampleAdapterConstants.EXAMPLE_TELEGRAM_LENGTH);
        this.rawContent[0] = 'm';
        this.rawContent[1] = (byte) (isContinuousTask ? 1 : 0);
    }
}
