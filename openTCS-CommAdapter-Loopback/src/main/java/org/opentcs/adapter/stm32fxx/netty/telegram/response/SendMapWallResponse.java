package org.opentcs.adapter.stm32fxx.netty.telegram.response;

import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;
import org.opentcs.adapter.network.TelegramUtils;
import org.opentcs.adapter.stm32fxx.STM32FXXAdapterConstants;
import org.opentcs.adapter.stm32fxx.netty.telegram.request.SendMapWallRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SendMapWallResponse extends Response {
    private static final Logger LOG = LoggerFactory.getLogger(SendMapWallResponse.class);
    private final boolean isCorrect;

    public SendMapWallResponse(byte[] telegramData) {
        super(telegramData);
        this.isCorrect = (telegramData.length == STM32FXXAdapterConstants.STM32FXX_TELEGRAM_LENGTH)
                && (telegramData[0] == 85)
                && (telegramData[1] == 2)
                && (telegramData[2] == 84)
                && TelegramUtils.checkResponse(telegramData);
    }

    @Override
    public void handle(VehicleCommAdapter vehicleCommAdapter) {

    }

    @Override
    public boolean requestEquals(Request request) {
        return (request instanceof SendMapWallRequest);
    }

    @Override
    public boolean isCorrectResponse() {
        return isCorrect;
    }
}
