---
title: TalonFX
---

# TalonFX

`MotorIOTalonFX` runs Kraken and Falcon motors, and works with `Roller`, `Pivot` and `LinearSystem`. Create one with its builder:

```java
MotorIOTalonFX io =
    new MotorIOTalonFX.Builder(new CANBus(CANPort.CAN_S0), 1, talonConfig)
        .addFollower(2, MotorAlignmentValue.Aligned)
        .addFollower(3, MotorAlignmentValue.Opposed)
        .build();
```

The same configuration is applied to the leader and every follower. The public constructors are deprecated, so use the builder.

## Gear ratios

Set `SensorToMechanismRatio` so that positions and velocities are measured at the mechanism:

```java
talonConfig.Feedback.SensorToMechanismRatio = 12.0; // 12 motor rotations per mechanism rotation
```

## Position requests

By default, position control uses `PositionVoltage` with the gains in slot 0 of your config. To use something else, add requests to the builder:

```java
MotorIOTalonFX io =
    new MotorIOTalonFX.Builder(canBus, 1, talonConfig)
        .addControlRequest(new MotionMagicVoltage(0)) // request 0
        .addControlRequest(new PositionVoltage(0).withSlot(1)) // request 1
        .build();
```

`PositionVoltage`, `MotionMagicVoltage` and `MotionMagicExpoVoltage` are supported. They're numbered from zero in the order you add them.

`pivot.runPosition(1, angle)` picks a request by that number, which is separate from the Phoenix gain slot set by `withSlot(...)`. `runPosition(angle)` always uses request 0, and a number that doesn't exist is ignored.

Velocity control always uses `VelocityVoltage` with gain slot 0.

## Using a CANcoder

Pass the same encoder object to the motor and the mechanism:

```java
EncoderIOCANcoder encoder = new EncoderIOCANcoder(canBus, 7, encoderConfig);

MotorIOTalonFX io =
    new MotorIOTalonFX.Builder(canBus, 4, talonConfig).addCANCoder(encoder).build();

Pivot pivot = new Pivot("Arm", io, encoder);
```

`addCANCoder` sets the feedback source to `FusedCANcoder`, which is a Phoenix Pro feature. To use a different source, set `FeedbackSensorSource` and `FeedbackRemoteSensorID` in your config and leave out `addCANCoder`.

With a CANcoder, the ratios mean something different. If the CANcoder is mounted on the mechanism itself:

```java
talonConfig.Feedback.RotorToSensorRatio = 75.0; // motor to CANcoder
talonConfig.Feedback.SensorToMechanismRatio = 1.0; // CANcoder to mechanism
```

## Custom requests and callbacks

For a Phoenix request the builder doesn't cover, add your own:

```java
TorqueCurrentFOC torqueRequest = new TorqueCurrentFOC(0);

MotorIOTalonFX io =
    new MotorIOTalonFX.Builder(canBus, 1, talonConfig)
        .addControlRequest((motor, output) -> motor.setControl(torqueRequest.withOutput(output)))
        .addCallback(motor -> motor.clearStickyFaults())
        .build();
Roller roller = new Roller("Intake", io);

roller.getIO().setOutput(0, 40.0); // the custom request
roller.getIO().runCallback(1); // the callback
```

Custom requests and callbacks share one set of numbers, separate from position requests. These calls skip [over-temperature protection](../mechanisms/common.md#over-temperature-protection) and don't update the logged motor mode.

## Signal rates

| Signals | Default | Builder method |
|---|---|---|
| Velocity, and position when used | 100 Hz | `setSignalUpdateFrequency(primary, secondary)` |
| Voltage, current, temperature | 50 Hz | `setSignalUpdateFrequency(primary, secondary)` |
| Everything else | 4 Hz | `setOptimizedSignalFrequency(hz)` |

Lower these if your CAN bus is overloaded.
