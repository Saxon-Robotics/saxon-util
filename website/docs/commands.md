---
title: Commands
---

# Commands

Commands represent actions that the robot can take. In Commands v3, commands are written using coroutines, which makes complex sequences easier to read. Many commands are much simpler, such as running a motor until a button is released.

The `Commands` class provides factories for these simple cases. They behave like the factories of the same name in Commands v2. For more information on Commands v3, refer to the [WPILib documentation](https://docs.wpilib.org).

## Available Factories

| Factory | Description | Finishes |
|---|---|---|
| `none()` | Does nothing | Immediately |
| `runOnce(action)` | Runs an action once | Immediately |
| `run(action)` | Runs an action every loop cycle | When interrupted |
| `startEnd(start, end)` | Runs one action at the start and another at the end | When interrupted |
| `runEnd(run, end)` | Runs an action every loop cycle, and another at the end | When interrupted |
| `startRun(start, run)` | Runs an action once, then another every loop cycle | When interrupted |

Except for `none()`, each factory also accepts the mechanisms required by the command:

```java
// Run the intake until interrupted
Command runIntake =
    Commands.startEnd(() -> roller.runVoltage(6.0), roller::stop, intake).named("Run Intake");
```

## Naming Commands

Every command in Commands v3 must have a name. The factories above return a builder, and the command is created by calling `named`. Other options can be added before the name:

```java
// Run the intake until the current is above 40 amps
Command intakeUntilStall =
    Commands.run(() -> roller.runVoltage(6.0), intake)
        .until(() -> roller.getStatorCurrentAmps() > 40.0)
        .whenExited(roller::stop)
        .named("Intake Until Stall");
```

The `Commands.Unnamed` class includes the same factories, but provides a default name such as `RunOnceCommand`:

```java
Command zeroPivot = Commands.Unnamed.runOnce(() -> pivot.resetPosition(Degrees.of(0)));
```

:::tip
We recommend giving each command a descriptive name. Default names are difficult to tell apart when viewing a log.
:::

## Using Factories in a Subsystem

Subsystems include their own versions of `startEnd`, `runEnd`, and `startRun`, which require the subsystem automatically. See [Command Factories](subsystems.md#command-factories).

:::warning
The `run` method inherited from WPILib's `Mechanism` interface accepts a coroutine and **does not repeat**. To run an action every loop cycle, use `runRepeatedly(action)` or `Commands.run(action, this)`.
:::
