/**
 * Copyright (c) The openTCS Authors.
 * <p>
 * This program is free software and subject to the MIT license. (For details,
 * see the licensing information (LICENSE.txt) you should have received with
 * this copy of the software.)
 */
package org.opentcs.adapter;

import com.google.inject.Singleton;
import com.google.inject.assistedinject.FactoryModuleBuilder;
import org.opentcs.adapter.charge.ChargeAdapterComponentsFactory;
import org.opentcs.adapter.charge.ChargeCommAdapterFactory;
import org.opentcs.adapter.common.ResourceCache;
import org.opentcs.adapter.virtualvehicle.LoopbackAdapterComponentsFactory;
import org.opentcs.adapter.virtualvehicle.LoopbackCommunicationAdapterFactory;
import org.opentcs.adapter.virtualvehicle.VirtualVehicleConfiguration;
import org.opentcs.customizations.kernel.KernelInjectionModule;
import org.opentcs.adapter.example.ExampleAdapterComponentsFactory;
import org.opentcs.adapter.example.ExampleVehicleCommAdapterFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Configures/binds the loopback communication adapters of the openTCS kernel.
 *
 * @author Stefan Walter (Fraunhofer IML)
 */
public class AllCommAdapterInjectModule
        extends KernelInjectionModule {

    /**
     * This class's logger.
     */
    private static final Logger LOG = LoggerFactory.getLogger(AllCommAdapterInjectModule.class);

    @Override
    protected void configure() {
        VirtualVehicleConfiguration configuration
                = getConfigBindingProvider().get(VirtualVehicleConfiguration.PREFIX,
                VirtualVehicleConfiguration.class);

        // if (configuration.enable()) {
        //     LOG.info("virtual vehicle driver adapter enable by configuration.");
        //     bind(VirtualVehicleConfiguration.class)
        //             .toInstance(configuration);
        //
        //     install(new FactoryModuleBuilder().build(LoopbackAdapterComponentsFactory.class));
        //     vehicleCommAdaptersBinder().addBinding().to(LoopbackCommunicationAdapterFactory.class);
        // }

        // LOG.info("real vehicle driver adapter enable by configuration.");
        // install(new FactoryModuleBuilder().build(STM32FXXAdapterComponentsFactory.class));
        // vehicleCommAdaptersBinder().addBinding().to(STM32FXXVehicleCommAdapterFactory.class);

        // bind(ResourceCache.class).in(Singleton.class);
        //
        install(new FactoryModuleBuilder().build(ExampleAdapterComponentsFactory.class));
        vehicleCommAdaptersBinder().addBinding().to(ExampleVehicleCommAdapterFactory.class);

        // install(new FactoryModuleBuilder().build(ChargeAdapterComponentsFactory.class));
        // vehicleCommAdaptersBinder().addBinding().to(ChargeCommAdapterFactory.class);
    }

}
