package org.opentcs.adapter.example.netty.telegram.request;

import org.opentcs.adapter.example.ExampleAdapterConstants;
import org.opentcs.drivers.vehicle.network.Request;

public class HeartBeatRequest extends Request {
    public HeartBeatRequest() {
        super(ExampleAdapterConstants.EXAMPLE_TELEGRAM_LENGTH);
        this.rawContent[0] = 'a';
    }
}
