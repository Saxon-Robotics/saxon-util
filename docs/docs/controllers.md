---
title: Controllers
---

# Controllers

saxon-util includes utilities for working with driver and operator controllers.

## Rumble

Controller rumble is often used to notify the driver of an event, such as picking up a game piece. The `RumbleUtil` class manages requests from different parts of the robot code. When several requests are active, the one with the **highest priority** is used.

### Configuring Controllers

Before using `RumbleUtil`, set the driver and operator controllers at the end of the `Robot` constructor:

```java
RumbleUtil.setControllers(driverController, operatorController);
```

### Creating a Request

Each request includes an intensity between 0 and 1, along with a priority:

```java
// Rumble at 80% with a priority of 0
RumbleUtil.RumbleRequest elevatorRumble = new RumbleUtil.RumbleRequest(0.8, 0);
```

The following constructors are available:

| Constructor | Description |
|---|---|
| `RumbleRequest(intensity, priority)` | Rumbles both sides equally |
| `RumbleRequest(left, right, priority)` | Rumbles each side separately |
| `RumbleRequest(left, right, priority, true)` | Rumbles the triggers |

### Using a Request

A request is active until it is stopped. We recommend using a `startEnd` command, which stops the request automatically:

```java
Command rumbleCommand =
    Commands.startEnd(
            () -> RumbleUtil.requestOperatorRumble(elevatorRumble),
            () -> RumbleUtil.stopOperatorRumble(elevatorRumble))
        .named("Elevator Rumble");
```

The command can then be bound to the same buttons as other commands in an opmode. In the example below, the controller rumbles while an elevator button is held:

```java
operatorController.dpadLeft().onTrue(l1Elevator).whileTrue(rumbleCommand);
operatorController.dpadRight().onTrue(l2Elevator).whileTrue(rumbleCommand);
```

For the driver controller, use `requestDriverRumble` and `stopDriverRumble`.

:::warning
Requests with the same values are treated as the same request. If two requests have identical values, stopping one will also stop the other. Use a different priority for each request.
:::

### Logging Rumble Requests

Active requests are logged to `RumbleUtil/DriverRumble/Active` and `RumbleUtil/OperatorRumble/Active`.

To log the full queue of requests, set a callback for the driver and/or operator controller:

```java
RumbleUtil.setDriverLoggingCallback(
    queue -> Logger.recordOutput("RumbleUtil/DriverRumble/Queue", queue));
    RumbleUtil.setOperatorLoggingCallback(
    queue -> Logger.recordOutput("RumbleUtil/OperatorRumble/Queue", queue));
```

Once controllers have been set, the callback is called whenever the queue changes or the controllers are updated. It receives the active requests sorted from highest to lowest priority. The `RumbleRequest` class is a record, so AdvantageKit can log the array directly. The callbacks are optional; without them, the active requests are still logged.

## Guitar Hero Controller

The `GuitarHeroController` class allows a Guitar Hero controller to be used with command-based code. Create the controller in the `Robot` class with the other controllers:

```java
public final GuitarHeroController guitarHeroController =
    new GuitarHeroController(ControllerConstants.GUITAR_HERO_CONTROLLER_PORT);
```

Each input is available as a `Trigger`. The frets can be combined with the strum bar to control more commands than there are frets:

```java
GuitarHeroController guitarHeroController = robot.guitarHeroController;

BooleanSupplier upStrumBar = guitarHeroController.getHID().povUp();
BooleanSupplier downStrumBar = guitarHeroController.getHID().povDown();
BooleanSupplier neutralStrumBar = guitarHeroController.getHID().povCenter();

// Press a fret
guitarHeroController.green().and(neutralStrumBar).whileTrue(groundIntake);

// Hold the strum bar up and press a fret
guitarHeroController.blue().and(upStrumBar).onTrue(elevatorHoming);
guitarHeroController.orange().and(upStrumBar).whileTrue(disableElevator);

// Hold the strum bar down and press a fret
guitarHeroController.green().and(downStrumBar).whileTrue(gripperIntake);
guitarHeroController.red().and(downStrumBar).whileTrue(gripperEject);
```

:::note
The strum bar is neutral by default. A trigger such as `green().and(neutralStrumBar)` also becomes true when the strum bar is released while the green fret is still held, which can start a command when the operator did not press the fret again.
:::

To avoid this, check `neutralStrumBar` inside a command wrapper so it is only checked when the fret trigger fires:

```java
// Avoid firing a command when the strum bar is released while a fret is still held
UnaryOperator<Command> neutralOnly =
    command ->
        Command.noRequirements(
                co -> {
                  if (neutralStrumBar.getAsBoolean()) {
                    co.fork(command);
                  }
                })
            .named("Neutral Only Command");

// Main elevator controls
guitarHeroController.green().whileTrue(neutralOnly.apply(groundIntake));
guitarHeroController.red().onTrue(neutralOnly.apply(rampElevator));
guitarHeroController.yellow().onTrue(neutralOnly.apply(l1Elevator));
guitarHeroController.blue().onTrue(neutralOnly.apply(l2Elevator));
guitarHeroController.orange().onTrue(neutralOnly.apply(l3Elevator));
```

Releasing the strum bar while a fret is still held does not re-trigger the fret, so the wrapper does not run again. Commands combined with `upStrumBar` or `downStrumBar` do not need this wrapper because those states are not active by default.

| Input | Methods | Notes |
|---|---|---|
| Frets | `green()`, `red()`, `yellow()`, `blue()`, `orange()` | The upper and lower frets share the same signal |
| Whammy bar | `whammyBar()`, `getWhammyBarAxis()` | Only has two states (-1 and 0.98) |
| Tilt | `tilt()`, `getTiltAxis()` | Ranges from 0.19 to 1 |
| Strum bar | `getHID()` | Available as a POV |

The whammy bar and tilt triggers use a threshold of 0.5 by default.
