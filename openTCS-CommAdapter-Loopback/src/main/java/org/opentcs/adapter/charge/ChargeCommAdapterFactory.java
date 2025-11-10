package org.opentcs.adapter.charge;

import org.opentcs.data.model.Vehicle;
import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.drivers.vehicle.VehicleCommAdapterFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.inject.Inject;

/**
 * @author jos
 * @date 2022/10/8 11:07:41
 * @description 充电车相关类的工厂类
 */

public class ChargeVehicleCommAdapterFactory implements VehicleCommAdapterFactory {

    private static final Logger LOG =
            LoggerFactory.getLogger(ChargeVehicleCommAdapterFactory.class);

    private final ChargeAdapterComponentsFactory componentsFactory;

    private boolean initialized;

    @Inject
    public ChargeVehicleCommAdapterFactory(ChargeAdapterComponentsFactory componentsFactory) {
        this.componentsFactory = componentsFactory;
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
    public boolean providesAdapterFor(@Nonnull Vehicle vehicle) {
        return false;
    }

    @Nullable
    @Override
    public VehicleCommAdapter getAdapterFor(@Nonnull Vehicle vehicle) {
        return null;
    }
}
