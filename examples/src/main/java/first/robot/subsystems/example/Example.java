package first.robot.subsystems.example;

import static org.saxonrobotics.saxonutil.examples.Constants.CANConstants;
import static org.wpilib.units.Units.*;

import com.ctre.phoenix6.controls.MotionMagicVoltage;
import com.ctre.phoenix6.controls.PositionVoltage;
import com.ctre.phoenix6.signals.MotorAlignmentValue;
import org.saxonrobotics.saxonutil.examples.Constants;
import org.saxonrobotics.saxonutil.lib.io.motors.MotorIO;
import org.saxonrobotics.saxonutil.lib.io.motors.MotorIOSparkMax;
import org.saxonrobotics.saxonutil.lib.io.motors.MotorIOTalonFX;
import org.saxonrobotics.saxonutil.lib.io.motors.elevator.LinearSystem;
import org.saxonrobotics.saxonutil.lib.io.motors.elevator.LinearSystemIO;
import org.saxonrobotics.saxonutil.lib.io.motors.elevator.LinearSystemIOSim;
import org.saxonrobotics.saxonutil.lib.io.motors.pivot.Pivot;
import org.saxonrobotics.saxonutil.lib.io.motors.pivot.PivotIO;
import org.saxonrobotics.saxonutil.lib.io.motors.pivot.PivotIOSim;
import org.saxonrobotics.saxonutil.lib.io.motors.roller.Roller;
import org.saxonrobotics.saxonutil.lib.io.motors.roller.RollerIO;
import org.saxonrobotics.saxonutil.lib.io.motors.roller.RollerIOSim;
import org.saxonrobotics.saxonutil.lib.io.sensors.encoder.EncoderIO;
import org.saxonrobotics.saxonutil.lib.io.sensors.encoder.EncoderIOCANcoder;
import org.saxonrobotics.saxonutil.lib.subsystems.Subsystem;
import org.wpilib.hardware.bus.CANPort;
import org.wpilib.math.system.DCMotor;
import org.wpilib.simulation.SingleJointedArmSim;

public class Example extends Subsystem {
  private final Roller talonRoller;
  private final Roller sparkRoller;

  private final Pivot talonPivot;
  private final Pivot sparkPivot;

  private final LinearSystem talonElevator;
  private final LinearSystem sparkElevator;

