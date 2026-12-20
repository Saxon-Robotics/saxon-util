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

## The Robot Code Crashes With "Alert Already Allocated"

Every alert requires a unique ID. This error occurs when:

- Two mechanisms are created with the same name. Each mechanism creates its own alerts using its name.
- Two alerts in your code use the same ID and level.
- An alert uses the name of a mechanism as its ID.

Use a descriptive ID for each alert, such as `Gripper/TopDisconnected`. See [Reading Data](mechanisms/common.md#reading-data) for an example.

## Buttons Do Not Run Any Commands

Bindings created in an opmode are only active while that opmode is selected. Check that:

1. The correct opmode is selected on the Driver Station, and the robot is enabled.
2. The opmode has the `@Teleop` annotation, and is in the same package as the `Robot` class or in a package inside it.
3. `Scheduler.getDefault().run()` is called in `robotPeriodic()`.

## A Command Ends Immediately

Commands started with `fork` are canceled when the command that started them ends. If the last line of a coroutine is `co.fork(...)`, the forked commands only run for one loop cycle. Use `co.await(...)` or `co.awaitAll(...)` instead. See [Combining Subsystems](commands.md#combining-subsystems) for an example.

## Data Is Missing During Replay

Subsystems should be created _after_ calling `Logger.start()`. Create them at the end of the `Robot` constructor rather than in a field initializer, as shown in [Your First Subsystem](getting-started.mdx#step-4-updating-the-robot-class). See [Uninitialized Inputs](https://docs.advantagekit.org/getting-started/common-issues/uninitialized-inputs) in the AdvantageKit documentation for more information.

## The Motor Stops Responding

When a motor exceeds 75°C, it is stopped and all requests are ignored until it cools down. Check for an alert on the dashboard, or use `isTempCritical()`. The previous request is **not** resumed automatically.

## Positions or Velocities Are Off by the Gear Ratio

The gear ratio is handled by the motor IO. TalonFX motors read it from the `Feedback` configuration, while `MotorIOSparkMax` takes it as a constructor argument. In both cases, the ratio is the number of motor rotations per mechanism rotation. See the gear ratio sections for [TalonFX](hardware/talonfx.md#gear-ratios) and [SPARK MAX](hardware/sparkmax.md#gear-ratios).

For a SPARK MAX, also check the ratio passed to `getAbsoluteEncoder` and `withFeedbackToMechanismRatio` if the mechanism uses a geared absolute encoder.

If the elevator height or raw position and velocity are only incorrect in simulation, check that `LinearMechanismConstraints` and `configureMotionConversion` use the same number of stages. See [Elevator Units](hardware/simulation.md#elevator-units).

## A Simulated Roller Never Reaches Its Setpoint

The roller simulation does not include feedforward, so it settles below the requested velocity. Increase the simulation's `kP` to reduce the error.

## A Pivot Does Not Coast When Disabled

By default, a `Pivot` selects brake or coast mode when `stop()` is called. Call `stop()` in the `disable()` method of the subsystem to release the pivot when the robot is disabled, and in the `enable()` method to return to brake mode. See [Neutral Mode](mechanisms/common.md#neutral-mode).
