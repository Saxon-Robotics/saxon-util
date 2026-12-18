package org.saxonrobotics.saxonutil.lib.io.motors.roller;

import static org.wpilib.units.Units.RotationsPerSecond;

import java.util.function.BooleanSupplier;
import org.littletonrobotics.junction.Logger;
import org.saxonrobotics.saxonutil.lib.io.motors.Motor;
import org.saxonrobotics.saxonutil.lib.io.motors.MotorIO;
import org.wpilib.units.measure.AngularVelocity;

public class Roller extends Motor<RollerIO, RollerIOInputsAutoLogged> {
  private final String setpointLogKey;

  public Roller(String name, RollerIO io, BooleanSupplier brakeMode) {
    super(name, io, new RollerIOInputsAutoLogged(), null, brakeMode);
    io.configure(false, true);
    this.setpointLogKey = name + "/SetpointRPS";
  }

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

  public void runVelocity(double rps) {
    if (tempCritical) return;

    io.setVelocity(rps);
    mode = MotorIO.MotorIOMode.VELOCITY_CONTROL;
    Logger.recordOutput(setpointLogKey, rps);
    Logger.recordOutput(modeLogKey, mode);
  }

  public AngularVelocity getVelocity() {
    return RotationsPerSecond.of(inputs.velocityRPS);
  }

  public double getVelocityRPS() {
    return inputs.velocityRPS;
  }
}
