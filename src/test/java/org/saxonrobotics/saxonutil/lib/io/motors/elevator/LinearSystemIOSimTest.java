package org.saxonrobotics.saxonutil.lib.io.motors.elevator;

import static org.junit.jupiter.api.Assertions.*;
import static org.wpilib.units.Units.*;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.saxonrobotics.saxonutil.lib.io.motors.MotorIO;
import org.wpilib.hardware.hal.HAL;
import org.wpilib.math.controller.ElevatorFeedforward;
import org.wpilib.math.controller.PIDController;
import org.wpilib.math.system.DCMotor;
import org.wpilib.math.util.Units;

class LinearSystemIOSimTest {
  @BeforeAll
  static void initializeHal() {
    HAL.initialize();
  }

  @Test
  void positionUnits() {
    var io =
        new LinearSystemIOSim(
                DCMotor.getKrakenX60(2),
                new MotorIO.LinearMechanismConstraints(9.0, 5.0, 0.02, 2, 0.0, 0.5),
                50.0,
                0.0,
                1)
            .withProfiledPID(2.0, 10.0);
    var inputs = new LinearSystemIO.LinearSystemIOInputs();
    // 0.5 m on a 2-stage, 0.02 m radius drum = 12.5 drum rad
    io.setPosition(Radians.of(12.5));
    for (int i = 0; i < 200; i++) io.updateInputs(inputs);
    assertEquals(12.5, inputs.positionRad, 0.2);
    assertEquals(0.5, inputs.positionRad * 0.02 * 2, 0.01);
    assertEquals(0.0, inputs.velocityRadPerSec, 0.1);

    // The simulated carriage is limited to 0.5 m, which is 12.5 drum rad.
    // A request for 0.6 m (15 drum rad) clamps at the upper limit.
    io.setPosition(Radians.of(15.0));
    for (int i = 0; i < 200; i++) io.updateInputs(inputs);
    assertEquals(12.5, inputs.positionRad, 0.1);

    // Reset position to 1 drum rotation
    io.resetPosition(Rotations.of(1.0));
    io.setVoltage(0.0);
    io.updateInputs(inputs);
    assertEquals(2 * Math.PI, inputs.positionRad, 0.1);
  }

  @Test
  void velocityControl() {
    DCMotor motor = DCMotor.getKrakenX60(2);
    double mass = 5.0;
    double drumRadius = 0.02;
    double stages = 2;
    double gearing = 9.0;
    double effectiveRadius = drumRadius * stages;
    double kg = mass * 9.80665 * effectiveRadius / gearing / motor.Kt * motor.R;
    double kv = 1.0 / motor.Kv * gearing / effectiveRadius;
    var io =
        new LinearSystemIOSim(
                motor,
                new MotorIO.LinearMechanismConstraints(
                    gearing, mass, drumRadius, (int) stages, 0.0, 1.0),
                0.5,
                0.0,
                1,
                new PIDController(0.5, 0.0, 0.0))
            .withFeedforward(new ElevatorFeedforward(0.0, kg, kv, 0.0));
    var inputs = new LinearSystemIO.LinearSystemIOInputs();
    io.setVelocity(0.5);
    for (int i = 0; i < 50; i++) io.updateInputs(inputs);
    double rps = Units.radiansToRotations(inputs.velocityRadPerSec);
    assertTrue(inputs.positionRad > 0, "position should increase");
    assertEquals(0.5, rps, 0.05);
  }

  @Test
  void resetsControllersOnOpenLoopAndResetPosition() {
    var io =
        new LinearSystemIOSim(
                DCMotor.getKrakenX60(2),
                new MotorIO.LinearMechanismConstraints(9.0, 5.0, 0.02, 2, 0.0, 0.5),
                50.0,
                0.0,
                1)
            .withProfiledPID(2.0, 10.0);
    var inputs = new LinearSystemIO.LinearSystemIOInputs();

    // Move to 10 rad, then switch to open-loop and reset to 2 rad
    io.setPosition(Radians.of(10.0));
    for (int i = 0; i < 100; i++) io.updateInputs(inputs);
    io.setVoltage(0.0);
    io.resetPosition(Rotations.of(0.5));
    io.updateInputs(inputs);
    assertEquals(Math.PI, inputs.positionRad, 0.1);

    // Re-entering position control at the reset position should hold near 0.5 rot without jumping
    io.setPosition(Rotations.of(0.5));
    io.updateInputs(inputs);
    assertEquals(Math.PI, inputs.positionRad, 0.15);
  }

  @Test
  void velocityControlIsDisabledWithoutController() {
    var io =
        new LinearSystemIOSim(
            DCMotor.getKrakenX60(2),
            new MotorIO.LinearMechanismConstraints(9.0, 5.0, 0.02, 2, 0.0, 0.5),
            0.5,
            0.0,
            1);
    var inputs = new LinearSystemIO.LinearSystemIOInputs();
    io.setVelocity(5.0);
    for (int i = 0; i < 50; i++) io.updateInputs(inputs);
    assertEquals(0.0, inputs.positionRad, 1e-6);
    assertEquals(0.0, inputs.velocityRadPerSec, 1e-6);
  }

  @Test
  void positionControlWithoutProfile() {
    var io =
        new LinearSystemIOSim(
            DCMotor.getKrakenX60(2),
            new MotorIO.LinearMechanismConstraints(9.0, 5.0, 0.02, 2, 0.0, 0.5),
            50.0,
            0.0,
            1);
    var inputs = new LinearSystemIO.LinearSystemIOInputs();
    // 1 rotation = 2 pi drum radians, which is below the 0.5 m (12.5 rad) upper limit.
    io.setPosition(Rotations.of(1.0));
    for (int i = 0; i < 200; i++) io.updateInputs(inputs);
    assertEquals(2 * Math.PI, inputs.positionRad, 0.2);
    assertEquals(0.0, inputs.velocityRadPerSec, 0.1);
  }

  @Test
  void rejectsInvalidConstraints() {
    assertThrows(
        IllegalArgumentException.class,
        () -> new MotorIO.LinearMechanismConstraints(9.0, 5.0, 0.02, 0, 0.0, 0.5));
    assertThrows(
        IllegalArgumentException.class,
        () -> new MotorIO.LinearMechanismConstraints(9.0, 5.0, 0.0, 1, 0.0, 0.5));
  }
}
