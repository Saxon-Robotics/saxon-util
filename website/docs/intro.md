---
slug: /
title: What is saxon-util?
---

# What is saxon-util?

saxon-util is a Java library of utility classes for FRC robots, developed by Saxon Robotics. It is built on WPILib 2027 for Systemcore, Commands v3, and [AdvantageKit](https://docs.advantagekit.org).

Most FRC robots are made of the same few mechanisms: rollers, pivots, and elevators. Each one needs code to control its motors, log its data, and run in simulation. saxon-util provides this code, so your subsystems only need to describe what the mechanism should _do_.

## Features

- **[Mechanisms](mechanisms/common.md):** Ready-made classes for rollers, pivots, and linear systems, with built-in logging and over-temperature protection.
- **[Hardware support](io-layer.md):** Implementations for TalonFX and SPARK MAX motor controllers, as well as physics simulation and log replay.
- **[Subsystems](subsystems.md):** A base class with `enable()`, `disable()`, and `periodic()` methods.
- **[Commands](commands.md):** Factories such as `runOnce` and `startEnd` that work like their Commands v2 equivalents.
- **[Driver controls](controllers.md):** A rumble manager with priorities and a Guitar Hero controller class.

## Example

The code below creates a gripper powered by a TalonFX and runs it at 50 rotations per second. Its inputs, setpoint, and control mode are logged automatically.

```java
// Create the hardware implementation
RollerIO io =
    new MotorIOTalonFX.Builder(
            CANConstants.SUPERSTRUCTURE, CANConstants.GRIPPER_TOP, GripperConstants.MOTOR_CONFIG)
        .build();

// Create the mechanism
Roller roller = new Roller("Gripper", io);

// Run the gripper at 50 rotations per second
roller.runVelocity(GripperConstants.RPS);
```

## Next Steps

1. Follow the [installation guide](installation.mdx) to add saxon-util to your robot project.
2. Create [your first subsystem](getting-started.mdx).
3. Read about [the IO layer](io-layer.md) to learn how the library is structured.

:::info
saxon-util is built on alpha releases of WPILib 2027 and its vendor libraries. APIs may change between versions.
:::
