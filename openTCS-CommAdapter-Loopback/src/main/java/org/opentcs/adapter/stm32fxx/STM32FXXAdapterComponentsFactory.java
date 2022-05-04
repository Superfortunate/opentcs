package org.opentcs.adapter.stm32fxx;

import org.opentcs.data.model.Vehicle;

public interface STM32FXXAdapterComponentsFactory {
    @Deprecated
    STM32FXXVehicleCommAdapter createVehicleCommAdapterInstance(Vehicle vehicle);

    STM32FXXWifiCommAdapter createSTM32FXXWifiCommAdapterInstance(Vehicle vehicle);
    STM32FXX4GCommAdapter createSTM32FXX4GCommAdapterInstance(Vehicle vehicle);
}
