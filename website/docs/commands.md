---
title: Commands
---

# Commands

Commands v3 uses coroutines. The `Commands` class brings back the short factory methods from Commands v2 for simple cases.

| Factory | Behavior | Ends by itself |
|---|---|---|
| `none()` | Does nothing | Yes |
| `runOnce(action)` | Runs once | Yes |
| `run(action)` | Runs every loop | No |
| `startEnd(start, end)` | Runs `start` once, waits, then runs `end` on exit | No |
| `runEnd(run, end)` | Runs `run` every loop, then `end` on exit | No |
| `startRun(start, run)` | Runs `start` once, then `run` every loop | No |

Except for `none()`, pass the mechanisms the command requires as the last arguments:

```java
Command spin = Commands.startEnd(() -> roller.runVoltage(6), roller::stop, intake).named("Spin");
```

## Naming

Commands v3 requires every command to have a name. The factories return a builder, and `named(...)` finishes it. Before that you can add other options:

```java
Command timed =
    Commands.run(() -> roller.runVoltage(6), intake)
        .until(() -> roller.getStatorCurrentAmps() > 40)
        .whenExited(roller::stop)
        .named("Run Until Stall");
```

`Commands.Unnamed` has the same factories with a generic name filled in, such as `StartEndCommand`:

```java
Command zero = Commands.Unnamed.runOnce(() -> pivot.resetPosition(Degrees.of(0)));
```

Real names are easier to follow in logs, so use `Unnamed` only for small things.

## Inside a subsystem

[`Subsystem`](subsystems.md#command-factories) has its own `startEnd`, `runEnd` and `startRun`, which add the requirement for you.

WPILib's `Mechanism` also has a `run` method, but it takes a coroutine and doesn't repeat by itself. To run an action every loop, use WPILib's `runRepeatedly(action)` or `Commands.run(action, this)`.
