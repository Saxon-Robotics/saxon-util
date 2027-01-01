package org.saxonrobotics.saxonutil.lib.io.motors;

import static org.saxonrobotics.saxonutil.dependencies.SparkUtil.*;
import static org.wpilib.units.Units.*;

import com.revrobotics.*;
import com.revrobotics.spark.FeedbackSensor;
import com.revrobotics.spark.SparkClosedLoopController;
import com.revrobotics.spark.SparkLowLevel;
import com.revrobotics.spark.SparkMax;
import com.revrobotics.spark.config.SparkBaseConfig;
import com.revrobotics.spark.config.SparkMaxConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.saxonrobotics.saxonutil.lib.io.motors.elevator.LinearSystemIO;
import org.saxonrobotics.saxonutil.lib.io.motors.pivot.PivotIO;
import org.saxonrobotics.saxonutil.lib.io.motors.roller.RollerIO;
import org.saxonrobotics.saxonutil.lib.io.sensors.encoder.EncoderIO;
import org.wpilib.hardware.bus.CANPort;
import org.wpilib.math.util.UnitConversions;
import org.wpilib.units.measure.Angle;

/** Motor IO implementation backed by a REV SPARK MAX motor controller. */
public class MotorIOSparkMax implements RollerIO, PivotIO, LinearSystemIO {
  /** A custom control request that receives the raw leader SPARK MAX and an output value. */
  @FunctionalInterface
  public interface ControlRequest {
    /**
     * Applies the control request to the motor.
     *
     * @param motor The leader SPARK MAX.
     * @param output The output value passed to the request.
     */
    void apply(SparkMax motor, double output);
  }

  private static final SparkBaseConfig coastConfig =
      new SparkMaxConfig().idleMode(SparkBaseConfig.IdleMode.kCoast);
  private static final SparkBaseConfig brakeConfig =
      new SparkMaxConfig().idleMode(SparkBaseConfig.IdleMode.kBrake);

  private final SparkMax leader;
  private final SparkMax[] followers;
  private final RelativeEncoder leaderEncoder;

  private final SparkClosedLoopController controller;
  private SparkLowLevel.ControlType positionControlType = SparkLowLevel.ControlType.kPosition;
  private List<ControlRequest> customRequests;

  private final double rotorToMechanismRatio;
  private double feedbackToMechanismRatio;
  private boolean brakeMode;

  /**
   * Constructs a new MotorIOSparkMax.
   *
   * @param canbus The port of the CAN bus that the SPARK MAX is connected to.
   * @param id The CAN ID of the SPARK MAX.
   * @param config The desired configuration to be applied to the SPARK MAX.
   * @param gearRatio The ratio of motor rotations to mechanism rotations. For example, if the motor
   *     sits behind a 3:1 reduction, this value should be set to 3.0. If the mechanism is directly
   *     driven, this value should be 1.0.
   * @param followerIds The CAN IDs of the follower motor controllers as an array of integers. This
   *     value should not be null; if you do not have any followers, use {@link
   *     MotorIOSparkMax(CANPort, int, SparkBaseConfig, double)} instead.
   * @param followersOpposed Whether each follower motor should run opposed to the leader, as an
   *     array of booleans. Each index in this array should match the index of the desired follower
   *     for which its value should apply to. This value should not be null; if you do not have any
   *     followers, use {@link MotorIOSparkMax(CANPort, int, SparkBaseConfig, double)} instead.
   * @throws IllegalArgumentException if gearRatio is not finite and positive, if either follower
   *     array is null, or if the follower arrays have different lengths
   */
  @SuppressWarnings("resource")
  public MotorIOSparkMax(
      CANPort canbus,
      int id,
      SparkBaseConfig config,
      double gearRatio,
      int[] followerIds,
      boolean[] followersOpposed) {
    if (!Double.isFinite(gearRatio) || gearRatio <= 0) {
      throw new IllegalArgumentException("gearRatio must be finite and positive: " + gearRatio);
    }
    if (followerIds == null || followersOpposed == null) {
      throw new IllegalArgumentException("followerIds and followersOpposed must not be null");
    }
    if (followerIds.length != followersOpposed.length) {
      throw new IllegalArgumentException(
          "Every follower motor must have an alignment value: "
              + followersOpposed.length
              + " follower alignments were provided for "
              + followerIds.length
              + " motors");
    }

    leader = new SparkMax(canbus, id, SparkLowLevel.MotorType.kBrushless);
    followers = new SparkMax[followerIds.length];
    for (int i = 0; i < followers.length; i++) {
      followers[i] = new SparkMax(canbus, followerIds[i], SparkLowLevel.MotorType.kBrushless);
    }

    tryUntilOk(
        5,
        () ->
            leader.configure(
                config, ResetMode.kResetSafeParameters, PersistMode.kPersistParameters));

    this.rotorToMechanismRatio = gearRatio;
    FeedbackSensor sensor = leader.configAccessor.closedLoop.getFeedbackSensor();
    boolean feedbackInMotorUnits =
        sensor == FeedbackSensor.kPrimaryEncoder || sensor == FeedbackSensor.kNoSensor;
    this.feedbackToMechanismRatio = feedbackInMotorUnits ? gearRatio : 1.0;

    for (int i = 0; i < followers.length; i++) {
      SparkBaseConfig followerConfig = new SparkMaxConfig();
      followerConfig.apply(config);
      followerConfig.follow(leader.getDeviceId(), followersOpposed[i]);
      SparkMax follower = followers[i];
      tryUntilOk(
          5,
          () ->
              follower.configure(
                  followerConfig, ResetMode.kResetSafeParameters, PersistMode.kPersistParameters));
    }

    controller = leader.getClosedLoopController();

    leaderEncoder = leader.getEncoder();
    leaderEncoder.setPosition(0);

    this.brakeMode = leader.configAccessor.getIdleMode() == SparkBaseConfig.IdleMode.kBrake;
  }

