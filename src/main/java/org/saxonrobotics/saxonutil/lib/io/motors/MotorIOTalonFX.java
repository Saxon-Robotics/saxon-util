package org.saxonrobotics.saxonutil.lib.io.motors;

import static org.saxonrobotics.saxonutil.dependencies.PhoenixUtil.tryUntilOk;
import static org.wpilib.units.Units.*;

import com.ctre.phoenix6.BaseStatusSignal;
import com.ctre.phoenix6.CANBus;
import com.ctre.phoenix6.StatusSignal;
import com.ctre.phoenix6.configs.FeedbackConfigs;
import com.ctre.phoenix6.configs.TalonFXConfiguration;
import com.ctre.phoenix6.controls.*;
import com.ctre.phoenix6.hardware.ParentDevice;
import com.ctre.phoenix6.hardware.TalonFX;
import com.ctre.phoenix6.signals.FeedbackSensorSourceValue;
import com.ctre.phoenix6.signals.MotorAlignmentValue;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.saxonrobotics.saxonutil.lib.io.motors.elevator.LinearSystemIO;
import org.saxonrobotics.saxonutil.lib.io.motors.pivot.PivotIO;
import org.saxonrobotics.saxonutil.lib.io.motors.roller.RollerIO;
import org.saxonrobotics.saxonutil.lib.io.sensors.encoder.EncoderIOCANcoder;
import org.wpilib.units.measure.*;
import org.wpilib.util.Pair;

/** Motor IO implementation backed by one or more CTRE TalonFX motor controllers. */
public class MotorIOTalonFX implements AutoCloseable, RollerIO, PivotIO, LinearSystemIO {
  @FunctionalInterface
  private interface PositionRequest {
    void apply(TalonFX motor, Angle angle);
  }

  /** A custom control request that receives the raw leader motor and an output value. */
  @FunctionalInterface
  public interface ControlRequest {
    /**
     * Applies the control request to the motor.
     *
     * @param motor The leader TalonFX motor.
     * @param output The output value passed to the request.
     */
    void apply(TalonFX motor, double output);
  }

  private final TalonFX leader;
  private final TalonFX[] followers;

  private VelocityVoltage velocityRequest;
  private PositionRequest[] positionRequests;
  private final ControlRequest[] customRequests;
  private final VoltageOut voltageRequest = new VoltageOut(0);
  private final CoastOut coastRequest = new CoastOut();
  private final StaticBrake brakeRequest = new StaticBrake();

  private final double positionSignalFreqHz;
  private final StatusSignal<Angle> position;
  private final StatusSignal<AngularVelocity> velocity;
  private final StatusSignal<Voltage> voltage;
  private final StatusSignal<Current> statorCurrent;
  private final StatusSignal<Temperature> temp;
  private final BaseStatusSignal[] followerTemps;

  private boolean positionConfigured;

  @SuppressWarnings("resource")
  private MotorIOTalonFX(
      CANBus canbus,
      int id,
      TalonFXConfiguration config,
      int[] followerIds,
      MotorAlignmentValue[] followerAlignments,
      PositionRequest[] positionRequests,
      ControlRequest[] customRequests,
      EncoderIOCANcoder encoder,
      double primarySignalUpdateFreq,
      double secondarySignalUpdateFreq,
      double optimizedSignalUpdateFreq) {
    if (followerIds.length != followerAlignments.length) {
      throw new IllegalArgumentException(
          "Every follower motor must have an alignment value: "
              + followerAlignments.length
              + " follower alignments were provided for "
              + followerIds.length
              + " motors");
    }

    // Instantiate motors
    leader = new TalonFX(id, canbus);
    followers = new TalonFX[followerIds.length];
    for (int i = 0; i < followers.length; i++) {
      followers[i] = new TalonFX(followerIds[i], canbus);
    }
    // Configure motors
    tryUntilOk(5, () -> leader.getConfigurator().apply(config));
    for (TalonFX follower : followers) {
      tryUntilOk(5, () -> follower.getConfigurator().apply(config));
    }
    // Create status signals
    position = leader.getPosition();
    velocity = leader.getVelocity();
    voltage = leader.getMotorVoltage();
    statorCurrent = leader.getStatorCurrent();
    temp = leader.getDeviceTemp();
    followerTemps = new BaseStatusSignal[followers.length];
    for (int i = 0; i < followerTemps.length; i++) {
      followerTemps[i] = followers[i].getDeviceTemp();
    }
    // Register status signals
    this.positionSignalFreqHz = primarySignalUpdateFreq;
    voltage.setUpdateFrequency(primarySignalUpdateFreq);
    BaseStatusSignal.setUpdateFrequencyForAll(
        secondarySignalUpdateFreq, velocity, statorCurrent, temp);
    BaseStatusSignal.setUpdateFrequencyForAll(secondarySignalUpdateFreq, followerTemps);
    leader.optimizeBusUtilization(optimizedSignalUpdateFreq);
    ParentDevice.optimizeBusUtilizationForAll(optimizedSignalUpdateFreq, followers);
    tryUntilOk(5, () -> leader.setPosition(0));
    // Set follower behavior
    for (int i = 0; i < followers.length; i++) {
      followers[i].setControl(new Follower(leader.getDeviceID(), followerAlignments[i]));
    }
    this.positionRequests = positionRequests;
    this.customRequests = customRequests;
    // Configure feedback
    if (encoder != null) {
      FeedbackConfigs encoderConfig =
          config.Feedback.clone()
              .withFeedbackSensorSource(FeedbackSensorSourceValue.FusedCANcoder)
              .withFeedbackRemoteSensorID(encoder.getDeviceID());
      tryUntilOk(5, () -> leader.getConfigurator().apply(encoderConfig));
    }
  }

