package org.opentcs.adapter.stm32fxx.netty.telegram.response;

import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;
import org.opentcs.adapter.network.TelegramUtils;
import org.opentcs.adapter.stm32fxx.netty.telegram.request.SendNextStepRequest;

public class SendNextStepResponse extends Response {
    private final boolean isCorrect;
    private final int isFinal;

    public SendNextStepResponse(byte[] telegramData) {
        super(telegramData);
        this.isCorrect = (telegramData.length == 24)
                && (telegramData[0] == 80)
                && (telegramData[1] == 1 || telegramData[1] == 2)
                && (telegramData[2] == 84)
                && TelegramUtils.checkResponse(telegramData);
        this.isFinal = telegramData[1];
    }

    @Override
    public void handle(VehicleCommAdapter vehicleCommAdapter) {

    }

    @Override
    public boolean requestEquals(Request request) {
        return (request instanceof SendNextStepRequest);
    }

    @Override
    public boolean isCorrectResponse() {
        return isCorrect;
    }

    public int getIsFinal() {
        return isFinal;
    }
}
