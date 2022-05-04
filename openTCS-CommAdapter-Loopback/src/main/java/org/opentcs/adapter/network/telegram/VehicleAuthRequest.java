package org.opentcs.adapter.network.telegram;

import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.adapter.example.ExampleAdapterConstants;

public class VehicleAuthRequest extends Request {
    public VehicleAuthRequest(boolean isCorrect, boolean isAuth, boolean isClose) {
        super(ExampleAdapterConstants.EXAMPLE_TELEGRAM_LENGTH);
        this.rawContent[0] = 'w';
        this.rawContent[1] = (byte) (isCorrect ? 1 : 0);
        this.rawContent[2] = (byte) (isAuth ? 1: 0);
        this.rawContent[3] = (byte) (isClose ? 1 : 0);
    }
}
