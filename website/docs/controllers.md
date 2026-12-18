---
title: Controllers
---

# Controllers

saxon-util includes utilities for working with driver and operator controllers.

## Rumble

Controller rumble is often used to notify the driver of an event, such as picking up a game piece. The `RumbleUtil` class manages requests from different parts of the robot code. When several requests are active, the one with the **highest priority** is used.

### Configuring Controllers

Before using `RumbleUtil`, set the driver and operator controllers in the `Robot` constructor:

```java
RumbleUtil.setControllers(driver, operator);
```

### Creating a Request

Each request includes an intensity between 0 and 1, along with a priority:

```java
// Rumble at 50% with a priority of 1
RumbleUtil.RumbleRequest hasGamePiece = new RumbleUtil.RumbleRequest(0.5, 1);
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
Command rumble =
    Commands.startEnd(
            () -> RumbleUtil.requestDriverRumble(hasGamePiece),
            () -> RumbleUtil.stopDriverRumble(hasGamePiece))
        .named("Rumble");
```

For the operator controller, use `requestOperatorRumble` and `stopOperatorRumble`.

:::warning
Requests with the same values are treated as the same request. If two requests have identical values, stopping one will also stop the other. Use a different priority for each request.
:::

Active requests are logged to `XboxController/DriverRumble` and `XboxController/OperatorRumble`.

## Guitar Hero Controller

The `GuitarHeroController` class allows a Guitar Hero controller to be used with command-based code. Each input is available as a `Trigger`:

```java
GuitarHeroController guitar = new GuitarHeroController(1);

guitar.green().onTrue(command);
guitar.whammyBar().whileTrue(command);
guitar.tilt(0.8).onTrue(command); // Custom threshold
```

| Input | Methods | Notes |
|---|---|---|
| Frets | `green()`, `red()`, `yellow()`, `blue()`, `orange()` | The upper and lower frets share the same signal |
| Whammy bar | `whammyBar()`, `getWhammyBarAxis()` | Only has two states (-1 and 0.98) |
| Tilt | `tilt()`, `getTiltAxis()` | Ranges from 0.19 to 1 |
| Strum bar | `getHID()` | Available as a POV |

The whammy bar and tilt triggers use a threshold of 0.5 by default.
