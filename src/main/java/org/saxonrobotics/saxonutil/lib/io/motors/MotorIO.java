package org.saxonrobotics.saxonutil.lib.io.motors;

public interface MotorIO {
  abstract class MotorIOInputs {
    public boolean connected;
    public double appliedVoltage;
    public double statorCurrentAmps;
    public double tempCelsius;

    public boolean[] followerConnected = new boolean[0];
    public double[] followerTempCelsius = new double[0];
  }

  enum MotorIOMode {
    COAST,
    BRAKE,
    VOLTAGE_CONTROL,
    POSITION_CONTROL,
    VELOCITY_CONTROL,
  }

  record RotationalMechanismConstraints(
      double reduction,
      double moi,
      double radiusMeters,
      double minAngleRads,
      double maxAngleRads,
      double startingAngleRads) {}

  record LinearMechanismConstraints(
      double reduction,
      double carriageMassKg,
      double drumRadiusMeters,
      int numStages,
      double minHeightMeters,
      double maxHeightMeters) {
    public LinearMechanismConstraints {
      if (numStages <= 0) {
        throw new IllegalArgumentException("numStages must be positive, got " + numStages);
      }
      if (drumRadiusMeters <= 0) {
        throw new IllegalArgumentException(
            "drumRadiusMeters must be positive, got " + drumRadiusMeters);
      }
    }

    public LinearMechanismConstraints(
        double reduction,
        double carriageMassKg,
        double drumRadiusMeters,
        double minHeightMeters,
        double maxHeightMeters) {
      this(reduction, carriageMassKg, drumRadiusMeters, 1, minHeightMeters, maxHeightMeters);
    }
  }

  default void configure(boolean positionControl, boolean velocityControl) {}

  default void setVoltage(double volts) {}

  /** Send a custom output request to the motor through a user-defined callback. */
  default void setOutput(int slot, double output) {}

  /** Run a user-defined callback. These can be configured in the MotorIO constructors. */
  default void runCallback(int slot) {}

  default void coast() {}

  default void brake() {}

  default int getNumFollowers() {
    return 0;
  }
}