  /**
   * Constructs a new MotorIOTalonFX.
   *
   * @param canbus The CAN bus this device is connected on
   * @param id The CAN ID of the leader motor
   * @param config The config to apply to the motors
   * @param followerIds The CAN IDs of the follower motors
   * @param followerAlignments The alignments of the follower motors relative to the leader
   * @deprecated Use {@link MotorIOTalonFX.Builder} instead, which provides a more streamlined setup
   *     process with more customizability.
   */
  @Deprecated(since = "2.1.0")
  public MotorIOTalonFX(
      CANBus canbus,
      int id,
      TalonFXConfiguration config,
      int[] followerIds,
      MotorAlignmentValue[] followerAlignments) {
    this(
        canbus,
        id,
        config,
        followerIds,
        followerAlignments,
        new PositionRequest[0],
        null,
        null,
        100.0,
        50.0,
        4.0);
  }

  /**
   * Constructs a new MotorIOTalonFX.
   *
   * @param canbus The CAN bus this device is connected on
   * @param id The CAN ID of the leader motor
   * @param config The config to apply to the motors
   * @deprecated Use {@link MotorIOTalonFX.Builder} instead, which provides a more streamlined setup
   *     process with more customizability.
   */
  @Deprecated(since = "2.1.0")
  public MotorIOTalonFX(CANBus canbus, int id, TalonFXConfiguration config) {
    this(canbus, id, config, new int[0], new MotorAlignmentValue[0]);
  }

  @Override
  public void configure(boolean positionControl, boolean velocityControl) {
    if (positionControl) {
      configurePositionControl();
    }
    if (velocityControl) {
      configureVelocityControl();
    }
  }

  private void updateMotorInputs(MotorIOInputs inputs) {
    inputs.connected = BaseStatusSignal.refreshAll(velocity, voltage, statorCurrent, temp).isOK();
    inputs.appliedVoltage = voltage.getValueAsDouble();
    inputs.statorCurrentAmps = statorCurrent.getValueAsDouble();
    inputs.tempCelsius = temp.getValueAsDouble();

    BaseStatusSignal.refreshAll(followerTemps);
    for (int i = 0; i < followerTemps.length; i++) {
      inputs.followerConnected[i] = followerTemps[i].getStatus().isOK();
      inputs.followerTempCelsius[i] = followerTemps[i].getValueAsDouble();
    }
  }

  @Override
  public void updateInputs(RollerIOInputs inputs) {
    updateMotorInputs(inputs);
    inputs.velocityRPS = velocity.getValueAsDouble();
  }

  @Override
  public void updateInputs(PivotIOInputs inputs) {
    updateMotorInputs(inputs);
    if (!position.refresh().getStatus().isOK()) {
      inputs.connected = false;
    }
    inputs.positionDeg = position.getValue().in(Degrees);
    inputs.velocityDegPerSec = velocity.getValue().in(DegreesPerSecond);
  }

  @Override
  public void updateInputs(LinearSystemIOInputs inputs) {
    updateMotorInputs(inputs);
    if (!position.refresh().getStatus().isOK()) {
      inputs.connected = false;
    }
    inputs.positionRad = position.getValue().in(Radians);
    inputs.velocityRadPerSec = velocity.getValue().in(RadiansPerSecond);
  }

  @Override
  public void setVoltage(double volts) {
    leader.setControl(voltageRequest.withOutput(volts));
  }

  @Override
  public void setPosition(Angle angle) {
    setPosition(0, angle);
  }

