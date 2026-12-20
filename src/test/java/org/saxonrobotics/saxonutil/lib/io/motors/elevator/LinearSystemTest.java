package org.saxonrobotics.saxonutil.lib.io.motors.elevator;

import static org.junit.jupiter.api.Assertions.*;
import static org.wpilib.units.Units.Meters;
import static org.wpilib.units.Units.Radians;
import static org.wpilib.units.Units.Rotations;

import java.util.function.Function;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.saxonrobotics.saxonutil.lib.io.motors.MotorIO;
import org.wpilib.hardware.hal.HAL;
import org.wpilib.units.measure.Angle;
import org.wpilib.units.measure.Distance;

class LinearSystemTest {
  private static int nextId;

  private static String name() {
    return "TestElevator" + nextId++;
  }

  @BeforeAll
  static void initializeHal() {
    HAL.initialize();
  }

  private static class FakeLinearSystemIO implements LinearSystemIO {
    double positionRad;
    double velocityRadPerSec;
    double appliedVoltage;
    double tempCelsius;
    int numFollowers;

    Angle lastPositionAngle;
    double lastVelocitySetpoint = Double.NaN;
    Angle lastResetAngle;
    Boolean configuredPositionControl;
    Boolean configuredVelocityControl;
    boolean brakeCalled;
    boolean coastCalled;

    @Override
    public void updateInputs(LinearSystemIOInputs inputs) {
      inputs.positionRad = positionRad;
      inputs.velocityRadPerSec = velocityRadPerSec;
      inputs.appliedVoltage = appliedVoltage;
      inputs.tempCelsius = tempCelsius;
      inputs.connected = true;
    }

    @Override
    public void setPosition(Angle angle) {
      lastPositionAngle = angle;
    }

    @Override
    public void setVelocity(double rps) {
      lastVelocitySetpoint = rps;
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
    public void coast() {
      coastCalled = true;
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

  @Test
  void constructorConfiguresIOAndDefaultsToBrake() {
    var io = new FakeLinearSystemIO();
    io.numFollowers = 2;

    var elevator = new LinearSystem.Builder(name(), io).build();

    assertEquals(Boolean.TRUE, io.configuredPositionControl);
    assertEquals(Boolean.TRUE, io.configuredVelocityControl);
    assertTrue(io.brakeCalled, "LinearSystem should brake by default");
    assertEquals(MotorIO.MotorIOMode.BRAKE, elevator.getMode());
    assertEquals(2, elevator.getFollowerConnected().length);
    assertEquals(2, elevator.getFollowerTempCelsius().length);
  }

  @Test
  void brakeModeCanBeConfigured() {
    var io = new FakeLinearSystemIO();
    var elevator = new LinearSystem.Builder(name(), io).setBrakeMode(() -> false).build();

    assertTrue(io.coastCalled);
    assertEquals(MotorIO.MotorIOMode.COAST, elevator.getMode());
  }

  @Test
  void motionConversionConvertsBetweenHeightAndAngle() {
    var io = new FakeLinearSystemIO();
    var elevator = new LinearSystem.Builder(name(), io).configureMotionConversion(2, 0.02).build();

    // 0.5 m on a 2-stage, 0.02 m radius drum is 12.5 drum radians.
    io.positionRad = 12.5;
    elevator.periodic();
    assertEquals(0.5, elevator.getHeight().in(Meters), 1e-9);
    assertEquals(12.5, elevator.getPositionRad(), 1e-9);
    assertEquals(12.5, elevator.getPosition().in(Radians), 1e-9);

    elevator.runPosition(Meters.of(0.5));
    assertEquals(12.5, io.lastPositionAngle.in(Radians), 1e-9);

    elevator.runPosition(Rotations.of(1.0));
    assertEquals(2 * Math.PI, io.lastPositionAngle.in(Radians), 1e-9);
  }

  @Test
  void angleControlWorksWithoutMotionConversion() {
    var io = new FakeLinearSystemIO();
    var elevator = new LinearSystem.Builder(name(), io).build();

    io.positionRad = 1.0;
    elevator.periodic();
    assertEquals(1.0, elevator.getPosition().in(Radians), 1e-9);

    elevator.runPosition(Radians.of(2.0));
    assertEquals(2.0, io.lastPositionAngle.in(Radians), 1e-9);
  }

  @Test
  void linearOperationsRequireMotionConversion() {
    var elevator = new LinearSystem.Builder(name(), new FakeLinearSystemIO()).build();

    assertThrows(IllegalStateException.class, elevator::getHeight);
    assertThrows(IllegalStateException.class, () -> elevator.runPosition(Meters.of(1.0)));
    assertThrows(
        IllegalStateException.class,
        () -> new LinearSystem.Builder(name(), new FakeLinearSystemIO()).enableVisualization());
  }

  @Test
  void customPositionFunctionsAreNotOverwrittenByConfigureMotionConversion() {
    var io = new FakeLinearSystemIO();
    Function<Distance, Angle> distanceToAngle = distance -> Rotations.of(2.0);
    Function<Angle, Distance> angleToDistance = angle -> Meters.of(3.0);

    var elevator =
        new LinearSystem.Builder(name(), io)
            .useCustomPositionFunctions(distanceToAngle, angleToDistance)
            .configureMotionConversion(2, 0.02)
            .build();

    elevator.periodic();
    assertEquals(3.0, elevator.getHeight().in(Meters), 1e-9);

    elevator.runPosition(Meters.of(1.0));
    assertEquals(2.0, io.lastPositionAngle.in(Rotations), 1e-9);
  }

  @Test
  void runVelocityPassesThroughAndUpdatesMode() {
    var io = new FakeLinearSystemIO();
    var elevator = new LinearSystem.Builder(name(), io).build();

    elevator.runVelocity(3.5);

    assertEquals(3.5, io.lastVelocitySetpoint, 1e-9);
    assertEquals(MotorIO.MotorIOMode.VELOCITY_CONTROL, elevator.getMode());
  }

  @Test
  void resetPositionPassesAngleToIO() {
    var io = new FakeLinearSystemIO();
    var elevator = new LinearSystem.Builder(name(), io).build();

    elevator.resetPosition(Rotations.of(0.25));
    assertEquals(0.25, io.lastResetAngle.in(Rotations), 1e-9);
  }

  @Test
  void criticalTemperatureBlocksCommands() {
    var io = new FakeLinearSystemIO();
    var elevator = new LinearSystem.Builder(name(), io).build();

    io.tempCelsius = 80.0;
    elevator.periodic();
    assertTrue(elevator.isTempCritical());

    io.lastPositionAngle = null;
    elevator.runPosition(Rotations.of(1.0));
    assertNull(io.lastPositionAngle, "hot elevator should ignore position requests");
    elevator.runVelocity(1.0);
    assertTrue(Double.isNaN(io.lastVelocitySetpoint), "hot elevator should ignore velocity");

    io.tempCelsius = 50.0;
    elevator.periodic();
    assertFalse(elevator.isTempCritical());
    elevator.runVelocity(1.0);
    assertEquals(1.0, io.lastVelocitySetpoint, 1e-9);
  }

  @Test
  void visualizationRunsWhenConfigured() {
    var io = new FakeLinearSystemIO();
    io.positionRad = 5.0;
    var elevator =
        new LinearSystem.Builder(name(), io)
            .configureMotionConversion(2, 0.02)
            .enableVisualization()
            .build();

    assertDoesNotThrow(elevator::periodic);
    assertDoesNotThrow(elevator::getHeight);
  }
}
