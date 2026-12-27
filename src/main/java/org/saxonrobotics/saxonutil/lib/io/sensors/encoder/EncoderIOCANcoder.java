package org.saxonrobotics.saxonutil.lib.io.sensors.encoder;

import static org.saxonrobotics.saxonutil.dependencies.PhoenixUtil.tryUntilOk;

import com.ctre.phoenix6.CANBus;
import com.ctre.phoenix6.StatusSignal;
import com.ctre.phoenix6.configs.CANcoderConfiguration;
import com.ctre.phoenix6.hardware.CANcoder;
import org.wpilib.units.measure.Angle;

/** Encoder IO implementation backed by a CTRE CANcoder. */
public class EncoderIOCANcoder implements EncoderIO {
  private final CANcoder cancoder;

  private final StatusSignal<Angle> position;

  /**
   * Constructs a CANcoder encoder IO.
   *
   * @param canbus The CAN bus the CANcoder is connected to.
   * @param id The CAN ID of the CANcoder.
   * @param config The configuration to apply to the CANcoder.
   * @param frequencyHz The update frequency of the position signal, in hertz.
   */
  public EncoderIOCANcoder(
      CANBus canbus, int id, CANcoderConfiguration config, double frequencyHz) {
    cancoder = new CANcoder(id, canbus);
    tryUntilOk(5, () -> cancoder.getConfigurator().apply(config));
    position = cancoder.getAbsolutePosition();
    position.setUpdateFrequency(frequencyHz);
  }

  /**
   * Constructs a CANcoder encoder IO with a 100 Hz update frequency.
   *
   * @param canbus The CAN bus the CANcoder is connected to.
   * @param id The CAN ID of the CANcoder.
   * @param config The configuration to apply to the CANcoder.
   */
  public EncoderIOCANcoder(CANBus canbus, int id, CANcoderConfiguration config) {
    this(canbus, id, config, 100.0);
  }

  @Override
  public void updateInputs(EncoderIOInputs inputs) {
    inputs.connected = position.refresh().getStatus().isOK();
    inputs.absolutePosition = position.getValue();
  }

  /**
   * Returns the CAN ID of the CANcoder.
   *
   * @return The device ID.
   */
  public int getDeviceID() {
    return cancoder.getDeviceID();
  }
}
