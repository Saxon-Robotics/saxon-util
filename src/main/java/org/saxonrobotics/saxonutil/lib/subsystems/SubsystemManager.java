package org.saxonrobotics.saxonutil.lib.subsystems;

import java.util.HashSet;
import java.util.Set;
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

  private final Set<Subsystem> subsystems = new HashSet<>();

  private SubsystemManager() {
    RobotModeTriggers.disabled()
        .onTrue(Commands.Unnamed.runOnce(this::disable))
        .onFalse(Commands.Unnamed.runOnce(this::enable));
  }

  public void registerSubsystem(Subsystem... subsystems) {
    for (Subsystem subsystem : subsystems) {
      if (subsystem == null || this.subsystems.contains(subsystem)) {
        continue;
      }
      this.subsystems.add(subsystem);
    }
  }

  /**
   * Runs the periodic method of each registered subsystem. Call this at the start of your main
   * robotPeriodic() method.
   */
  public void periodic() {
    subsystems.forEach(Subsystem::periodic);
  }

  private void enable() {
    robotEnabled = true;
    subsystems.forEach(Subsystem::enable);
  }

  private void disable() {
    robotEnabled = false;
    subsystems.forEach(Subsystem::disable);
  }
}
