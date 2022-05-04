package org.opentcs.adapter.example.netty.telegram.response;

import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;


/**
 * @author jos
 * @date 2022/1/12 15/12
 * @description 车辆主控询问当前订单
 */

public class QueryCurrentOrderResponse extends Response {

    public QueryCurrentOrderResponse(byte[] telegramData) {
        super(telegramData);
    }

    @Override
    public void handle(VehicleCommAdapter vehicleCommAdapter) {

    }

    @Override
    public boolean requestEquals(Request request) {
        return false;
    }

    @Override
    public boolean isCorrectResponse() {
        return true;
    }
}
