package org.opentcs.adapter.example.netty.telegram.response;

import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.adapter.example.ExampleAdapterConstants;
import org.opentcs.adapter.example.netty.telegram.request.WithdrawOrderRequest;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;

public class WithdrawOrderResponse extends Response {
    private final boolean isCorrect;

    public WithdrawOrderResponse(byte[] telegramData) {
        super(telegramData);
        this.isCorrect = (this.rawContent.length == ExampleAdapterConstants.EXAMPLE_TELEGRAM_LENGTH)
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
