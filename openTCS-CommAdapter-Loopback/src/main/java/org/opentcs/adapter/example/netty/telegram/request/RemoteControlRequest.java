package org.opentcs.adapter.example.netty.telegram.request;

import org.opentcs.adapter.example.ExampleAdapterConstants;
import org.opentcs.drivers.vehicle.network.Request;

/**
 * @author jos
 * @date 2022/5/19 10:06:36
 * @description 远程控制数据发送类
 */

public class RemoteControlRequest extends Request {
    public RemoteControlRequest(String operation) {
        super(ExampleAdapterConstants.EXAMPLE_TELEGRAM_LENGTH);
        this.rawContent[0] = 'o';
        this.rawContent[1] = (byte) translateOperation(operation);
    }

    private int translateOperation(String operation) {
        if (operation == null || operation.length() <= 0) {
            return 0;
        }
        char firstChar = operation.charAt(0);
        switch (firstChar) {
            case 'u': return 1;
            case 'd': return 2;
            case 'l': return 3;
            case 'r': return 4;
            case 's': return 5;
            default: return 0;
        }
    }
}
