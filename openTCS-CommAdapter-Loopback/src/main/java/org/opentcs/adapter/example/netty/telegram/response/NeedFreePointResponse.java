package org.opentcs.adapter.example.netty.telegram.response;

import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;
import org.opentcs.adapter.example.ExampleAdapterConstants;

public class NeedFreePointResponse extends Response {
    private final boolean isCorrect;

    public NeedFreePointResponse(byte[] telegramData) {
        super(telegramData);
        this.isCorrect = (telegramData.length == ExampleAdapterConstants.EXAMPLE_TELEGRAM_LENGTH)
                && (telegramData[0] == 'k');
    }

    @Override
    public void handle(VehicleCommAdapter vehicleCommAdapter) {

    }

    @Override
    public boolean requestEquals(Request request) {
        return false;
    }

    @Override
    public boolean isCorrectResponse() {
        return isCorrect;
    }
}
