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

    // 给最后一位加校验码，校验码是除最后一位所有位的异或值
    protected void updateCheckCode() {
        int checkCode = 0;
        int length = this.rawContent.length;
        if (length == 0) {
            return;
        }
        for (int i = 0; i < length - 1; i ++) {
            checkCode ^= this.rawContent[i];
        }
        this.rawContent[length-1] = (byte) (checkCode & 0xff);
    }
}