  /**
   * Set the target position using one of the configured position requests.
   *
   * @param slot The zero-indexed position request slot.
   * @param angle The target position.
   * @throws IllegalArgumentException if the slot is not a valid position request slot
   */
  @Override
  public void setPosition(int slot, Angle angle) {
    configurePositionControl();
    if (slot < 0 || slot >= positionRequests.length) {
      throw new IllegalArgumentException(
          "Invalid position request slot "
              + slot
              + "; expected 0 <= slot < "
              + positionRequests.length);
    }
    positionRequests[slot].apply(leader, angle);
  }

  @Override
  public void setVelocity(double rps) {
    configureVelocityControl();
    leader.setControl(velocityRequest.withVelocity(rps));
  }

  /**
   * This method is designed to allow using other compatible ControlRequest types from the Phoenix 6
   * API with this motor that are not explicitly offered in the {@link Builder} methods. This method
   * may also be used to call user-defined callbacks that require the raw motor object.
   *
   * @param slot The zero-indexed custom request slot.
   * @param output The output passed to the custom request.
   * @throws IllegalStateException if no custom requests have been configured for this motor
   * @throws IllegalArgumentException if the slot is not a valid custom request slot
   */
  @Override
  public void setOutput(int slot, double output) {
    if (customRequests == null) {
      throw new IllegalStateException("No custom requests have been configured for this motor");
    }
    if (slot < 0 || slot >= customRequests.length) {
      throw new IllegalArgumentException(
          "Invalid custom request slot "
              + slot
              + "; expected 0 <= slot < "
              + customRequests.length);
    }
    customRequests[slot].apply(leader, output);
  }

  @Override
  public void coast() {
    leader.setControl(coastRequest);
  }

  @Override
  public void brake() {
    leader.setControl(brakeRequest);
  }

  @Override
  public void resetPosition(Angle angle) {
    leader.setPosition(angle, 0.0);
  }

  @Override
  public int getNumFollowers() {
    return followers.length;
  }

  @Override
  public void close() {
    leader.close();
    for (TalonFX follower : followers) {
      follower.close();
    }
  }

  /**
   * Returns the unwrapped motor object for more advanced control. Not recommended for regular use;
   * may cause unexpected behavior.
   */
  public TalonFX getRawIO() {
    return leader;
  }

  /**
   * Returns the unwrapped follower motor object(s) for more advanced control. Not recommended for
   * regular use; may cause unexpected behavior.
   */
  public TalonFX[] getRawFollowerIO() {
    return followers;
  }

  private void configurePositionControl() {
    if (positionConfigured) return;
    if (positionRequests == null || positionRequests.length == 0) {
      PositionVoltage defaultRequest = new PositionVoltage(0);
      positionRequests =
          new PositionRequest[] {
            (leader, angle) -> leader.setControl(defaultRequest.withPosition(angle))
          };
    }
    position.setUpdateFrequency(positionSignalFreqHz);
    positionConfigured = true;
  }

  private void configureVelocityControl() {
    if (velocityRequest != null) return;
    velocityRequest = new VelocityVoltage(0);
  }

  public static class Builder {
    private final CANBus canbus;
    private final int id;
    private final TalonFXConfiguration config;
    private final List<Pair<Integer, MotorAlignmentValue>> followers = new ArrayList<>();
    private final List<PositionRequest> positionRequests = new ArrayList<>();
    private final List<ControlRequest> customRequests = new ArrayList<>();
    private EncoderIOCANcoder encoder;
    private double primarySignalUpdateFreq = 100.0;
    private double secondarySignalUpdateFreq = 50.0;
    private double optimizedSignalUpdateFreq = 4.0;

    /**
     * Create a builder for a TalonFX motor.
     *
     * @param canbus The CAN bus the motor is connected to.
     * @param id The CAN ID of the leader motor.
     * @param config The configuration to apply to the motors.
     */
    public Builder(CANBus canbus, int id, TalonFXConfiguration config) {
      this.canbus = canbus;
      this.id = id;
      this.config = config;
    }

    /**
     * Add a follower motor that matches the output of the leader motor.
     *
     * @param id The CAN ID of the follower motor.
     * @param alignment Choose whether the follower motor's direction is the same or the opposite of
     *     the leader motor.
     */
    public Builder addFollower(int id, MotorAlignmentValue alignment) {
      followers.add(Pair.of(id, alignment));
      return this;
    }

    public Builder addControlRequest(PositionVoltage request) {
      positionRequests.add((leader, angle) -> leader.setControl(request.withPosition(angle)));
      return this;
    }

