/**
 * Copyright (c) The openTCS Authors.
 *
 * This program is free software and subject to the MIT license. (For details,
 * see the licensing information (LICENSE.txt) you should have received with
 * this copy of the software.)
 */
package org.opentcs.adapter.virtualvehicle;

import org.opentcs.drivers.vehicle.VehicleCommAdapterDescription;

/**
 * The loopback adapter's {@link VehicleCommAdapterDescription}.
 *
 * @author Martin Grzenia (Fraunhofer IML)
 */
public class LoopbackCommunicationAdapterDescription
    extends VehicleCommAdapterDescription {

  @Override
  public String getDescription() {
    // return ResourceBundle.getBundle(BUNDLE_PATH)
    //     .getString("loopbackCommunicationAdapterDescription.description");
    return "virtual";
  }

  @Override
  public boolean isSimVehicleCommAdapter() {
    return true;
  }

}
