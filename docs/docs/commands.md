---
title: Commands
---

# Commands

Commands represent actions that the robot can take. In Commands v3, commands are written using [coroutines](#writing-coroutines), which makes complex sequences easier to read. Many commands are much simpler, such as running a motor until a button is released.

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

## Writing Coroutines

Commands with several steps can be written as a coroutine using the `run` method of a subsystem. The code runs from top to bottom, and `co.yield()` pauses the command until the next loop cycle. The example below moves an elevator to a setpoint, then finishes when it arrives:

```java
public Command goTo(Setpoint setpoint) {
  return run(co -> {
        runSetpoint(setpoint);
        while (!hasReachedSetpoint()) {
          co.yield();
        }
      })
      .named("Elevator " + setpoint.toString());
}
```

:::danger
Every loop in a coroutine must call `co.yield()`. Otherwise, the loop never ends and **the robot code will freeze**.
:::

## Combining Subsystems

Commands that use several subsystems are placed in the `Superstructure` class. Each subsystem provides its own simple commands, which are combined using a coroutine:

```java
package first.robot.commands;

import static org.wpilib.units.Units.Seconds;

import first.robot.subsystems.arm.Arm;
import first.robot.subsystems.elevator.Elevator;
import first.robot.subsystems.elevator.ElevatorConstants;
import first.robot.subsystems.gripper.Gripper;
import org.wpilib.command3.Command;
import org.wpilib.units.measure.Time;

public class Superstructure {
  private static final Time WAIT_TIMEOUT = Seconds.of(1.0);

  /** Stows the elevator, then lowers the arm while running the gripper. */
  public static Command intakeFromGround(Elevator elevator, Arm arm, Gripper gripper) {
    return Command.requiring(elevator, arm, gripper)
        .executing(
            co -> {
              // Wait for the elevator to reach its setpoint
              co.await(elevator.goTo(ElevatorConstants.Setpoint.STOWED));

              // Run both commands until interrupted
              co.awaitAll(arm.ground(), gripper.intake());
            })
        .named("Ground Intake");
  }

  /** Moves the arm to its scoring position, then ejects the game piece. */
  public static Command outtake(Arm arm, Gripper gripper) {
    return Command.requiring(arm, gripper)
        .executing(
            co -> {
              // Start moving the arm, and continue without waiting for the command to finish
              co.fork(arm.outtake());

              // Wait for the arm to reach its setpoint, or for the timeout
              co.waitUntil(arm::hasReachedSetpoint, WAIT_TIMEOUT);

              // Run the gripper until interrupted
              co.await(gripper.eject());
            })
        .named("End Effector Eject");
  }
}
```

The following methods are used to run other commands in a coroutine:

| Method | Description |
|---|---|
| `co.await(command)` | Runs a command and waits for it to finish |
| `co.awaitAll(commands)` | Runs several commands and waits for all of them to finish |
| `co.fork(commands)` | Starts one or more commands and continues immediately |
| `co.waitUntil(condition, timeout)` | Waits for a condition to be true, or for the timeout |

:::warning
Forked commands are canceled when the command that started them ends. Do not use `co.fork` as the last line of a coroutine. Use `co.await` or `co.awaitAll` so that the command continues to run.
:::

The combined commands are created in an opmode and bound to buttons in the same way as any other command:

```java
@Teleop
public class DefaultTeleop implements OpMode {
  public DefaultTeleop(Robot robot) {
    Elevator elevator = robot.elevator;
    Arm arm = robot.arm;
    Gripper gripper = robot.gripper;

    CommandXboxController operatorController = robot.operatorController;

    Command groundIntake = Superstructure.intakeFromGround(elevator, arm, gripper);
    Command gripperEject = Superstructure.outtake(arm, gripper);
    Command l1Elevator = elevator.goTo(ElevatorConstants.Setpoint.L1);
    Command l2Elevator = elevator.goTo(ElevatorConstants.Setpoint.L2);

    operatorController.rightBumper().whileTrue(groundIntake);
    operatorController.y().whileTrue(gripperEject);
    operatorController.dpadLeft().onTrue(l1Elevator);
    operatorController.dpadRight().onTrue(l2Elevator);
  }
}
```

## Command Priorities

When two commands require the same subsystem, the new command interrupts the one that is running. Use `withPriority` to change this behavior. A command cannot be interrupted by a command with a lower priority. The default priority is 0.

A high priority is useful for emergency controls. The command below allows the elevator to be moved by hand, and cannot be interrupted by a setpoint:

```java
public Command release() {
  return startEnd(
          () -> {
            coastOverride = true;
            elevator.stop(); // Coast
          },
          () -> {
            coastOverride = false;
            elevator.stop(); // Brake
          })
      .withPriority(10)
      .named("Elevator Release");
}
```

A low priority is useful for commands that run in the background. See [Holding Game Pieces](mechanisms/roller.mdx#holding-game-pieces) for an example.

## Using Factories in a Subsystem

Subsystems include their own versions of `startEnd`, `runEnd`, and `startRun`, which require the subsystem automatically. See [Command Factories](subsystems.md#command-factories).

:::warning
The `run` method inherited from WPILib's `Mechanism` interface accepts a coroutine and **does not repeat**. To run an action every loop cycle, use `runRepeatedly(action)` or `Commands.run(action, this)`.
:::
