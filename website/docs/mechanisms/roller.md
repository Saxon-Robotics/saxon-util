---
title: Roller
---

# Roller

`Roller` is for anything that spins freely: intakes, indexers and flywheels.

```java
Roller roller = new Roller("Intake", io);

// Or choose the neutral mode: this one always brakes
Roller indexer = new Roller("Indexer", io, () -> true);
```

A roller coasts by default when stopped.

## Control

```java
roller.runVoltage(6.0);
roller.runVelocity(40.0); // rotations per second
roller.stop();
```

`runVelocity` uses the motor controller's closed loop, so set its gains in the motor config. On a TalonFX with a gear ratio in its config, the velocity is the roller's speed. Otherwise it's the motor's speed. See gear ratios for [TalonFX](../hardware/talonfx.md#gear-ratios) and [SPARK MAX](../hardware/sparkmax.md#gear-ratios).

## Reading velocity

```java
double rps = roller.getVelocityRPS();
boolean atSpeed = Math.abs(rps - 40.0) < 2.0;
```

`getVelocity()` returns the same value as an `AngularVelocity`.
