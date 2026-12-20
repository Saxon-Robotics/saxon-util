package org.saxonrobotics.saxonutil.lib.io.hid;

import java.util.*;
import java.util.function.Consumer;
import lombok.Setter;
import org.littletonrobotics.junction.Logger;
import org.wpilib.command3.button.CommandGamepad;
import org.wpilib.command3.button.CommandGenericHID;
import org.wpilib.command3.button.CommandXboxController;
import org.wpilib.driverstation.GenericHID;

/**
 * This class contains methods that are used throughout the codebase and are not bound to one
 * subsystem or class.
 */
public final class RumbleUtil {
  public record RumbleRequest(double left, double right, int priority, boolean isTriggerRumble)
      implements Comparable<RumbleRequest> {
    public RumbleRequest(double intensity, int priority) {
      this(intensity, intensity, priority, false);
    }

    public RumbleRequest(double left, double right, int priority) {
      this(left, right, priority, false);
    }

    @Override
    public int compareTo(RumbleRequest other) {
      return Integer.compare(other.priority, this.priority);
    }
  }

  private static CommandGenericHID driverController;
  private static CommandGenericHID operatorController;
  private static final PriorityQueue<RumbleRequest> driverRumble = new PriorityQueue<>();
  private static final PriorityQueue<RumbleRequest> operatorRumble = new PriorityQueue<>();

  /**
   * Callback to log the full queue of driver rumble requests. Recommended logging location:
   * 'RumbleUtil/DriverRumble/Queue'
   */
  @Setter private static Consumer<RumbleRequest[]> driverLoggingCallback;

  /**
   * Callback to log the full queue of operator rumble requests. Recommended logging location:
   * 'RumbleUtil/OperatorRumble/Queue'
   */
  @Setter private static Consumer<RumbleRequest[]> operatorLoggingCallback;

  public static void setControllers(CommandGenericHID driver, CommandGenericHID operator) {
    driverController = driver;
    operatorController = operator;
    updateDriverRumble();
    updateOperatorRumble();
  }

  public static void setControllers(CommandGamepad driver, CommandGamepad operator) {
    setControllers(driver.getHID(), operator.getHID());
  }

  public static void setControllers(CommandXboxController driver, CommandXboxController operator) {
    setControllers(driver.getHID(), operator.getHID());
  }

  /** Request driver controller rumble. */
  public static void requestDriverRumble(RumbleRequest request) {
    if (request == null) return;
    if (!driverRumble.contains(request)) {
      driverRumble.offer(request);
      updateDriverRumble();
    }
  }

  /** Stop driver controller rumble. */
  public static void stopDriverRumble(RumbleRequest request) {
    if (request == null) return;
    if (driverRumble.remove(request)) {
      updateDriverRumble();
    }
  }

  /** Request operator controller rumble. */
  public static void requestOperatorRumble(RumbleRequest request) {
    if (request == null) return;
    if (!operatorRumble.contains(request)) {
      operatorRumble.offer(request);
      updateOperatorRumble();
    }
  }

  /** Stop operator controller rumble. */
  public static void stopOperatorRumble(RumbleRequest request) {
    if (request == null) return;
    if (operatorRumble.remove(request)) {
      updateOperatorRumble();
    }
  }

  /** Update driver controller rumbles based on current queue head */
  private static void updateDriverRumble() {
    if (driverController == null) return;
    if (driverLoggingCallback != null) {
      RumbleRequest[] queueAsArray = driverRumble.toArray(new RumbleRequest[0]);
      Arrays.sort(queueAsArray);
      driverLoggingCallback.accept(queueAsArray);
    }
    RumbleRequest active = driverRumble.peek();
    Logger.recordOutput("RumbleUtil/DriverRumble/Active", active);
    if (active != null) {
      if (active.isTriggerRumble) {
        driverController.setRumble(GenericHID.RumbleType.LEFT_TRIGGER_RUMBLE, active.left);
        driverController.setRumble(GenericHID.RumbleType.RIGHT_TRIGGER_RUMBLE, active.right);
        driverController.setRumble(GenericHID.RumbleType.LEFT_RUMBLE, 0.0);
        driverController.setRumble(GenericHID.RumbleType.RIGHT_RUMBLE, 0.0);
      } else {
        driverController.setRumble(GenericHID.RumbleType.LEFT_RUMBLE, active.left);
        driverController.setRumble(GenericHID.RumbleType.RIGHT_RUMBLE, active.right);
        driverController.setRumble(GenericHID.RumbleType.LEFT_TRIGGER_RUMBLE, 0.0);
        driverController.setRumble(GenericHID.RumbleType.RIGHT_TRIGGER_RUMBLE, 0.0);
      }
    } else {
      driverController.setRumble(GenericHID.RumbleType.LEFT_RUMBLE, 0.0);
      driverController.setRumble(GenericHID.RumbleType.RIGHT_RUMBLE, 0.0);
      driverController.setRumble(GenericHID.RumbleType.LEFT_TRIGGER_RUMBLE, 0.0);
      driverController.setRumble(GenericHID.RumbleType.RIGHT_TRIGGER_RUMBLE, 0.0);
    }
  }

  /** Update operator controller rumbles based on current queue head */
  private static void updateOperatorRumble() {
    if (operatorController == null) return;
    if (operatorLoggingCallback != null) {
      RumbleRequest[] queueAsArray = operatorRumble.toArray(new RumbleRequest[0]);
      Arrays.sort(queueAsArray);
      operatorLoggingCallback.accept(queueAsArray);
    }
    RumbleRequest active = operatorRumble.peek();
    Logger.recordOutput("RumbleUtil/OperatorRumble/Active", active);
    if (active != null) {
      if (active.isTriggerRumble) {
        operatorController.setRumble(GenericHID.RumbleType.LEFT_TRIGGER_RUMBLE, active.left);
        operatorController.setRumble(GenericHID.RumbleType.RIGHT_TRIGGER_RUMBLE, active.right);
        operatorController.setRumble(GenericHID.RumbleType.LEFT_RUMBLE, 0.0);
        operatorController.setRumble(GenericHID.RumbleType.RIGHT_RUMBLE, 0.0);
      } else {
        operatorController.setRumble(GenericHID.RumbleType.LEFT_RUMBLE, active.left);
        operatorController.setRumble(GenericHID.RumbleType.RIGHT_RUMBLE, active.right);
        operatorController.setRumble(GenericHID.RumbleType.LEFT_TRIGGER_RUMBLE, 0.0);
        operatorController.setRumble(GenericHID.RumbleType.RIGHT_TRIGGER_RUMBLE, 0.0);
      }
    } else {
      operatorController.setRumble(GenericHID.RumbleType.LEFT_RUMBLE, 0.0);
      operatorController.setRumble(GenericHID.RumbleType.RIGHT_RUMBLE, 0.0);
      operatorController.setRumble(GenericHID.RumbleType.LEFT_TRIGGER_RUMBLE, 0.0);
      operatorController.setRumble(GenericHID.RumbleType.RIGHT_TRIGGER_RUMBLE, 0.0);
    }
  }
}
