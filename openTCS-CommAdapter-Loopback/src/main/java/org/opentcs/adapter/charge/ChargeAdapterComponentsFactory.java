package org.opentcs.adapter.charge;

import org.opentcs.data.model.Vehicle;

/**
 * @author jos
 * @date 2022/10/8 11:00:58
 * @description 充电车适配器工厂类
 */

public interface ChargeAdapterComponentsFactory {

    ChargeCommAdapter createChargeCommAdapterInstance(Vehicle vehicle);

}
