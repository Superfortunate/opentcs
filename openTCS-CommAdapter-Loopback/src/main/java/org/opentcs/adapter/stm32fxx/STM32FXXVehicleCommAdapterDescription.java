package org.opentcs.adapter.stm32fxx;

import org.opentcs.drivers.vehicle.VehicleCommAdapterDescription;

public class STM32FXXVehicleCommAdapterDescription extends VehicleCommAdapterDescription {
    @Override
    public String getDescription() {
        return STM32FXXAdapterConstants.DESCRIPTION;
    }
}
