package org.opentcs.adapter.network;

import org.opentcs.data.model.Vehicle;

public class TelegramUtils {

    private TelegramUtils() {
    }

    public static byte getCheckSum(byte[] bytes) {
        int len = bytes.length;
        int ret = 0;
        for (int i = 0; i < len - 1; i ++) {
            ret ^= bytes[i];
        }
        return (byte) (ret & 0xff);
    }

    public static boolean checkResponse(byte[] bytes) {
        int ans = 0;
        for (byte aByte : bytes) {
            ans ^= aByte;
        }
        return ans == 0;
    }

    public static int byteToInt(byte val) {
        return (val & 0xff);
    }

    public static int StringToInt(String val) {
        if (isEmptyString(val)) {
            return 0;
        }
        try {
            return Integer.parseInt(val);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static boolean isEmptyString(String str) {
        return (str == null || str.length() <= 0);
    }

    public static Vehicle.State transformVehicleState(int val) {
        switch (val) {
            case 1: return Vehicle.State.IDLE;
            case 2: return Vehicle.State.EXECUTING;
            case 3: return Vehicle.State.OPERATING;
            default: return Vehicle.State.UNKNOWN;
        }
    }

    public static Vehicle.State parsingExampleVehicleState(int index) {
        switch (index) {
            case 1:
                return Vehicle.State.UNAVAILABLE;
            case 3:
                return Vehicle.State.IDLE;
            case 4:
                return Vehicle.State.EXECUTING;
            case 5:
                return Vehicle.State.CHARGING;
            case 7:
                return Vehicle.State.REMOTE;
            case 8:
                return Vehicle.State.AVOIDANCE;
            case 9:
                return Vehicle.State.PAUSE;
            case 2:
            default:
                return Vehicle.State.ERROR;
        }
    }

}
