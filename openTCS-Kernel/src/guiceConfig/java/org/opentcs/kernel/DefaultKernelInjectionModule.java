/**
 * Copyright (c) The openTCS Authors.
 * <p>
 * This program is free software and subject to the MIT license. (For details,
 * see the licensing information (LICENSE.txt) you should have received with
 * this copy of the software.)
 */
package org.opentcs.kernel;

import com.google.inject.TypeLiteral;
import com.google.inject.assistedinject.FactoryModuleBuilder;
import com.google.inject.multibindings.MapBinder;
import org.opentcs.access.Kernel;
import org.opentcs.access.LocalKernel;
import org.opentcs.access.SslParameterSet;
import org.opentcs.common.LoggingScheduledThreadPoolExecutor;
import org.opentcs.components.kernel.ObjectNameProvider;
import org.opentcs.components.kernel.services.*;
import org.opentcs.customizations.ApplicationEventBus;
import org.opentcs.customizations.ApplicationHome;
import org.opentcs.customizations.kernel.GlobalSyncObject;
import org.opentcs.customizations.kernel.KernelExecutor;
import org.opentcs.customizations.kernel.KernelInjectionModule;
import org.opentcs.data.cache.AreaCache;
import org.opentcs.drivers.vehicle.VehicleControllerPool;
import org.opentcs.drivers.vehicle.network.ClientChannelManager;
import org.opentcs.drivers.vehicle.network.ServerChannelManager;
import org.opentcs.kernel.extensions.controlcenter.vehicles.AttachmentManager;
import org.opentcs.kernel.extensions.controlcenter.vehicles.VehicleEntryPool;
import org.opentcs.kernel.persistence.ModelPersister;
import org.opentcs.kernel.persistence.XMLFileModelPersister;
import org.opentcs.kernel.services.*;
import org.opentcs.kernel.vehicles.DefaultVehicleControllerPool;
import org.opentcs.kernel.vehicles.LocalVehicleControllerPool;
import org.opentcs.kernel.vehicles.VehicleCommAdapterRegistry;
import org.opentcs.kernel.vehicles.VehicleControllerFactory;
import org.opentcs.kernel.workingset.*;
import org.opentcs.adapter.network.DefaultClientChannelManager;
import org.opentcs.adapter.network.DefaultServerChannelManager;
import org.opentcs.adapter.network.NetworkExecutor;
import org.opentcs.adapter.network.VehicleNetworkConfiguration;
import org.opentcs.util.event.EventBus;
import org.opentcs.util.event.EventHandler;
import org.opentcs.util.event.SimpleEventBus;
import org.opentcs.util.logging.UncaughtExceptionLogger;

import javax.inject.Singleton;
import java.io.File;
import java.util.concurrent.*;

/**
 * A Guice module for the openTCS kernel application.
 *
 * @author Stefan Walter (Fraunhofer IML)
 */
