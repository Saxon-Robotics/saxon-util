package org.saxonrobotics.saxonutil.lib.io.motors.elevator;

import static org.wpilib.units.Units.Radians;
import static org.wpilib.units.Units.Rotations;

import org.saxonrobotics.saxonutil.lib.io.motors.MotorIOSim;
import org.wpilib.math.controller.ElevatorFeedforward;
import org.wpilib.math.controller.ProfiledPIDController;
import org.wpilib.math.system.DCMotor;
import org.wpilib.math.trajectory.TrapezoidProfile;
import org.wpilib.math.util.Units;
import org.wpilib.simulation.ElevatorSim;
import org.wpilib.units.measure.Angle;

public class LinearSystemIOSim extends MotorIOSim implements LinearSystemIO {
  private final ElevatorSim sim;
  private ProfiledPIDController profiledPID;
  private ElevatorFeedforward feedforward;

  private final double gearing;
  private final double drumRadiusMeters;

  private double targetPositionRot = 0.0;
  private double lastSetpointVelocityRPS = 0.0;

  public LinearSystemIOSim(
      DCMotor gearbox,
      LinearMechanismConstraints constraints,
      double kP,
      double kD,
      int numFollowers) {
    super(kP, kD, numFollowers);

    this.gearing = constraints.reduction();
    this.drumRadiusMeters = constraints.drumRadiusMeters();

    this.sim =
        new ElevatorSim(
            gearbox,
            gearing,
            constraints.carriageMassKg(),
            drumRadiusMeters,
            constraints.minHeightMeters(),
            constraints.maxHeightMeters(),
            true,
            0.0);
  }

  /**
   * Set up the simulation to use profiled trapezoidal PID instead of standard PID.
   *
   * @param maxVelocity Max velocity of the elevator, in motor rotations per second.
   * @param maxAcceleration Max acceleration of the elevator, in motor rotations per second squared.
   * @return The modified {@link LinearSystemIOSim} object for method chaining.
   */
  public LinearSystemIOSim withProfiledPID(double maxVelocity, double maxAcceleration) {
    profiledPID =
        new ProfiledPIDController(
            pid.getP(),
            pid.getI(),
            pid.getD(),
            new TrapezoidProfile.Constraints(maxVelocity, maxAcceleration));
    lastSetpointVelocityRPS = 0.0;
    return this;
  }

  /**
   * Set up elevator feedforward. The elevator simulation will use the provided feedforward object
   * while calculating closed loop outputs.
   */
  public LinearSystemIOSim withFeedforward(ElevatorFeedforward feedforward) {
    this.feedforward = feedforward;
    return this;
  }

  @Override
  public void updateInputs(LinearSystemIOInputs inputs) {
    if (isClosedLoop) {
      double currentMotorRot = Units.radiansToRotations(carriageMetersToRad(sim.getPosition()));
      double pidOutput;
      double currentVelocityMPS = 0.0;
      double nextVelocityMPS = 0.0;

      if (profiledPID != null) {
        pidOutput = profiledPID.calculate(currentMotorRot, targetPositionRot);
        currentVelocityMPS = rotationsToCarriageMeters(lastSetpointVelocityRPS);
        nextVelocityMPS = rotationsToCarriageMeters(profiledPID.getSetpoint().velocity);
        lastSetpointVelocityRPS = profiledPID.getSetpoint().velocity;
      } else {
        pidOutput = pid.calculate(currentMotorRot, targetPositionRot);
      }

      double feedforwardVoltage =
          feedforward != null ? feedforward.calculate(currentVelocityMPS, nextVelocityMPS) : 0.0;
      appliedVoltage = Math.clamp(pidOutput + feedforwardVoltage, -12, 12);
    }
    updateMotorInputs(inputs);

    sim.setInputVoltage(appliedVoltage);
    sim.update(0.020);
    inputs.positionRad = carriageMetersToRad(sim.getPosition());
    inputs.velocityRadPerSec = carriageMetersToRad(sim.getVelocity());
    inputs.statorCurrentAmps = sim.getCurrentDraw();
  }

  @Override
  public void setPosition(Angle angle) {
    this.targetPositionRot = angle.in(Rotations);
    isClosedLoop = true;
  }

  @Override
  public void resetPosition(Angle angle) {
    sim.setState(radsToCarriageMeters(angle.in(Radians)), 0.0);
  }

  private double carriageMetersToRad(double meters) {
    double drumRotations = meters / drumRadiusMeters;
    return drumRotations * gearing;
  }

  private double radsToCarriageMeters(double radians) {
    double drumRadians = radians / gearing;
    return drumRadians * drumRadiusMeters;
  }

  private double rotationsToCarriageMeters(double rotations) {
    return radsToCarriageMeters(Units.rotationsToRadians(rotations));
  }
}
