package org.opentcs.adapter.example.commands;

import org.opentcs.data.model.Point;
import org.opentcs.data.model.Vehicle;
import org.opentcs.drivers.vehicle.AdapterCommand;
import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SetVehiclePositionCommand implements AdapterCommand {
    private static final Logger LOG = LoggerFactory.getLogger(SetVehiclePositionCommand.class);
    private final Vehicle vehicle;
    private final Point point;

    public SetVehiclePositionCommand(Vehicle vehicle, Point point) {
        this.vehicle = vehicle;
        this.point = point;
    }

    @Override
    public void execute(VehicleCommAdapter adapter) {
        adapter.getProcessModel().setVehiclePosition(point.getName());
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public Point getPoint() {
        return point;
    }

    @Override
    public String toString() {
        return "CustomSetVehiclePositionCommand{" +
                "vehicle=" + vehicle.getName() +
                ", point=" + point.getName() +
                '}';
    }
}