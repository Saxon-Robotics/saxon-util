package org.saxonrobotics.saxonutil.lib.io.motors;

import java.util.function.BooleanSupplier;
import lombok.Getter;
import org.littletonrobotics.junction.Logger;
import org.saxonrobotics.saxonutil.lib.io.sensors.encoder.EncoderIO;
import org.saxonrobotics.saxonutil.lib.io.sensors.encoder.EncoderIOInputsAutoLogged;
import org.wpilib.units.measure.Angle;
import org.wpilib.util.Alert;

public abstract class Motor<T extends MotorIO, U extends MotorIO.MotorIOInputs> {
  protected final String name;
  protected final T io;
  protected final U inputs;
  protected final EncoderIO encoderIO;
  protected final EncoderIOInputsAutoLogged encoderInputs = new EncoderIOInputsAutoLogged();
  @Getter protected MotorIO.MotorIOMode mode;
  private final BooleanSupplier brakeDurNeutral;

  protected final String modeLogKey;
  private final String encoderLogKey;

  private final Alert tempWarning;
  private final Alert tempFault;
  @Getter protected boolean tempCritical;

  protected Motor(String name, T io, U inputs, EncoderIO encoderIO, BooleanSupplier brakeMode) {
    this.name = name;
    this.io = io;
    this.inputs = inputs;
    this.encoderIO = encoderIO;
    this.brakeDurNeutral = brakeMode;

    this.modeLogKey = name + "/MotorMode";
    this.encoderLogKey = name + "/Encoder";

    // Initialize input arrays
    inputs.followerConnected = new boolean[io.getNumFollowers()];
    inputs.followerTempCelsius = new double[io.getNumFollowers()];

    // Initialize alerts
    tempWarning =
        new Alert(name, "tempWarning", name + " motor temperature above 60°C", Alert.Level.MEDIUM);
    tempFault =
        new Alert(
            name,
            "tempFault",
            name + " motor disabled due to temperature above 75°C",
            Alert.Level.HIGH);

    // Use correct brake/coast state
    stop();
  }

  /**
   * Updates motor and encoder inputs and handles motor safety features. Call this first in your
   * subsystem {@code periodic()} method.
   */
  public void periodic() {
    if (encoderIO != null) {
      encoderIO.updateInputs(encoderInputs);
      Logger.processInputs(encoderLogKey, encoderInputs);
    }

    double highestTemp =
        Double.isFinite(inputs.tempCelsius) ? inputs.tempCelsius : Double.NEGATIVE_INFINITY;
    for (double temp : inputs.followerTempCelsius) {
      if (Double.isFinite(temp)) {
        highestTemp = Math.max(highestTemp, temp);
      }
    }
    if (highestTemp > 75.0) {
      tempCritical = true;
      stop();
      tempFault.set(true);
      tempWarning.set(false);
    } else {
      tempCritical = false;
      tempFault.set(false);
      tempWarning.set(highestTemp > 60.0);
    }
  }

  /**
   * Runs the motor(s) at a specified voltage.
   *
   * @param volts The voltage to apply, typically between -12 and 12 volts.
   */
  public void runVoltage(double volts) {
    if (tempCritical) return;

    io.setVoltage(volts);
    mode = MotorIO.MotorIOMode.VOLTAGE_CONTROL;
    Logger.recordOutput(modeLogKey, mode);
  }

  /**
   * Set the output of the motor using a configured custom request.
   *
   * @param slot The zero-indexed slot of the request based on the order of configuration. This is
   *     shared between custom requests and callbacks.
   * @param output Output of the motor. This will not take gear ratios into account.
   * @throws IllegalStateException if the underlying IO has no configured custom requests
   * @throws IllegalArgumentException if the slot is not a valid configured custom request slot
   */
  public void runCustom(int slot, double output) {
    if (tempCritical) return;

    io.setOutput(slot, output);
    mode = MotorIO.MotorIOMode.CUSTOM;
    Logger.recordOutput(modeLogKey, mode);
  }

  /**
   * Run a configured custom callback.
   *
   * @param slot The zero-indexed slot of the request based on the order of configuration. This is
   *     shared between custom requests and callbacks.
   * @throws IllegalStateException if the underlying IO has no configured custom requests
   * @throws IllegalArgumentException if the slot is not a valid configured custom request slot
   */
  public void runCallback(int slot) {
    runCustom(slot, 0.0);
  }

  /** Stops the motor using the configured neutral mode (brake or coast). */
  public void stop() {
    if (brakeDurNeutral.getAsBoolean()) {
      io.brake();
      mode = MotorIO.MotorIOMode.BRAKE;
    } else {
      io.coast();
      mode = MotorIO.MotorIOMode.COAST;
    }
    Logger.recordOutput(modeLogKey, mode);
  }

  /**
   * Returns the position reported by the external absolute encoder.
   *
   * @param refresh Whether to refresh the encoder inputs before reading.
   * @return The absolute encoder position.
   * @throws IllegalStateException if this mechanism has no absolute encoder
   */
  public Angle getAbsolutePosition(boolean refresh) {
    if (encoderIO == null) {
      throw new IllegalStateException("This mechanism has no absolute encoder");
    }
    if (refresh) {
      encoderIO.updateInputs(encoderInputs);
      Logger.processInputs(encoderLogKey, encoderInputs);
    }
    return encoderInputs.absolutePosition;
  }

  /**
   * Returns the cached position reported by the external absolute encoder.
   *
   * @return The absolute encoder position.
   * @throws IllegalStateException if this mechanism has no absolute encoder
   */
  public Angle getAbsolutePosition() {
    return getAbsolutePosition(false);
  }

  /** Returns whether the external encoder is connected. */
  public boolean isEncoderConnected() {
    return encoderInputs.connected;
  }

  /** Returns whether the leader motor is connected. */
  public boolean isConnected() {
    return inputs.connected;
  }

  /** Returns the voltage currently applied to the motor. */
  public double getAppliedVoltage() {
    return inputs.appliedVoltage;
  }

  /** Returns the stator current of the leader motor in amps. */
  public double getStatorCurrentAmps() {
    return inputs.statorCurrentAmps;
  }

  /** Returns the temperature of the leader motor in degrees Celsius. */
  public double getTempCelsius() {
    return inputs.tempCelsius;
  }

  /**
   * Returns whether each follower motor is connected.
   *
   * @return An array of connection states, ordered by the order the followers were configured
   */
  public boolean[] getFollowerConnected() {
    return inputs.followerConnected;
  }

  /**
   * Returns the temperature of each follower motor.
   *
   * @return An array of temperatures in degrees Celsius, ordered by the order the followers were
   *     configured
   */
  public double[] getFollowerTempCelsius() {
    return inputs.followerTempCelsius;
  }

  /** Returns the wrapped motor IO object used by this mechanism. */
  public T getIO() {
    return io;
  }
}
