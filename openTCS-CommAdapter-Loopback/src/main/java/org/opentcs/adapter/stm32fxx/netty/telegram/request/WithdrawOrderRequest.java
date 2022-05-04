package org.opentcs.adapter.stm32fxx.netty.telegram.request;

import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.adapter.stm32fxx.STM32FXXAdapterConstants;

public class WithdrawOrderRequest extends Request {
    public WithdrawOrderRequest() {
        super(STM32FXXAdapterConstants.STM32FXX_TELEGRAM_LENGTH);
        this.rawContent[0] = 'r';
    }
}
