---
title: Your first subsystem
---

# Your first subsystem

This page builds an intake: one roller driven by a TalonFX, which also runs in simulation and log replay.

## 1. Define the robot mode

The code picks its hardware based on where it's running, so add a mode to your constants:

```java
package first.robot;

import org.wpilib.framework.RobotBase;

public final class Constants {
  public enum Mode {
    REAL,
    SIM,
    REPLAY
  }

  /** Change this to REPLAY to replay a log file. */
  public static final Mode simMode = Mode.SIM;

  public static final Mode currentMode = RobotBase.isReal() ? Mode.REAL : simMode;
}
```

## 2. Write the subsystem

```java
package first.robot;

import com.ctre.phoenix6.CANBus;
import com.ctre.phoenix6.configs.Slot0Configs;
import com.ctre.phoenix6.configs.TalonFXConfiguration;
import org.saxonrobotics.saxonutil.lib.io.motors.MotorIO;
import org.saxonrobotics.saxonutil.lib.io.motors.MotorIOTalonFX;
import org.saxonrobotics.saxonutil.lib.io.motors.roller.Roller;
import org.saxonrobotics.saxonutil.lib.io.motors.roller.RollerIO;
import org.saxonrobotics.saxonutil.lib.io.motors.roller.RollerIOSim;
import org.saxonrobotics.saxonutil.lib.subsystems.Subsystem;
import org.wpilib.command3.Command;
import org.wpilib.hardware.bus.CANPort;
import org.wpilib.math.system.DCMotor;

public class Intake extends Subsystem {
  private static final int MOTOR_ID = 1;
  private static final double GEAR_RATIO = 2.0;

  private final Roller roller;

  public Intake() {
    RollerIO io =
        switch (Constants.currentMode) {
          case REAL -> {
            TalonFXConfiguration config =
                new TalonFXConfiguration().withSlot0(new Slot0Configs().withKP(0.3).withKV(0.24));
            config.Feedback.SensorToMechanismRatio = GEAR_RATIO;
            yield new MotorIOTalonFX.Builder(new CANBus(CANPort.CAN_S0), MOTOR_ID, config).build();
          }
          case SIM ->
              new RollerIOSim(
                  DCMotor.getKrakenX60(1),
                  // gear ratio and moment of inertia; the other values don't apply to rollers
                  new MotorIO.RotationalMechanismConstraints(GEAR_RATIO, 0.01, 0, 0, 0, 0),
                  0.3, // kP
                  0.0, // kD
                  0); // follower motors
          case REPLAY -> new RollerIO() {};
        };

    roller = new Roller("Intake", io);
  }

  @Override
  public void periodic() {
    roller.periodic(); // always call this first
  }

  public Command intake() {
    return startEnd(() -> roller.runVelocity(30.0), roller::stop).named("Intake");
  }

  public Command eject() {
    return startEnd(() -> roller.runVoltage(-6.0), roller::stop).named("Eject");
  }
}
```

The gains are only starting points. Tune them for your own mechanism.

## 3. Run it from `Robot`

`SubsystemManager` calls `periodic()` on every subsystem. Call it before the command scheduler, so that commands see fresh sensor data:

```java
package first.robot;

import org.littletonrobotics.junction.LoggedRobot;
import org.saxonrobotics.saxonutil.lib.subsystems.SubsystemManager;
import org.wpilib.command3.Scheduler;
import org.wpilib.command3.button.CommandXboxController;

public class Robot extends LoggedRobot {
  private final Intake intake;
  private final CommandXboxController driver = new CommandXboxController(0);

  public Robot() {
    // Configure and start the AdvantageKit Logger here, before creating subsystems.

    intake = new Intake();
    driver.a().whileTrue(intake.intake());
    driver.b().whileTrue(intake.eject());
  }

  @Override
  public void robotPeriodic() {
    SubsystemManager.getInstance().periodic();
    Scheduler.getDefault().run();
  }
}
```

:::warning
If you leave out `SubsystemManager.getInstance().periodic()`, inputs never update. Logged values stay at zero, simulations don't move and over-temperature protection doesn't run.
:::

## 4. Check the logs

Run the simulation and open AdvantageScope. You should see:

- `Intake/VelocityRPS`, `Intake/AppliedVoltage` and the other motor inputs
- `Intake/MotorMode` and `Intake/SetpointRPS` under the outputs (`RealOutputs`)

The full list is in [Logged values](mechanisms/common.md#logged-values).
