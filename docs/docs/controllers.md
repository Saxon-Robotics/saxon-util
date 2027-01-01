---
title: Controllers
---

# Controllers

saxon-util includes utilities for working with driver and operator controllers.

## Rumble

Controller rumble is often used to notify the driver of an event, such as picking up a game piece. The `RumbleUtil` class manages requests from different parts of the robot code. Each element (left stick, right stick, left trigger, and right trigger) is arbitrated independently: every element uses the governing request with the **highest priority** for that element. If two governing requests have the same priority, the newest request wins.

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
| `RumbleRequest(intensity, priority)` | Rumbles both stick sides equally |
| `RumbleRequest(left, right, priority)` | Rumbles each stick side separately |
| `RumbleRequest(left, right, leftTrigger, rightTrigger, priority)` | Rumbles all four elements separately |
| `RumbleRequest(left, right, leftTrigger, rightTrigger, priority, governAll)` | Rumbles all four elements and controls whether zero-intensity elements are held |

By default, an element with an intensity of `0` is not governed by that request, so lower-priority requests can still control it. This lets different requests control different elements at the same time. For example, one request can drive the left stick, another the right stick, and another the triggers without any of them cancelling the others:

```java
RumbleUtil.RumbleRequest leftStick = new RumbleUtil.RumbleRequest(0.5, 0, 1);
RumbleUtil.RumbleRequest rightStick = new RumbleUtil.RumbleRequest(0, 0.8, 2);
RumbleUtil.RumbleRequest triggers = new RumbleUtil.RumbleRequest(0, 0, 0.3, 0.3, 3);
```

### Holding Zero-Intensity Elements

Set `governAll` to `true` when a request should keep control of every element even when one or more of its intensities is `0`. The request still participates in the same per-element arbitration as any other request, but a zero intensity still counts as governing that element: lower-priority requests cannot claim it, and the element outputs zero. A higher-priority request, or a newer request with the same priority, can still govern any element it claims.

```java
// Rumble only the left stick while holding the other elements at zero
RumbleUtil.RumbleRequest holdRumble =
    new RumbleUtil.RumbleRequest(0.4, 0, 0, 0, 5, true);
```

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

### Updating a Request

To change an active request without stopping and restarting it, replace it with `updateDriverRumble` or `updateOperatorRumble`:

```java
RumbleUtil.updateDriverRumble(oldRequest, newRequest);
RumbleUtil.updateOperatorRumble(oldRequest, newRequest);
```

The update method finds `oldRequest` in the queue, replaces it in place with `newRequest`, and recomputes the controller outputs. Replacing in place keeps the original queue position, so equal-priority tie behavior does not change just because a request's values were updated. If `oldRequest` is not queued, the update does nothing.

Keep a field holding the current request so you can pass it as `oldRequest` on the next update:

```java
private RumbleUtil.RumbleRequest triggerRumble =
    new RumbleUtil.RumbleRequest(0, 0, 0, 0, 10);

public void startTriggerRumble() {
  RumbleUtil.requestOperatorRumble(triggerRumble);
}

public void updateTriggerRumble(double trigger) {
  RumbleUtil.RumbleRequest next =
      new RumbleUtil.RumbleRequest(
          0,
          0,
          trigger * 0.5,
          trigger * 0.5,
          triggerRumble.priority(),
          triggerRumble.governAll());
  RumbleUtil.updateOperatorRumble(triggerRumble, next);
  triggerRumble = next;
}

public void stopTriggerRumble() {
  RumbleUtil.stopOperatorRumble(triggerRumble);
}
```

Always stop using the current request reference after updating it, since the old request is no longer in the queue.

:::warning
Requests with the same values are treated as the same request. If two requests have identical values, stopping one will also stop the other. Use a different priority for each request, and do not update a request to values identical to another queued request.
:::

### Logging Rumble Requests

The governing request for each element is logged to `RumbleUtil/DriverRumble/Active` and `RumbleUtil/OperatorRumble/Active` as a four-element array ordered left stick, right stick, left trigger, right trigger. An entry is `null` when no request governs that element.

To log the full queue of requests, set a callback for the driver and/or operator controller:

```java
RumbleUtil.setDriverLoggingCallback(
    queue -> Logger.recordOutput("RumbleUtil/DriverRumble/Queue", queue));
RumbleUtil.setOperatorLoggingCallback(
    queue -> Logger.recordOutput("RumbleUtil/OperatorRumble/Queue", queue));
```

Once controllers have been set, the callback is called whenever the queue changes or the controllers are updated. It receives the queued requests sorted from highest to lowest priority, preserving insertion order for equal priorities. The `RumbleRequest` class is a record, so AdvantageKit can log the array directly. The callbacks are optional; without them, the governing requests are still logged.

To trace rumble update performance, set a callback with `RumbleUtil.setPerformanceLoggingCallback(Runnable)`. It runs whenever rumble outputs are applied to a controller.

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
