---
title: SPARK MAX
---

# SPARK MAX

The `MotorIOSparkMax` class controls brushless motors connected to a SPARK MAX, such as the NEO. It can be used with any [mechanism](../mechanisms/common.md). For details on configuring the motor, refer to the [REVLib documentation](https://docs.revrobotics.com/revlib).

## Creating the IO Object

Provide the CAN port, the CAN ID of the motor, a configuration, and the gear ratio:

```java
RollerIO io =
    new MotorIOSparkMax(
        CANPort.CAN_S0,
        Constants.CANConstants.GRIPPER_TOP,
        GripperConstants.MOTOR_CONFIG,
        GripperConstants.GEAR_RATIO);
```

The gear ratio is the number of motor rotations per rotation of the mechanism. For example, use `3.0` behind a 3:1 reduction, or `1.0` when the mechanism is driven directly. The IO object applies the gear ratio, so mechanism code always uses mechanism units. See [Gear Ratios](#gear-ratios).

## Configuring the Motor

We recommend storing the configuration in the constants class of the subsystem. It should include the current limit, direction, idle mode, and gains of the motor:

```java
public static final SparkBaseConfig MOTOR_CONFIG =
    new SparkMaxConfig()
        .smartCurrentLimit(40)
        .voltageCompensation(12.0)
        .inverted(false)
        .idleMode(SparkBaseConfig.IdleMode.kBrake)
        .apply(
            // Placeholder gains, tune these for your mechanism
            new ClosedLoopConfig()
                .pid(0.0, 0.0, 0.0)
                .apply(new FeedForwardConfig().kV(0.0)));
```

## Adding Followers

Motors that power the same mechanism can be added as followers. Provide the CAN IDs and an array indicating whether each follower is inverted relative to the leader, after the configuration and gear ratio:

```java
LinearSystemIO io =
    new MotorIOSparkMax(
        CANPort.CAN_S0,
        Constants.CANConstants.ELEVATOR_LEFT,
        ElevatorConstants.MOTOR_CONFIG,
        ElevatorConstants.GEAR_RATIO,
        new int[] {Constants.CANConstants.ELEVATOR_RIGHT}, // Follower IDs
        new boolean[] {true}); // Follower inversions
```

Each follower receives a copy of the leader's configuration with its follower settings applied. The two arrays must have the same length.

:::note
All followers must be on the same CAN bus as the leader. The constructor uses the leader's CAN port for every follower; there is no separate CAN port setting for each follower.
:::

## Gear Ratios

The `MotorIOSparkMax` constructor takes the gear ratio as the number of motor rotations per rotation of the mechanism. Positions and velocities read from a mechanism (`Roller`, `Pivot`, or `LinearSystem`) are measured at the **mechanism**, and setpoints are converted automatically. No gear ratio math is needed in robot code:

```java
// Roller: request and read mechanism rotations per second
roller.runVelocity(GripperConstants.RPS);
double rollerVelocity = roller.getVelocityRPS();

// Pivot: request and read mechanism angle
pivot.runPosition(Degrees.of(70));
double armPositionDeg = pivot.getPositionDeg();

// LinearSystem: use the actual drum radius
LinearSystem elevator =
    new LinearSystem.Builder("Elevator", elevatorIO)
        .configureMotionConversion(
            ElevatorConstants.NUM_STAGES,
            ElevatorConstants.DRUM_RADIUS) // Meters
        .build();
```

When the primary encoder (or no sensor) is used for closed-loop feedback, setpoints are converted using the same gear ratio. When an external encoder such as the SPARK MAX absolute encoder is selected as the feedback sensor, `MotorIOSparkMax` assumes the encoder is mounted 1:1 with the mechanism. See [Closed-Loop Feedback](#closed-loop-feedback) for geared encoders.

## MAXMotion

Position control uses the `kPosition` control type by default. To use a MAXMotion profile instead, call `withPositionControlType`:

```java
PivotIO io =
    new MotorIOSparkMax(
            CANPort.CAN_S0,
            Constants.CANConstants.ARM,
            ArmConstants.PIVOT_CONFIG,
            ArmConstants.GEAR_RATIO)
        .withPositionControlType(SparkLowLevel.ControlType.kMAXMotionPositionControl);
```

No other control types are supported by this method.

## Using an Absolute Encoder

An absolute encoder connected to the data port of the SPARK MAX can be accessed using `getAbsoluteEncoder`:

```java
MotorIOSparkMax io =
    new MotorIOSparkMax(
        CANPort.CAN_S0,
        Constants.CANConstants.ARM,
        ArmConstants.PIVOT_CONFIG,
        ArmConstants.GEAR_RATIO);
Pivot pivot = new Pivot("Arm", io, io.getAbsoluteEncoder());
```

`getAbsoluteEncoder()` assumes the encoder is mounted 1:1 with the mechanism. If the encoder rotates relative to the mechanism, pass the ratio of encoder rotations to mechanism rotations to `getAbsoluteEncoder(sensorToMechanismRatio)`. For example, use `io.getAbsoluteEncoder(3.0)` if the encoder spins three times for every rotation of the mechanism.

The position of the encoder is returned by `pivot.getAbsolutePosition()`. There are two ways to use it.

### Resetting the Motor Position

The absolute encoder can be used to set the starting position of the motor. Add the following line to the end of the subsystem's constructor:

```java
pivot.resetPosition(pivot.getAbsolutePosition(true));
```

`resetPosition` takes a mechanism angle and converts it to motor rotations using the configured gear ratio.

### Closed-Loop Feedback

The absolute encoder can also be used directly for position control:

```java
public static final SparkBaseConfig PIVOT_CONFIG =
    new SparkMaxConfig()
        .apply(
            // Placeholder gains, tune these for your mechanism
            new ClosedLoopConfig()
                .pid(0.0, 0.0, 0.0)
                .feedbackSensor(FeedbackSensor.kAbsoluteEncoder));
```

Setpoints are then measured at the absolute encoder. By default, the encoder is assumed to be mounted 1:1 with the mechanism, so setpoints are not scaled. If the encoder rotates relative to the mechanism, use `withFeedbackToMechanismRatio` with the ratio of encoder rotations to mechanism rotations:

```java
PivotIO io =
    new MotorIOSparkMax(
            CANPort.CAN_S0,
            Constants.CANConstants.ARM,
            ArmConstants.PIVOT_CONFIG,
            ArmConstants.GEAR_RATIO)
        .withFeedbackToMechanismRatio(ArmConstants.ENCODER_TO_MECHANISM_RATIO);
```

If the absolute encoder is also passed to the mechanism using `getAbsoluteEncoder(sensorToMechanismRatio)`, pass the same ratio.

:::warning
The `getPosition()` method is calculated from the motor's built-in encoder, regardless of the feedback sensor. Use `getAbsolutePosition()` when checking whether the pivot has reached its setpoint.
:::

## Custom Control Requests

Custom control requests and callbacks can be added to run code using the `SparkMax` object:

```java
RollerIO io =
    new MotorIOSparkMax(
            CANPort.CAN_S0,
            Constants.CANConstants.GRIPPER_TOP,
            GripperConstants.MOTOR_CONFIG,
            GripperConstants.GEAR_RATIO)
        .addControlRequest((motor, output) -> motor.setThrottle(output)) // Index 0
        .addCallback(motor -> motor.clearFaults()); // Index 1
Roller roller = new Roller("Gripper", io);

// Run the custom request at 50% output
roller.runCustom(0, 0.5);

// Run the callback
roller.runCallback(1);
```

Requests and callbacks share the same set of indices, which are numbered from zero in the order that they are added. The mechanism methods `runCustom(slot, output)` and `runCallback(slot)` run the configured request or callback directly, so you do not need to access the IO object with `getIO()`. `runCallback` calls the configured callback with an output of `0.0`, which callbacks added with `addCallback` ignore.

:::info
Custom requests respect [over-temperature protection](../mechanisms/common.md#over-temperature-protection) and log the mechanism's control mode as `CUSTOM`, but do not automatically apply gear ratios to their output.
:::