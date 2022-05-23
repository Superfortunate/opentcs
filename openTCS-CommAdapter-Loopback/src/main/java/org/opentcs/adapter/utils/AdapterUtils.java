package org.opentcs.adapter.utils;

import org.opentcs.data.model.Point;
import org.opentcs.data.model.Triple;
import org.opentcs.adapter.stm32fxx.STM32FXXAdapterConstants;

import java.util.Set;

public class AdapterUtils {

    private AdapterUtils() {}

    public static boolean isOverLine(Triple position, Triple target, int direction) {
        return false;
    }

    public static boolean isArrive(Triple position, Triple target) {
        if (position == null || target == null) {
            return false;
        }
        return (Math.abs(target.getX() - position.getX()) <= 150 &&
                Math.abs(target.getY() - position.getY()) <= 150);
    }

    public static Point findPoint(Set<Point> points, Triple currentPosition) {
        return points.stream().filter(point -> isArrive(point.getPosition(), currentPosition)).findFirst().orElse(null);
    }

    public static Point findPoint (Set<Point> points, Point currentPoint) {
        return findPoint(points, currentPoint.getPosition());
    }

    public static byte getStringHash(String str) {
        int hashVal = str.hashCode();
        byte ret = (byte) (((hashVal >> 24) ^ (hashVal >> 16) ^ (hashVal >> 8) ^ hashVal) & 0xff);
        return ret;
    }

    public static int transformOperationStringToInt(String operation) {
        switch (operation) {
            case STM32FXXAdapterConstants.LOAD_OPERATION:
                return 1;
            case STM32FXXAdapterConstants.UNLOAD_OPERATION:
                return 2;
            case STM32FXXAdapterConstants.CHARGE_OPERATION:
            case STM32FXXAdapterConstants.PARK_OPERATION:
            case STM32FXXAdapterConstants.REPORT_OPERATION:
            default: return 0;
        }
    }

    public static double byteArrayToDouble (byte[] data) {
        if (data == null || data.length != 8) {
            return 0;
        }
        long value = 0;
        for (int i = 0; i < 8; i ++) {
            value |= ((long) (data[i] & 0xff)) << (8 * i);
        }
        return Double.longBitsToDouble(value);
    }

}
