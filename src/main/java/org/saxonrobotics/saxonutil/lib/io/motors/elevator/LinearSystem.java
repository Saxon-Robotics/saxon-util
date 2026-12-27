package org.saxonrobotics.saxonutil.lib.io.motors.elevator;

import static org.wpilib.units.Units.*;

import java.util.function.BooleanSupplier;
import java.util.function.Function;
import org.littletonrobotics.junction.Logger;
import org.saxonrobotics.saxonutil.lib.io.motors.Motor;
import org.saxonrobotics.saxonutil.lib.io.motors.MotorIO;
import org.saxonrobotics.saxonutil.lib.io.sensors.encoder.EncoderIO;
import org.wpilib.math.geometry.Pose3d;
import org.wpilib.math.geometry.Rotation3d;
import org.wpilib.units.measure.Angle;
import org.wpilib.units.measure.AngularVelocity;
import org.wpilib.units.measure.Distance;

public class LinearSystem extends Motor<LinearSystemIO, LinearSystemIOInputsAutoLogged> {
  private final String positionSetpointLogKey;
  private final String velocitySetpointLogKey;
  private final String robotComponentLogKey;

  private final Function<Distance, Angle> distanceToAngle;
  private final Function<Angle, Distance> angleToDistance;
  private final Pose3d[] visualizedComponents;

  private LinearSystem(
      String name,
      LinearSystemIO io,
      EncoderIO encoderIO,
      BooleanSupplier brakeMode,
      Function<Distance, Angle> distanceToAngle,
      Function<Angle, Distance> angleToDistance,
      int numStages) {
    super(name, io, new LinearSystemIOInputsAutoLogged(), encoderIO, brakeMode);
    io.configure(true, true);
    this.positionSetpointLogKey = name + "/SetpointRad";
    this.velocitySetpointLogKey = name + "/SetpointRPS";
    this.robotComponentLogKey = name + "/RobotComponents";
    this.distanceToAngle = distanceToAngle;
    this.angleToDistance = angleToDistance;
    if (numStages > 0) {
      this.visualizedComponents = new Pose3d[numStages];
    } else {
      this.visualizedComponents = null;
    }
  }

  /** {@inheritDoc} */
  @Override
  public void periodic() {
    io.updateInputs(inputs);
    Logger.processInputs(name, inputs);
    super.periodic();

    if (visualizedComponents != null) {
      double carriagePosition = angleToDistance.apply(getPosition()).in(Meters);
      for (int i = 0; i < visualizedComponents.length - 1; i++) {
        double stageHeight = carriagePosition * (i + 1) / visualizedComponents.length;
        visualizedComponents[i] = new Pose3d(0, 0, stageHeight, Rotation3d.ZERO);
      }
      visualizedComponents[visualizedComponents.length - 1] =
          new Pose3d(0, 0, carriagePosition, Rotation3d.ZERO);
      Logger.recordOutput(robotComponentLogKey, visualizedComponents);
    }
  }

  /**
   * Move the mechanism to a rotational position.
   *
   * @param angle The target angle.
   */
  public void runPosition(Angle angle) {
    if (tempCritical) return;

    io.setPosition(angle);
    mode = MotorIO.MotorIOMode.POSITION_CONTROL;
    Logger.recordOutput(positionSetpointLogKey, angle.in(Radians));
    Logger.recordOutput(modeLogKey, mode);
  }

  /**
   * Move the mechanism to a linear position.
   *
   * @param position The target height.
   * @throws IllegalStateException if {@link LinearSystem.Builder#configureMotionConversion} was not
   *     called and custom position functions were not configured
   */
  public void runPosition(Distance position) {
    if (distanceToAngle == null) {
      throw new IllegalStateException(
          "Motion conversion or custom position functions must be configured in the builder in order to use linear position requests");
    }
    runPosition(distanceToAngle.apply(position));
  }

  /**
   * Run the mechanism at a velocity.
   *
   * @param rps The target velocity in mechanism rotations per second.
   * @throws IllegalStateException if the underlying IO does not support velocity control
   */
  public void runVelocity(double rps) {
    if (tempCritical) return;

    io.setVelocity(rps);
    mode = MotorIO.MotorIOMode.VELOCITY_CONTROL;
    Logger.recordOutput(velocitySetpointLogKey, rps);
    Logger.recordOutput(modeLogKey, mode);
  }

  /** Resets the mechanism position to the given angle. */
  public void resetPosition(Angle angle) {
    io.resetPosition(angle);
  }

  /**
   * Returns the current rotational position of the mechanism.
   *
   * @return The current angle.
   */
  public Angle getPosition() {
    return Radians.of(inputs.positionRad);
  }

  /**
   * Returns the current rotational position of the mechanism in radians.
   *
   * @return The current position in radians.
   */
  public double getPositionRad() {
    return inputs.positionRad;
  }

  /**
   * Returns the current linear position of the mechanism.
   *
   * @return The current height.
   * @throws IllegalStateException if {@link LinearSystem.Builder#configureMotionConversion} was not
   *     called and custom position functions were not configured
   */
  public Distance getHeight() {
    if (angleToDistance == null) {
      throw new IllegalStateException(
          "Motion conversion or custom position functions must be configured in the builder in order to get linear position");
    }
    return angleToDistance.apply(getPosition());
  }

