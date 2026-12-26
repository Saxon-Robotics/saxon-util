package org.saxonrobotics.saxonutil.lib.io.motors.roller;

import static org.junit.jupiter.api.Assertions.*;
import static org.wpilib.units.Units.RotationsPerSecond;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.saxonrobotics.saxonutil.lib.io.motors.MotorIO;
import org.wpilib.hardware.hal.HAL;

class RollerTest {
  private static int nextId;

  private static String name() {
    return "TestRoller" + nextId++;
  }

  @BeforeAll
  static void initializeHal() {
    HAL.initialize();
  }

  private static class FakeRollerIO implements RollerIO {
    double velocityRPS;
    double appliedVoltage;
    double tempCelsius;
    double followerTempCelsius = Double.NaN;
    boolean connected = true;
    int numFollowers;

    double lastVelocitySetpoint = Double.NaN;
    double lastVoltage = Double.NaN;
    boolean brakeCalled;
    boolean coastCalled;
    Boolean configuredPositionControl;
    Boolean configuredVelocityControl;

    @Override
    public void updateInputs(RollerIOInputs inputs) {
      inputs.velocityRPS = velocityRPS;
      inputs.appliedVoltage = appliedVoltage;
      inputs.tempCelsius = tempCelsius;
      inputs.connected = connected;
      for (int i = 0; i < inputs.followerTempCelsius.length; i++) {
        inputs.followerConnected[i] = true;
        inputs.followerTempCelsius[i] =
            Double.isNaN(followerTempCelsius) ? tempCelsius : followerTempCelsius;
      }
    }

    @Override
    public void setVelocity(double rps) {
      lastVelocitySetpoint = rps;
    }

    @Override
    public void setVoltage(double volts) {
      lastVoltage = volts;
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
  void constructorConfiguresIOAndSizesFollowerInputs() {
    var io = new FakeRollerIO();
    io.numFollowers = 2;

    var roller = new Roller(name(), io, () -> true);

    assertEquals(Boolean.FALSE, io.configuredPositionControl);
    assertEquals(Boolean.TRUE, io.configuredVelocityControl);
    assertEquals(2, roller.getFollowerConnected().length);
    assertEquals(2, roller.getFollowerTempCelsius().length);
    // The constructor applies the neutral mode immediately.
    assertTrue(io.brakeCalled);
    assertEquals(MotorIO.MotorIOMode.BRAKE, roller.getMode());
  }

  @Test
  void runVelocityPassesThroughAndUpdatesMode() {
    var io = new FakeRollerIO();
    var roller = new Roller(name(), io);

    roller.runVelocity(5.5);

    assertEquals(5.5, io.lastVelocitySetpoint, 1e-9);
    assertEquals(MotorIO.MotorIOMode.VELOCITY_CONTROL, roller.getMode());

    io.velocityRPS = 4.0;
    roller.periodic();
    assertEquals(4.0, roller.getVelocityRPS(), 1e-9);
    assertEquals(4.0, roller.getVelocity().in(RotationsPerSecond), 1e-9);
  }

  @Test
  void runVoltagePassesThroughAndUpdatesMode() {
    var io = new FakeRollerIO();
    var roller = new Roller(name(), io);

    roller.runVoltage(3.5);

    assertEquals(3.5, io.lastVoltage, 1e-9);
    assertEquals(MotorIO.MotorIOMode.VOLTAGE_CONTROL, roller.getMode());
  }

  @Test
  void stopUsesBrakeSupplier() {
    var brakeIO = new FakeRollerIO();
    var brakingRoller = new Roller("Braking", brakeIO, () -> true);
    brakeIO.coastCalled = false;
    brakingRoller.stop();
    assertTrue(brakeIO.brakeCalled);
    assertFalse(brakeIO.coastCalled);
    assertEquals(MotorIO.MotorIOMode.BRAKE, brakingRoller.getMode());

    var coastIO = new FakeRollerIO();
    var coastingRoller = new Roller("Coasting", coastIO, () -> false);
    coastIO.brakeCalled = false;
    coastingRoller.stop();
    assertTrue(coastIO.coastCalled);
    assertFalse(coastIO.brakeCalled);
    assertEquals(MotorIO.MotorIOMode.COAST, coastingRoller.getMode());
  }

  @Test
  void criticalTemperatureBlocksCommands() {
    var io = new FakeRollerIO();
    var roller = new Roller(name(), io);

    io.tempCelsius = 80.0;
    roller.periodic();
    assertTrue(roller.isTempCritical());

    roller.runVelocity(5.0);
    assertTrue(Double.isNaN(io.lastVelocitySetpoint), "hot motor should ignore velocity requests");
    roller.runVoltage(6.0);
    assertTrue(Double.isNaN(io.lastVoltage), "hot motor should ignore voltage requests");

    io.tempCelsius = 50.0;
    roller.periodic();
    assertFalse(roller.isTempCritical());

    roller.runVelocity(5.0);
    assertEquals(5.0, io.lastVelocitySetpoint, 1e-9);
  }

  @Test
  void temperatureThresholdsMatchWarningAndFaultLevels() {
    var io = new FakeRollerIO();
    var roller = new Roller(name(), io);

    io.tempCelsius = 65.0;
    roller.periodic();
    assertFalse(roller.isTempCritical(), "65 C should only warn, not disable the motor");

    io.tempCelsius = 76.0;
    roller.periodic();
    assertTrue(roller.isTempCritical());
  }

  @Test
  void followerTemperatureCanTriggerCriticalState() {
    var io = new FakeRollerIO();
    io.numFollowers = 1;
    var roller = new Roller(name(), io);

    io.tempCelsius = 30.0;
    io.followerTempCelsius = 80.0;
    roller.periodic();

    assertTrue(roller.isTempCritical(), "a hot follower should disable the mechanism");
  }

  @Test
  void nanLeaderTemperatureIsIgnored() {
    var io = new FakeRollerIO();
    io.numFollowers = 1;
    io.tempCelsius = Double.NaN;
    io.followerTempCelsius = 40.0;
    var roller = new Roller(name(), io);

    roller.periodic();

    assertFalse(roller.isTempCritical(), "NaN temperature should be ignored");
    roller.runVoltage(6.0);
    assertEquals(6.0, io.lastVoltage, 1e-9);

    io.followerTempCelsius = 80.0;
    roller.periodic();
    assertTrue(roller.isTempCritical(), "NaN leader should not mask a hot follower");
  }

  @Test
  void nanFollowerTemperatureIsIgnored() {
    var io =
        new FakeRollerIO() {
          @Override
          public void updateInputs(RollerIOInputs inputs) {
            super.updateInputs(inputs);
            inputs.followerTempCelsius[0] = Double.NaN;
          }
        };
    io.numFollowers = 1;
    io.tempCelsius = 30.0;
    var roller = new Roller(name(), io);

    roller.periodic();

    assertFalse(roller.isTempCritical(), "NaN follower temperature should be ignored");
  }

  @Test
  void readsLoggedInputs() {
    var io = new FakeRollerIO();
    var roller = new Roller(name(), io);

    io.appliedVoltage = 7.0;
    io.tempCelsius = 40.0;
    io.connected = false;
    roller.periodic();

    assertEquals(7.0, roller.getAppliedVoltage(), 1e-9);
    assertEquals(40.0, roller.getTempCelsius(), 1e-9);
    assertFalse(roller.isConnected());
  }
}
