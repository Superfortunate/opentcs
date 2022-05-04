package org.opentcs.adapter.example.netty.telegram.request;

import org.opentcs.adapter.example.ExampleAdapterConstants;
import org.opentcs.drivers.vehicle.network.Request;

public class SendFreePointCheckRequest extends Request {
    public SendFreePointCheckRequest() {
        super(ExampleAdapterConstants.EXAMPLE_TELEGRAM_LENGTH);
        this.rawContent[0] = 'g';
    }
}
