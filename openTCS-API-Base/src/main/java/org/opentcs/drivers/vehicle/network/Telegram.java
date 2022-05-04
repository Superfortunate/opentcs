package org.opentcs.drivers.vehicle.network;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Serializable;

public abstract class Telegram implements Serializable {
    protected byte[] rawContent;

    public Telegram(int telegramLength) {
        this.rawContent = new byte[telegramLength];
    }

    public Telegram(byte[] telegramData) {
        this.rawContent = telegramData;
    }

    public final byte[] getRawContent() {
        return rawContent;
    }
}