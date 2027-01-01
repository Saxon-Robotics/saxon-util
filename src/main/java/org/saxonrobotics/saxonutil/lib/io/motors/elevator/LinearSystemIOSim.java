package org.saxonrobotics.saxonutil.lib.io.motors.elevator;

import static org.wpilib.units.Units.Radians;
import static org.wpilib.units.Units.Rotations;

import org.saxonrobotics.saxonutil.lib.io.motors.MotorIOSim;
import org.wpilib.math.controller.ElevatorFeedforward;
import org.wpilib.math.controller.PIDController;
import org.wpilib.math.controller.ProfiledPIDController;
import org.wpilib.math.system.DCMotor;
import org.wpilib.math.trajectory.TrapezoidProfile;
import org.wpilib.math.util.UnitConversions;
import org.wpilib.simulation.ElevatorSim;
import org.wpilib.units.measure.Angle;

/** Simulated elevator IO backed by {@link ElevatorSim}. */
public class LinearSystemIOSim extends MotorIOSim implements LinearSystemIO {
  private final ElevatorSim sim;
  private ProfiledPIDController profiledPID;
  private ElevatorFeedforward feedforward;
  private final PIDController velocityController;

  private final double effectiveDrumRadiusMeters;

  private double targetPositionRot = 0.0;
  private double targetVelocityRPS = 0.0;
  private boolean velocityControl = false;
  private double lastSetpointVelocityRPS = 0.0;

  /**
   * Constructs a simulated elevator.
   *
   * @param gearbox The motor model, including the number of motors driving the mechanism.
   * @param constraints The physical constraints of the mechanism.
   * @param kP The proportional gain of the simulation controller, in volts per rotation.
   * @param kD The derivative gain of the simulation controller.
   * @param numFollowers The number of follower motors to simulate.
   * @param velocityController An optional PID controller for velocity control, or {@code null} to
   *     disable velocity control.
   */
  public LinearSystemIOSim(
      DCMotor gearbox,
      LinearMechanismConstraints constraints,
      double kP,
      double kD,
      int numFollowers,
      PIDController velocityController) {
    super(kP, kD, numFollowers);
    this.effectiveDrumRadiusMeters = constraints.drumRadiusMeters() * constraints.numStages();
    this.sim =
        new ElevatorSim(
            gearbox,
            constraints.reduction(),
            constraints.carriageMassKg(),
            effectiveDrumRadiusMeters,
            constraints.minHeightMeters(),
            constraints.maxHeightMeters(),
            true,
            0.0);
    this.velocityController = velocityController;
  }

  /**
   * Constructs a simulated elevator without velocity control.
   *
   * @param gearbox The motor model, including the number of motors driving the mechanism.
   * @param constraints The physical constraints of the mechanism.
   * @param kP The proportional gain of the simulation controller, in volts per rotation.
   * @param kD The derivative gain of the simulation controller.
   * @param numFollowers The number of follower motors to simulate.
   */
  public LinearSystemIOSim(
      DCMotor gearbox,
      LinearMechanismConstraints constraints,
      double kP,
      double kD,
      int numFollowers) {
    this(gearbox, constraints, kP, kD, numFollowers, null);
  }

  /**
   * Set up the simulation to use profiled trapezoidal PID instead of standard PID.
   *
   * @param maxVelocity Max velocity of the drum, in mechanism rotations per second.
   * @param maxAcceleration Max acceleration of the drum, in mechanism rotations per second squared.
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
      if (velocityControl) {
        double currentVelocityRot =
            UnitConversions.radiansToRotations(carriageMetersToRad(sim.getVelocity()));
        double pidOutput = velocityController.calculate(currentVelocityRot, targetVelocityRPS);
        double feedforwardVoltage =
            feedforward != null
                ? feedforward.calculate(rotationsToCarriageMeters(targetVelocityRPS))
                : 0.0;
        appliedVoltage = Math.clamp(pidOutput + feedforwardVoltage, -12, 12);
      } else {
        double currentPositionRot =
            UnitConversions.radiansToRotations(carriageMetersToRad(sim.getPosition()));
        double pidOutput;
        double currentVelocityMPS = 0.0;
        double nextVelocityMPS = 0.0;

        if (profiledPID != null) {
          pidOutput = profiledPID.calculate(currentPositionRot, targetPositionRot);
          currentVelocityMPS = rotationsToCarriageMeters(lastSetpointVelocityRPS);
          nextVelocityMPS = rotationsToCarriageMeters(profiledPID.getSetpoint().velocity);
          lastSetpointVelocityRPS = profiledPID.getSetpoint().velocity;
        } else {
          pidOutput = pid.calculate(currentPositionRot, targetPositionRot);
        }

        double feedforwardVoltage =
            feedforward != null ? feedforward.calculate(currentVelocityMPS, nextVelocityMPS) : 0.0;
        appliedVoltage = Math.clamp(pidOutput + feedforwardVoltage, -12, 12);
      }
    }
    updateMotorInputs(inputs);

    sim.setInputVoltage(appliedVoltage);
    sim.update(0.020);
    inputs.positionRad = carriageMetersToRad(sim.getPosition());
    inputs.velocityRadPerSec = carriageMetersToRad(sim.getVelocity());
    inputs.statorCurrentAmps = sim.getMotorCurrent();
  }

  @Override
  public void setPosition(Angle angle) {
    if (!isClosedLoop || velocityControl) {
      double currentPositionRot =
          UnitConversions.radiansToRotations(carriageMetersToRad(sim.getPosition()));
      double currentVelocityRot =
          UnitConversions.radiansToRotations(carriageMetersToRad(sim.getVelocity()));
      pid.reset();
      if (profiledPID != null) {
        profiledPID.reset(currentPositionRot, currentVelocityRot);
      }
      lastSetpointVelocityRPS = currentVelocityRot;
    }
    this.targetPositionRot = angle.in(Rotations);
    this.velocityControl = false;
    isClosedLoop = true;
  }

  /**
   * Run the mechanism at a velocity.
   *
   * @param rps The target velocity in mechanism rotations per second.
   * @throws IllegalStateException if this simulation was created without a velocity PID controller
   */
  @Override
  public void setVelocity(double rps) {
    if (velocityController == null) {
      throw new IllegalStateException(
          "LinearSystemIOSim must be instantiated with a velocity PID controller to use velocity control");
    }
    if (!isClosedLoop || !velocityControl) {
      velocityController.reset();
    }
    this.targetVelocityRPS = rps;
    this.velocityControl = true;
    isClosedLoop = true;
  }

  @Override
  public void resetPosition(Angle angle) {
    sim.setState(radsToCarriageMeters(angle.in(Radians)), 0.0);
    pid.reset();
    if (profiledPID != null) {
      profiledPID.reset(angle.in(Rotations), 0.0);
    }
    if (velocityController != null) {
      velocityController.reset();
    }
    lastSetpointVelocityRPS = 0.0;
  }

  /** Convert carriage height in meters to mechanism (drum) radians. */
  private double carriageMetersToRad(double meters) {
    return meters / effectiveDrumRadiusMeters;
  }

  /** Convert mechanism (drum) radians to carriage height in meters. */
  private double radsToCarriageMeters(double radians) {
    return radians * effectiveDrumRadiusMeters;
  }

  private double rotationsToCarriageMeters(double rotations) {
    return radsToCarriageMeters(UnitConversions.rotationsToRadians(rotations));
  }
}
