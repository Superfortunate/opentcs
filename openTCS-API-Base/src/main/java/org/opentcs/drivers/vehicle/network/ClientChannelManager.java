package org.opentcs.drivers.vehicle.network;

import org.opentcs.components.Lifecycle;

import java.util.concurrent.Future;

public interface ClientChannelManager extends Lifecycle {
    void register(String vehicleName, VehicleListener listener, String ip, Integer port);
    void unregister(String vehicleName);
    Future<Object> sendTelegram(String vehicleName, Request request);
    void sendTelegramWithoutFuture(String vehicleName, Request request);
    void connect(String vehicleName);
    void disconnect(String vehicleName);
}
