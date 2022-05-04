package org.opentcs.drivers.vehicle.network;

import java.util.List;

public interface VehicleListener {
    void onConnect();
    void onDisconnect();
    void receivedResponse(Response response);
    List<?> getHandlerList(Object param);
}
