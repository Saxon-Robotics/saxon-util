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
 * Manages controller rumble requests independently for the left stick, right stick, left trigger,
 * and right trigger.
 */
public final class RumbleUtil {
  /**
   * A request to rumble part of a controller.
   *
   * <p>Requests with {@code isTriggerRumble == false} govern the sticks, and requests with {@code
   * isTriggerRumble == true} govern the triggers. Each side is arbitrated independently. A zero
   * intensity means the request does not govern that side, so lower-priority requests can still
   * control it.
   */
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

  private static final int LEFT = 0;
  private static final int RIGHT = 1;
  private static final int LEFT_TRIGGER = 2;
  private static final int RIGHT_TRIGGER = 3;

  private static CommandGenericHID driverController;
  private static CommandGenericHID operatorController;
  private static final List<RumbleRequest> driverRumble = new ArrayList<>();
  private static final List<RumbleRequest> operatorRumble = new ArrayList<>();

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

  private static boolean enqueue(List<RumbleRequest> queue, RumbleRequest request) {
    if (queue.contains(request)) {
      return false;
    }
    queue.add(request);
    return true;
  }

  private static RumbleRequest[] sortedSnapshot(List<RumbleRequest> queue) {
    RumbleRequest[] requests = queue.toArray(new RumbleRequest[0]);
    Arrays.sort(requests);
    return requests;
  }

  /**
   * Finds the governing request for each element. The array order is left stick, right stick, left
   * trigger, right trigger. Ties keep the oldest governing request.
   */
  private static RumbleRequest[] activeRequests(List<RumbleRequest> queue) {
    RumbleRequest[] active = new RumbleRequest[4];
    for (RumbleRequest request : queue) {
      if (request.isTriggerRumble()) {
        selectActive(active, LEFT_TRIGGER, request, request.left());
        selectActive(active, RIGHT_TRIGGER, request, request.right());
      } else {
        selectActive(active, LEFT, request, request.left());
        selectActive(active, RIGHT, request, request.right());
      }
    }
    return active;
  }

  private static void selectActive(
      RumbleRequest[] active, int element, RumbleRequest request, double intensity) {
    if (intensity == 0.0) {
      return;
    }
    RumbleRequest current = active[element];
    if (current == null || request.priority() > current.priority()) {
      active[element] = request;
    }
  }

  private static double intensity(RumbleRequest request, boolean left) {
    if (request == null) {
      return 0.0;
    }
    return left ? request.left() : request.right();
  }

  private static void applyRumble(CommandGenericHID controller, RumbleRequest[] active) {
    controller.setRumble(GenericHID.RumbleType.LEFT_RUMBLE, intensity(active[LEFT], true));
    controller.setRumble(GenericHID.RumbleType.RIGHT_RUMBLE, intensity(active[RIGHT], false));
    controller.setRumble(
        GenericHID.RumbleType.LEFT_TRIGGER_RUMBLE, intensity(active[LEFT_TRIGGER], true));
    controller.setRumble(
        GenericHID.RumbleType.RIGHT_TRIGGER_RUMBLE, intensity(active[RIGHT_TRIGGER], false));
  }

  /** Request driver controller rumble. */
  public static void requestDriverRumble(RumbleRequest request) {
    if (request == null) return;
    if (enqueue(driverRumble, request)) {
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
    if (enqueue(operatorRumble, request)) {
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

  /** Update driver controller rumble outputs from the governing request for each element. */
  private static void updateDriverRumble() {
    if (driverController == null) return;
    if (driverLoggingCallback != null) {
      driverLoggingCallback.accept(sortedSnapshot(driverRumble));
    }
    RumbleRequest[] active = activeRequests(driverRumble);
    Logger.recordOutput("RumbleUtil/DriverRumble/Active", active);
    applyRumble(driverController, active);
  }

  /** Update operator controller rumble outputs from the governing request for each element. */
  private static void updateOperatorRumble() {
    if (operatorController == null) return;
    if (operatorLoggingCallback != null) {
      operatorLoggingCallback.accept(sortedSnapshot(operatorRumble));
    }
    RumbleRequest[] active = activeRequests(operatorRumble);
    Logger.recordOutput("RumbleUtil/OperatorRumble/Active", active);
    applyRumble(operatorController, active);
  }
}
