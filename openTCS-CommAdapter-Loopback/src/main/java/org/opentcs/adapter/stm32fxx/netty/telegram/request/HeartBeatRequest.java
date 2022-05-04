package org.opentcs.adapter.stm32fxx.netty.telegram.request;


import org.opentcs.adapter.stm32fxx.STM32FXXAdapterConstants;
import org.opentcs.drivers.vehicle.network.Request;

@Deprecated
public class HeartBeatRequest extends Request {
    public HeartBeatRequest() {
        this(false);
    }

    public HeartBeatRequest(boolean isHasOrder) {
        super(STM32FXXAdapterConstants.STM32FXX_TELEGRAM_LENGTH);
        this.rawContent[0] = 'A';
        this.rawContent[1] = (byte) (isHasOrder ? 1 : 3);
        this.rawContent[23] = (byte) (this.rawContent[0] ^ this.rawContent[1]);
    }
}
