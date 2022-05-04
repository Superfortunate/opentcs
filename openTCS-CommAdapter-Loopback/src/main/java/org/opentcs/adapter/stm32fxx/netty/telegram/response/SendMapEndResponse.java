package org.opentcs.adapter.stm32fxx.netty.telegram.response;

import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;
import org.opentcs.adapter.network.TelegramUtils;
import org.opentcs.adapter.stm32fxx.STM32FXXAdapterConstants;
import org.opentcs.adapter.stm32fxx.netty.telegram.request.SendMapEndRequest;

public class SendMapEndResponse extends Response {
    private final boolean isCorrect;

    public SendMapEndResponse(byte[] telegramData) {
        super(telegramData);
        this.isCorrect = (telegramData.length == STM32FXXAdapterConstants.STM32FXX_TELEGRAM_LENGTH)
                && (telegramData[0] == 85)
                && (telegramData[1] == 3)
                && (telegramData[2] == 84)
                && (telegramData[3] == 84)
                && TelegramUtils.checkResponse(telegramData);
    }

    @Override
    public void handle(VehicleCommAdapter vehicleCommAdapter) {

    }

    @Override
    public boolean requestEquals(Request request) {
        return (request instanceof SendMapEndRequest);
    }

    @Override
    public boolean isCorrectResponse() {
        return isCorrect;
    }
}
