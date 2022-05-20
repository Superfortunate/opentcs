package org.opentcs.drivers.vehicle.network;

import org.opentcs.components.Lifecycle;

import java.util.concurrent.Future;

public interface ServerChannelManager extends Lifecycle {
    void register(String authKey, String vehicleName, VehicleListener listener);
    void unregister(String authKey);
    Future<Object> sendTelegram(String authKey, Request request);
    void sendDelayTelegramWithoutFuture(String authKey, Request request);
    void sendDelayTelegramWithoutFuture(String authKey, Request request, Long delayTime);
    void sendTelegramWithoutFuture(String authKey, Request request);
}
