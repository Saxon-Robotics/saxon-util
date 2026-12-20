package org.saxonrobotics.saxonutil.lib.io.motors.pivot;

import static org.junit.jupiter.api.Assertions.*;
import static org.wpilib.units.Units.Degrees;
import static org.wpilib.units.Units.Rotations;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.saxonrobotics.saxonutil.lib.io.motors.MotorIO;
import org.wpilib.hardware.hal.HAL;
import org.wpilib.math.system.DCMotor;

class PivotIOSimTest {
  private static final double MOI = 0.05; // kg * m^2
  private static final double ARM_LENGTH = 0.5; // Meters
  private static final double MIN_ANGLE = Math.toRadians(-90);
  private static final double MAX_ANGLE = Math.toRadians(90);

  @BeforeAll
  static void initializeHal() {
    HAL.initialize();
  }

  private static PivotIOSim newSim(double kP, double kD, double startingAngleRads) {
    return new PivotIOSim(
        DCMotor.getKrakenX60(1),
        new MotorIO.RotationalMechanismConstraints(
            1.0, MOI, ARM_LENGTH, MIN_ANGLE, MAX_ANGLE, startingAngleRads),
        kP,
        kD,
        0);
  }

  @Test
  void reportsStartingAngleInDegrees() {
    var io = newSim(120.0, 15.0, Math.toRadians(45));
    var inputs = new PivotIO.PivotIOInputs();

    io.updateInputs(inputs);

    assertEquals(45.0, inputs.positionDeg, 0.5);
  }

  @Test
  void resetPositionUsesTheRequestedAngle() {
    var io = newSim(120.0, 15.0, 0.0);
    var inputs = new PivotIO.PivotIOInputs();

    io.resetPosition(Degrees.of(30));
    io.updateInputs(inputs);
    assertEquals(30.0, inputs.positionDeg, 0.5);

    io.resetPosition(Rotations.of(0.25));
    io.updateInputs(inputs);
    assertEquals(90.0, inputs.positionDeg, 0.5);
  }

  @Test
  void positionControlMovesToSetpoint() {
    var io = newSim(120.0, 15.0, 0.0);
    var inputs = new PivotIO.PivotIOInputs();

    io.setPosition(Degrees.of(80));
    for (int i = 0; i < 500; i++) io.updateInputs(inputs);

    assertEquals(80.0, inputs.positionDeg, 3.0);
    assertTrue(Math.abs(inputs.appliedVoltage) <= 12.0, "output must stay within 12 volts");
  }

  @Test
  void positionControlClampsAtAngleLimits() {
    var io = newSim(120.0, 15.0, 0.0);
    var inputs = new PivotIO.PivotIOInputs();

    // The pivot is limited to 90 degrees, so a request for 120 degrees must stop at the limit.
    io.setPosition(Degrees.of(120));
    for (int i = 0; i < 500; i++) io.updateInputs(inputs);

    assertTrue(inputs.positionDeg <= 90.5, "pivot should not pass its maximum angle");
    assertTrue(inputs.positionDeg > 85.0, "pivot should push against its maximum angle");
  }

  @Test
  void gravityPullsTheArmDown() {
    var io = newSim(120.0, 15.0, Math.toRadians(45));
    var inputs = new PivotIO.PivotIOInputs();

    io.setVoltage(0.0);
    for (int i = 0; i < 5; i++) io.updateInputs(inputs);

    assertTrue(inputs.positionDeg < 45.0, "gravity should pull the arm toward horizontal");
    assertTrue(inputs.velocityDegPerSec < 0.0);
  }
}
