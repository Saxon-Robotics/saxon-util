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
        DCMotor.getKrakenX44(2),
        new MotorIO.RotationalMechanismConstraints(
            1, // Gear ratio
            GripperConstants.MOI, // Moment of inertia (kg * m^2)
            0, 0, 0, 0), // Not used by rollers
        0.5, // kP (volts per rotation/sec)
        0, // kD
        1); // Number of followers
```

The simulated roller does not include feedforward, so its velocity will settle below the setpoint. Increase `kP` to reduce the error.

## Pivot

```java
PivotIO io =
    new PivotIOSim(
        DCMotor.getKrakenX60(1),
        new MotorIO.RotationalMechanismConstraints(
            ArmConstants.GEAR_RATIO,
            SingleJointedArmSim.estimateMOI(ArmConstants.RADIUS, ArmConstants.MASS),
            ArmConstants.RADIUS, // Arm length (meters)
            ArmConstants.MIN_ANGLE_RAD,
            ArmConstants.MAX_ANGLE_RAD,
            ArmConstants.MAX_ANGLE_RAD), // Starting angle
        ArmConstants.PIVOT_CONFIG.Slot0.kP, // kP (volts per rotation)
        ArmConstants.PIVOT_CONFIG.Slot0.kD, // kD
        0); // Number of followers
```

When using a TalonFX with voltage control, the gains from the motor configuration can be used as a starting point because they have the same units.

The simulation includes gravity, where an angle of zero is horizontal. The moment of inertia can be found using CAD software, or estimated from the length and mass of the arm as shown above.

## Elevator

```java
LinearSystemIO io =
    new LinearSystemIOSim(
            DCMotor.getKrakenX60(2),
            new MotorIO.LinearMechanismConstraints(
                ElevatorConstants.GEAR_RATIO,
                ElevatorConstants.CARRIAGE_MASS, // Kilograms
                ElevatorConstants.DRUM_RADIUS * ElevatorConstants.NUM_STAGES, // Meters
                ElevatorConstants.MIN_HEIGHT_METERS,
                ElevatorConstants.MAX_HEIGHT_METERS),
            // kP (volts per motor rotation)
            ElevatorConstants.MOTOR_CONFIG.Slot0.kP / ElevatorConstants.GEAR_RATIO,
            // kD
            ElevatorConstants.MOTOR_CONFIG.Slot0.kD / ElevatorConstants.GEAR_RATIO,
            1) // Number of followers
        // Max velocity (motor rotations/sec) and acceleration (motor rotations/sec^2)
        .withProfiledPID(
            ElevatorConstants.MAX_VELOCITY * ElevatorConstants.GEAR_RATIO,
            ElevatorConstants.MAX_ACCELERATION * ElevatorConstants.GEAR_RATIO);
```

The simulation includes gravity. The motion profile is optional. Feedforward can also be added by calling `withFeedforward` with an `ElevatorFeedforward`, which uses meters per second at the carriage.

### Elevator Limitations

The elevator simulation has several limitations in the current version:

- **Gear ratio:** The simulation reports the angle of the _motor_ rather than the drum. To correct the height, divide the drum radius by the gear ratio in `configureMotionConversion` when running in simulation.
- **Multiple stages:** The elevator is always simulated with a single stage. To correct the height, multiply the drum radius by the number of stages in `LinearMechanismConstraints`, as shown above.
- **Velocity control:** The `runVelocity` method has no effect.

Both corrections are used in the [example elevator subsystem](../mechanisms/linear-system.mdx#example-subsystem).
