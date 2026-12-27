package org.saxonrobotics.saxonutil.lib.io.motors.roller;

import static org.wpilib.units.Units.RotationsPerSecond;

import java.util.function.BooleanSupplier;
import org.littletonrobotics.junction.Logger;
import org.saxonrobotics.saxonutil.lib.io.motors.Motor;
import org.saxonrobotics.saxonutil.lib.io.motors.MotorIO;
import org.wpilib.units.measure.AngularVelocity;

public class Roller extends Motor<RollerIO, RollerIOInputsAutoLogged> {
  private final String setpointLogKey;

  /**
   * Constructs a roller mechanism.
   *
   * @param name The name of the mechanism, used for logging and alerts. Must be unique.
   * @param io The IO implementation used to communicate with the hardware.
   * @param brakeMode A supplier that returns {@code true} for brake mode and {@code false} for
   *     coast mode when {@link #stop()} is called.
   */
  public Roller(String name, RollerIO io, BooleanSupplier brakeMode) {
    super(name, io, new RollerIOInputsAutoLogged(), null, brakeMode);
    io.configure(false, true);
    this.setpointLogKey = name + "/SetpointRPS";
  }

  /**
   * Constructs a roller mechanism that coasts when stopped.
   *
   * @param name The name of the mechanism, used for logging and alerts. Must be unique.
   * @param io The IO implementation used to communicate with the hardware.
   */
  public Roller(String name, RollerIO io) {
    this(name, io, () -> false);
  }

  /** {@inheritDoc} */
  @Override
  public void periodic() {
    io.updateInputs(inputs);
    Logger.processInputs(name, inputs);
    super.periodic();
  }

  /**
   * Runs the roller at a velocity.
   *
   * @param rps The target velocity in mechanism rotations per second.
   */
  public void runVelocity(double rps) {
    if (tempCritical) return;

    io.setVelocity(rps);
    mode = MotorIO.MotorIOMode.VELOCITY_CONTROL;
    Logger.recordOutput(setpointLogKey, rps);
    Logger.recordOutput(modeLogKey, mode);
  }

  /** Returns the current velocity of the roller. */
  public AngularVelocity getVelocity() {
    return RotationsPerSecond.of(inputs.velocityRPS);
  }

  /** Returns the current velocity of the roller in rotations per second. */
  public double getVelocityRPS() {
    return inputs.velocityRPS;
  }
}
