package org.saxonrobotics.saxonutil.lib.io.sensors.distance;

import java.util.function.BooleanSupplier;
import org.littletonrobotics.junction.AutoLog;

@FunctionalInterface
public interface DistanceSensorIO {
  @AutoLog
  class DistanceSensorIOInputs {
    public boolean connected;
    public boolean measurementValid;
    public double distanceMillimeters;
  }

  /**
   * Updates the sensor inputs from the hardware or simulation.
   *
   * @param inputs The inputs to populate.
   */
  void updateInputs(DistanceSensorIOInputs inputs);

  /**
   * Creates a simulated beam break from a boolean supplier and a distance threshold.
   *
   * @param beambreak A supplier that returns {@code true} when the beam is broken.
   * @param threshold The threshold distance in millimeters.
   * @return A simulated distance sensor IO implementation.
   */
  static DistanceSensorIO beambreakSim(BooleanSupplier beambreak, double threshold) {
    return inputs -> {
      inputs.connected = true;
      inputs.measurementValid = true;
      inputs.distanceMillimeters = beambreak.getAsBoolean() ? threshold - 1 : threshold + 1;
    };
  }
}
