package org.opentcs.adapter.example.netty.telegram.response;

import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.adapter.example.ExampleAdapterConstants;
import org.opentcs.adapter.example.netty.telegram.request.SendStepCheckRequest;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;
import org.opentcs.adapter.network.TelegramUtils;

public class SendStepCheckResponse extends Response {
    private final boolean isCorrect;
    private final int stepNum;

    public SendStepCheckResponse(byte[] telegramData) {
        super(telegramData);
        this.isCorrect = (this.rawContent.length == ExampleAdapterConstants.EXAMPLE_TELEGRAM_LENGTH) && (this.rawContent[0] == 'm');
        this.stepNum = TelegramUtils.byteToInt(this.rawContent[1]);
    }

    @Override
    public void handle(VehicleCommAdapter vehicleCommAdapter) {

    }

    @Override
    public boolean requestEquals(Request request) {
        return (request instanceof SendStepCheckRequest);
    }

    @Override
    public boolean isCorrectResponse() {
        return isCorrect;
    }

    public int getStepNum() {
        return stepNum;
    }
}
