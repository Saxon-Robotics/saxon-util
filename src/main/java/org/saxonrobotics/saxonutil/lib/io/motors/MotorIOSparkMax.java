package org.saxonrobotics.saxonutil.lib.io.motors;

import static org.saxonrobotics.saxonutil.dependencies.SparkUtil.*;
import static org.wpilib.units.Units.*;

import com.revrobotics.*;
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
import org.wpilib.math.util.Units;
import org.wpilib.units.measure.Angle;

public class MotorIOSparkMax implements RollerIO, PivotIO, LinearSystemIO {
  @FunctionalInterface
  public interface ControlRequest {
    void apply(SparkMax motor, double output);
  }

  private static final SparkBaseConfig coastConfig =
      new SparkMaxConfig().idleMode(SparkBaseConfig.IdleMode.kCoast);
  private static final SparkBaseConfig brakeConfig =
      new SparkMaxConfig().idleMode(SparkBaseConfig.IdleMode.kBrake);

  private final SparkMax leader;
  private final SparkMax[] followers;

  private final SparkClosedLoopController controller;
  private SparkLowLevel.ControlType positionControlType = SparkLowLevel.ControlType.kPosition;

  private List<ControlRequest> customRequests;

  private final RelativeEncoder leaderEncoder;

  private boolean brakeMode;

  @SuppressWarnings("resource")
  public MotorIOSparkMax(
      CANPort canbus,
      int id,
      SparkBaseConfig config,
      int[] followerIds,
      boolean[] followersOpposed) {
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

    if (followers.length != followersOpposed.length) {
      throw new IllegalArgumentException("Every follower motor must have an alignment value!");
    }

    SparkBaseConfig followerConfig = new SparkMaxConfig();
    followerConfig.apply(config);

    for (int i = 0; i < followers.length; i++) {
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

  public MotorIOSparkMax(CANPort canbus, int id, SparkBaseConfig config) {
    this(canbus, id, config, new int[0], new boolean[0]);
  }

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
   * the order they are added.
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
    sparkStickyFault = false;
    ifOk(
        values -> inputs.appliedVoltage = values[0] * values[1],
        leader::getAppliedOutput,
        leader::getBusVoltage);
    ifOk(leader::getOutputCurrent, value -> inputs.statorCurrentAmps = value);
    ifOk(leader::getMotorTemperature, value -> inputs.tempCelsius = value);
    inputs.connected = !sparkStickyFault;

    for (int i = 0; i < followers.length; i++) {
      var temperature = followers[i].getMotorTemperature();
      inputs.followerTempCelsius[i] = temperature.get();
      inputs.followerConnected[i] = temperature.isValid();
    }
  }

  @Override
  public void updateInputs(RollerIOInputs inputs) {
    inputs.velocityRPS = leaderEncoder.getVelocity().get() / 60.0;
    updateMotorInputs(inputs);
  }

  @Override
  public void updateInputs(PivotIOInputs inputs) {
    inputs.positionDeg = Units.rotationsToDegrees(leaderEncoder.getPosition().get());
    inputs.velocityDegPerSec =
        DegreesPerSecond.convertFrom(leaderEncoder.getVelocity().get(), RotationsPerMinute);
    updateMotorInputs(inputs);
  }

  @Override
  public void updateInputs(LinearSystemIOInputs inputs) {
    inputs.positionRad = Units.rotationsToRadians(leaderEncoder.getPosition().get());
    inputs.velocityRadPerSec =
        Units.rotationsPerMinuteToRadiansPerSecond(leaderEncoder.getVelocity().get());
    updateMotorInputs(inputs);
  }

  @Override
  public void setVoltage(double volts) {
    leader.setVoltage(volts);
  }

  @Override
  public void setPosition(Angle angle) {
    controller.setSetpoint(angle.in(Rotations), positionControlType);
  }

  @Override
  public void setVelocity(double rps) {
    controller.setSetpoint(rps * 60, SparkLowLevel.ControlType.kVelocity);
  }

  @Override
  public void setOutput(int slot, double output) {
    if (customRequests == null || slot < 0 || slot >= customRequests.size()) return;
    customRequests.get(slot).apply(leader, output);
  }

  @Override
  public void runCallback(int slot) {
    setOutput(slot, 0);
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
    leaderEncoder.setPosition(angle.in(Rotations));
  }

  @Override
  public int getNumFollowers() {
    return followers.length;
  }

  public EncoderIO getAbsoluteEncoder() {
    AbsoluteEncoder encoder = leader.getAbsoluteEncoder();
    return inputs -> {
      var position = encoder.getPosition();
      inputs.connected = position.isValid();
      if (inputs.connected) {
        inputs.absolutePosition = Rotations.of(position.get());
      }
    };
  }
}
