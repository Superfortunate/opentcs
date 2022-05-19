package org.opentcs.adapter.example.commands;

import org.opentcs.drivers.vehicle.AdapterCommand;
import org.opentcs.drivers.vehicle.VehicleCommAdapter;

/**
 * @author jos
 * @date 2022/5/19 10:03:04
 * @description 远程控制命令
 */

public class RemoteControlCommand implements AdapterCommand {

    private final String operationStr;

    public RemoteControlCommand(String operationStr) {
        this.operationStr = operationStr;
    }

    public String getOperationStr() {
        return operationStr;
    }

    @Override
    public void execute(VehicleCommAdapter adapter) {

    }
}
