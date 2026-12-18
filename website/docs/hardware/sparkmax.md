---
title: SPARK MAX
---

# SPARK MAX

`MotorIOSparkMax` runs brushless motors such as the NEO, and works with `Roller`, `Pivot` and `LinearSystem`.

```java
// One motor
MotorIOSparkMax io = new MotorIOSparkMax(CANPort.CAN_S0, 1, sparkConfig);

// With followers 2 and 3, where 3 spins the opposite way to the leader
MotorIOSparkMax group =
    new MotorIOSparkMax(
        CANPort.CAN_S0, 1, sparkConfig, new int[] {2, 3}, new boolean[] {false, true});
```

The two arrays must be the same length.

:::warning
When there are followers, the constructor changes the config object you pass in, setting it to follow the leader. Don't reuse that object for another motor.
:::

## Gear ratios

`MotorIOSparkMax` always works in **motor** rotations. The REVLib version this library uses (2027.0.0-alpha-9) has no conversion factor settings, so you have to apply the gear ratio yourself:

- **Roller:** multiply targets by the ratio and divide readings by it.

  ```java
  roller.runVelocity(40.0 * gearRatio);
  double rollerRps = roller.getVelocityRPS() / gearRatio;
  ```

- **Pivot:** do the same with angles. The logged position, and any visualization, will show the motor's angle.

  ```java
  pivot.runPosition(Degrees.of(45).times(gearRatio));
  double armDegrees = pivot.getPositionDeg() / gearRatio;
  ```

- **LinearSystem:** divide the drum radius by the ratio once, and heights come out right everywhere.

  ```java
  LinearSystem elevator =
      new LinearSystem.Builder("Elevator", io)
          .configureMotionConversion(1, drumRadiusMeters / gearRatio)
          .build();
  ```

This assumes the closed loop uses the motor's built-in encoder, which is the default.

## Position control type

Position control uses `kPosition` by default. To use MAXMotion:

```java
MotorIOSparkMax io =
    new MotorIOSparkMax(CANPort.CAN_S0, 1, sparkConfig)
        .withPositionControlType(SparkLowLevel.ControlType.kMAXMotionPositionControl);
```

Other control types throw an `IllegalArgumentException`.

## Absolute encoder

`getAbsoluteEncoder()` returns an `EncoderIO` for an encoder wired to the SPARK MAX data port:

```java
MotorIOSparkMax io = new MotorIOSparkMax(CANPort.CAN_S0, 4, sparkConfig);
Pivot pivot = new Pivot("Arm", io, io.getAbsoluteEncoder());
```

Read it with `pivot.getAbsolutePosition()`. `pivot.getPosition()` always reads the motor's built-in encoder. You can use the absolute encoder in two ways:

- **At startup only:** copy its position into the built-in encoder at the end of your subsystem's constructor. Targets then need the gear ratio, as described above.

  ```java
  pivot.resetPosition(pivot.getAbsolutePosition(true).times(gearRatio));
  ```

- **For control:** select it with `feedbackSensor(FeedbackSensor.kAbsoluteEncoder)` in your closed-loop config. Targets are then measured at the absolute encoder, so if it's mounted on the mechanism, don't multiply them by the gear ratio.

## Custom requests and callbacks

```java
MotorIOSparkMax io =
    new MotorIOSparkMax(CANPort.CAN_S0, 1, sparkConfig)
        .addControlRequest((motor, output) -> motor.setThrottle(output))
        .addCallback(motor -> motor.clearFaults());
Roller roller = new Roller("Intake", io);

roller.getIO().setOutput(0, 0.5); // the custom request
roller.getIO().runCallback(1); // the callback
```

They're numbered together from zero, in the order you add them. These calls skip [over-temperature protection](../mechanisms/common.md#over-temperature-protection).
