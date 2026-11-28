package org.saxonrobotics.saxonutil.lib.io.motors;

import static org.saxonrobotics.saxonutil.dependencies.SparkUtil.tryUntilOk;
import static org.wpilib.units.Units.*;

import com.revrobotics.AbsoluteEncoder;
import com.revrobotics.PersistMode;
import com.revrobotics.RelativeEncoder;
import com.revrobotics.ResetMode;
import com.revrobotics.spark.SparkClosedLoopController;
import com.revrobotics.spark.SparkLowLevel;
import com.revrobotics.spark.SparkMax;
import com.revrobotics.spark.config.SparkBaseConfig;
import com.revrobotics.spark.config.SparkMaxConfig;
import org.saxonrobotics.saxonutil.lib.io.motors.elevator.LinearSystemIO;
import org.saxonrobotics.saxonutil.lib.io.motors.pivot.PivotIO;
import org.saxonrobotics.saxonutil.lib.io.motors.roller.RollerIO;
import org.saxonrobotics.saxonutil.lib.io.sensors.encoder.EncoderIO;
import org.wpilib.hardware.bus.CANPort;
import org.wpilib.units.AngleUnit;
import org.wpilib.units.AngularVelocityUnit;
import org.wpilib.units.measure.Angle;

public class MotorIOSparkMax implements RollerIO, PivotIO, LinearSystemIO {
  private static final SparkBaseConfig coastConfig =
      new SparkMaxConfig().idleMode(SparkBaseConfig.IdleMode.kCoast);
  private static final SparkBaseConfig brakeConfig =
      new SparkMaxConfig().idleMode(SparkBaseConfig.IdleMode.kBrake);

  private final SparkMax leader;
  private final SparkMax[] followers;

  // the unit used for the motor's conversion factor
  private final AngleUnit positionUnit;
  private final AngularVelocityUnit velocityUnit;

  private final SparkClosedLoopController controller;
  private SparkLowLevel.ControlType positionControlType = SparkLowLevel.ControlType.kPosition;

  private final RelativeEncoder leaderEncoder;

  private boolean brakeMode;

  @SuppressWarnings("resource")
  public MotorIOSparkMax(
      CANPort canbus,
      int id,
      SparkBaseConfig config,
      AngleUnit positionUnit,
      AngularVelocityUnit velocityUnit,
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
    for (int i = 0; i < followers.length; i++) {
      config.follow(leader.getDeviceId(), followersOpposed[i]);
      SparkMax follower = followers[i];
      tryUntilOk(
          5,
          () ->
              follower.configure(
                  config, ResetMode.kResetSafeParameters, PersistMode.kPersistParameters));
    }

    this.positionUnit = positionUnit;
    this.velocityUnit = velocityUnit;

    controller = leader.getClosedLoopController();

    leaderEncoder = leader.getEncoder();
    leaderEncoder.setPosition(0);

    this.brakeMode = leader.configAccessor.getIdleMode() == SparkBaseConfig.IdleMode.kBrake;
  }

  public MotorIOSparkMax(
      CANPort canbus,
      int id,
      SparkBaseConfig config,
      AngleUnit positionUnit,
      AngularVelocityUnit velocityUnit) {
    this(canbus, id, config, positionUnit, velocityUnit, new int[0], new boolean[0]);
  }

  public MotorIOSparkMax withPositionControlType(SparkLowLevel.ControlType controlType) {
    switch (controlType) {
      case kPosition, kMAXMotionPositionControl -> this.positionControlType = controlType;
      default -> throw new IllegalArgumentException("ControlType not supported: " + controlType);
    }
    return this;
  }

  private void updateMotorInputs(MotorIO.MotorIOInputs inputs) {
    inputs.connected = !leader.hasActiveFault().get();
    inputs.appliedVoltage = leader.getBusVoltage().get() * leader.getAppliedOutput().get();
    inputs.statorCurrentAmps = leader.getOutputCurrent().get();
    inputs.tempCelsius = leader.getMotorTemperature().get();

    for (int i = 0; i < followers.length; i++) {
      inputs.followerConnected[i] = !followers[i].hasActiveFault().get();
      inputs.followerTempCelsius[i] = followers[i].getMotorTemperature().get();
    }
  }

  @Override
  public void updateInputs(RollerIOInputs inputs) {
    inputs.velocityRPS =
        RotationsPerSecond.convertFrom(leaderEncoder.getVelocity().get(), velocityUnit);
    updateMotorInputs(inputs);
  }

  @Override
  public void updateInputs(PivotIOInputs inputs) {
    inputs.positionDeg = Degrees.convertFrom(leaderEncoder.getPosition().get(), positionUnit);
    inputs.velocityDegPerSec =
        DegreesPerSecond.convertFrom(leaderEncoder.getVelocity().get(), velocityUnit);
    updateMotorInputs(inputs);
  }

  @Override
  public void updateInputs(LinearSystemIOInputs inputs) {
    inputs.positionRad = Radians.convertFrom(leaderEncoder.getPosition().get(), positionUnit);
    inputs.velocityRadPerSec =
        RadiansPerSecond.convertFrom(leaderEncoder.getVelocity().get(), velocityUnit);
    updateMotorInputs(inputs);
  }

  @Override
  public void setVoltage(double volts) {
    leader.setVoltage(volts);
  }

  @Override
  public void setPosition(Angle angle) {
    controller.setSetpoint(angle.in(positionUnit), positionControlType);
  }

  @Override
  public void setVelocity(double rps) {
    controller.setSetpoint(rps, SparkLowLevel.ControlType.kVelocity);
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
    leaderEncoder.setPosition(angle.in(positionUnit));
  }

  @Override
  public int getNumFollowers() {
    return followers.length;
  }

  public EncoderIO getAbsoluteEncoder(AngleUnit encoderUnit) {
    AbsoluteEncoder encoder = leader.getAbsoluteEncoder();
    return inputs -> {
      inputs.connected = !leader.hasActiveFault().get();
      inputs.absolutePosition = encoderUnit.of(encoder.getPosition().get());
    };
  }
}
