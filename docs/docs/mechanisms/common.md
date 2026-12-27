---
title: Overview
---

# Mechanisms Overview

A mechanism is a motor, or a group of motors, that moves one part of the robot. saxon-util includes three mechanism classes:

| Class | Example Uses | Control Modes |
|---|---|---|
| [`Roller`](roller.mdx) | Intakes, indexers, flywheels | Voltage, velocity |
| [`Pivot`](pivot.mdx) | Arms, wrists, hoods, turrets | Voltage, position |
| [`LinearSystem`](linear-system.mdx) | Elevators, extensions | Voltage, position, velocity |

All three extend the `Motor` class. The features on this page are available in every mechanism.

## Updating Inputs

The `periodic()` method reads data from the hardware, logs it, and checks the motor temperature. It must be called at the start of the subsystem's `periodic()` method:

```java
@Override
public void periodic() {
  roller.periodic(); // Update and log inputs

  // Subsystem logic goes here
}
```

## Neutral Mode

The `stop()` method stops the motor in either brake or coast mode. The default mode depends on the mechanism:

| Class | Default Neutral Mode |
|---|---|
| `Roller` | Coast |
| `Pivot` | Brake when the robot is enabled, coast when disabled |
| `LinearSystem` | Brake |

The neutral mode can be changed by providing a `BooleanSupplier` when creating the mechanism, where `true` represents brake mode.

:::note
The neutral mode is only updated when `stop()` is called. To allow a `Pivot` to be moved by hand when the robot is disabled, call `stop()` in the `enable()` and `disable()` methods of the subsystem:

```java
@Override
public void enable() {
  pivot.stop(); // Brake
}

@Override
public void disable() {
  pivot.stop(); // Coast
}
```
:::

## Over-Temperature Protection

Mechanisms monitor the temperature of every motor, including followers, to prevent damage. The response is based on the hottest motor:

| Temperature | Response |
|---|---|
| Above 60°C | A medium priority alert is displayed |
| Above 75°C | A high priority alert is displayed and the mechanism is **stopped** |

While the temperature is above 75°C, all requests to the mechanism are ignored, including custom requests sent with `runCustom` or `runCallback`. Use the `isTempCritical()` method to check for this condition.

:::warning
The previous request is not resumed when the motor cools down. Commands that only send a request once, such as `startEnd`, must be scheduled again.
:::

## Reading Data

The following methods return the latest inputs from the hardware:

| Method | Description |
|---|---|
| `isConnected()` | Whether the leader motor is connected |
| `getAppliedVoltage()` | The voltage applied to the motor |
| `getStatorCurrentAmps()` | The stator current in amps |
| `getTempCelsius()` | The temperature of the leader motor |
| `getFollowerConnected()` | Whether each follower is connected |
| `getFollowerTempCelsius()` | The temperature of each follower |
| `getMode()` | The current control mode |
| `isEncoderConnected()` | Whether the external encoder is connected |
| `getAbsolutePosition()` | The position of the external encoder |

We recommend using alerts to warn the drive team when a motor is disconnected. Create the alerts as fields of the subsystem, then update them in the `periodic()` method:

```java
private final Alert topDisconnectedAlert =
    new Alert("Gripper", "topDisconnected", "Top gripper motor disconnected.", Alert.Level.HIGH);
private final Alert bottomDisconnectedAlert =
    new Alert(
        "Gripper", "bottomDisconnected", "Bottom gripper motor disconnected.", Alert.Level.HIGH);

@Override
public void periodic() {
  roller.periodic();
  topDisconnectedAlert.set(!roller.isConnected());
  bottomDisconnectedAlert.set(!roller.getFollowerConnected()[0]);
}
```

:::warning
The first argument of an alert is its ID if using the 3-arg constructor, or the second argument if using the 4-arg constructor. Each ID must be unique, and must not match the name of a mechanism.
:::

## Logged Fields

Data is logged to AdvantageKit using the name of the mechanism. Outputs are found under `RealOutputs`, or `ReplayOutputs` during replay.

| Field | Type | Mechanisms |
|---|---|---|
| `<name>/...` | Input | All |
| `<name>/Encoder/...` | Input | All |
| `<name>/MotorMode` | Output | All |
| `<name>/SetpointRPS` | Output | `Roller`, `LinearSystem` |
| `<name>/SetpointDeg` | Output | `Pivot` |
| `<name>/SetpointRad` | Output | `LinearSystem` |
| `<name>/RobotComponents` | Output | `Pivot`, `LinearSystem` (when visualization is enabled) |

:::warning
Every mechanism must have a unique name. Names are used for alerts as well as logging, so the robot code will **crash on startup** if two mechanisms share the same name.
:::

## Accessing the IO Object

The `getIO()` method returns the IO object of the mechanism. This can be used to call IO methods directly or implement custom IO behavior. To run [custom control requests](../hardware/talonfx.md#custom-control-requests), use the mechanism's `runCustom(slot, output)` and `runCallback(slot)` methods instead. See the custom control request sections for [TalonFX](../hardware/talonfx.md#custom-control-requests) and [SPARK MAX](../hardware/sparkmax.md#custom-control-requests).

:::danger
Direct IO calls risk breaking replay determinism if not handled correctly, may conflict with over-temperature protection, and do not update the logged control mode. Prefer the mechanism methods when possible.
:::
