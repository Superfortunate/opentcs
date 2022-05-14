package org.opentcs.adapter.example.netty.telegram.response;

import org.opentcs.adapter.example.ExampleAdapterConstants;
import org.opentcs.adapter.example.netty.telegram.request.SendStepRequest;
import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;

public class SendStepResponse extends Response {
    private final boolean isCorrect;
    private final String pointName; // 接收的点名

    public SendStepResponse(byte[] telegramData) {
        super(telegramData);
        this.pointName =
                String.valueOf(((this.rawContent[1] & 0xff) << 8) | (this.rawContent[2] & 0xff));
        this.isCorrect = (this.rawContent.length == ExampleAdapterConstants.EXAMPLE_TELEGRAM_LENGTH)
                && (this.rawContent[0] == 'n');
    }

    @Override
    public void handle(VehicleCommAdapter vehicleCommAdapter) {

    }

    @Override
    public boolean requestEquals(Request request) {
        if (request instanceof SendStepRequest) {
            SendStepRequest tempRequest = (SendStepRequest) request;
            if (this.pointName.equals(tempRequest.getDestinationPoint().getName()) && this.rawContent[22] == 0) {
                return true;
            }
            tempRequest.setIsResend(true);
        }
        return false;
    }

    @Override
    public boolean isCorrectResponse() {
        return isCorrect;
    }
}
