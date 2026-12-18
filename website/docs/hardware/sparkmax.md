---
title: SPARK MAX
---

# SPARK MAX

The `MotorIOSparkMax` class controls brushless motors connected to a SPARK MAX, such as the NEO. It can be used with any [mechanism](../mechanisms/common.md). For details on configuring the motor, refer to the [REVLib documentation](https://docs.revrobotics.com/revlib).

## Creating the IO Object

Provide the CAN port, the CAN ID of the motor, and a `SparkMaxConfig`:

```java
MotorIOSparkMax io = new MotorIOSparkMax(CANPort.CAN_S0, 1, sparkConfig);
```

## Adding Followers

Motors that power the same mechanism can be added as followers. Provide an array of CAN IDs, followed by an array indicating whether each follower is inverted relative to the leader:

```java
MotorIOSparkMax io =
    new MotorIOSparkMax(
        CANPort.CAN_S0,
        1,
        sparkConfig,
        new int[] {2, 3}, // Follower IDs
        new boolean[] {false, true}); // Follower inversions
```

:::warning
The configuration object is modified when followers are used. Create a separate `SparkMaxConfig` for each mechanism.
:::

## Gear Ratios

All positions and velocities are measured at the **motor**, not the mechanism. The current version of REVLib (2027.0.0-alpha-9) does not include conversion factors, so the gear ratio must be applied in your code.

For a `Roller` or `Pivot`, multiply each setpoint by the gear ratio and divide each measurement by it:

```java
// Roller
roller.runVelocity(40.0 * gearRatio);
double rollerVelocity = roller.getVelocityRPS() / gearRatio;

// Pivot
pivot.runPosition(Degrees.of(45).times(gearRatio));
double armPositionDeg = pivot.getPositionDeg() / gearRatio;
```

For a `LinearSystem`, divide the drum radius by the gear ratio. No other changes are required.

```java
LinearSystem elevator =
    new LinearSystem.Builder("Elevator", io)
        .configureMotionConversion(1, drumRadiusMeters / gearRatio)
        .build();
```

:::note
Logged positions and velocities are also measured at the motor. This affects the 3D visualization of a `Pivot`.
:::

## MAXMotion

Position control uses the `kPosition` control type by default. To use a MAXMotion profile instead, call `withPositionControlType`:

```java
MotorIOSparkMax io =
    new MotorIOSparkMax(CANPort.CAN_S0, 1, sparkConfig)
        .withPositionControlType(SparkLowLevel.ControlType.kMAXMotionPositionControl);
```

No other control types are supported by this method.

## Using an Absolute Encoder

An absolute encoder connected to the data port of the SPARK MAX can be accessed using `getAbsoluteEncoder`:

```java
MotorIOSparkMax io = new MotorIOSparkMax(CANPort.CAN_S0, 4, sparkConfig);
Pivot pivot = new Pivot("Arm", io, io.getAbsoluteEncoder());
```

The position of the encoder is returned by `pivot.getAbsolutePosition()`. There are two ways to use it.

### Resetting the Motor Position

The absolute encoder can be used to set the starting position of the motor. Add the following line to the end of the subsystem's constructor:

```java
pivot.resetPosition(pivot.getAbsolutePosition(true).times(gearRatio));
```

### Closed-Loop Feedback

The absolute encoder can also be used directly for position control:

```java
sparkConfig.closedLoop.feedbackSensor(FeedbackSensor.kAbsoluteEncoder);
```

Setpoints are then measured at the absolute encoder. If it is mounted 1:1 with the mechanism, do **not** multiply setpoints by the gear ratio.

:::warning
The `getPosition()` method always returns the position of the motor's built-in encoder, regardless of the feedback sensor. Use `getAbsolutePosition()` when checking whether the pivot has reached its setpoint.
:::

## Custom Control Requests

Custom control requests and callbacks can be added to run code using the `SparkMax` object:

```java
MotorIOSparkMax io =
    new MotorIOSparkMax(CANPort.CAN_S0, 1, sparkConfig)
        .addControlRequest((motor, output) -> motor.setThrottle(output)) // Index 0
        .addCallback(motor -> motor.clearFaults()); // Index 1
Roller roller = new Roller("Intake", io);

// Run the custom request at 50% output
roller.getIO().setOutput(0, 0.5);

// Run the callback
roller.getIO().runCallback(1);
```

Requests and callbacks share the same set of indices, which are numbered from zero in the order that they are added.

:::danger
Custom requests bypass [over-temperature protection](../mechanisms/common.md#over-temperature-protection) and do not update the logged control mode.
:::
