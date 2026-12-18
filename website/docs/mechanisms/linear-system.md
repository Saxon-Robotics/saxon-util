---
title: LinearSystem
---

# LinearSystem

`LinearSystem` is for mechanisms where a motor drives straight-line motion, such as elevators and extending arms. Create one with its builder:

```java
LinearSystem elevator =
    new LinearSystem.Builder("Elevator", io)
        .configureMotionConversion(2, 0.02) // stages, drum radius in meters
        .enableVisualization()
        .build();
```

| Builder method | Purpose |
|---|---|
| `configureMotionConversion(numStages, drumRadiusMeters)` | Converts between drum rotation and height |
| `useCustomPositionFunctions(toAngle, toDistance)` | Supplies your own conversion instead |
| `setBrakeMode(supplier)` | Sets the neutral mode. The default is brake. |
| `addEncoder(encoderIO)` | Adds an external encoder |
| `enableVisualization()` | Logs stage poses. Call it after setting up the conversion. |

## Control

```java
elevator.runPosition(Meters.of(1.2)); // height
elevator.runPosition(Rotations.of(5)); // angle
elevator.runVelocity(2.0); // rotations per second
elevator.runVoltage(3.0);
elevator.stop();
```

Using a `Distance`, or calling `getHeight()`, throws an `IllegalStateException` if no conversion is set up.

## How height is calculated

```text
height = stages × drum angle (radians) × drum radius
```

This expects the angle of the **drum**, not the motor, so the gear ratio has to be accounted for:

- **TalonFX:** set the ratio in the [motor config](../hardware/talonfx.md#gear-ratios).
- **SPARK MAX:** pass [the drum radius divided by the gear ratio](../hardware/sparkmax.md#gear-ratios).

:::warning
The simulation reports **motor** rotation, like a SPARK MAX. If you set the ratio in a TalonFX config, simulated heights will be wrong by that ratio. See [Elevator limitations](../hardware/simulation.md#elevator-limitations).
:::

## Reading position

```java
Distance height = elevator.getHeight();
Angle angle = elevator.getPosition();
double radiansPerSecond = elevator.getVelocityRadPerSec();
```

## Homing

The position is set to zero when the code starts. To zero it again, for example at a limit switch:

```java
elevator.resetPosition(Radians.of(0));
```

## Visualization

With visualization on, the mechanism logs one `Pose3d` per stage to `<name>/RobotComponents`. The last pose is the carriage, and the stages below it are spaced evenly. All poses move straight up the Z axis from the robot origin.
