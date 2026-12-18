---
title: Pivot
---

# Pivot

`Pivot` is for mechanisms that rotate to an angle: arms, wrists, hoods and turrets.

```java
Pivot pivot = new Pivot("Arm", io);

// With an absolute encoder
Pivot wrist = new Pivot("Wrist", io, encoderIO);

// With an absolute encoder and a custom neutral mode
Pivot hood = new Pivot("Hood", io, encoderIO, () -> true);
```

By default, `stop()` brakes while the robot is enabled and coasts while it's disabled. See [Stopping and neutral mode](common.md#stopping-and-neutral-mode).

## Control

```java
pivot.runPosition(Degrees.of(45));
pivot.runVoltage(2.0);
pivot.stop();
```

On a TalonFX you can register several position requests and choose one by slot, for example Motion Magic for large moves and plain PID for holding:

```java
pivot.runPosition(1, Degrees.of(45));
```

Angles are measured at the mechanism only if the motor accounts for the gear ratio, which a SPARK MAX doesn't. See gear ratios for [TalonFX](../hardware/talonfx.md#gear-ratios) and [SPARK MAX](../hardware/sparkmax.md#gear-ratios).

SPARK MAX and simulation ignore the slot. See [position requests](../hardware/talonfx.md#position-requests).

## Reading position

```java
double degrees = pivot.getPositionDeg();
Angle position = pivot.getPosition();
double degreesPerSecond = pivot.getVelocityDegPerSec();
```

## Starting position

The motor's position is set to zero when the code starts. If the mechanism doesn't always start in the same place, use an absolute encoder.

- **TalonFX with a CANcoder:** pass the encoder to the motor's builder and the motor uses it directly. See [Using a CANcoder](../hardware/talonfx.md#using-a-cancoder).
- **SPARK MAX with its own absolute encoder:** see [Absolute encoder](../hardware/sparkmax.md#absolute-encoder).
- **TalonFX with any other encoder:** copy the absolute position into the motor's own encoder at the end of your subsystem's constructor:

  ```java
  pivot.resetPosition(pivot.getAbsolutePosition(true));
  ```

  Passing `true` reads the encoder immediately, because `periodic()` hasn't run yet. This only works if the absolute encoder turns at the same rate as the mechanism.

## Visualization

`enableVisualization` logs a `Pose3d` to `<name>/RobotComponents`, which AdvantageScope can use to move a part of your 3D robot model:

```java
pivot.enableVisualization(false, new Transform3d(0.2, 0.0, 0.5, Rotation3d.ZERO));
```

The first argument reverses the direction of rotation. The second is where the pivot sits on the robot, in meters. Rotation is about the pitch (Y) axis.

If the pivot rides on a moving mechanism, pass suppliers instead:

```java
pivot.enableVisualization(
    false, () -> new Translation3d(0.2, 0.0, elevator.getHeight().in(Meters)), null);
```

The last argument is a rotation supplier, and `null` means no rotation offset.
