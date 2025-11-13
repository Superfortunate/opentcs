package org.opentcs.adapter.stm32fxx;

import org.opentcs.data.model.Vehicle;
import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.drivers.vehicle.VehicleCommAdapterDescription;
import org.opentcs.drivers.vehicle.VehicleCommAdapterFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.inject.Inject;

import static java.util.Objects.requireNonNull;

public class STM32FXXVehicleCommAdapterFactory implements VehicleCommAdapterFactory {
    private static final Logger LOG = LoggerFactory.getLogger(STM32FXXVehicleCommAdapterFactory.class);
    private final STM32FXXAdapterComponentsFactory componentsFactory;
    private boolean initialized;

    @Inject
    public STM32FXXVehicleCommAdapterFactory(STM32FXXAdapterComponentsFactory componentsFactory) {
        this.componentsFactory = requireNonNull(componentsFactory, "componentsFactory");
    }

    @Override
    public void initialize() {
        if (initialized) {
            return;
        }
        initialized = true;
    }

    @Override
    public boolean isInitialized() {
        return initialized;
    }

    @Override
    public void terminate() {
        if (!initialized) {
            return;
        }
        initialized = false;
    }

    @Override
    public VehicleCommAdapterDescription getDescription() {
        return new STM32FXXVehicleCommAdapterDescription();
    }

    @Override
    public boolean providesAdapterFor(@Nonnull Vehicle vehicle) {
        return true;
    }

    @Nullable
    @Override
    public VehicleCommAdapter getAdapterFor(@Nonnull Vehicle vehicle) {
        requireNonNull(vehicle, "vehicle");
        if (!providesAdapterFor(vehicle)) {
            return null;
        }
        // return componentsFactory.createVehicleCommAdapterInstance(vehicle);
        if (vehicle.getProperties().getOrDefault("link", "1").equals("1")) {
            return componentsFactory.createSTM32FXX4GCommAdapterInstance(vehicle);
        } else {
            return componentsFactory.createSTM32FXXWifiCommAdapterInstance(vehicle);
        }
    }
}
