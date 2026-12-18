---
title: Simulation
---

# Simulation

Each mechanism has a simulated IO class built on WPILib's physics models:

| Class | Use with | WPILib model |
|---|---|---|
| `RollerIOSim` | `Roller` | `FlywheelSim` |
| `PivotIOSim` | `Pivot` | `SingleJointedArmSim`, with gravity |
| `LinearSystemIOSim` | `LinearSystem` | `ElevatorSim`, with gravity |

All three take a motor model, the mechanism's physical properties, `kP`, `kD` and the number of follower motors. Count every motor in the `DCMotor` model: for a leader and one follower, use `DCMotor.getKrakenX60(2)` and `1`.

The simulation runs its own PID controller, whose output is in volts and limited to ±12. Its gains are separate from the ones in your motor config.

## Roller

```java
RollerIO io =
    new RollerIOSim(
        DCMotor.getKrakenX60(1),
        new MotorIO.RotationalMechanismConstraints(
            2.0, // gear ratio
            0.01, // moment of inertia, kg·m²
            0, 0, 0, 0), // unused for rollers
        0.3, // kP, volts per rotation per second of error
        0.0, // kD
        0); // followers
```

There's no feedforward, so a simulated roller settles below its target speed. Raise `kP` to shrink the gap.

## Pivot

```java
PivotIO io =
    new PivotIOSim(
        DCMotor.getKrakenX60(1),
        new MotorIO.RotationalMechanismConstraints(
            75.0, // gear ratio
            SingleJointedArmSim.estimateMOI(0.5, 2.0), // arm length in m, mass in kg
            0.5, // arm length, m
            Math.toRadians(0), // minimum angle
            Math.toRadians(130), // maximum angle
            Math.toRadians(0)), // starting angle
        60.0, // kP, volts per rotation of error
        0.0, // kD
        0); // followers
```

An angle of zero is horizontal.

## Elevator

```java
LinearSystemIO io =
    new LinearSystemIOSim(
            DCMotor.getKrakenX60(2),
            new MotorIO.LinearMechanismConstraints(
                1.0, // gear ratio
                5.0, // carriage mass, kg
                0.02, // drum radius, m
                0.0, // minimum height, m
                1.5), // maximum height, m
            5.0, // kP, volts per motor rotation of error
            0.0, // kD
            1) // followers
        .withProfiledPID(20.0, 40.0) // motor rotations/s and rotations/s²
        .withFeedforward(new ElevatorFeedforward(0.0, 0.2, 4.0)); // kS, kG, kV
```

`withProfiledPID` and `withFeedforward` are optional.

### Elevator limitations

- **Gear ratio:** the simulation reports motor rotation, but `LinearSystem` expects drum rotation. With a gear ratio other than 1, `getHeight()` is off by that ratio, and so is the height the simulated carriage actually moves to. To correct it, pass `drumRadius / gearRatio` to `configureMotionConversion` when simulating. Keep the real radius in `LinearMechanismConstraints`.
- **Stages:** the simulation treats the elevator as a single stage, so heights are also off if you pass more than one stage to `configureMotionConversion`.
- **Velocity control:** `runVelocity` has no effect in simulation.

## Sensors

Use an empty lambda for an encoder you don't want to simulate. [Sensors](sensors.md#simulated-beam-break) covers simulated beam breaks.

```java
EncoderIO encoder = inputs -> {};
```
