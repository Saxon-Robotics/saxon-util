---
title: TalonFX
---

# TalonFX

The `MotorIOTalonFX` class controls motors with an integrated TalonFX, including the Kraken and Falcon 500. It can be used with any [mechanism](../mechanisms/common.md). For details on configuring the motor, refer to the [Phoenix 6 documentation](https://v6.docs.ctr-electronics.com).

## Creating the IO Object

Use the builder to create a `MotorIOTalonFX`. It requires the CAN bus, the CAN ID of the motor, and a `TalonFXConfiguration`:

```java
RollerIO io =
    new MotorIOTalonFX.Builder(
            Constants.CANConstants.SUPERSTRUCTURE,
            Constants.CANConstants.GRIPPER_TOP,
            GripperConstants.MOTOR_CONFIG)
        .build();
```

:::note
The constructors of `MotorIOTalonFX` are deprecated. Use the builder instead.
:::

## Configuring the Motor

We recommend storing the configuration in the constants class of the subsystem. It should include the current limits, direction, neutral mode, and gains of the motor:

```java
public static final TalonFXConfiguration MOTOR_CONFIG =
    new TalonFXConfiguration()
        .withCurrentLimits(
            new CurrentLimitsConfigs()
                .withStatorCurrentLimit(40)
                .withSupplyCurrentLimit(40)
                .withStatorCurrentLimitEnable(true)
                .withSupplyCurrentLimitEnable(true))
        .withMotorOutput(
            new MotorOutputConfigs()
                .withInverted(InvertedValue.Clockwise_Positive)
                .withNeutralMode(NeutralModeValue.Brake))
        // Placeholder gains, tune these for your mechanism
        .withSlot0(new Slot0Configs().withKP(0.0).withKV(0.0));
```

## Adding Followers

Motors that power the same mechanism can be added as followers. Each follower requires a CAN ID and its alignment relative to the leader:

```java
LinearSystemIO io =
    new MotorIOTalonFX.Builder(
            Constants.CANConstants.SUPERSTRUCTURE,
            Constants.CANConstants.ELEVATOR_LEFT,
            ElevatorConstants.MOTOR_CONFIG)
        // Opposite direction to the leader
        .addFollower(Constants.CANConstants.ELEVATOR_RIGHT, MotorAlignmentValue.Opposed)
        .build();
```

Use `MotorAlignmentValue.Aligned` if the follower spins in the same direction as the leader. The configuration of the leader is also applied to every follower.

:::note
All followers must be on the same CAN bus as the leader. The builder uses the leader's CAN bus for every follower; there is no separate CAN bus setting for each follower.
:::

## Gear Ratios

Set `SensorToMechanismRatio` to the number of motor rotations per rotation of the mechanism. All positions and velocities are then measured at the mechanism.

```java
public static final double GEAR_RATIO = 9; // 9 motor rotations per drum rotation

public static final TalonFXConfiguration MOTOR_CONFIG =
    new TalonFXConfiguration()
        .withFeedback(
            new FeedbackConfigs()
                .withFeedbackSensorSource(FeedbackSensorSourceValue.RotorSensor)
                .withSensorToMechanismRatio(GEAR_RATIO));
```

## Position Requests

Position control uses a `PositionVoltage` request by default. Other types can be selected using the builder. For example, an elevator often uses Motion Magic to follow a smooth profile:

```java
LinearSystemIO io =
    new MotorIOTalonFX.Builder(
            Constants.CANConstants.SUPERSTRUCTURE,
            Constants.CANConstants.ELEVATOR_LEFT,
            ElevatorConstants.MOTOR_CONFIG)
        .addControlRequest(new MotionMagicVoltage(0))
        .build();
```

Several requests can be added to the same motor:

```java
PivotIO io =
    new MotorIOTalonFX.Builder(
            Constants.CANConstants.SUPERSTRUCTURE,
            Constants.CANConstants.ARM,
            ArmConstants.PIVOT_CONFIG)
        .addControlRequest(new MotionMagicVoltage(0)) // Index 0
        .addControlRequest(new PositionVoltage(0).withSlot(1)) // Index 1
        .build();
```

The supported types are `PositionVoltage`, `MotionMagicVoltage`, and `MotionMagicExpoVoltage`. Requests are numbered from zero in the order that they are added. The request at index 0 is used by default, and a `Pivot` can [select another request](../mechanisms/pivot.mdx#using-multiple-position-requests) by providing its index.

:::note
The index of a request is separate from its gain slot. In the example above, `withSlot(1)` selects the gains from `Slot1` of the configuration.
:::

Velocity control always uses a `VelocityVoltage` request with the gains from `Slot0`.

## Using a CANcoder

A CANcoder can be used as the feedback source of the motor. Set the source and the CAN ID of the encoder in the configuration. If the encoder is mounted 1:1 with the mechanism, set the gear ratio using `RotorToSensorRatio`:

```java
public static final TalonFXConfiguration PIVOT_CONFIG =
    new TalonFXConfiguration()
        .withFeedback(
            new FeedbackConfigs()
                .withFeedbackSensorSource(FeedbackSensorSourceValue.FusedCANcoder)
                .withFeedbackRemoteSensorID(Constants.CANConstants.ARM_ENCODER)
                .withRotorToSensorRatio(GEAR_RATIO));
```

Next, create the encoder and pass it to the mechanism. This applies the encoder's configuration and logs its position:

```java
EncoderIO encoderIO =
    new EncoderIOCANcoder(
        Constants.CANConstants.SUPERSTRUCTURE,
        Constants.CANConstants.ARM_ENCODER,
        ArmConstants.ENCODER_CONFIG);

Pivot pivot = new Pivot("Arm", pivotIO, encoderIO);
```

See the [example arm subsystem](../mechanisms/pivot.mdx#example-subsystem) for the complete code.

:::info
The `FusedCANcoder` feedback source requires [Phoenix Pro](https://v6.docs.ctr-electronics.com). Use `RemoteCANcoder` if your devices are not licensed.
:::

:::tip
The `addCANCoder` method of the builder can be used instead of setting the source and CAN ID in the configuration. It always uses `FusedCANcoder`, and the gear ratio must still be configured.
:::

## Custom Control Requests

Any other Phoenix 6 control request can be added as a function. Callbacks can also be added to run code using the `TalonFX` object:

```java
TorqueCurrentFOC torqueRequest = new TorqueCurrentFOC(0);

RollerIO io =
    new MotorIOTalonFX.Builder(
            Constants.CANConstants.SUPERSTRUCTURE,
            Constants.CANConstants.GRIPPER_TOP,
            GripperConstants.MOTOR_CONFIG)
        // Index 0
        .addControlRequest((motor, output) -> motor.setControl(torqueRequest.withOutput(output)))
        // Index 1
        .addCallback(motor -> motor.clearStickyFaults())
        .build();
Roller roller = new Roller("Gripper", io);

// Run the custom request with an output of 40 amps
roller.getIO().setOutput(0, 40.0);

// Run the callback
roller.getIO().runCallback(1);
```

Custom requests and callbacks share the same set of indices, which is separate from the indices of position requests.

:::danger
Custom requests bypass [over-temperature protection](../mechanisms/common.md#over-temperature-protection) and do not update the logged control mode.
:::

## Signal Update Frequency

The update frequency of each signal can be changed to reduce CAN bus utilization:

| Signals | Default | Builder Method |
|---|---|---|
| Position and voltage | 100 Hz | `setSignalUpdateFrequency` (first argument) |
| Velocity, current, and temperature | 50 Hz | `setSignalUpdateFrequency` (second argument) |
| All other signals | 4 Hz | `setOptimizedSignalFrequency` |

Voltage is kept at the primary frequency so follower motors can match the leader's output. Position is configured at the primary frequency when position control is enabled.

```java
RollerIO io =
    new MotorIOTalonFX.Builder(
            Constants.CANConstants.TRADER,
            Constants.CANConstants.TRADER_BELTS,
            TraderConstants.MOTOR_CONFIG)
        .setSignalUpdateFrequency(50.0, 50.0)
        .build();
```
