---
title: TalonFX
---

# TalonFX

The `MotorIOTalonFX` class controls motors with an integrated TalonFX, including the Kraken and Falcon 500. It can be used with any [mechanism](../mechanisms/common.md). For details on configuring the motor, refer to the [Phoenix 6 documentation](https://v6.docs.ctr-electronics.com).

## Creating the IO Object

Use the builder to create a `MotorIOTalonFX`. It requires the CAN bus, the CAN ID of the motor, and a `TalonFXConfiguration`:

```java
MotorIOTalonFX io =
    new MotorIOTalonFX.Builder(new CANBus(CANPort.CAN_S0), 1, talonConfig).build();
```

:::note
The constructors of `MotorIOTalonFX` are deprecated. Use the builder instead.
:::

## Adding Followers

Motors that power the same mechanism can be added as followers. Each follower requires a CAN ID and its alignment relative to the leader:

```java
MotorIOTalonFX io =
    new MotorIOTalonFX.Builder(canBus, 1, talonConfig)
        .addFollower(2, MotorAlignmentValue.Aligned) // Same direction as the leader
        .addFollower(3, MotorAlignmentValue.Opposed) // Opposite direction to the leader
        .build();
```

The configuration of the leader is also applied to every follower.

## Gear Ratios

Set `SensorToMechanismRatio` to the number of motor rotations per rotation of the mechanism. All positions and velocities are then measured at the mechanism.

```java
// 12 motor rotations per mechanism rotation
talonConfig.Feedback.SensorToMechanismRatio = 12.0;
```

## Position Requests

Position control uses a `PositionVoltage` request by default. Other types can be selected using the builder:

```java
MotorIOTalonFX io =
    new MotorIOTalonFX.Builder(canBus, 1, talonConfig)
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

A CANcoder can be used as the feedback source of the motor. Provide the same encoder to both the motor and the mechanism:

```java
// Create the encoder
EncoderIOCANcoder encoder = new EncoderIOCANcoder(canBus, 7, encoderConfig);

// Use the encoder as the feedback source
MotorIOTalonFX io =
    new MotorIOTalonFX.Builder(canBus, 4, talonConfig).addCANCoder(encoder).build();

// Log the position of the encoder
Pivot pivot = new Pivot("Arm", io, encoder);
```

The gear ratios must be configured differently when using a CANcoder. If the encoder is mounted 1:1 with the mechanism, use the following configuration:

```java
talonConfig.Feedback.RotorToSensorRatio = 75.0; // Motor to CANcoder
talonConfig.Feedback.SensorToMechanismRatio = 1.0; // CANcoder to mechanism
```

:::info
The `addCANCoder` method uses the `FusedCANcoder` feedback source, which requires [Phoenix Pro](https://v6.docs.ctr-electronics.com). To use another source, set `FeedbackSensorSource` and `FeedbackRemoteSensorID` in the configuration and do not call `addCANCoder`.
:::

## Custom Control Requests

Any other Phoenix 6 control request can be added as a function. Callbacks can also be added to run code using the `TalonFX` object:

```java
TorqueCurrentFOC torqueRequest = new TorqueCurrentFOC(0);

MotorIOTalonFX io =
    new MotorIOTalonFX.Builder(canBus, 1, talonConfig)
        // Index 0
        .addControlRequest((motor, output) -> motor.setControl(torqueRequest.withOutput(output)))
        // Index 1
        .addCallback(motor -> motor.clearStickyFaults())
        .build();
Roller roller = new Roller("Intake", io);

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
| Position and velocity | 100 Hz | `setSignalUpdateFrequency` (first argument) |
| Voltage, current, and temperature | 50 Hz | `setSignalUpdateFrequency` (second argument) |
| All other signals | 4 Hz | `setOptimizedSignalFrequency` |

```java
MotorIOTalonFX io =
    new MotorIOTalonFX.Builder(canBus, 1, talonConfig)
        .setSignalUpdateFrequency(50.0, 20.0)
        .build();
```
