---
title: Simulation
---

# Simulation

saxon-util includes a physics simulation for each type of mechanism. This allows robot code to be tested without a robot. The simulations are based on the [physics simulation classes](https://docs.wpilib.org/en/stable/docs/software/wpilib-tools/robot-simulation/physics-sim.html) in WPILib:

| Implementation | Mechanism | WPILib Class |
|---|---|---|
| `RollerIOSim` | `Roller` | `FlywheelSim` |
| `PivotIOSim` | `Pivot` | `SingleJointedArmSim` |
| `LinearSystemIOSim` | `LinearSystem` | `ElevatorSim` |

Each simulation requires a motor model, the physical properties of the mechanism, PID gains, and the number of followers.

:::note
The simulation uses its own PID controller with an output in volts. Its gains are separate from the gains in the motor configuration and will usually be different.
:::

:::tip
The motor model should include **every** motor in the mechanism. For example, a mechanism with one leader and one follower should use `DCMotor.getKrakenX60(2)`.
:::

## Roller

```java
RollerIO io =
    new RollerIOSim(
        DCMotor.getKrakenX60(1),
        new MotorIO.RotationalMechanismConstraints(
            2.0, // Gear ratio
            0.01, // Moment of inertia (kg * m^2)
            0, 0, 0, 0), // Not used by rollers
        0.3, // kP (volts per rotation/sec)
        0.0, // kD
        0); // Number of followers
```

The simulated roller does not include feedforward, so its velocity will settle below the setpoint. Increase `kP` to reduce the error.

## Pivot

```java
PivotIO io =
    new PivotIOSim(
        DCMotor.getKrakenX60(1),
        new MotorIO.RotationalMechanismConstraints(
            75.0, // Gear ratio
            SingleJointedArmSim.estimateMOI(0.5, 2.0), // Moment of inertia (kg * m^2)
            0.5, // Arm length (meters)
            Math.toRadians(0.0), // Minimum angle
            Math.toRadians(130.0), // Maximum angle
            Math.toRadians(0.0)), // Starting angle
        60.0, // kP (volts per rotation)
        0.0, // kD
        0); // Number of followers
```

The simulation includes gravity, where an angle of zero is horizontal. The moment of inertia can be found using CAD software, or estimated from the length and mass of the arm as shown above.

## Elevator

```java
LinearSystemIO io =
    new LinearSystemIOSim(
        DCMotor.getKrakenX60(2),
        new MotorIO.LinearMechanismConstraints(
            1.0, // Gear ratio
            5.0, // Carriage mass (kg)
            0.02, // Drum radius (meters)
            0.0, // Minimum height (meters)
            1.5), // Maximum height (meters)
        5.0, // kP (volts per motor rotation)
        0.0, // kD
        1); // Number of followers
```

The simulation includes gravity. A motion profile and feedforward can be added to more closely match the behavior of the real mechanism:

```java
LinearSystemIO io =
    new LinearSystemIOSim(DCMotor.getKrakenX60(2), elevatorConstraints, 5.0, 0.0, 1)
        // Max velocity (motor rotations/sec) and acceleration (motor rotations/sec^2)
        .withProfiledPID(20.0, 40.0)
        // kS, kG, and kV
        .withFeedforward(new ElevatorFeedforward(0.0, 0.2, 4.0));
```

### Elevator Limitations

The elevator simulation has several limitations in the current version:

- **Gear ratio:** The simulation reports the angle of the _motor_ rather than the drum. If the gear ratio is not 1:1, heights will be incorrect. To correct this, pass the drum radius divided by the gear ratio to `configureMotionConversion` when running in simulation. The values in `LinearMechanismConstraints` should not be changed.
- **Multiple stages:** The elevator is always simulated with a single stage. Heights will be incorrect if more than one stage is passed to `configureMotionConversion`.
- **Velocity control:** The `runVelocity` method has no effect.
