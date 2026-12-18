---
title: Sensors
---

# Sensors

## Encoders

`EncoderIO` represents an absolute encoder. Pass one to a `Pivot` or `LinearSystem`, which then updates and logs it for you.

| Implementation | Hardware |
|---|---|
| `EncoderIOCANcoder` | CTRE CANcoder |
| `MotorIOSparkMax.getAbsoluteEncoder()` | Absolute encoder wired to a SPARK MAX |

```java
EncoderIO encoder = new EncoderIOCANcoder(canBus, 7, encoderConfig);
Pivot pivot = new Pivot("Arm", io, encoder);

Angle absolute = pivot.getAbsolutePosition();
```

A CANcoder updates at 100 Hz unless you pass a different rate as the fourth constructor argument.

`EncoderIO` has one method, so other encoders can be written as a lambda:

```java
EncoderIO encoder =
    inputs -> {
      inputs.connected = true;
      inputs.absolutePosition = Rotations.of(0.25); // read from your device
    };
```

## Distance sensors

`DistanceSensorIO` is for distance sensors and beam breaks. No mechanism class wraps it, so update and log it in your subsystem:

```java
public class Indexer extends Subsystem {
  private final DistanceSensorIO sensor;
  private final DistanceSensorIOInputsAutoLogged inputs = new DistanceSensorIOInputsAutoLogged();

  public Indexer(DistanceSensorIO sensor) {
    this.sensor = sensor;
  }

  @Override
  public void periodic() {
    sensor.updateInputs(inputs);
    Logger.processInputs("Indexer/Sensor", inputs);
  }

  public boolean hasPiece() {
    return inputs.connected && inputs.measurementValid && inputs.distanceMillimeters < 50;
  }
}
```

:::note
There's no ready-made hardware implementation at the moment. The LaserCAN one is commented out in the source.
:::

### Simulated beam break

`beambreakSim` turns a true/false condition into a distance reading. It reports 1 mm below the threshold when the condition is true, and 1 mm above when it's false:

```java
DistanceSensorIO sensor = DistanceSensorIO.beambreakSim(() -> simulatedPiece, 50);
```
