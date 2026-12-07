package org.saxonrobotics.saxonutil.lib.subsystems;

import lombok.Getter;
import org.saxonrobotics.saxonutil.lib.commands.Commands;
import org.wpilib.command3.button.RobotModeTriggers;

public class SubsystemManager {
  private static SubsystemManager instance;

  /** Returns the singleton instance of the {@link SubsystemManager}. */
  public static SubsystemManager getInstance() {
    if (instance == null) {
      instance = new SubsystemManager();
    }
    return instance;
  }

  @Getter private boolean robotEnabled;

  private Subsystem[] subsystems = {};

  private SubsystemManager() {
    RobotModeTriggers.disabled()
        .onTrue(Commands.Unnamed.runOnce(this::disable))
        .onFalse(Commands.Unnamed.runOnce(this::enable));
  }

  void registerSubsystem(Subsystem... subsystems) {
    Subsystem[] allSubsystems = new Subsystem[this.subsystems.length + subsystems.length];
    System.arraycopy(this.subsystems, 0, allSubsystems, 0, this.subsystems.length);
    System.arraycopy(subsystems, 0, allSubsystems, this.subsystems.length, subsystems.length);
    this.subsystems = allSubsystems;
  }

  /**
   * Runs the periodic method of each registered subsystem. Call this at the start of your main
   * robotPeriodic() method.
   */
  public void periodic() {
    for (Subsystem subsystem : subsystems) {
      subsystem.periodic();
    }
  }

  private void enable() {
    robotEnabled = true;
    for (Subsystem subsystem : subsystems) {
      subsystem.enable();
    }
  }

  private void disable() {
    robotEnabled = false;
    for (Subsystem subsystem : subsystems) {
      subsystem.disable();
    }
  }
}
