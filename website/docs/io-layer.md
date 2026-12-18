---
title: The IO layer
---

# The IO layer

saxon-util follows AdvantageKit's IO pattern. Subsystem logic talks to an interface, and each kind of hardware implements that interface.

| Layer | Examples | Job |
|---|---|---|
| Mechanism | `Roller`, `Pivot`, `LinearSystem` | What your subsystem uses. Logs inputs and handles safety. |
| IO interface | `RollerIO`, `PivotIO`, `LinearSystemIO` | Defines what the hardware can do. |
| IO implementation | `MotorIOTalonFX`, `MotorIOSparkMax`, `RollerIOSim` | Talks to a real or simulated motor. |

`MotorIOTalonFX` and `MotorIOSparkMax` each implement all three motor interfaces, so the same class works for a roller, a pivot or an elevator. Simulation has one class per mechanism, because the physics differ.

## Choosing an implementation

Create the IO object for the current mode, then pass it to the mechanism:

```java
RollerIO io =
    switch (Constants.currentMode) {
      case REAL -> new MotorIOTalonFX.Builder(canBus, 1, talonConfig).build();
      case SIM -> new RollerIOSim(DCMotor.getKrakenX60(1), constraints, 0.3, 0.0, 0);
      case REPLAY -> new RollerIO() {};
    };

Roller roller = new Roller("Intake", io);
```

The rest of the subsystem is the same for all hardware, except that a SPARK MAX [needs the gear ratio applied](hardware/sparkmax.md#gear-ratios).

## Replay

Every method on the motor IO interfaces has a default body that does nothing, so `new RollerIO() {}` is a working placeholder. In replay, AdvantageKit fills in the inputs from the log file.

For replay to be accurate, read sensor data through the mechanism (`roller.getVelocityRPS()`) and never straight from the motor object. Values that bypass the IO layer aren't logged.

## Custom hardware

To support another motor controller, implement the interface you need. Read from the device only in `updateInputs`:

```java
public class MyRollerIO implements RollerIO {
  @Override
  public void updateInputs(RollerIOInputs inputs) {
    inputs.connected = true;
    inputs.velocityRPS = 0.0; // read from your device
    inputs.appliedVoltage = 0.0;
  }

  @Override
  public void setVoltage(double volts) {
    // send to your device
  }

  @Override
  public void setVelocity(double rps) {
    // send to your device
  }

  @Override
  public void coast() {
    // stop, letting the motor spin freely
  }

  @Override
  public void brake() {
    // stop, holding the motor still
  }
}
```

:::danger
Always implement `coast()` and `brake()`. `stop()` and over-temperature protection rely on them, and their defaults do nothing, so without them **the motor won't stop**.
:::

If you have followers, override `getNumFollowers()` too. It sets the size of the follower input arrays.
