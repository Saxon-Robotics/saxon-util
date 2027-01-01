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
   * A request to rumble part of a controller. Each element is arbitrated independently: the
   * highest-priority request that governs an element controls it, and equal priorities favor the
   * newest request.
   *
   * <p>A zero intensity normally means the request does not govern that element, so lower-priority
   * requests can still control it. If {@code governAll} is true, the request participates in the
   * same per-element arbitration as any other request, except zero-intensity elements are still
   * governed by it and remain held at zero against lower-priority requests.
   *
   * @param left Left side intensity.
   * @param right Right side intensity.
   * @param leftTrigger Left trigger intensity.
   * @param rightTrigger Right trigger intensity.
   * @param priority Priority level.
   * @param governAll Whether this request keeps governing zero-intensity elements instead of
   *     releasing them to lower-priority requests.
   */
  public record RumbleRequest(
      double left,
      double right,
      double leftTrigger,
      double rightTrigger,
      int priority,
      boolean governAll)
      implements Comparable<RumbleRequest> {
    public RumbleRequest(double intensity, int priority) {
      this(intensity, intensity, priority);
    }

    public RumbleRequest(double left, double right, int priority) {
      this(left, right, 0, 0, priority, false);
    }

    public RumbleRequest(
        double left, double right, double leftTrigger, double rightTrigger, int priority) {
      this(left, right, leftTrigger, rightTrigger, priority, false);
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

  private static GenericHID driverController;
  private static GenericHID operatorController;
  private static List<RumbleRequest> driverRumble;
  private static List<RumbleRequest> operatorRumble;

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

  /** Callback that runs for rumble updates to use with LoggedTracer or other performance logger. */
  @Setter private static Runnable performanceLoggingCallback;

  /** Set the controller references to use with rumble. */
  public static void setControllers(GenericHID driver, GenericHID operator) {
    // Clear rumble on old controllers
    if (driverController != null) {
      applyRumble(driverController, new RumbleRequest[4]);
    }
    if (operatorController != null) {
      applyRumble(operatorController, new RumbleRequest[4]);
    }
    // Set new controllers
    driverController = driver;
    operatorController = operator;
    // Instantiate queues if necessary
    if (driverRumble == null) {
      driverRumble = new ArrayList<>();
    }
    if (operatorRumble == null) {
      operatorRumble = new ArrayList<>();
    }
    // Update new controllers with current rumble state if new ones were provided
    if (driverController != null) {
      updateDriverRumble();
    }
    if (operatorController != null) {
      updateOperatorRumble();
    }
  }

  /** Set the controller references to use with rumble. */
  public static void setControllers(CommandGenericHID driver, CommandGenericHID operator) {
    setControllers(
        driver == null ? null : driver.getHID(), operator == null ? null : operator.getHID());
  }

  /** Set the controller references to use with rumble. */
  public static void setControllers(CommandGamepad driver, CommandGamepad operator) {
    setControllers(
        driver == null ? null : driver.getHID(), operator == null ? null : operator.getHID());
  }

  /** Set the controller references to use with rumble. */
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

  /**
   * Replace a queued driver rumble request with a new request. The replacement keeps the original
   * queue position, so equal-priority tie order is unchanged. Does nothing if {@code oldRequest} is
   * not queued.
   */
  public static void updateDriverRumble(RumbleRequest oldRequest, RumbleRequest newRequest) {
    checkInitialized(driverController);
    if (oldRequest == null || newRequest == null) return;
    int index = driverRumble.indexOf(oldRequest);
    if (index < 0) return;
    driverRumble.set(index, newRequest);
    updateDriverRumble();
  }

  /**
   * Replace a queued operator rumble request with a new request. The replacement keeps the original
   * queue position, so equal-priority tie order is unchanged. Does nothing if {@code oldRequest} is
   * not queued.
   */
  public static void updateOperatorRumble(RumbleRequest oldRequest, RumbleRequest newRequest) {
    checkInitialized(operatorController);
    if (oldRequest == null || newRequest == null) return;
    int index = operatorRumble.indexOf(oldRequest);
    if (index < 0) return;
    operatorRumble.set(index, newRequest);
    updateOperatorRumble();
  }

  /** Stop driver controller rumble. */
  public static void stopDriverRumble(RumbleRequest request) {
    checkInitialized(driverController);
    if (request == null) return;
    if (driverRumble.remove(request)) {
      updateDriverRumble();
    }
  }

  /** Stop operator controller rumble. */
  public static void stopOperatorRumble(RumbleRequest request) {
    checkInitialized(operatorController);
    if (request == null) return;
    if (operatorRumble.remove(request)) {
      updateOperatorRumble();
    }
  }

  private static void checkInitialized(GenericHID controller) {
    if (controller == null) throw new IllegalStateException("Controller is uninitialized");
  }

  private static boolean enqueue(List<RumbleRequest> queue, RumbleRequest request) {
    if (queue.contains(request)) {
      return false;
    }
    queue.add(request);
    return true;
  }

  /** Update driver controller rumble outputs from the governing request for each element. */
  private static void updateDriverRumble() {
    if (driverLoggingCallback != null) {
      driverLoggingCallback.accept(sortedSnapshot(driverRumble));
    }
    RumbleRequest[] active = activeRequests(driverRumble);
    Logger.recordOutput("RumbleUtil/DriverRumble/Active", active);
    applyRumble(driverController, active);
  }

  /** Update operator controller rumble outputs from the governing request for each element. */
  private static void updateOperatorRumble() {
    if (operatorLoggingCallback != null) {
      operatorLoggingCallback.accept(sortedSnapshot(operatorRumble));
    }
    RumbleRequest[] active = activeRequests(operatorRumble);
    Logger.recordOutput("RumbleUtil/OperatorRumble/Active", active);
    applyRumble(operatorController, active);
  }

  private static RumbleRequest[] sortedSnapshot(List<RumbleRequest> queue) {
    RumbleRequest[] requests = queue.toArray(new RumbleRequest[0]);
    Arrays.sort(requests);
    return requests;
  }

  /**
   * Finds the governing request for each element. The array order is left side, right side, left
   * trigger, right trigger. Ties keep the newest governing request.
   */
  private static RumbleRequest[] activeRequests(List<RumbleRequest> queue) {
    RumbleRequest[] active = new RumbleRequest[4];
    for (RumbleRequest request : queue) {
      selectActive(active, LEFT, request, request.left());
      selectActive(active, RIGHT, request, request.right());
      selectActive(active, LEFT_TRIGGER, request, request.leftTrigger());
      selectActive(active, RIGHT_TRIGGER, request, request.rightTrigger());
    }
    return active;
  }

  private static void selectActive(
      RumbleRequest[] active, int element, RumbleRequest request, double intensity) {
    if (intensity == 0.0 && !request.governAll()) {
      return;
    }
    RumbleRequest current = active[element];
    if (current == null || request.priority() >= current.priority()) {
      active[element] = request;
    }
  }

  private static double intensity(RumbleRequest request, int part) {
    if (request == null) {
      return 0.0;
    }
    return switch (part) {
      case LEFT -> request.left();
      case RIGHT -> request.right();
      case LEFT_TRIGGER -> request.leftTrigger();
      case RIGHT_TRIGGER -> request.rightTrigger();
      default -> 0;
    };
  }

  private static void applyRumble(GenericHID controller, RumbleRequest[] active) {
    controller.setRumble(GenericHID.RumbleType.LEFT_RUMBLE, intensity(active[LEFT], LEFT));
    controller.setRumble(GenericHID.RumbleType.RIGHT_RUMBLE, intensity(active[RIGHT], RIGHT));
    controller.setRumble(
        GenericHID.RumbleType.LEFT_TRIGGER_RUMBLE, intensity(active[LEFT_TRIGGER], LEFT_TRIGGER));
    controller.setRumble(
        GenericHID.RumbleType.RIGHT_TRIGGER_RUMBLE,
        intensity(active[RIGHT_TRIGGER], RIGHT_TRIGGER));

    if (performanceLoggingCallback != null) {
      performanceLoggingCallback.run();
    }
  }
}
