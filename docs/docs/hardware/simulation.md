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
        ArmConstants.SIM_KP, // kP (volts per rotation)
        0, // kD
        0); // Number of followers
```

The simulation includes gravity, where an angle of zero is horizontal. The moment of inertia can be found using CAD software, or estimated from the length and mass of the arm as shown above.

## Elevator

```java
LinearSystemIO io =
    new LinearSystemIOSim(
            DCMotor.getKrakenX60(2),
            new MotorIO.LinearMechanismConstraints(
                ElevatorConstants.GEAR_RATIO,
                ElevatorConstants.CARRIAGE_MASS, // Kilograms
                ElevatorConstants.DRUM_RADIUS, // Meters
                ElevatorConstants.NUM_STAGES,
                ElevatorConstants.MIN_HEIGHT_METERS,
                ElevatorConstants.MAX_HEIGHT_METERS),
            ElevatorConstants.SIM_KP, // kP (volts per drum rotation)
            0, // kD
            1, // Number of followers
            new PIDController(
                ElevatorConstants.SIM_VELOCITY_KP,
                0,
                0)) // Velocity controller (optional, see below)
        // Max velocity (drum rotations/sec) and acceleration (drum rotations/sec^2)
        .withProfiledPID(
            ElevatorConstants.MAX_VELOCITY,
            ElevatorConstants.MAX_ACCELERATION);
```

The simulation includes gravity. The motion profile is optional. Feedforward can also be added by calling `withFeedforward` with an `ElevatorFeedforward`, which uses meters per second at the carriage.

The velocity controller is also optional. It is only needed to test velocity control, and the constructor without it leaves velocity control disabled. See [Velocity Control](#velocity-control).

### Elevator Units

`LinearSystemIOSim` reports the angle and velocity of the drum, matching the hardware motor IOs. Pass the number of stages in `LinearMechanismConstraints` so the simulated carriage uses the effective drum radius `drumRadius * numStages`. This should match the number of stages passed to `configureMotionConversion` in the `LinearSystem.Builder`.

### Velocity Control

The position gains are not reused for velocity. To call `runVelocity` on the simulated elevator, such as for manual control from a joystick, pass a `PIDController` as the last argument of the constructor:

```java
new LinearSystemIOSim(
    DCMotor.getKrakenX60(2),
    constraints,
    ElevatorConstants.SIM_KP,
    0,
    1,
    new PIDController(0.5, 0, 0)) // Volts per drum rotation per second
```

The controller measures the error in drum rotations per second and outputs volts, so its gains are separate from `SIM_KP` and must be tuned for the mechanism. Feedforward added with `withFeedforward` is also applied during velocity control, which reduces the steady state error.

:::warning
If the constructor without a `PIDController` is used, `setVelocity` does nothing. `runVelocity` will not move the simulated elevator, even though the same code works on the real robot.
:::
