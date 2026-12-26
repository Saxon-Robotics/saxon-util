package org.saxonrobotics.saxonutil.lib.io.motors;

import java.util.Arrays;
import org.wpilib.math.controller.PIDController;

public abstract class MotorIOSim implements MotorIO {
  private final int numFollowers;

  protected double appliedVoltage;
  protected final PIDController pid;
  protected boolean isClosedLoop;

  /**
   * Constructs a simulated motor IO.
   *
   * @param kP The proportional gain of the simulation controller, in volts per rotation.
   * @param kD The derivative gain of the simulation controller.
   * @param numFollowers The number of follower motors to simulate.
   */
  protected MotorIOSim(double kP, double kD, int numFollowers) {
    this.numFollowers = numFollowers;
    pid = new PIDController(kP, 0.0, kD);
  }

  protected void updateMotorInputs(MotorIOInputs inputs) {
    inputs.connected = true;
    inputs.appliedVoltage = appliedVoltage;
    inputs.tempCelsius = 0.0;

    Arrays.fill(inputs.followerConnected, true);
    Arrays.fill(inputs.followerTempCelsius, 0.0);
  }

  @Override
  public void setVoltage(double volts) {
    isClosedLoop = false;
    appliedVoltage = volts;
  }

  @Override
  public void coast() {
    isClosedLoop = false;
    appliedVoltage = 0.0;
  }

  @Override
  public void brake() {
    coast();
  }

  @Override
  public int getNumFollowers() {
    return numFollowers;
  }
}
