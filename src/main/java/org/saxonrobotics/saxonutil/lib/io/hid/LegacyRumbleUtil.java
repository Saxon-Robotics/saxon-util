package org.saxonrobotics.saxonutil.lib.io.hid;

import java.util.*;
import java.util.function.Consumer;
import lombok.Setter;
import org.littletonrobotics.junction.Logger;
import org.wpilib.command3.button.CommandGamepad;
import org.wpilib.command3.button.CommandGenericHID;
import org.wpilib.command3.button.CommandXboxController;
import org.wpilib.driverstation.GenericHID;

/** Utility class to manage controller rumble requests with a priority system. */
public final class LegacyRumbleUtil {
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

  private record QueuedRumble(RumbleRequest request, long sequence)
      implements Comparable<QueuedRumble> {
    @Override
    public int compareTo(QueuedRumble other) {
      int priorityComparison = Integer.compare(other.request.priority(), request.priority());
      return priorityComparison == 0 ? Long.compare(sequence, other.sequence) : priorityComparison;
    }
  }

  private static GenericHID driverController;
  private static GenericHID operatorController;
  private static PriorityQueue<QueuedRumble> driverRumble;
  private static PriorityQueue<QueuedRumble> operatorRumble;
  private static long nextSequence = 0;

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

  public static void setControllers(GenericHID driver, GenericHID operator) {
    // Clear rumble on old controllers
    if (driverController != null) {
      clearRumble(driverController);
    }
    if (operatorController != null) {
      clearRumble(operatorController);
    }
    // Set new controllers
    driverController = driver;
    operatorController = operator;
    // Instantiate queues if necessary
    if (driverRumble == null) {
      driverRumble = new PriorityQueue<>();
    }
    if (operatorRumble == null) {
      operatorRumble = new PriorityQueue<>();
    }
    // Update new controllers with current rumble state if new ones were provided
    if (driverController != null) {
      updateDriverRumble();
    }
    if (operatorController != null) {
      updateOperatorRumble();
    }
  }

  public static void setControllers(CommandGenericHID driver, CommandGenericHID operator) {
    setControllers(
        driver == null ? null : driver.getHID(), operator == null ? null : operator.getHID());
  }

  public static void setControllers(CommandGamepad driver, CommandGamepad operator) {
    setControllers(
        driver == null ? null : driver.getHID(), operator == null ? null : operator.getHID());
  }

  public static void setControllers(CommandXboxController driver, CommandXboxController operator) {
    setControllers(
        driver == null ? null : driver.getHID(), operator == null ? null : operator.getHID());
  }

  /** Request driver controller rumble. */
  public static void requestDriverRumble(RumbleRequest request) {
    checkInitialized(driverController);
    if (request == null) return;
    if (enqueue(driverRumble, request)) {
      updateDriverRumble();
    }
  }

  /** Request operator controller rumble. */
  public static void requestOperatorRumble(RumbleRequest request) {
    checkInitialized(operatorController);
    if (request == null) return;
    if (enqueue(operatorRumble, request)) {
      updateOperatorRumble();
    }
  }

  /** Stop driver controller rumble. */
  public static void stopDriverRumble(RumbleRequest request) {
    checkInitialized(driverController);
    if (request == null) return;
    if (driverRumble.removeIf(queued -> queued.request().equals(request))) {
      updateDriverRumble();
    }
  }

  /** Stop operator controller rumble. */
  public static void stopOperatorRumble(RumbleRequest request) {
    checkInitialized(operatorController);
    if (request == null) return;
    if (operatorRumble.removeIf(queued -> queued.request().equals(request))) {
      updateOperatorRumble();
    }
  }

  private static void checkInitialized(GenericHID controller) {
    if (controller == null) throw new IllegalStateException("Controller is uninitialized");
  }

  private static void clearRumble(GenericHID controller) {
    controller.setRumble(GenericHID.RumbleType.LEFT_RUMBLE, 0.0);
    controller.setRumble(GenericHID.RumbleType.RIGHT_RUMBLE, 0.0);
    controller.setRumble(GenericHID.RumbleType.LEFT_TRIGGER_RUMBLE, 0.0);
    controller.setRumble(GenericHID.RumbleType.RIGHT_TRIGGER_RUMBLE, 0.0);
  }

  private static boolean enqueue(PriorityQueue<QueuedRumble> queue, RumbleRequest request) {
    for (QueuedRumble queued : queue) {
      if (queued.request().equals(request)) {
        return false;
      }
    }
    queue.offer(new QueuedRumble(request, nextSequence++));
    return true;
  }

  /** Update driver controller rumbles based on current queue head */
  private static void updateDriverRumble() {
    if (driverController == null) return;
    if (driverLoggingCallback != null) {
      driverLoggingCallback.accept(sortedSnapshot(driverRumble));
    }
    QueuedRumble head = driverRumble.peek();
    RumbleRequest active = head != null ? head.request() : null;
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
      operatorLoggingCallback.accept(sortedSnapshot(operatorRumble));
    }
    QueuedRumble head = operatorRumble.peek();
    RumbleRequest active = head != null ? head.request() : null;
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

  private static RumbleRequest[] sortedSnapshot(PriorityQueue<QueuedRumble> queue) {
    QueuedRumble[] queued = queue.toArray(new QueuedRumble[0]);
    Arrays.sort(queued);
    RumbleRequest[] requests = new RumbleRequest[queued.length];
    for (int i = 0; i < queued.length; i++) {
      requests[i] = queued[i].request();
    }
    return requests;
  }
}
