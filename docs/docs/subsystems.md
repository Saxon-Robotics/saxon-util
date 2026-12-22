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
public class Trader extends Subsystem {
  private final Roller roller;

  private final Alert beltsDisconnectedAlert =
      new Alert("Trader/BeltsDisconnected", "Trader belts motor disconnected.", Alert.Level.HIGH);
  private final Alert rollerDisconnectedAlert =
      new Alert("Trader/RollerDisconnected", "Trader roller motor disconnected.", Alert.Level.HIGH);

  public Trader() {
    RollerIO io =
        switch (Constants.currentMode) {
          case REAL ->
              new MotorIOTalonFX.Builder(
                      Constants.CANConstants.TRADER,
                      Constants.CANConstants.TRADER_BELTS,
                      TraderConstants.MOTOR_CONFIG)
                  .addFollower(Constants.CANConstants.TRADER_ROLLER, MotorAlignmentValue.Opposed)
                  .build();
          case SIM ->
              new RollerIOSim(
                  DCMotor.getKrakenX60(2),
                  new MotorIO.RotationalMechanismConstraints(1, TraderConstants.MOI, 0, 0, 0, 0),
                  0.5,
                  0,
                  1);
          case REPLAY -> RollerIO.replay(1);
        };
    roller = new Roller("Trader", io, () -> true);
  }

  @Override
  public void periodic() {
    roller.periodic(); // Update and log inputs
    beltsDisconnectedAlert.set(!roller.isConnected());
    rollerDisconnectedAlert.set(!roller.getFollowerConnected()[0]);
  }

  public Command eject() {
    return startEnd(() -> roller.runVelocity(TraderConstants.RPS), roller::stop)
        .named("Trader Eject");
  }

  public Command reverse() {
    return startEnd(() -> roller.runVelocity(-TraderConstants.RPS), roller::stop)
        .named("Trader Reverse");
  }
}
```

For a complete guide, see [Your First Subsystem](getting-started.mdx).

Subsystems are created in the constructor of the `Robot` class and stored in public fields. Each [opmode](getting-started.mdx#step-5-creating-the-opmodes) then uses these fields to bind commands:

```java
public class Robot extends LoggedOpModeRobot {
  public final Elevator elevator;
  public final Arm arm;
  public final Gripper gripper;

  public Robot() {
    // Configure and start the logger here

    elevator = new Elevator();
    arm = new Arm(elevator::getPositionMeters);
    gripper = new Gripper();
  }
}
```

## Enabling and Disabling

The `enable()` and `disable()` methods are useful for changing the behavior of a mechanism when it is not in use. For example, an arm can be released when the robot is disabled, so that it can be moved by hand:

```java
@Override
public void enable() {
  pivot.stop(); // Brake
}

@Override
public void disable() {
  pivot.stop(); // Coast
}
```

A `Pivot` selects brake or coast mode based on whether the robot is enabled. See [Neutral Mode](mechanisms/common.md#neutral-mode) for more information.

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
public Command eject() {
  return startEnd(() -> roller.runVoltage(GripperConstants.VOLTAGE), roller::stop)
      .named("Gripper Eject");
}
```

See [Commands](commands.md) for a description of each factory.
