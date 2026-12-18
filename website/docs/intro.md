---
slug: /
title: Introduction
---

# saxon-util

Java utility classes for FRC robots from Saxon Robotics. The library is built on WPILib 2027, Commands v3 and [AdvantageKit](https://docs.advantagekit.org/).

## What's in it

- **[Mechanism classes](mechanisms/common.md)** for rollers, pivots and linear systems such as elevators. They handle logging, over-temperature shutdown and neutral mode.
- **[Hardware IO](io-layer.md)** for TalonFX and SPARK MAX motors, plus physics simulations. They share the same interfaces, so subsystem code stays nearly the same whichever you use.
- **[A `Subsystem` base class](subsystems.md)** with `enable()`, `disable()` and `periodic()` methods.
- **[Command factories](commands.md)** such as `runOnce` and `startEnd`, ported from Commands v2 to Commands v3.
- **[Controller helpers](controllers.md)**: a rumble manager with priorities, and a Guitar Hero controller wrapper.

## Where to start

1. [Install the library](installation.md).
2. [Build your first subsystem](getting-started.md).
3. Read about [the IO layer](io-layer.md) to see how real, simulated and replayed hardware fit together.

:::note
saxon-util targets alpha releases of WPILib 2027 and its vendor libraries. Expect APIs to change between versions.
:::