  public Example() {
    /* TALON FX (Kraken/Falcon) MOTOR IO EXAMPLES */
    // Roller or flywheel with 4 total motors
    RollerIO talonRollerIO =
        switch (Constants.currentMode) {
          case REAL ->
              new MotorIOTalonFX.Builder(
                      CANConstants.EXAMPLE_CAN_BUS_0,
                      CANConstants.EXAMPLE_ROLLER_LEADER,
                      ExampleConstants.ROLLER_TALON_CONFIG)
                  .addFollower(CANConstants.EXAMPLE_ROLLER_FOLLOWER_1, MotorAlignmentValue.Aligned)
                  .addFollower(CANConstants.EXAMPLE_ROLLER_FOLLOWER_2, MotorAlignmentValue.Opposed)
                  .addFollower(CANConstants.EXAMPLE_ROLLER_FOLLOWER_3, MotorAlignmentValue.Opposed)
                  .build();
          case SIM ->
              new RollerIOSim(
                  DCMotor.getKrakenX60(4),
                  new MotorIO.RotationalMechanismConstraints(
                      ExampleConstants.ROLLER_GEAR_RATIO,
                      ExampleConstants.ROLLER_MOI,
                      ExampleConstants.ROLLER_RADIUS_METERS,
                      0,
                      0,
                      0),
                  0.3,
                  0,
                  3);
          case REPLAY -> RollerIO.replay(3);
        };
    // Pivot with one motor and an absolute encoder
    EncoderIO pivotEncoder =
        switch (Constants.currentMode) {
          case REAL ->
              new EncoderIOCANcoder(
                  CANConstants.EXAMPLE_CAN_BUS_1,
                  CANConstants.EXAMPLE_PIVOT_ENCODER,
                  ExampleConstants.PIVOT_ENCODER_CONFIG);
          default -> ignored -> {};
        };
    PivotIO talonPivotIO =
        switch (Constants.currentMode) {
          case REAL ->
              new MotorIOTalonFX.Builder(
                      CANConstants.EXAMPLE_CAN_BUS_1,
                      CANConstants.EXAMPLE_PIVOT_MOTOR,
                      ExampleConstants.PIVOT_TALON_CONFIG)
                  .addCANCoder(
                      (EncoderIOCANcoder)
                          pivotEncoder) /* automatically configures feedback on motor, not needed if
                                        FeedbackConfigs were manually set */
                  .addControlRequest(new MotionMagicVoltage(0)) // slot 0
                  .addControlRequest(new PositionVoltage(0)) // slot 1
                  .build();
          case SIM ->
              new PivotIOSim(
                  DCMotor.getKrakenX60(1),
                  new MotorIO.RotationalMechanismConstraints(
                      ExampleConstants.PIVOT_GEAR_RATIO,
                      SingleJointedArmSim.estimateMOI(0.5, 2),
                      0.5,
                      ExampleConstants.PIVOT_MIN_ANGLE.in(Radians),
                      ExampleConstants.PIVOT_MAX_ANGLE.in(Radians),
                      0),
                  60.0,
                  0.0,
                  0);
          case REPLAY -> PivotIO.replay(0);
        };
    // Elevator with one follower motor
    LinearSystemIO talonElevatorIO =
        switch (Constants.currentMode) {
          case REAL ->
              new MotorIOTalonFX.Builder(
                      CANConstants.EXAMPLE_CAN_BUS_0,
                      CANConstants.EXAMPLE_ELEVATOR_LEADER,
                      ExampleConstants.ELEVATOR_TALON_CONFIG)
                  .addFollower(CANConstants.EXAMPLE_ELEVATOR_FOLLOWER, MotorAlignmentValue.Aligned)
                  .addControlRequest(new MotionMagicVoltage(0))
                  .build();
          case SIM ->
              new LinearSystemIOSim(
                  DCMotor.getKrakenX60(2),
                  new MotorIO.LinearMechanismConstraints(
                      ExampleConstants.ELEVATOR_GEAR_RATIO,
                      ExampleConstants.ELEVATOR_LOAD_KG,
                      ExampleConstants.ELEVATOR_DRUM_RADIUS,
                      1,
                      ExampleConstants.ELEVATOR_MIN_HEIGHT.in(Meters),
                      ExampleConstants.ELEVATOR_MAX_HEIGHT.in(Meters)),
                  60.0,
                  0.0,
                  1);
          case REPLAY -> LinearSystemIO.replay(1);
        };

    /* SPARK MAX (NEO/other) MOTOR IO EXAMPLES */
    // Roller or flywheel with 4 total motors
    RollerIO sparkRollerIO =
        switch (Constants.currentMode) {
          case REAL ->
              new MotorIOSparkMax(
                  CANPort.CAN_S0,
                  CANConstants.EXAMPLE_ROLLER_LEADER,
                  ExampleConstants.ROLLER_SPARK_CONFIG,
                  ExampleConstants.ROLLER_GEAR_RATIO,
                  new int[] {
                    CANConstants.EXAMPLE_ROLLER_FOLLOWER_1,
                    CANConstants.EXAMPLE_ROLLER_FOLLOWER_2,
                    CANConstants.EXAMPLE_ROLLER_FOLLOWER_3
                  },
                  new boolean[] {false, true, true});
          case SIM ->
              new RollerIOSim(
                  DCMotor.getNEO(4),
                  new MotorIO.RotationalMechanismConstraints(
                      ExampleConstants.ROLLER_GEAR_RATIO,
                      ExampleConstants.ROLLER_MOI,
                      ExampleConstants.ROLLER_RADIUS_METERS,
                      0,
                      0,
                      0),
                  0.3,
                  0,
                  3);
          case REPLAY -> RollerIO.replay(3);
        };
    // Pivot with one motor and an absolute encoder
    PivotIO sparkPivotIO =
        switch (Constants.currentMode) {
          case REAL ->
              new MotorIOSparkMax(
                  CANPort.CAN_S0,
                  CANConstants.EXAMPLE_PIVOT_MOTOR,
                  ExampleConstants.PIVOT_SPARK_CONFIG,
                  ExampleConstants.PIVOT_GEAR_RATIO);
          case SIM ->
              new PivotIOSim(
                  DCMotor.getNEO(1),
                  new MotorIO.RotationalMechanismConstraints(
                      ExampleConstants.PIVOT_GEAR_RATIO,
                      SingleJointedArmSim.estimateMOI(0.5, 2),
                      0.5,
                      ExampleConstants.PIVOT_MIN_ANGLE.in(Radians),
                      ExampleConstants.PIVOT_MAX_ANGLE.in(Radians),
                      0),
                  60.0,
                  0.0,
                  0);
          case REPLAY -> PivotIO.replay(0);
        };
    EncoderIO sparkEncoderIO =
        switch (Constants.currentMode) {
          case REAL -> ((MotorIOSparkMax) sparkPivotIO).getAbsoluteEncoder();
          default -> ignored -> {};
        };
    // Elevator with one follower motor
    LinearSystemIO sparkElevatorIO =
        switch (Constants.currentMode) {
          case REAL ->
              new MotorIOSparkMax(
                  CANPort.CAN_S0,
                  CANConstants.EXAMPLE_ELEVATOR_LEADER,
                  ExampleConstants.ELEVATOR_SPARK_CONFIG,
                  ExampleConstants.ELEVATOR_GEAR_RATIO,
                  new int[] {CANConstants.EXAMPLE_ELEVATOR_FOLLOWER},
                  new boolean[] {false});
          case SIM ->
              new LinearSystemIOSim(
                  DCMotor.getNEO(2),
                  new MotorIO.LinearMechanismConstraints(
                      ExampleConstants.ELEVATOR_GEAR_RATIO,
                      ExampleConstants.ELEVATOR_LOAD_KG,
                      ExampleConstants.ELEVATOR_DRUM_RADIUS,
                      1,
                      ExampleConstants.ELEVATOR_MIN_HEIGHT.in(Meters),
                      ExampleConstants.ELEVATOR_MAX_HEIGHT.in(Meters)),
                  60.0,
                  0.0,
                  1);
          case REPLAY -> LinearSystemIO.replay(1);
        };

    // pass in the motor io objects to their respective mechanisms to finish
    // as you can see, the final instantiation works the same regardless of hardware
    talonRoller = new Roller("ExampleTalonRoller", talonRollerIO);
    sparkRoller = new Roller("ExampleSparkRoller", sparkRollerIO);
    talonPivot = new Pivot("ExampleTalonPivot", talonPivotIO, pivotEncoder);
    sparkPivot = new Pivot("ExampleSparkPivot", sparkPivotIO, sparkEncoderIO);
    talonElevator =
        new LinearSystem.Builder("ExampleTalonLinearSystem", talonElevatorIO)
            .configureMotionConversion(1, ExampleConstants.ELEVATOR_DRUM_RADIUS)
            .build();
    sparkElevator =
        new LinearSystem.Builder("ExampleSparkLinearSystem", sparkElevatorIO)
            .configureMotionConversion(1, ExampleConstants.ELEVATOR_DRUM_RADIUS)
            .build();

    // if you wanted to use a SPARK MAX with a CANcoder, you would have to 'seed' the motor's
    // built-in encoder using the CANcoder and then use the built-in encoder for everything else.
    // Example:
    Pivot sparkPivotWithCANCoder =
        new Pivot("SparkMaxPivotWithCANCoder", sparkPivotIO, pivotEncoder); // (your pivot object)
    sparkPivotWithCANCoder.resetPosition(
        sparkPivotWithCANCoder.getAbsolutePosition(true)); // put at end of constructor
  }

  @Override
  public void periodic() {
    // in your subsystem periodic() method, call the periodic() method of the motor object before
    // running your logic
    talonRoller.periodic();
    sparkRoller.periodic();

    talonPivot.periodic();
    sparkPivot.periodic();

    talonElevator.periodic();
    sparkElevator.periodic();
  }
}
