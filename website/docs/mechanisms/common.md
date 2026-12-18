---
title: Common features
---

# Common features

`Roller`, `Pivot` and `LinearSystem` all extend `Motor`, so everything on this page applies to all three.

| Class | Use it for | Control modes |
|---|---|---|
| [`Roller`](roller.md) | Intakes, indexers, flywheels | Voltage, velocity |
| [`Pivot`](pivot.md) | Arms, wrists, hoods, turrets | Voltage, position |
| [`LinearSystem`](linear-system.md) | Elevators, extensions | Voltage, position, velocity |

## Call `periodic()` first

Call the mechanism's `periodic()` at the start of your subsystem's `periodic()`. It reads the hardware, logs the inputs and runs the temperature check.

```java
@Override
public void periodic() {
  roller.periodic();
  // your logic here
}
```

## Stopping and neutral mode

`stop()` either brakes or coasts, depending on the `BooleanSupplier` passed to the mechanism. The supplier is read each time you call `stop()`.

| Class | Default behavior |
|---|---|
| `Roller` | Coast |
| `Pivot` | Brake while the robot is enabled, coast while it's disabled |
| `LinearSystem` | Brake |

`Pivot` doesn't switch to coast on its own when the robot is disabled. Call `stop()` in your subsystem's `disable()` method:

```java
@Override
public void disable() {
  pivot.stop();
}
```

## Over-temperature protection

The hottest motor in the group, followers included, decides what happens:

| Temperature | Result |
|---|---|
| Above 60 °C | Medium-level alert |
| Above 75 °C | High-level alert. The motor stops, and all `run...` calls are ignored until it cools to 75 °C or below. |

Use `isTempCritical()` to check for a shutdown. The motor doesn't resume its old setpoint after cooling, so a command that sets its output only once (such as `startEnd`) has to be restarted.

Calls made directly on `getIO()` skip this protection.

## Reading state

| Method | Returns |
|---|---|
| `isConnected()` | Whether the leader motor is responding |
| `getAppliedVoltage()` | Output voltage |
| `getStatorCurrentAmps()` | Stator current |
| `getTempCelsius()` | Leader temperature |
| `getFollowerConnected()`, `getFollowerTempCelsius()` | One value per follower |
| `getMode()` | `COAST`, `BRAKE`, `VOLTAGE_CONTROL`, `POSITION_CONTROL` or `VELOCITY_CONTROL` |
| `getAbsolutePosition()` | Position of the external encoder, if there is one |
| `isEncoderConnected()` | Whether the external encoder is responding |
| `getIO()` | The IO object, for custom requests |

## Logged values

Everything is logged under the name you give the mechanism.

| Key | Type | Logged by |
|---|---|---|
| `<name>/...` | Input | All: connection, voltage, current, temperature, position and velocity |
| `<name>/Encoder/...` | Input | All: external encoder |
| `<name>/MotorMode` | Output | All |
| `<name>/SetpointRPS` | Output | `Roller`, `LinearSystem` |
| `<name>/SetpointDeg` | Output | `Pivot` |
| `<name>/SetpointRad` | Output | `LinearSystem` |
| `<name>/RobotComponents` | Output | `Pivot` and `LinearSystem`, with visualization on |

Give each mechanism a unique name, or they'll overwrite each other's data.
