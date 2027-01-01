package org.saxonrobotics.saxonutil.lib.io.motors.roller;

import org.saxonrobotics.saxonutil.lib.io.motors.MotorIOSim;
import org.wpilib.math.system.DCMotor;
import org.wpilib.math.system.Models;
import org.wpilib.math.util.UnitConversions;
import org.wpilib.simulation.FlywheelSim;

/** Simulated roller IO backed by {@link FlywheelSim}. */
public class RollerIOSim extends MotorIOSim implements RollerIO {
  private final FlywheelSim sim;

  /**
   * Constructs a simulated roller.
   *
   * @param motorModel The motor model, including the number of motors driving the roller.
   * @param constraints The physical constraints of the mechanism. Only the reduction and moment of
   *     inertia are used.
   * @param kP The proportional gain of the simulation controller, in volts per rotation per second.
   * @param kD The derivative gain of the simulation controller.
   * @param numFollowers The number of follower motors to simulate.
   */
  public RollerIOSim(
      DCMotor motorModel,
      RotationalMechanismConstraints constraints,
      double kP,
      double kD,
      int numFollowers) {
    super(kP, kD, numFollowers);
    sim =
        new FlywheelSim(
            Models.angularVelocityFromPhysicalConstants(
                motorModel, constraints.moi(), constraints.reduction()),
            motorModel);
  }

  @Override
  public void updateInputs(RollerIOInputs inputs) {
    if (isClosedLoop) {
      appliedVoltage =
          Math.clamp(
              pid.calculate(UnitConversions.radiansToRotations(sim.getAngularVelocity())),
              -12.0,
              12.0);
    }
    updateMotorInputs(inputs);
    sim.setInputVoltage(appliedVoltage);
    sim.update(0.02);
    inputs.velocityRPS = UnitConversions.radiansToRotations(sim.getAngularVelocity());
    inputs.statorCurrentAmps = sim.getMotorCurrent();
  }

  @Override
  public void setVelocity(double rps) {
    if (!isClosedLoop) {
      pid.reset();
    }
    pid.setSetpoint(rps);
    isClosedLoop = true;
  }
}
