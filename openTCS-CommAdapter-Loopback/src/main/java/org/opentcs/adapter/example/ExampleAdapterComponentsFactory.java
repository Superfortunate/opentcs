package org.opentcs.adapter.example;

import org.opentcs.data.model.Vehicle;

public interface ExampleAdapterComponentsFactory {
    @Deprecated
    ExampleVehicleCommAdapter createVehicleCommAdapterInstance(Vehicle vehicle);
    @Deprecated
    ExampleVehicle4GAdapter createVehicleCommAdapter4GInstance(Vehicle vehicle);

    Example4GCommAdapter createExample4GCommAdapterInstance(Vehicle vehicle);

    ExampleWifiCommAdapter createExampleWifiCommAdapterInstance(Vehicle vehicle);

    LiuDongCommAdapter createLiuDongCommAdapterInstance(Vehicle vehicle);
}
