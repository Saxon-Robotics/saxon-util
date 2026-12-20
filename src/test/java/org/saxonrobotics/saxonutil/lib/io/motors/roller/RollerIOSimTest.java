package org.saxonrobotics.saxonutil.lib.io.motors.roller;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.saxonrobotics.saxonutil.lib.io.motors.MotorIO;
import org.wpilib.hardware.hal.HAL;
import org.wpilib.math.system.DCMotor;

class RollerIOSimTest {
  private static final double MOI = 0.01; // kg * m^2

  @BeforeAll
  static void initializeHal() {
    HAL.initialize();
  }

  private static RollerIOSim newSim(double kP, int numFollowers) {
    return new RollerIOSim(
        DCMotor.getKrakenX44(2),
        new MotorIO.RotationalMechanismConstraints(1.0, MOI, 0.05, 0, 0, 0),
        kP,
        0.0,
        numFollowers);
  }

  private static RollerIO.RollerIOInputs inputsFor(RollerIOSim io) {
    var inputs = new RollerIO.RollerIOInputs();
    inputs.followerConnected = new boolean[io.getNumFollowers()];
    inputs.followerTempCelsius = new double[io.getNumFollowers()];
    return inputs;
  }

  @Test
  void openLoopVoltageSpinsTheRoller() {
    var io = newSim(1.0, 0);
    var inputs = inputsFor(io);

    io.setVoltage(6.0);
    for (int i = 0; i < 100; i++) io.updateInputs(inputs);

    assertTrue(inputs.velocityRPS > 1.0, "roller should spin under a positive voltage");
    assertEquals(6.0, inputs.appliedVoltage, 1e-9);
    assertTrue(inputs.statorCurrentAmps > 0.0, "spinning roller should draw current");
    assertTrue(inputs.connected);
  }

  @Test
  void closedLoopVelocityReachesSetpoint() {
    var io = newSim(4.0, 0);
    var inputs = inputsFor(io);

    io.setVelocity(2.0);
    for (int i = 0; i < 200; i++) io.updateInputs(inputs);

    // A proportional-only controller settles slightly below the setpoint.
    assertEquals(2.0, inputs.velocityRPS, 0.1);
    assertTrue(Math.abs(inputs.appliedVoltage) <= 12.0, "output must stay within 12 volts");
  }

  @Test
  void closedLoopVelocityIsClampedToTwelveVolts() {
    var io = newSim(4.0, 0);
    var inputs = inputsFor(io);

    io.setVelocity(1000.0);
    io.updateInputs(inputs);
    assertEquals(12.0, inputs.appliedVoltage, 1e-9);

    io.setVelocity(-1000.0);
    io.updateInputs(inputs);
    assertEquals(-12.0, inputs.appliedVoltage, 1e-9);
  }

  @Test
  void voltageCommandOverridesVelocityControl() {
    var io = newSim(4.0, 0);
    var inputs = inputsFor(io);

    io.setVelocity(2.0);
    for (int i = 0; i < 200; i++) io.updateInputs(inputs);
    assertEquals(2.0, inputs.velocityRPS, 0.1);

    // Open loop at zero volts should let the roller coast down instead of holding the setpoint.
    io.setVoltage(0.0);
    for (int i = 0; i < 100; i++) io.updateInputs(inputs);
    assertEquals(0.0, inputs.appliedVoltage, 1e-9);
    assertTrue(inputs.velocityRPS < 1.0, "velocity control should be cancelled by setVoltage");
  }

  @Test
  void coastAndBrakeStopTheRoller() {
    var io = newSim(4.0, 0);
    var inputs = inputsFor(io);

    io.setVelocity(5.0);
    for (int i = 0; i < 200; i++) io.updateInputs(inputs);
    double settledVelocity = inputs.velocityRPS;
    assertEquals(5.0, settledVelocity, 0.2);

    io.coast();
    io.updateInputs(inputs);
    assertEquals(0.0, inputs.appliedVoltage, 1e-9);
    for (int i = 0; i < 50; i++) io.updateInputs(inputs);
    assertTrue(inputs.velocityRPS < settledVelocity - 1.0, "coasting roller should slow down");

    io.brake();
    io.updateInputs(inputs);
    assertEquals(0.0, inputs.appliedVoltage, 1e-9);
  }

  @Test
  void followerInputsAreFilled() {
    var io = newSim(1.0, 2);
    var inputs = inputsFor(io);

    io.updateInputs(inputs);

    assertEquals(2, io.getNumFollowers());
    assertArrayEquals(new boolean[] {true, true}, inputs.followerConnected);
    assertArrayEquals(new double[] {0.0, 0.0}, inputs.followerTempCelsius);
  }
}
