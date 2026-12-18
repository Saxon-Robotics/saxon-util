---
title: Subsystems
---

# Subsystems

`Subsystem` is a base class that adds three methods to a Commands v3 `Mechanism`. Override the ones you need:

| Method | When it runs |
|---|---|
| `periodic()` | Every loop, normally 50 times a second |
| `enable()` | When the robot is enabled |
| `disable()` | When the robot is disabled |

```java
public class Arm extends Subsystem {
  private final Pivot pivot;

  public Arm(PivotIO io) {
    pivot = new Pivot("Arm", io);
  }

  @Override
  public void periodic() {
    pivot.periodic();
  }

  @Override
  public void disable() {
    pivot.stop();
  }
}
```

## SubsystemManager

Subsystems register themselves with `SubsystemManager` when they're constructed. You only need to call its `periodic()` from your robot class, before the scheduler:

```java
@Override
public void robotPeriodic() {
  SubsystemManager.getInstance().periodic();
  Scheduler.getDefault().run();
}
```

`enable()` and `disable()` run as commands, so they also need the scheduler to be running.

`SubsystemManager.getInstance().isRobotEnabled()` tells you whether the robot is enabled.

## Command factories

`Subsystem` has `startEnd`, `runEnd` and `startRun` methods that require the subsystem automatically:

```java
public Command stow() {
  return runEnd(() -> pivot.runPosition(Degrees.of(0)), pivot::stop).named("Stow");
}
```

See [Commands](commands.md) for what each one does.
