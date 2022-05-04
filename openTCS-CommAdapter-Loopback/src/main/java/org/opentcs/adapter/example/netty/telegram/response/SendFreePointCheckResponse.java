package org.opentcs.adapter.example.netty.telegram.response;

import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.adapter.example.ExampleAdapterConstants;
import org.opentcs.adapter.example.netty.telegram.request.SendFreePointCheckRequest;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;

public class SendFreePointCheckResponse extends Response {
    private final boolean isCorrect;
    private final int freePointNum;

    public SendFreePointCheckResponse(byte[] telegramData) {
        super(telegramData);
        this.isCorrect = (this.rawContent.length == ExampleAdapterConstants.EXAMPLE_TELEGRAM_LENGTH)
                && (this.rawContent[0] == 'g');
        this.freePointNum = this.rawContent[1];
    }

    @Override
    public void handle(VehicleCommAdapter vehicleCommAdapter) {

    }

    @Override
    public boolean requestEquals(Request request) {
        return (request instanceof SendFreePointCheckRequest);
    }

    @Override
    public boolean isCorrectResponse() {
        return isCorrect;
    }

    public int getFreePointNum() {
        return freePointNum;
    }
}
