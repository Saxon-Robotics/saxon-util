package org.saxonrobotics.saxonutil.lib.io.motors.pivot;

import static org.junit.jupiter.api.Assertions.*;
import static org.wpilib.units.Units.Degrees;
import static org.wpilib.units.Units.DegreesPerSecond;
import static org.wpilib.units.Units.Rotations;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.saxonrobotics.saxonutil.lib.io.motors.MotorIO;
import org.saxonrobotics.saxonutil.lib.io.sensors.encoder.EncoderIO;
import org.wpilib.hardware.hal.HAL;
import org.wpilib.math.geometry.Translation3d;
import org.wpilib.units.measure.Angle;

class PivotTest {
  private static int nextId;

  private static String name() {
    return "TestPivot" + nextId++;
  }

  @BeforeAll
  static void initializeHal() {
    HAL.initialize();
  }

  private static class FakePivotIO implements PivotIO {
    double positionDeg;
    double velocityDegPerSec;
    double appliedVoltage;
    double tempCelsius;
    int numFollowers;

    int lastPositionSlot = -1;
    Angle lastPositionAngle;
    Angle lastResetAngle;
    Boolean configuredPositionControl;
    Boolean configuredVelocityControl;
    boolean brakeCalled;

    @Override
    public void updateInputs(PivotIOInputs inputs) {
      inputs.positionDeg = positionDeg;
      inputs.velocityDegPerSec = velocityDegPerSec;
      inputs.appliedVoltage = appliedVoltage;
      inputs.tempCelsius = tempCelsius;
      inputs.connected = true;
    }

    @Override
    public void setPosition(Angle angle) {
      setPosition(0, angle);
    }

    @Override
    public void setPosition(int slot, Angle angle) {
      lastPositionSlot = slot;
      lastPositionAngle = angle;
    }

    @Override
    public void resetPosition(Angle angle) {
      lastResetAngle = angle;
    }

    @Override
    public void brake() {
      brakeCalled = true;
    }

    @Override
    public int getNumFollowers() {
      return numFollowers;
    }

    @Override
    public void configure(boolean positionControl, boolean velocityControl) {
      configuredPositionControl = positionControl;
      configuredVelocityControl = velocityControl;
    }
  }

  private static class FakeEncoderIO implements EncoderIO {
    int updates;

    @Override
    public void updateInputs(EncoderIOInputs inputs) {
      updates++;
      inputs.connected = true;
      inputs.absolutePosition = Rotations.of(0.5);
    }
  }

  @Test
  void constructorConfiguresIO() {
    var io = new FakePivotIO();
    var pivot = new Pivot(name(), io, null, () -> true);

    assertEquals(Boolean.TRUE, io.configuredPositionControl);
    assertEquals(Boolean.FALSE, io.configuredVelocityControl);
    assertTrue(io.brakeCalled);
    assertEquals(MotorIO.MotorIOMode.BRAKE, pivot.getMode());
  }

  @Test
  void runPositionPassesAngleAndSlotToIO() {
    var io = new FakePivotIO();
    var pivot = new Pivot(name(), io, null, () -> true);

    pivot.runPosition(Degrees.of(45));
    assertEquals(0, io.lastPositionSlot);
    assertEquals(45.0, io.lastPositionAngle.in(Degrees), 1e-9);
    assertEquals(MotorIO.MotorIOMode.POSITION_CONTROL, pivot.getMode());

    pivot.runPosition(2, Rotations.of(0.25));
    assertEquals(2, io.lastPositionSlot);
    assertEquals(90.0, io.lastPositionAngle.in(Degrees), 1e-9);
  }

  @Test
  void resetPositionPassesAngleToIO() {
    var io = new FakePivotIO();
    var pivot = new Pivot(name(), io, null, () -> true);

    pivot.resetPosition(Degrees.of(12));
    assertEquals(12.0, io.lastResetAngle.in(Degrees), 1e-9);
  }

  @Test
  void reportsPositionAndVelocityInDegrees() {
    var io = new FakePivotIO();
    io.positionDeg = 30.0;
    io.velocityDegPerSec = -15.0;
    var pivot = new Pivot(name(), io, null, () -> true);

    pivot.periodic();

    assertEquals(30.0, pivot.getPositionDeg(), 1e-9);
    assertEquals(30.0, pivot.getPosition().in(Degrees), 1e-9);
    assertEquals(-15.0, pivot.getVelocityDegPerSec(), 1e-9);
    assertEquals(-15.0, pivot.getVelocity().in(DegreesPerSecond), 1e-9);
  }

  @Test
  void criticalTemperatureBlocksPositionRequests() {
    var io = new FakePivotIO();
    var pivot = new Pivot(name(), io, null, () -> true);

    io.tempCelsius = 80.0;
    pivot.periodic();
    assertTrue(pivot.isTempCritical());

    io.lastPositionAngle = null;
    pivot.runPosition(Degrees.of(45));
    assertNull(io.lastPositionAngle, "hot pivot should ignore position requests");
  }

  @Test
  void absolutePositionRequiresEncoder() {
    var io = new FakePivotIO();
    var pivot = new Pivot(name(), io, null, () -> true);

    assertThrows(IllegalStateException.class, pivot::getAbsolutePosition);
  }

  @Test
  void absolutePositionReadsFromEncoder() {
    var encoder = new FakeEncoderIO();
    var pivot = new Pivot(name(), new FakePivotIO(), encoder, () -> true);

    Angle position = pivot.getAbsolutePosition(true);
    assertEquals(0.5, position.in(Rotations), 1e-9);
    assertEquals(1, encoder.updates);
    assertTrue(pivot.isEncoderConnected());

    // A cached read should not refresh the encoder.
    pivot.getAbsolutePosition(false);
    assertEquals(1, encoder.updates);
  }

  @Test
  void visualizationHandlesNullOffset() {
    var io = new FakePivotIO();
    var pivot = new Pivot(name(), io, null, () -> true);

    assertSame(pivot, pivot.enableVisualization(false, null));
    assertDoesNotThrow(pivot::periodic);

    assertSame(pivot, pivot.enableVisualization(true, () -> new Translation3d(0, 0, 0.1), null));
    assertDoesNotThrow(pivot::periodic);
  }
}
