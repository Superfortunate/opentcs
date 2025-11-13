package org.opentcs.adapter.example;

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

public class ExampleVehicleCommAdapterFactory implements VehicleCommAdapterFactory {
    private static final Logger LOG = LoggerFactory.getLogger(ExampleVehicleCommAdapterFactory.class);
    private final ExampleAdapterComponentsFactory componentsFactory;
    private boolean initialized;

    @Inject
    public ExampleVehicleCommAdapterFactory(ExampleAdapterComponentsFactory componentsFactory) {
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
        return new ExampleVehicleCommAdapterDescription();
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

        // Deprecated
        // if (vehicle.getProperties().containsKey("4G")) {
        //     return componentsFactory.createVehicleCommAdapter4GInstance(vehicle);
        // } else {
        //     return componentsFactory.createVehicleCommAdapterInstance(vehicle);
        // }

        if (vehicle.getProperties().getOrDefault("link", "1").equals("1")) {
            LOG.debug("ExampleVehicleCommAdapterFactory create a 4G instance {}", vehicle.getName());
            return componentsFactory.createExample4GCommAdapterInstance(vehicle);
            // LOG.debug("ExampleVehicleCommAdapterFactory create a liudong instance {}",
            //         vehicle.getName());
            // return componentsFactory.createLiuDongCommAdapterInstance(vehicle);
        } else {
            LOG.debug("ExampleVehicleCommAdapterFactory create a wifi instance {}",
                    vehicle.getName());
            return componentsFactory.createExampleWifiCommAdapterInstance(vehicle);
        }
    }
}
