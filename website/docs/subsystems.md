---
title: Subsystems
---

# Subsystems

Subsystems are the basic unit of organization in a command-based robot project. Each subsystem represents a part of the robot, such as an intake or an arm, and contains the hardware and logic needed to control it.

The `Subsystem` class in saxon-util implements the `Mechanism` interface from Commands v3, and adds methods that run at specific times. It can be used anywhere that a `Mechanism` is required.

## Creating a Subsystem

To create a subsystem, extend the `Subsystem` class and override any of the following methods:

| Method | Description |
|---|---|
| `periodic()` | Runs once per loop cycle (typically 50 Hz) |
| `enable()` | Runs once when the robot is enabled |
| `disable()` | Runs once when the robot is disabled |

```java
public class Arm extends Subsystem {
  private final Pivot pivot;

  public Arm(PivotIO io) {
    pivot = new Pivot("Arm", io);
  }

  @Override
  public void periodic() {
    pivot.periodic(); // Update and log inputs
  }

  @Override
  public void disable() {
    pivot.stop(); // Release the arm when the robot is disabled
  }
}
```

## Subsystem Manager

The `SubsystemManager` class runs the methods above. Subsystems are registered automatically when they are created, but the manager must be updated in the `robotPeriodic()` method of the `Robot` class:

```java
@Override
public void robotPeriodic() {
  SubsystemManager.getInstance().periodic();
  Scheduler.getDefault().run();
}
```

:::note
The `enable()` and `disable()` methods are called using commands. They will not run unless the scheduler is also running.
:::

The manager can also be used to check whether the robot is enabled:

```java
boolean enabled = SubsystemManager.getInstance().isRobotEnabled();
```

## Command Factories

The `Subsystem` class includes the `startEnd`, `runEnd`, and `startRun` factories. Commands created with these methods automatically require the subsystem.

```java
public Command stow() {
  return runEnd(() -> pivot.runPosition(Degrees.of(0)), pivot::stop).named("Stow");
}
```

See [Commands](commands.md) for a description of each factory.
