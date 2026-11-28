package org.saxonrobotics.saxonutil.lib.io.motors.roller;

import static org.wpilib.units.Units.RotationsPerSecond;

import java.util.function.BooleanSupplier;
import org.littletonrobotics.junction.Logger;
import org.saxonrobotics.saxonutil.lib.io.motors.Motor;
import org.saxonrobotics.saxonutil.lib.io.motors.MotorIO;
import org.wpilib.units.measure.AngularVelocity;

public class Roller extends Motor<RollerIO, RollerIOInputsAutoLogged> {
  public Roller(String name, RollerIO io, BooleanSupplier brakeMode) {
    super(name, io, new RollerIOInputsAutoLogged(), ignored -> {}, brakeMode);
    io.configure(false, true);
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
    Logger.recordOutput(name + "/SetpointRPS", rps);
    Logger.recordOutput(name + "/MotorMode", mode);
  }

  public AngularVelocity getVelocity() {
    return RotationsPerSecond.of(inputs.velocityRPS);
  }

  public double getVelocityRPS() {
    return inputs.velocityRPS;
  }
}
