package org.opentcs.adapter.stm32fxx.netty.telegram.request;

import org.opentcs.adapter.stm32fxx.STM32FXXAdapterConstants;
import org.opentcs.drivers.vehicle.network.Request;

/**
 * @author jos
 * @date 2022/4/21 09:54:43
 * @description 新版的车辆心跳包的发送
 */

public class VehicleHeartBeatRequest extends Request {
    public VehicleHeartBeatRequest() {
    super(STM32FXXAdapterConstants.STM32FXX_TELEGRAM_LENGTH);
        this.rawContent[0] = 'a';
    }
}
