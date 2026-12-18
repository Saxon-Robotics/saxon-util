---
title: Controllers
---

# Controllers

## Rumble

`RumbleUtil` lets different parts of your code request rumble without fighting over the controller. When several requests are active, the highest priority number wins.

Register the controllers once at startup:

```java
RumbleUtil.setControllers(driver, operator);
```

Then create a request, start it, and stop it with the same request:

```java
RumbleUtil.RumbleRequest hasPiece = new RumbleUtil.RumbleRequest(0.5, 1); // intensity, priority

RumbleUtil.requestDriverRumble(hasPiece);
RumbleUtil.stopDriverRumble(hasPiece);
```

A request stays active until you stop it, so `startEnd` is a good fit:

```java
Command rumble =
    Commands.startEnd(
            () -> RumbleUtil.requestDriverRumble(hasPiece),
            () -> RumbleUtil.stopDriverRumble(hasPiece))
        .named("Rumble");
```

Use `requestOperatorRumble` and `stopOperatorRumble` for the operator.

| Constructor | Rumbles |
|---|---|
| `RumbleRequest(intensity, priority)` | Both sides equally |
| `RumbleRequest(left, right, priority)` | Each side separately |
| `RumbleRequest(left, right, priority, true)` | The triggers instead of the handles |

Requests with identical values count as the same request. If two parts of your code use the same values, stopping one stops both, so give them different priorities.

Active requests are logged to `XboxController/DriverRumble` and `XboxController/OperatorRumble`.

## Guitar Hero controller

`GuitarHeroController` provides triggers for a Guitar Hero guitar:

```java
GuitarHeroController guitar = new GuitarHeroController(1);

guitar.green().onTrue(command);
guitar.whammyBar().whileTrue(command);
guitar.tilt(0.8).onTrue(command);
```

| Input | Methods | Notes |
|---|---|---|
| Frets | `green()`, `red()`, `yellow()`, `blue()`, `orange()` | Upper and lower frets share a signal |
| Whammy bar | `whammyBar()`, `getWhammyBarAxis()` | Only two states: -1 and 0.98 |
| Tilt | `tilt()`, `getTiltAxis()` | Ranges from 0.19 to 1 |
| Strum bar | `getHID()` | Reported as a POV |

`whammyBar()` and `tilt()` activate above 0.5 unless you pass a threshold.
