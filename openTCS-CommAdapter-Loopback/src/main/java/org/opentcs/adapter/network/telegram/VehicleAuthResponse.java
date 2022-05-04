package org.opentcs.adapter.network.telegram;

import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.adapter.example.ExampleAdapterConstants;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;

public class VehicleAuthResponse extends Response {
    private final boolean isCorrect;
    private final int authKeyLen;
    private final String authKey;

    public VehicleAuthResponse(byte[] telegramData) {
        super(telegramData);
        this.isCorrect = (this.rawContent[0] == 'w');
        this.authKeyLen = 15;
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < Math.min(this.authKeyLen, ExampleAdapterConstants.EXAMPLE_TELEGRAM_LENGTH - 2); i++) {
            builder.append((char) (this.rawContent[i+1]));
        }
        this.authKey = builder.toString();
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

    public int getAuthKeyLen() {
        return authKeyLen;
    }

    public String getAuthKey() {
        return authKey;
    }
}
