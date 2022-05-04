package org.opentcs.adapter.example.netty.telegram.response;

import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.adapter.example.ExampleAdapterConstants;
import org.opentcs.adapter.example.netty.telegram.request.SetVehiclePositionRequest;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;

public class SetVehiclePositionResponse extends Response {
    private final boolean isCorrect;

    public SetVehiclePositionResponse(byte[] telegramData) {
        super(telegramData);
        this.isCorrect = (this.rawContent.length == ExampleAdapterConstants.EXAMPLE_TELEGRAM_LENGTH)
                && (this.rawContent[0] == 'c');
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
