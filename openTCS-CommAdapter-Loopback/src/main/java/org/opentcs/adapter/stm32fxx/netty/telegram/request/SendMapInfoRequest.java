package org.opentcs.adapter.stm32fxx.netty.telegram.request;

import org.opentcs.adapter.utils.AdapterUtils;
import org.opentcs.adapter.stm32fxx.STM32FXXAdapterConstants;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.adapter.network.TelegramUtils;

public class SendMapInfoRequest extends Request {
    private final String mapName;
    private final int wallNumber;

    public SendMapInfoRequest(String mapName, int wallNumber) {
        super(STM32FXXAdapterConstants.STM32FXX_TELEGRAM_LENGTH);
        this.mapName = mapName;
        this.wallNumber = wallNumber;
        this.rawContent[0] = 'U';
        this.rawContent[1] = 1;
        this.rawContent[2] = AdapterUtils.getStringHash(mapName);
        this.rawContent[3] = (byte) ((wallNumber >> 24) & 0xff);
        this.rawContent[4] = (byte) ((wallNumber >> 16) & 0xff);
        this.rawContent[5] = (byte) ((wallNumber >> 8) & 0xff);
        this.rawContent[6] = (byte) (wallNumber & 0xff);
        this.rawContent[23] = TelegramUtils.getCheckSum(this.rawContent);
    }

    public String getMapName() {
        return mapName;
    }

    public int getWallNumber() {
        return wallNumber;
    }
}
