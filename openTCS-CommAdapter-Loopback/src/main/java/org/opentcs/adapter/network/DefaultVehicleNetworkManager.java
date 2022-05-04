package org.opentcs.adapter.network;

import org.opentcs.components.Lifecycle;
import org.opentcs.drivers.vehicle.network.ClientChannelManager;
import org.opentcs.drivers.vehicle.network.ServerChannelManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.inject.Inject;
import java.util.concurrent.ScheduledExecutorService;

import static java.util.Objects.requireNonNull;

/**
 * @author jos
 * @date 2022/4/6 15:35:54
 * @description 默认的车辆通信网络管理类
 */

@Deprecated
public class DefaultVehicleNetworkManager implements Lifecycle {
    private static final Logger LOG = LoggerFactory.getLogger(DefaultServerChannelManager.class);
    private final VehicleNetworkConfiguration configuration;
    private final ScheduledExecutorService kernelExecutor;
    private boolean initialized = false;
    private ServerChannelManager serverChannelManager;
    private ClientChannelManager clientChannelManager;

    @Inject
    public DefaultVehicleNetworkManager(VehicleNetworkConfiguration configuration,
                                        @NetworkExecutor ScheduledExecutorService kernelExecutor) {
        this.kernelExecutor = requireNonNull(kernelExecutor, "kernelExecutor");
        this.configuration = requireNonNull(configuration, "configuration");
        if (configuration.serverEnable()) {
            this.serverChannelManager =
                    new DefaultServerChannelManager(configuration, kernelExecutor);
        }
        if (configuration.clientEnable()) {
            this.clientChannelManager =
                    new DefaultClientChannelManager(configuration, kernelExecutor);
        }
    }


    @Override
    public void initialize() {
        if (isInitialized()) {
            return;
        }
        if (configuration.serverEnable()) {
            serverChannelManager.initialize();
        }
        if (configuration.clientEnable()) {
            clientChannelManager.initialize();
        }
        initialized = true;
    }

    @Override
    public boolean isInitialized() {
        return initialized;
    }

    @Override
    public void terminate() {
        if (!isInitialized()) {
            return;
        }
        if (configuration.serverEnable()) {
            serverChannelManager.terminate();
        }
        if (configuration.clientEnable()) {
            clientChannelManager.terminate();
        }
        initialized = false;
    }
}
