package org.opentcs.adapter.stm32fxx.netty.telegram.request;

import org.opentcs.adapter.stm32fxx.STM32FXXAdapterConstants;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.adapter.network.TelegramUtils;

public class CheckMapInfoRequest extends Request {
    public CheckMapInfoRequest() {
        super(STM32FXXAdapterConstants.STM32FXX_TELEGRAM_LENGTH);
        this.rawContent[0] = 'G';
        this.rawContent[1] = 1;
        this.rawContent[23] = TelegramUtils.getCheckSum(this.rawContent);
    }
}