  /**
   * Returns the current rotational velocity of the mechanism.
   *
   * @return The current angular velocity.
   */
  public AngularVelocity getVelocity() {
    return RadiansPerSecond.of(inputs.velocityRadPerSec);
  }

  /**
   * Returns the current rotational velocity of the mechanism in radians per second.
   *
   * @return The current velocity in radians per second.
   */
  public double getVelocityRadPerSec() {
    return inputs.velocityRadPerSec;
  }

  public static class Builder {
    private final String name;
    private final LinearSystemIO io;
    private EncoderIO encoderIO = null;
    private BooleanSupplier brakeMode = () -> true;
    private Function<Distance, Angle> distanceToAngle;
    private Function<Angle, Distance> angleToDistance;
    private int stages = 1;
    private boolean motionConversionConfigured = false;
    private boolean visualized = false;

    /**
     * Create a builder that constructs a {@link LinearSystem}.
     *
     * @param name The name of the mechanism, used for logging and alerts. Must be unique.
     * @param io The IO implementation used to communicate with the hardware.
     */
    public Builder(String name, LinearSystemIO io) {
      this.name = name;
      this.io = io;
    }

    /**
     * Optionally add an external encoder to use with this elevator.
     *
     * @param encoderIO The external encoder implementation.
     * @return The modified {@link Builder} object for method chaining.
     */
    public Builder addEncoder(EncoderIO encoderIO) {
      this.encoderIO = encoderIO;
      return this;
    }

    /**
     * Set a custom supplier to determine the neutral output of the motor.
     *
     * @param brakeMode A supplier that returns {@code true} for brake mode and {@code false} for
     *     coast mode.
     * @return The modified {@link Builder} object for method chaining.
     */
    public Builder setBrakeMode(BooleanSupplier brakeMode) {
      this.brakeMode = brakeMode;
      return this;
    }

    /**
     * Set up conversion between rotational and linear motion. This is required to handle linear
     * positions automatically.
     *
     * @param numStages The number of stages in this elevator.
     * @param drumRadiusMeters The drum radius of this elevator. This is typically the radius of the
     *     sprocket.
     * @return The modified {@link Builder} object for method chaining.
     * @throws IllegalArgumentException if numStages is not positive or drumRadiusMeters is not
     *     finite and positive
     */
    public Builder configureMotionConversion(int numStages, double drumRadiusMeters) {
      if (numStages <= 0) {
        throw new IllegalArgumentException("numStages must be greater than zero: " + numStages);
      }
      if (!Double.isFinite(drumRadiusMeters) || drumRadiusMeters <= 0) {
        throw new IllegalArgumentException(
            "drumRadiusMeters must be finite and positive: " + drumRadiusMeters);
      }
      if (motionConversionConfigured) {
        throw new IllegalStateException("Motion conversion has already been configured");
      }
      this.stages = numStages;
      // don't override if manually set
      if (distanceToAngle == null) {
        distanceToAngle =
            distance -> Radians.of(distance.in(Meters) / drumRadiusMeters / numStages);
      }
      if (angleToDistance == null) {
        angleToDistance = angle -> Meters.of(numStages * angle.in(Radians) * drumRadiusMeters);
      }
      motionConversionConfigured = true;
      return this;
    }

    /**
     * Use custom user-provided functions to convert between rotational and linear motion.
     *
     * @param distanceToAngle Function that converts a carriage height to a drum angle.
     * @param angleToDistance Function that converts a drum angle to a carriage height.
     * @return The modified {@link Builder} object for method chaining.
     */
    public Builder useCustomPositionFunctions(
        Function<Distance, Angle> distanceToAngle, Function<Angle, Distance> angleToDistance) {
      this.distanceToAngle = distanceToAngle;
      this.angleToDistance = angleToDistance;
      return this;
    }

    /**
     * Automatically set up visualization for this mechanism. Motion conversion or custom position
     * functions must be configured in order for this method to work. If the number of stages wasn't
     * set, visualization will default to single-stage.
     *
     * @return The modified {@link Builder} object for method chaining.
     * @throws IllegalStateException if {@link LinearSystem.Builder#configureMotionConversion} was
     *     not called and custom position functions were not configured
     */
    public Builder enableVisualization() {
      if (angleToDistance == null) {
        throw new IllegalStateException(
            "Motion conversion or custom position functions must be configured in the builder in order to visualize the mechanism");
      }
      visualized = true;
      return this;
    }

    /**
     * Construct a {@link LinearSystem} object using the parameters given to the builder. This is
     * the final method call in the builder chain.
     */
    public LinearSystem build() {
      int numStages = stages;
      if (!visualized) {
        // reset # of stages to 0 so visualizedComponents is empty
        numStages = 0;
      }
      return new LinearSystem(
          name, io, encoderIO, brakeMode, distanceToAngle, angleToDistance, numStages);
    }
  }
}