  /**
   * Constructs a new MotorIOSparkMax.
   *
   * @param canbus The port of the CAN bus that the SPARK MAX is connected to.
   * @param id The CAN ID of the SPARK MAX.
   * @param config The desired configuration to be applied to the SPARK MAX.
   * @param gearRatio The ratio of motor rotations to mechanism rotations. For example, if the motor
   *     sits behind a 3:1 reduction, this value should be set to 3.0. If the mechanism is directly
   *     driven, this value should be 1.0.
   * @throws IllegalArgumentException if gearRatio is not finite and positive
   */
  public MotorIOSparkMax(CANPort canbus, int id, SparkBaseConfig config, double gearRatio) {
    this(canbus, id, config, gearRatio, new int[0], new boolean[0]);
  }

  /**
   * Configure this motor to apply a ratio between its encoder and mechanism. Use this if you are
   * using an external encoder for feedback (e.g. alternate/absolute) that is behind a gear ratio
   * and not directly mounted at the mechanism's output shaft.
   *
   * @param ratio The ratio of encoder rotations to mechanism rotations.
   * @throws IllegalArgumentException if ratio is not finite and positive
   */
  public MotorIOSparkMax withFeedbackToMechanismRatio(double ratio) {
    if (!Double.isFinite(ratio) || ratio <= 0) {
      throw new IllegalArgumentException(
          "feedbackToMechanismRatio must be finite and positive: " + ratio);
    }
    this.feedbackToMechanismRatio = ratio;
    return this;
  }

  /**
   * Allows the use of MAXMotion with this SPARK MAX. The controller will use {@link
   * com.revrobotics.spark.SparkLowLevel.ControlType#kPosition} by default.
   *
   * @param controlType The position control type to use.
   * @throws IllegalArgumentException if the control type is not supported for position control
   */
  public MotorIOSparkMax withPositionControlType(SparkLowLevel.ControlType controlType) {
    switch (controlType) {
      case kPosition, kMAXMotionPositionControl -> this.positionControlType = controlType;
      default -> throw new IllegalArgumentException("ControlType not supported: " + controlType);
    }
    return this;
  }

  /**
   * This method provides a way to control the motor through any user-defined request given a
   * desired output. The slot numbers of custom control requests and callbacks are zero-indexed in
   * the order they are added. Note: The output will not automatically take gear ratios into
   * account, so the request should consider this when accepting output values.
   */
  public MotorIOSparkMax addControlRequest(ControlRequest request) {
    if (customRequests == null) {
      customRequests = new ArrayList<>(2);
    }
    customRequests.add(request);
    return this;
  }

  /**
   * This method may be used to add user-defined callbacks that require the raw motor object. The
   * slot numbers of custom control requests and callbacks are zero-indexed in the order they are
   * added.
   */
  public MotorIOSparkMax addCallback(Consumer<SparkMax> callback) {
    return addControlRequest((leader, _) -> callback.accept(leader));
  }

  private void updateMotorInputs(MotorIO.MotorIOInputs inputs) {
    ifOk(
        values -> inputs.appliedVoltage = values[0] * values[1],
        leader::getAppliedOutput,
        leader::getBusVoltage);
    ifOk(leader::getOutputCurrent, value -> inputs.statorCurrentAmps = value);
    ifOk(leader::getMotorTemperature, value -> inputs.tempCelsius = value);
    inputs.connected = !sparkStickyFault;

    for (int i = 0; i < followers.length; i++) {
      var temperature = followers[i].getMotorTemperature();
      inputs.followerConnected[i] = temperature.isValid();
      if (inputs.followerConnected[i]) {
        inputs.followerTempCelsius[i] = temperature.get();
      }
    }
  }

  @Override
  public void updateInputs(RollerIOInputs inputs) {
    sparkStickyFault = false;
    ifOk(
        leaderEncoder::getVelocity,
        value -> inputs.velocityRPS = value / 60.0 / rotorToMechanismRatio);
    updateMotorInputs(inputs);
  }

