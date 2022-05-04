package org.opentcs.adapter.example.commands;

import org.opentcs.drivers.vehicle.AdapterCommand;
import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class WithdrawOrderCommand implements AdapterCommand {
    private static final Logger LOG = LoggerFactory.getLogger(WithdrawOrderCommand.class);

    public WithdrawOrderCommand() {
    }

    @Override
    public void execute(VehicleCommAdapter adapter) {
    }

}
