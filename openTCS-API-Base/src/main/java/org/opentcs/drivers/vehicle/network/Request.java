package org.opentcs.drivers.vehicle.network;


public abstract class Request extends Telegram {
    /**
     * Creates a new instance.
     *
     * @param telegramLength The telegram's length
     */
    public Request(int telegramLength) {
        super(telegramLength);
    }
}
