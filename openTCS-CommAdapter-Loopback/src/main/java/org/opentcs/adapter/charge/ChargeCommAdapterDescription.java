package org.opentcs.adapter.charge;

import org.opentcs.drivers.vehicle.VehicleCommAdapterDescription;

/**
 * @author jos
 * @date 2022/10/8 11:11:47
 * @description 充电车适配器描述
 */

public class ChargeCommAdapterDescription extends VehicleCommAdapterDescription {
    @Override
    public String getDescription() {
        return ChargeAdapterConstants.DESCRIPTION;
    }
}
