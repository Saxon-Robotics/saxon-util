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
// Run the trader until interrupted
Command traderEject =
    Commands.startEnd(() -> roller.runVelocity(TraderConstants.RPS), roller::stop, trader)
        .named("Trader Eject");
```

## Naming Commands

Every command in Commands v3 must have a name. The factories above return a builder, and the command is created by calling `named`. Other options can be added before the name:

```java
// Run the gripper until the current is above 10 amps
Command intakeUntilStall =
    Commands.run(() -> roller.runVoltage(-GripperConstants.VOLTAGE), gripper)
        .until(() -> roller.getStatorCurrentAmps() > 10.0)
        .whenExited(roller::stop)
        .named("Intake Until Stall");
```

The `Commands.Unnamed` class includes the same factories, but provides a default name such as `RunOnceCommand`:

```java
Command zeroElevator =
    Commands.Unnamed.runOnce(() -> linearSystem.resetPosition(Rotations.of(0)), elevator);
```

:::tip
We recommend giving each command a descriptive name. Default names are difficult to tell apart when viewing a log.
:::

## Combining Subsystems

Commands that use several subsystems can be placed in a `Superstructure` class. Each subsystem provides its own simple commands, which are then combined into sequences and groups. Use `andThen` and `alongWith` for simple combinations, or a coroutine when the timing between subsystems matters:

```java
package first.robot.commands;

import static org.wpilib.units.Units.Seconds;

import first.robot.subsystems.arm.Arm;
import first.robot.subsystems.elevator.Elevator;
import first.robot.subsystems.gripper.Gripper;
import org.wpilib.command3.Command;

public final class Superstructure {
  /** Stows the elevator, then lowers the arm while running the gripper. */
  public static Command intakeFromGround(Elevator elevator, Arm arm, Gripper gripper) {
    Command lowerAndIntake = arm.ground().alongWith(gripper.intake()).named("Lower and Intake");
    return elevator.stow().andThen(lowerAndIntake).named("Ground Intake");
  }

  /** Moves the arm to its scoring position, then ejects the game piece. */
  public static Command outtake(Arm arm, Gripper gripper) {
    return Command.requiring(arm, gripper)
        .executing(
            coroutine -> {
              // Start moving the arm, and continue without waiting for the command to finish
              coroutine.fork(arm.outtake());

              // Wait up to one second for the arm to reach its setpoint
              coroutine.waitUntil(arm::hasReachedSetpoint, Seconds.of(1.0));

              // Run the gripper until interrupted
              coroutine.await(gripper.eject());
            })
        .named("Gripper Outtake");
  }
}
```

The combined commands are bound to buttons in the same way as any other command:

```java
operatorController
    .rightBumper()
    .whileTrue(Superstructure.intakeFromGround(elevator, arm, gripper));
operatorController.y().whileTrue(Superstructure.outtake(arm, gripper));
```

## Using Factories in a Subsystem

Subsystems include their own versions of `startEnd`, `runEnd`, and `startRun`, which require the subsystem automatically. See [Command Factories](subsystems.md#command-factories).

:::warning
The `run` method inherited from WPILib's `Mechanism` interface accepts a coroutine and **does not repeat**. To run an action every loop cycle, use `runRepeatedly(action)` or `Commands.run(action, this)`.
:::
