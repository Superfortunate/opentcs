package org.opentcs.adapter.stm32fxx.netty.telegram.response;

import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;
import org.opentcs.adapter.stm32fxx.STM32FXXAdapterConstants;
import org.opentcs.adapter.stm32fxx.netty.telegram.request.WithdrawOrderRequest;

public class WithdrawOrderResponse extends Response {
    private final boolean isCorrect;

    public WithdrawOrderResponse(byte[] telegramData) {
        super(telegramData);
        this.isCorrect = (this.rawContent.length == STM32FXXAdapterConstants.STM32FXX_TELEGRAM_LENGTH)
                && (this.rawContent[0] == 'r');
    }

    @Override
    public void handle(VehicleCommAdapter vehicleCommAdapter) {

    }

    @Override
    public boolean requestEquals(Request request) {
        return (request instanceof WithdrawOrderRequest);
    }

    @Override
    public boolean isCorrectResponse() {
        return isCorrect;
    }
}
