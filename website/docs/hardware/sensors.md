---
title: Sensors
---

# Sensors

saxon-util includes IO interfaces for absolute encoders and distance sensors. Like motors, sensors are logged using AdvantageKit and are supported in log replay.

## Absolute Encoders

The `EncoderIO` interface represents an absolute encoder. The following implementations are included:

| Implementation | Hardware |
|---|---|
| `EncoderIOCANcoder` | CTRE CANcoder |
| `MotorIOSparkMax.getAbsoluteEncoder()` | Absolute encoder connected to a SPARK MAX |

Encoders are passed to a `Pivot` or `LinearSystem`, which updates and logs the encoder automatically:

```java
EncoderIO encoder = new EncoderIOCANcoder(canBus, 7, encoderConfig);
Pivot pivot = new Pivot("Arm", io, encoder);

// Get the position of the encoder
Angle absolutePosition = pivot.getAbsolutePosition();
```

The CANcoder is updated at 100 Hz by default. To change this, provide a frequency as the fourth argument.

### Creating a Custom Encoder

`EncoderIO` is a functional interface, so other encoders can be added using a lambda expression:

```java
EncoderIO encoder =
    inputs -> {
      // Read data from the encoder
      inputs.connected = true;
      inputs.absolutePosition = Rotations.of(0.25);
    };
```

In simulation and replay, use an empty lambda expression to disable the encoder:

```java
EncoderIO encoder = inputs -> {};
```

## Distance Sensors

The `DistanceSensorIO` interface represents a distance sensor or beam break. Unlike encoders, distance sensors are updated and logged by your subsystem:

```java
public class Indexer extends Subsystem {
  private final DistanceSensorIO sensorIO;
  private final DistanceSensorIOInputsAutoLogged inputs = new DistanceSensorIOInputsAutoLogged();

  public Indexer(DistanceSensorIO sensorIO) {
    this.sensorIO = sensorIO;
  }

  @Override
  public void periodic() {
    sensorIO.updateInputs(inputs);
    Logger.processInputs("Indexer/Sensor", inputs);
  }

  /** Returns whether a game piece is within 50 mm of the sensor. */
  public boolean hasGamePiece() {
    return inputs.connected && inputs.measurementValid && inputs.distanceMillimeters < 50.0;
  }
}
```

:::info
saxon-util does not currently include a hardware implementation of `DistanceSensorIO`. Support for the LaserCAN is disabled in the current version.
:::

### Simulating a Beam Break

The `beambreakSim` method creates a simulated sensor from a `BooleanSupplier` and a threshold in millimeters. The distance is 1 mm below the threshold when the beam is broken, and 1 mm above it otherwise.

```java
DistanceSensorIO sensorIO = DistanceSensorIO.beambreakSim(() -> simulatedPiece, 50.0);
```
