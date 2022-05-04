package org.opentcs.adapter.example.netty.telegram.request;

import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.adapter.example.ExampleAdapterConstants;

public class WithdrawOrderRequest extends Request {
    public WithdrawOrderRequest() {
        super(ExampleAdapterConstants.EXAMPLE_TELEGRAM_LENGTH);
        this.rawContent[0] = 'r';
    }
}
