package org.opentcs.adapter.example;

import org.opentcs.drivers.vehicle.VehicleCommAdapterDescription;

public class ExampleVehicleCommAdapterDescription extends VehicleCommAdapterDescription {
    @Override
    public String getDescription() {
        return ExampleAdapterConstants.DESCRIPTION;
    }
}
