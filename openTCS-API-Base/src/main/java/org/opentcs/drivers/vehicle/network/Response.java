package org.opentcs.drivers.vehicle.network;

import org.opentcs.drivers.vehicle.VehicleCommAdapter;

public abstract class Response extends Telegram {
    /**
     * Creates a new instance.
     *
     * @param telegramLength The telegram's length
     */
    public Response(int telegramLength) {
        super(telegramLength);
    }

    public Response(byte[] telegramData) {
        super(telegramData);
    }

    public abstract void handle(VehicleCommAdapter vehicleCommAdapter);

    public abstract boolean requestEquals(Request request);

    public abstract boolean isCorrectResponse();
}
