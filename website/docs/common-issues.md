---
title: Common Issues
---

# Common Issues

This page lists common problems when using saxon-util, along with their solutions.

## Inputs Are Always Zero

If logged inputs never change, or if a simulated mechanism never moves, the `periodic()` methods are not being called. Check that:

1. `SubsystemManager.getInstance().periodic()` is called in `robotPeriodic()`.
2. The `periodic()` method of each mechanism is called in the subsystem's `periodic()` method.

:::danger
[Over-temperature protection](mechanisms/common.md#over-temperature-protection) also depends on `periodic()`. Motors are not protected if it is not called.
:::

## Data Is Missing During Replay

Subsystems should be created _after_ calling `Logger.start()`. Create them at the end of the `Robot` constructor rather than in field initializers. See [Uninitialized Inputs](https://docs.advantagekit.org/getting-started/common-issues/uninitialized-inputs) in the AdvantageKit documentation for more information.

## The Motor Stops Responding

When a motor exceeds 75°C, it is stopped and all requests are ignored until it cools down. Check for an alert on the dashboard, or use `isTempCritical()`. The previous request is **not** resumed automatically.

## Positions or Velocities Are Off by the Gear Ratio

The gear ratio is handled differently by each motor controller. TalonFX motors use the ratio from their configuration, while SPARK MAX motors always report _motor_ rotations. See the gear ratio sections for [TalonFX](hardware/talonfx.md#gear-ratios) and [SPARK MAX](hardware/sparkmax.md#gear-ratios).

If the elevator height is only incorrect in simulation, see [Elevator Limitations](hardware/simulation.md#elevator-limitations).

## A Simulated Roller Never Reaches Its Setpoint

The roller simulation does not include feedforward, so it settles below the requested velocity. Increase the simulation's `kP` to reduce the error.

## A Pivot Does Not Coast When Disabled

By default, a `Pivot` selects brake or coast mode when `stop()` is called. Call `stop()` in the `disable()` method of the subsystem to release the pivot when the robot is disabled. See [Neutral Mode](mechanisms/common.md#neutral-mode).

## A SPARK MAX Follows the Wrong Motor

The `MotorIOSparkMax` constructor modifies the configuration object when followers are used. Create a separate `SparkMaxConfig` for each mechanism rather than sharing one.
