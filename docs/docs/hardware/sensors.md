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
| `MotorIOSparkMax.getAbsoluteEncoder(double)` | Absolute encoder connected to a SPARK MAX |

`getAbsoluteEncoder()` assumes the encoder is mounted 1:1 with the mechanism. Use `getAbsoluteEncoder(sensorToMechanismRatio)` if the encoder rotates relative to the mechanism.

Encoders are passed to a `Pivot` or `LinearSystem`, which updates and logs the encoder automatically:

```java
EncoderIO encoderIO =
    switch (Constants.currentMode) {
      case REAL ->
          new EncoderIOCANcoder(
              Constants.CANConstants.SUPERSTRUCTURE,
              Constants.CANConstants.ARM_ENCODER,
              ArmConstants.ENCODER_CONFIG);
      // Disable the encoder in simulation and replay
      default -> inputs -> {};
    };
Pivot pivot = new Pivot("Arm", pivotIO, encoderIO);

// Get the position of the encoder
Angle absolutePosition = pivot.getAbsolutePosition();
```

The CANcoder is updated at 100 Hz by default. To change this, provide a frequency as the fourth argument.

### Creating a Custom Encoder

`EncoderIO` is a functional interface, so other encoders can be added using a lambda expression:

```java
EncoderIO encoderIO =
    inputs -> {
      // Read data from the encoder
      inputs.connected = true;
      inputs.absolutePosition = Rotations.of(0.25);
    };
```

## Distance Sensors

The `DistanceSensorIO` interface represents a distance sensor or beam break. Unlike encoders, distance sensors are updated and logged by your subsystem:

```java
public class Trader extends Subsystem {
  private static final double LOADED_THRESHOLD_MM = 150.0;

  private final DistanceSensorIO beambreak;
  private final DistanceSensorIOInputsAutoLogged beambreakInputs =
      new DistanceSensorIOInputsAutoLogged();

  private final Alert beambreakDisconnectedAlert =
      new Alert(
          "Trader/BeambreakDisconnected", "Trader beam break disconnected.", Alert.Level.HIGH);

  public Trader(DistanceSensorIO beambreak) {
    this.beambreak = beambreak;
  }

  @Override
  public void periodic() {
    beambreak.updateInputs(beambreakInputs);
    Logger.processInputs("Trader/DistanceSensor", beambreakInputs);
    beambreakDisconnectedAlert.set(!beambreakInputs.connected);
  }

  public boolean isLoaded() {
    return beambreakInputs.measurementValid
        && beambreakInputs.distanceMillimeters < LOADED_THRESHOLD_MM;
  }
}
```

:::info
saxon-util does not currently include a hardware implementation of `DistanceSensorIO`. Support for the LaserCAN is disabled in the current version, but will be added soon.
:::

### Simulating a Beam Break

The `beambreakSim` method creates a simulated sensor from a `BooleanSupplier` and a threshold in millimeters. The distance is 1 mm below the threshold when the beam is broken, and 1 mm above it otherwise.

```java
DistanceSensorIO beambreak = DistanceSensorIO.beambreakSim(() -> hasSimulatedPiece, 150.0);
```
