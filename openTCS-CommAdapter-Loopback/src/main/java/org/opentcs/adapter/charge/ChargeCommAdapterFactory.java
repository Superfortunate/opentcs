package org.opentcs.adapter.charge;

import org.opentcs.data.model.Vehicle;
import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.drivers.vehicle.VehicleCommAdapterFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.inject.Inject;

import static java.util.Objects.requireNonNull;

/**
 * @author jos
 * @date 2022/10/8 11:07:41
 * @description 充电车适配器相关类的工厂类
 */

public class ChargeCommAdapterFactory implements VehicleCommAdapterFactory {

    private static final Logger LOG = LoggerFactory.getLogger(ChargeCommAdapterFactory.class);

    private final ChargeAdapterComponentsFactory componentsFactory;

    private boolean initialized;

    @Inject
    public ChargeCommAdapterFactory(ChargeAdapterComponentsFactory componentsFactory) {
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
        return true;
    }

    @Nullable
    @Override
    public VehicleCommAdapter getAdapterFor(@Nonnull Vehicle vehicle) {
        requireNonNull(vehicle, "vehicle");
        if (!providesAdapterFor(vehicle)) {
            return null;
        }
        LOG.debug("ChargeCommAdapterFactory create a instance {}", vehicle.getName());
        return componentsFactory.createChargeCommAdapterInstance(vehicle);
    }
}
