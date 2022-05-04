package org.opentcs.adapter.network;


import org.opentcs.configuration.ConfigurationEntry;
import org.opentcs.configuration.ConfigurationPrefix;

@ConfigurationPrefix(VehicleNetworkConfiguration.PREFIX)
public interface VehicleNetworkConfiguration {

    /**
     * This configuration's prefix.
     */
    String PREFIX = "vehiclenetwork";

    @ConfigurationEntry(
            type = "Boolean",
            description = "Whether to enable to register/enable the server channel manager",
            orderKey = "0_server_enable")
    boolean serverEnable();

    @ConfigurationEntry(
            type = "Integer",
            description = "the server channel manager bind port",
            orderKey = "1_server_port")
    Integer serverPort();

    @ConfigurationEntry(
            type = "Boolean",
            description = "Whether to enable to register/enable the client channel manager",
            orderKey = "2_client_enable")
    boolean clientEnable();

    @ConfigurationEntry(
            type = "Integer",
            description = "the client channel manager bind port",
            orderKey = "3_client_port")
    Integer clientPort();
}
