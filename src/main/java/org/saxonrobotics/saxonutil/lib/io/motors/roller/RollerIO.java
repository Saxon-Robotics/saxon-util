package org.saxonrobotics.saxonutil.lib.io.motors.roller;

import org.littletonrobotics.junction.AutoLog;
import org.saxonrobotics.saxonutil.lib.io.motors.MotorIO;

public interface RollerIO extends MotorIO {
  @AutoLog
  class RollerIOInputs extends MotorIOInputs {
    public double velocityRPS;
  }

  default void updateInputs(RollerIOInputs inputs) {}

  default void setVelocity(double rps) {}

  /** Create a blank replay implementation that reports the given number of followers. */
  static RollerIO replay(int numFollowers) {
    return new RollerIO() {
      @Override
      public int getNumFollowers() {
        return numFollowers;
      }
    };
  }
}