public class DefaultKernelInjectionModule
        extends KernelInjectionModule {

    @Override
    protected void configure() {
        configureEventHub();
        configureKernelExecutor();

        // Ensure that the application's home directory can be used everywhere.
        File applicationHome = new File(System.getProperty("opentcs.home", "."));
        bind(File.class)
                .annotatedWith(ApplicationHome.class)
                .toInstance(applicationHome);

        // A single global synchronization object for the kernel.
        bind(Object.class)
                .annotatedWith(GlobalSyncObject.class)
                .to(Object.class)
                .in(Singleton.class);

        // The kernel's data pool structures.
        bind(TCSObjectPool.class).in(Singleton.class);
        bind(Model.class).in(Singleton.class);
        bind(TransportOrderPool.class).in(Singleton.class);
        bind(NotificationBuffer.class).in(Singleton.class);

        bind(ObjectNameProvider.class)
                .to(PrefixedUlidObjectNameProvider.class)
                .in(Singleton.class);

        configurePersistence();

        bind(VehicleCommAdapterRegistry.class)
                .in(Singleton.class);

        configureVehicleControllers();

        bind(AttachmentManager.class)
                .in(Singleton.class);
        bind(VehicleEntryPool.class)
                .in(Singleton.class);

        bind(StandardKernel.class)
                .in(Singleton.class);
        bind(LocalKernel.class)
                .to(StandardKernel.class);

        // 添加管制区域的控制类
        bind(AreaCache.class).in(Singleton.class);


        configureKernelStatesDependencies();
        configureKernelStarterDependencies();
        configureSslParameters();
        configureKernelServicesDependencies();
        configureVehicleNetwork();

        // Ensure all of these binders are initialized.
        extensionsBinderAllModes();
        extensionsBinderModelling();
        extensionsBinderOperating();
        vehicleCommAdaptersBinder();
    }

    private void configureKernelServicesDependencies() {
        bind(StandardPlantModelService.class).in(Singleton.class);
        bind(PlantModelService.class).to(StandardPlantModelService.class);
        bind(InternalPlantModelService.class).to(StandardPlantModelService.class);

        bind(StandardTransportOrderService.class).in(Singleton.class);
        bind(TransportOrderService.class).to(StandardTransportOrderService.class);
        bind(InternalTransportOrderService.class).to(StandardTransportOrderService.class);

        bind(StandardVehicleService.class).in(Singleton.class);
        bind(VehicleService.class).to(StandardVehicleService.class);
        bind(InternalVehicleService.class).to(StandardVehicleService.class);

        bind(StandardTCSObjectService.class).in(Singleton.class);
        bind(TCSObjectService.class).to(StandardTCSObjectService.class);

        bind(StandardNotificationService.class).in(Singleton.class);
        bind(NotificationService.class).to(StandardNotificationService.class);

        bind(StandardRouterService.class).in(Singleton.class);
        bind(RouterService.class).to(StandardRouterService.class);

        bind(StandardDispatcherService.class).in(Singleton.class);
        bind(DispatcherService.class).to(StandardDispatcherService.class);

        bind(StandardSchedulerService.class).in(Singleton.class);
        bind(SchedulerService.class).to(StandardSchedulerService.class);
    }

    private void configureVehicleControllers() {
        install(new FactoryModuleBuilder().build(VehicleControllerFactory.class));

        bind(DefaultVehicleControllerPool.class)
                .in(Singleton.class);
        bind(VehicleControllerPool.class)
                .to(DefaultVehicleControllerPool.class);
        bind(LocalVehicleControllerPool.class)
                .to(DefaultVehicleControllerPool.class);
    }

    private void configurePersistence() {
        bind(ModelPersister.class).to(XMLFileModelPersister.class);
    }

    @SuppressWarnings("deprecation")
    private void configureEventHub() {
        EventBus newEventBus = new SimpleEventBus();
        bind(EventHandler.class)
                .annotatedWith(ApplicationEventBus.class)
                .toInstance(newEventBus);
        bind(org.opentcs.util.event.EventSource.class)
                .annotatedWith(ApplicationEventBus.class)
                .toInstance(newEventBus);
        bind(EventBus.class)
                .annotatedWith(ApplicationEventBus.class)
                .toInstance(newEventBus);

        // A binding for the kernel's one and only central event hub.
        BusBackedEventHub<org.opentcs.util.eventsystem.TCSEvent> busBackedHub
                = new BusBackedEventHub<>(newEventBus, org.opentcs.util.eventsystem.TCSEvent.class);
        busBackedHub.initialize();
        bind(new TypeLiteral<org.opentcs.util.eventsystem.EventListener<org.opentcs.util.eventsystem.TCSEvent>>() {
        })
                .annotatedWith(org.opentcs.customizations.kernel.CentralEventHub.class)
                .toInstance(busBackedHub);
        bind(new TypeLiteral<org.opentcs.util.eventsystem.EventSource<org.opentcs.util.eventsystem.TCSEvent>>() {
        })
                .annotatedWith(org.opentcs.customizations.kernel.CentralEventHub.class)
                .toInstance(busBackedHub);
        bind(new TypeLiteral<org.opentcs.util.eventsystem.EventHub<org.opentcs.util.eventsystem.TCSEvent>>() {
        })
                .annotatedWith(org.opentcs.customizations.kernel.CentralEventHub.class)
                .toInstance(busBackedHub);
    }

    private void configureKernelStatesDependencies() {
        // A map for KernelState instances to be provided at runtime.
        MapBinder<Kernel.State, KernelState> stateMapBinder
                = MapBinder.newMapBinder(binder(), Kernel.State.class, KernelState.class);
        stateMapBinder.addBinding(Kernel.State.SHUTDOWN).to(KernelStateShutdown.class);
        stateMapBinder.addBinding(Kernel.State.MODELLING).to(KernelStateModelling.class);
        stateMapBinder.addBinding(Kernel.State.OPERATING).to(KernelStateOperating.class);

        bind(OrderPoolConfiguration.class)
                .toInstance(getConfigBindingProvider().get(OrderPoolConfiguration.PREFIX,
                        OrderPoolConfiguration.class));

        transportOrderCleanupApprovalBinder();
        orderSequenceCleanupApprovalBinder();
    }

    private void configureKernelStarterDependencies() {
        bind(KernelApplicationConfiguration.class)
                .toInstance(getConfigBindingProvider().get(KernelApplicationConfiguration.PREFIX,
                        KernelApplicationConfiguration.class));
    }

    private void configureSslParameters() {
        SslConfiguration configuration
                = getConfigBindingProvider().get(SslConfiguration.PREFIX,
                SslConfiguration.class);
        SslParameterSet sslParamSet = new SslParameterSet(SslParameterSet.DEFAULT_KEYSTORE_TYPE,
                new File(configuration.keystoreFile()),
                configuration.keystorePassword(),
                new File(configuration.truststoreFile()),
                configuration.truststorePassword());
        bind(SslParameterSet.class).toInstance(sslParamSet);
    }

    private void configureKernelExecutor() {
        ScheduledThreadPoolExecutor executor
                = new LoggingScheduledThreadPoolExecutor(
                8,
                (runnable) -> {
                    Thread thread = new Thread(runnable, "kernelExecutor");
                    thread.setUncaughtExceptionHandler(new UncaughtExceptionLogger(false));
                    return thread;
                }
        );
        bind(ScheduledThreadPoolExecutor.class)
                .annotatedWith(KernelExecutor.class)
                .toInstance(executor);
        bind(ScheduledExecutorService.class)
                .annotatedWith(KernelExecutor.class)
                .toInstance(executor);
        bind(ExecutorService.class)
                .annotatedWith(KernelExecutor.class)
                .toInstance(executor);
        bind(Executor.class)
                .annotatedWith(KernelExecutor.class)
                .toInstance(executor);
    }

    private void configureVehicleNetwork() {

        VehicleNetworkConfiguration configuration =
                getConfigBindingProvider().get(VehicleNetworkConfiguration.PREFIX,
                        VehicleNetworkConfiguration.class);

        ScheduledExecutorService scheduledExecutorService = Executors.newScheduledThreadPool(16);

        bind(ScheduledExecutorService.class)
                .annotatedWith(NetworkExecutor.class)
                .toInstance(scheduledExecutorService);

        bind(VehicleNetworkConfiguration.class).toInstance(configuration);

        bind(DefaultServerChannelManager.class).in(Singleton.class);
        bind(ServerChannelManager.class).to(DefaultServerChannelManager.class);

        bind(DefaultClientChannelManager.class).in(Singleton.class);
        bind(ClientChannelManager.class).to(DefaultClientChannelManager.class);
    }
}
