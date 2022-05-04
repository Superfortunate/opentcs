package org.opentcs.adapter.stm32fxx.netty.telegram.response;

import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;
import org.opentcs.adapter.network.TelegramUtils;
import org.opentcs.adapter.stm32fxx.STM32FXXAdapterConstants;
import org.opentcs.adapter.stm32fxx.netty.telegram.request.CheckMapInfoRequest;

public class CheckMapInfoResponse extends Response {
    private final boolean isCorrect;
    private final int mapNameHash;
    private final int mapWallNum;

    public CheckMapInfoResponse(byte[] telegramData) {
        super(telegramData);
        this.isCorrect = (telegramData.length == STM32FXXAdapterConstants.STM32FXX_TELEGRAM_LENGTH)
                && (telegramData[0] == 71)
                && (telegramData[1] == 1)
                && (telegramData[2] == 84)
                && TelegramUtils.checkResponse(telegramData);
        this.mapNameHash = telegramData[3];
        this.mapWallNum = ((telegramData[4] & 0xff) << 24)
                | ((telegramData[5] & 0xff) << 16)
                | ((telegramData[6] & 0xff) << 8)
                | ((telegramData[7] & 0xff));
    }

    @Override
    public boolean isCorrectResponse() {
        return isCorrect;
    }

    public int getMapNameHash() {
        return mapNameHash;
    }

    public int getMapWallNum() {
        return mapWallNum;
    }

    @Override
    public void handle(VehicleCommAdapter vehicleCommAdapter) {
    }

    @Override
    public boolean requestEquals(Request request) {
        return (request instanceof CheckMapInfoRequest);
    }
}
