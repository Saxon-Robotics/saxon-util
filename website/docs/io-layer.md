---
title: The IO Layer
---

# The IO Layer

saxon-util uses the IO layer structure recommended by AdvantageKit. All interaction with hardware is separated from the logic of the subsystem, so that the same code can run on a real robot, in simulation, or in log replay. For a full explanation of this structure, see [IO Interfaces](https://docs.advantagekit.org/data-flow/recording-inputs/io-interfaces) in the AdvantageKit documentation.

## Structure

Each mechanism is divided into three parts:

- The **mechanism** (`Roller`, `Pivot`, or `LinearSystem`) is the class used by your subsystem. It logs inputs, sends requests to the hardware, and handles over-temperature protection.

- The **IO interface** (`RollerIO`, `PivotIO`, or `LinearSystemIO`) defines the inputs and outputs of the hardware.

- The **IO implementation** (such as `MotorIOTalonFX`) communicates with a real or simulated motor.

The following implementations are included:

| Implementation | `Roller` | `Pivot` | `LinearSystem` |
|---|---|---|---|
| [`MotorIOTalonFX`](hardware/talonfx.md) | Yes | Yes | Yes |
| [`MotorIOSparkMax`](hardware/sparkmax.md) | Yes | Yes | Yes |
| [`RollerIOSim`](hardware/simulation.md#roller) | Yes | No | No |
| [`PivotIOSim`](hardware/simulation.md#pivot) | No | Yes | No |
| [`LinearSystemIOSim`](hardware/simulation.md#elevator) | No | No | Yes |

## Selecting an Implementation

Select the IO implementation based on the current mode of the robot, then pass it to the mechanism:

```java
RollerIO io =
    switch (Constants.currentMode) {
      // Real robot, instantiate hardware IO implementation
      case REAL -> new MotorIOTalonFX.Builder(canBus, 1, talonConfig).build();

      // Sim robot, instantiate physics sim IO implementation
      case SIM -> new RollerIOSim(DCMotor.getKrakenX60(1), constraints, 0.3, 0.0, 0);

      // Replayed robot, disable IO implementation
      case REPLAY -> new RollerIO() {};
    };

Roller roller = new Roller("Intake", io);
```

## Log Replay

During replay, AdvantageKit provides the inputs from the log file, so no hardware implementation is needed. Every method in the motor IO interfaces has a default implementation, which allows an empty object such as `new RollerIO() {}` to be used.

:::warning
Always read data using the methods of the mechanism, such as `roller.getVelocityRPS()`. Data that is read directly from a motor object is not logged and **cannot be replayed**.
:::

## Creating a Custom Implementation

Other motor controllers can be supported by implementing one of the IO interfaces. All data should be read in the `updateInputs` method, which is called once per loop cycle.

```java
public class RollerIOCustom implements RollerIO {
  @Override
  public void updateInputs(RollerIOInputs inputs) {
    // Read data from the motor controller
    inputs.connected = true;
    inputs.velocityRPS = 0.0;
    inputs.appliedVoltage = 0.0;
    inputs.statorCurrentAmps = 0.0;
    inputs.tempCelsius = 0.0;
  }

  @Override
  public void setVoltage(double volts) {
    // Run the motor at the specified voltage
  }

  @Override
  public void setVelocity(double rps) {
    // Run the motor at the specified velocity
  }

  @Override
  public void coast() {
    // Stop the motor in coast mode
  }

  @Override
  public void brake() {
    // Stop the motor in brake mode
  }
}
```

:::danger
The `coast()` and `brake()` methods must always be implemented. They are used by `stop()` and by over-temperature protection, and their default implementations do nothing. **The motor will not stop without them.**
:::

If the mechanism has followers, the `getNumFollowers()` method must also be implemented. It determines the size of the follower input arrays.
