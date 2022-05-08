package org.opentcs.adapter.example.netty.telegram.request;

import org.opentcs.adapter.example.ExampleAdapterConstants;
import org.opentcs.drivers.vehicle.network.Request;

/**
 * @author: sun
 * @date: 2022/4/18
 * @time: 上午10:52
 * @description: 确认收到任务确认按钮的请求的回复
 */

public class ConfirmOrderCallbackRequest extends Request {
    /**
     * Creates a new instance.
     */
    public ConfirmOrderCallbackRequest() {
        super(ExampleAdapterConstants.EXAMPLE_TELEGRAM_LENGTH);
        this.rawContent[0] = 'k';
        this.rawContent[1] = 1;
    }
}
