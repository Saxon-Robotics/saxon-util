package org.saxonrobotics.saxonutil.lib.io.motors.pivot;

import static org.wpilib.units.Units.Degrees;
import static org.wpilib.units.Units.DegreesPerSecond;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import org.littletonrobotics.junction.Logger;
import org.saxonrobotics.saxonutil.lib.io.motors.Motor;
import org.saxonrobotics.saxonutil.lib.io.motors.MotorIO;
import org.saxonrobotics.saxonutil.lib.io.sensors.encoder.EncoderIO;
import org.saxonrobotics.saxonutil.lib.subsystems.SubsystemManager;
import org.wpilib.math.geometry.Pose3d;
import org.wpilib.math.geometry.Rotation3d;
import org.wpilib.math.geometry.Transform3d;
import org.wpilib.math.geometry.Translation3d;
import org.wpilib.units.measure.Angle;
import org.wpilib.units.measure.AngularVelocity;

public class Pivot extends Motor<PivotIO, PivotIOInputsAutoLogged> {
  private final String setpointLogKey;
  private final String robotComponentLogKey;

  private Supplier<Translation3d> translationOffset;
  private Supplier<Rotation3d> rotationOffset;
  private int pitchSign;

  /**
   * Constructs a pivot mechanism.
   *
   * @param name The name of the mechanism, used for logging and alerts. Must be unique.
   * @param io The IO implementation used to communicate with the hardware.
   * @param encoderIO An optional external absolute encoder, or {@code null} if there is none.
   * @param brakeMode A supplier that returns {@code true} for brake mode and {@code false} for
   *     coast mode when {@link #stop()} is called.
   */
  public Pivot(String name, PivotIO io, EncoderIO encoderIO, BooleanSupplier brakeMode) {
    super(name, io, new PivotIOInputsAutoLogged(), encoderIO, brakeMode);
    io.configure(true, false);
    this.setpointLogKey = name + "/SetpointDeg";
    this.robotComponentLogKey = name + "/RobotComponents";
  }

  /**
   * Constructs a pivot mechanism with an external absolute encoder that brakes while the robot is
   * enabled and coasts while it is disabled.
   *
   * @param name The name of the mechanism, used for logging and alerts. Must be unique.
   * @param io The IO implementation used to communicate with the hardware.
   * @param encoderIO An optional external absolute encoder.
   */
  public Pivot(String name, PivotIO io, EncoderIO encoderIO) {
    this(name, io, encoderIO, SubsystemManager.getInstance()::isRobotEnabled);
  }

  /**
   * Constructs a pivot mechanism without an external absolute encoder that brakes while the robot
   * is enabled and coasts while it is disabled.
   *
   * @param name The name of the mechanism, used for logging and alerts. Must be unique.
   * @param io The IO implementation used to communicate with the hardware.
   */
  public Pivot(String name, PivotIO io) {
    this(name, io, null);
  }

  /**
   * Set up visualization for this mechanism.
   *
   * @param inverted Pivot inverted state. Use this to negate the pitch (Y) axis of the pivot's
   *     rotation.
   * @param offset Pivot offset. The pivot will move rotationally in the pitch (Y) axis. This can be
   *     changed by adding a yaw or roll transform. If this is set to null, visualization will be
   *     disabled.
   * @return The modified {@link Pivot} object for method chaining.
   */
  public Pivot enableVisualization(boolean inverted, Transform3d offset) {
    this.pitchSign = inverted ? -1 : 1;
    if (offset != null) {
      this.translationOffset = offset::getTranslation;
      this.rotationOffset = offset::getRotation;
    } else {
      this.translationOffset = null;
      this.rotationOffset = null;
    }
    return this;
  }

  /**
   * Set up visualization for this mechanism with dynamic offsets.
   *
   * @param inverted Pivot inverted state. Use this to negate the pitch (Y) axis of the pivot's
   *     rotation.
   * @param translation Pivot translational offset. If this is set to null, visualization will be
   *     disabled.
   * @param rotation Pivot rotational offset. The pivot will move in the pitch (Y) axis. This can be
   *     changed by adding a yaw or roll transform. If this is set to null, rotation offset will be
   *     assumed to be zero.
   * @return The modified {@link Pivot} object for method chaining.
   */
  public Pivot enableVisualization(
      boolean inverted, Supplier<Translation3d> translation, Supplier<Rotation3d> rotation) {
    if (rotation == null) {
      rotation = () -> Rotation3d.ZERO;
    }
    this.pitchSign = inverted ? -1 : 1;
    this.translationOffset = translation;
    this.rotationOffset = rotation;
    return this;
  }

  /** {@inheritDoc} */
  @Override
  public void periodic() {
    io.updateInputs(inputs);
    Logger.processInputs(name, inputs);
    super.periodic();

    if (translationOffset != null) {
      Logger.recordOutput(
          robotComponentLogKey,
          new Pose3d(
              translationOffset.get(),
              rotationOffset
                  .get()
                  .rotateBy(new Rotation3d(0, pitchSign * Math.toRadians(getPositionDeg()), 0))));
    }
  }

  /**
   * Move the pivot to an angle using a specific position request slot.
   *
   * @param slot The zero-indexed position request slot.
   * @param angle The target angle.
   * @throws IllegalArgumentException if the slot is not valid for the underlying IO
   */
  public void runPosition(int slot, Angle angle) {
    if (tempCritical) return;

    io.setPosition(slot, angle);
    mode = MotorIO.MotorIOMode.POSITION_CONTROL;
    Logger.recordOutput(setpointLogKey, angle.in(Degrees));
    Logger.recordOutput(modeLogKey, mode);
  }

  /** Move the pivot to an angle using the default position request. */
  public void runPosition(Angle angle) {
    runPosition(0, angle);
  }

  /**
   * Resets the pivot encoder to the given angle.
   *
   * @param newPosition The new position.
   */
  public void resetPosition(Angle newPosition) {
    io.resetPosition(newPosition);
  }

  /** Returns the current pivot angle. */
  public Angle getPosition() {
    return Degrees.of(inputs.positionDeg);
  }

  /** Returns the current pivot angle in degrees. */
  public double getPositionDeg() {
    return inputs.positionDeg;
  }

  /** Returns the current velocity of the pivot. */
  public AngularVelocity getVelocity() {
    return DegreesPerSecond.of(inputs.velocityDegPerSec);
  }

  /** Returns the current velocity of the pivot in degrees per second. */
  public double getVelocityDegPerSec() {
    return inputs.velocityDegPerSec;
  }
}