  @Override
  public void updateInputs(PivotIOInputs inputs) {
    sparkStickyFault = false;
    ifOk(
        leaderEncoder::getPosition,
        value ->
            inputs.positionDeg = UnitConversions.rotationsToDegrees(value) / rotorToMechanismRatio);
    ifOk(
        leaderEncoder::getVelocity,
        value ->
            inputs.velocityDegPerSec =
                DegreesPerSecond.convertFrom(value, RotationsPerMinute) / rotorToMechanismRatio);
    updateMotorInputs(inputs);
  }

  @Override
  public void updateInputs(LinearSystemIOInputs inputs) {
    sparkStickyFault = false;
    ifOk(
        leaderEncoder::getPosition,
        value ->
            inputs.positionRad = UnitConversions.rotationsToRadians(value) / rotorToMechanismRatio);
    ifOk(
        leaderEncoder::getVelocity,
        value ->
            inputs.velocityRadPerSec =
                UnitConversions.rotationsPerMinuteToRadiansPerSecond(value)
                    / rotorToMechanismRatio);
    updateMotorInputs(inputs);
  }

  @Override
  public void setVoltage(double volts) {
    leader.setVoltage(volts);
  }

  @Override
  public void setPosition(Angle angle) {
    controller.setSetpoint(angle.in(Rotations) * feedbackToMechanismRatio, positionControlType);
  }

  @Override
  public void setVelocity(double rps) {
    controller.setSetpoint(
        rps * 60 * feedbackToMechanismRatio, SparkLowLevel.ControlType.kVelocity);
  }

  /**
   * Set the output of the motor using a configured custom request.
   *
   * @param slot The zero-indexed slot of the request based on the order of configuration. This is
   *     shared between custom requests and callbacks.
   * @param output Output of the motor. This will not take gear ratios into account.
   * @throws IllegalStateException if no custom requests have been configured for this motor
   * @throws IllegalArgumentException if the slot is not a valid custom request slot
   */
  @Override
  public void setOutput(int slot, double output) {
    if (customRequests == null) {
      throw new IllegalStateException("No custom requests have been configured for this motor");
    }
    if (slot < 0 || slot >= customRequests.size()) {
      throw new IllegalArgumentException(
          "Invalid custom request slot "
              + slot
              + "; expected 0 <= slot < "
              + customRequests.size());
    }
    customRequests.get(slot).apply(leader, output);
  }

  @Override
  public void coast() {
    if (brakeMode) {
      leader.configureAsync(
          coastConfig, ResetMode.kNoResetSafeParameters, PersistMode.kNoPersistParameters);
      for (SparkMax follower : followers) {
        follower.configureAsync(
            coastConfig, ResetMode.kNoResetSafeParameters, PersistMode.kNoPersistParameters);
      }
    }
    brakeMode = false;
    leader.stopMotor();
  }

  @Override
  public void brake() {
    if (!brakeMode) {
      leader.configureAsync(
          brakeConfig, ResetMode.kNoResetSafeParameters, PersistMode.kNoPersistParameters);
      for (SparkMax follower : followers) {
        follower.configureAsync(
            brakeConfig, ResetMode.kNoResetSafeParameters, PersistMode.kNoPersistParameters);
      }
    }
    brakeMode = true;
    leader.stopMotor();
  }

  @Override
  public void resetPosition(Angle angle) {
    leaderEncoder.setPosition(angle.in(Rotations) * rotorToMechanismRatio);
  }

  @Override
  public int getNumFollowers() {
    return followers.length;
  }

  /**
   * Returns the absolute encoder connected to the leader's SPARK MAX as an EncoderIO object to plug
   * into the constructor of a mechanism.
   *
   * @param sensorToMechanismRatio The ratio of encoder rotations to mechanism rotations. For
   *     example, if the encoder sits behind a 3:1 gear reduction, this value should be 3.0.
   * @throws IllegalArgumentException if sensorToMechanismRatio is not finite and positive
   */
  public EncoderIO getAbsoluteEncoder(double sensorToMechanismRatio) {
    if (!Double.isFinite(sensorToMechanismRatio) || sensorToMechanismRatio <= 0) {
      throw new IllegalArgumentException(
          "sensorToMechanismRatio must be finite and positive: " + sensorToMechanismRatio);
    }
    AbsoluteEncoder encoder = leader.getAbsoluteEncoder();
    return inputs -> {
      var position = encoder.getPosition();
      inputs.connected = position.isValid();
      if (inputs.connected) {
        inputs.absolutePosition = Rotations.of(position.get() / sensorToMechanismRatio);
      }
    };
  }

  /**
   * Returns the absolute encoder connected to the leader's SPARK MAX as an EncoderIO object to plug
   * into the constructor of a mechanism.
   */
  public EncoderIO getAbsoluteEncoder() {
    return getAbsoluteEncoder(1.0);
  }
}
