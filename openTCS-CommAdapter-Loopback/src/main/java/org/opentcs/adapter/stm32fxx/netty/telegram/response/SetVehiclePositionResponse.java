package org.opentcs.adapter.stm32fxx.netty.telegram.response;

import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;
import org.opentcs.adapter.network.TelegramUtils;
import org.opentcs.adapter.stm32fxx.STM32FXXAdapterConstants;
import org.opentcs.adapter.stm32fxx.netty.telegram.request.SetVehiclePositionRequest;

public class SetVehiclePositionResponse extends Response {
    private final boolean isCorrect;

    public SetVehiclePositionResponse(byte[] telegramData) {
        super(telegramData);
        this.isCorrect = (telegramData.length == STM32FXXAdapterConstants.STM32FXX_TELEGRAM_LENGTH)
                && (telegramData[0] == 83)
                && (telegramData[1] == 1)
                && (telegramData[2] == 84)
                && TelegramUtils.checkResponse(telegramData);
    }

    @Override
    public void handle(VehicleCommAdapter vehicleCommAdapter) {

    }

    @Override
    public boolean requestEquals(Request request) {
        return (request instanceof SetVehiclePositionRequest);
    }

    @Override
    public boolean isCorrectResponse() {
        return isCorrect;
    }
}
