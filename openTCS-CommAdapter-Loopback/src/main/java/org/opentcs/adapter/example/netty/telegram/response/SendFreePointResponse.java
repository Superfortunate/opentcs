package org.opentcs.adapter.example.netty.telegram.response;

import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.adapter.example.ExampleAdapterConstants;
import org.opentcs.adapter.example.netty.telegram.request.SendFreePointRequest;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;

public class SendFreePointResponse extends Response {
    private final boolean isCorrect;
    private final int freePointName;

    public SendFreePointResponse(byte[] telegramData) {
        super(telegramData);
        this.freePointName = ((this.rawContent[1] & 0xff) << 8) | (this.rawContent[2] & 0xff);
        this.isCorrect = (this.rawContent.length == ExampleAdapterConstants.EXAMPLE_TELEGRAM_LENGTH)
                && (this.rawContent[0] == 'f');
    }

    @Override
    public void handle(VehicleCommAdapter vehicleCommAdapter) {

    }

    @Override
    public boolean requestEquals(Request request) {
        if (request instanceof SendFreePointRequest) {
            SendFreePointRequest tempRequest = (SendFreePointRequest) request;
            return (this.rawContent[22] == 0 && this.freePointName == tempRequest.getPointName());
        }
        return false;
    }

    @Override
    public boolean isCorrectResponse() {
        return isCorrect;
    }
}
