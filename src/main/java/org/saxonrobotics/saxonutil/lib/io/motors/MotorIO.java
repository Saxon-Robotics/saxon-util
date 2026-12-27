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

  /** The active control mode of a mechanism. */
  enum MotorIOMode {
    /** Stopped with no neutral hold. */
    COAST,
    /** Stopped with the motor braking. */
    BRAKE,
    /** Running at a voltage. */
    VOLTAGE_CONTROL,
    /** Running to a position setpoint. */
    POSITION_CONTROL,
    /** Running at a velocity setpoint. */
    VELOCITY_CONTROL,
    /** Running a user-configured custom control request. */
    CUSTOM
  }

  /**
   * Physical constraints of a rotational mechanism used for simulation.
   *
   * @param reduction The gear reduction between the motor and the mechanism.
   * @param moi The moment of inertia of the mechanism, in kg * m^2.
   * @param radiusMeters The length of the mechanism, in meters.
   * @param minAngleRads The minimum allowed angle, in radians.
   * @param maxAngleRads The maximum allowed angle, in radians.
   * @param startingAngleRads The starting angle, in radians.
   */
  record RotationalMechanismConstraints(
      double reduction,
      double moi,
      double radiusMeters,
      double minAngleRads,
      double maxAngleRads,
      double startingAngleRads) {}

  /**
   * Physical constraints of a linear mechanism used for simulation.
   *
   * @param reduction The gear reduction between the motor and the drum.
   * @param carriageMassKg The mass of the carriage, in kilograms.
   * @param drumRadiusMeters The radius of the drum, in meters.
   * @param numStages The number of elevator stages.
   * @param minHeightMeters The minimum allowed height, in meters.
   * @param maxHeightMeters The maximum allowed height, in meters.
   */
  record LinearMechanismConstraints(
      double reduction,
      double carriageMassKg,
      double drumRadiusMeters,
      int numStages,
      double minHeightMeters,
      double maxHeightMeters) {
    public LinearMechanismConstraints {
      if (numStages <= 0) {
        throw new IllegalArgumentException("numStages must be greater than zero: " + numStages);
      }
      if (!Double.isFinite(drumRadiusMeters) || drumRadiusMeters <= 0) {
        throw new IllegalArgumentException(
            "drumRadiusMeters must be finite and positive: " + drumRadiusMeters);
      }
    }

    /**
     * Creates constraints for a single-stage linear mechanism.
     *
     * @param reduction The gear reduction between the motor and the drum.
     * @param carriageMassKg The mass of the carriage, in kilograms.
     * @param drumRadiusMeters The radius of the drum, in meters.
     * @param minHeightMeters The minimum allowed height, in meters.
     * @param maxHeightMeters The maximum allowed height, in meters.
     */
    public LinearMechanismConstraints(
        double reduction,
        double carriageMassKg,
        double drumRadiusMeters,
        double minHeightMeters,
        double maxHeightMeters) {
      this(reduction, carriageMassKg, drumRadiusMeters, 1, minHeightMeters, maxHeightMeters);
    }
  }

  /**
   * Configures the motor for the control modes used by its mechanism.
   *
   * @param positionControl Whether position control will be used.
   * @param velocityControl Whether velocity control will be used.
   */
  default void configure(boolean positionControl, boolean velocityControl) {}

  /**
   * Runs the motor at a voltage.
   *
   * @param volts The voltage to apply, typically between -12 and 12 volts.
   */
  default void setVoltage(double volts) {}

  /**
   * Set the output of the motor using a configured custom request. Use {@link Motor#runCustom}
   * rather than directly calling the motor IO.
   *
   * @param slot The zero-indexed slot of the request based on the order of configuration. This is
   *     shared between custom requests and callbacks.
   * @param output Output of the motor. This will not take gear ratios into account.
   */
  default void setOutput(int slot, double output) {}

  /**
   * Run a configured custom callback.
   *
   * @param slot The zero-indexed slot of the request based on the order of configuration. This is
   *     shared between custom requests and callbacks.
   * @deprecated Use {@link Motor#runCallback} instead.
   */
  @Deprecated(forRemoval = true)
  default void runCallback(int slot) {
    setOutput(slot, 0);
  }

  /** Stops the motor in coast mode. */
  default void coast() {}

  /** Stops the motor in brake mode. */
  default void brake() {}

  /**
   * Returns the number of followers attached to this motor. In replay, this must match the real
   * number of followers.
   */
  default int getNumFollowers() {
    return 0;
  }
}
