package org.opentcs.adapter.stm32fxx.command;

import org.opentcs.data.model.Point;
import org.opentcs.data.model.Vehicle;
import org.opentcs.drivers.vehicle.AdapterCommand;
import org.opentcs.drivers.vehicle.VehicleCommAdapter;

/**
 * @author jos
 * @date 2022/4/11 14:41:34
 * @description 设置车辆位置
 */

public class SetVehiclePositionCommand implements AdapterCommand {

    private final Vehicle vehicle;
    private final Point point;
    private final Integer angle;

    public SetVehiclePositionCommand(Vehicle vehicle, Point point, Integer angle) {
        this.vehicle = vehicle;
        this.point = point;
        this.angle = angle;
    }

    @Override
    public void execute(VehicleCommAdapter adapter) {
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public Point getPoint() {
        return point;
    }

    public Integer getAngle() {
        return angle;
    }

    @Override
    public String toString() {
        return "SetVehiclePositionCommand{" +
                "vehicle=" + vehicle +
                ", point=" + point +
                ", angle=" + angle +
                '}';
    }
}