    public Builder addControlRequest(MotionMagicVoltage request) {
      positionRequests.add((leader, angle) -> leader.setControl(request.withPosition(angle)));
      return this;
    }

    public Builder addControlRequest(DynamicMotionMagicVoltage request) {
      positionRequests.add((leader, angle) -> leader.setControl(request.withPosition(angle)));
      return this;
    }

    public Builder addControlRequest(MotionMagicTorqueCurrentFOC request) {
      positionRequests.add((leader, angle) -> leader.setControl(request.withPosition(angle)));
      return this;
    }

    public Builder addControlRequest(DynamicMotionMagicTorqueCurrentFOC request) {
      positionRequests.add((leader, angle) -> leader.setControl(request.withPosition(angle)));
      return this;
    }

    public Builder addControlRequest(MotionMagicExpoVoltage request) {
      positionRequests.add((leader, angle) -> leader.setControl(request.withPosition(angle)));
      return this;
    }

    public Builder addControlRequest(DynamicMotionMagicExpoVoltage request) {
      positionRequests.add((leader, angle) -> leader.setControl(request.withPosition(angle)));
      return this;
    }

    public Builder addControlRequest(MotionMagicExpoTorqueCurrentFOC request) {
      positionRequests.add((leader, angle) -> leader.setControl(request.withPosition(angle)));
      return this;
    }

    public Builder addControlRequest(DynamicMotionMagicExpoTorqueCurrentFOC request) {
      positionRequests.add((leader, angle) -> leader.setControl(request.withPosition(angle)));
      return this;
    }

    /**
     * This method is designed to allow using other compatible ControlRequest types from the Phoenix
     * 6 API with this motor that are not explicitly offered in the other {@link
     * Builder#addControlRequest} methods. The slot numbers of custom control requests and callbacks
     * are zero-indexed in the order they are added.
     */
    public Builder addControlRequest(ControlRequest request) {
      customRequests.add(request);
      return this;
    }

    /**
     * This method may be used to add user-defined callbacks that require the raw motor object. The
     * slot numbers of custom control requests and callbacks are zero-indexed in the order they are
     * added.
     */
    public Builder addCallback(Consumer<TalonFX> callback) {
      return addControlRequest((leader, _) -> callback.accept(leader));
    }

    /**
     * Configure this motor to use a CANCoder as its feedback source. If the motor was already
     * configured to use the encoder, this method is not necessary.
     */
    public Builder addCANCoder(EncoderIOCANcoder encoder) {
      this.encoder = encoder;
      return this;
    }

    /**
     * Manually set the update frequency of the status signals.
     *
     * @param primaryFreqHz Frequency (in hertz) for primary signals: position and voltage. Voltage
     *     is kept at this rate so follower motors can match the leader's output.
     * @param secondaryFreqHz Frequency (in hertz) for secondary signals used for logging motor
     *     status: velocity, current, temperature, and follower temperatures.
     */
    public Builder setSignalUpdateFrequency(double primaryFreqHz, double secondaryFreqHz) {
      this.primarySignalUpdateFreq = primaryFreqHz;
      this.secondarySignalUpdateFreq = secondaryFreqHz;
      return this;
    }

    /**
     * Manually set the update frequency of the optimized status signals. These are signals that are
     * not being explicitly logged in AdvantageKit, but can be viewed in the hoot logs.
     */
    public Builder setOptimizedSignalFrequency(double optimizedFreqHz) {
      this.optimizedSignalUpdateFreq = optimizedFreqHz;
      return this;
    }

    /**
     * Build the motor object. This is the last step in the builder process, and converts the
     * Builder object into an instance of {@link MotorIOTalonFX}, which can now be used with
     * mechanism constructors.
     */
    public MotorIOTalonFX build() {
      int[] followerIds = new int[followers.size()];
      MotorAlignmentValue[] followerAlignments = new MotorAlignmentValue[followers.size()];
      for (int i = 0; i < followers.size(); i++) {
        followerIds[i] = followers.get(i).getFirst();
        followerAlignments[i] = followers.get(i).getSecond();
      }
      ControlRequest[] customRequestsArr;
      if (customRequests.isEmpty()) {
        customRequestsArr = null;
      } else {
        customRequestsArr = customRequests.toArray(new ControlRequest[0]);
      }
      return new MotorIOTalonFX(
          canbus,
          id,
          config,
          followerIds,
          followerAlignments,
          positionRequests.toArray(new PositionRequest[0]),
          customRequestsArr,
          encoder,
          primarySignalUpdateFreq,
          secondarySignalUpdateFreq,
          optimizedSignalUpdateFreq);
    }
  }
}
