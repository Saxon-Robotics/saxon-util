package org.saxonrobotics.saxonutil.lib.io.hid;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.wpilib.command3.button.CommandGenericHID;
import org.wpilib.driverstation.GenericHID;
import org.wpilib.hardware.hal.HAL;

class RumbleUtilTest {
  private static final int RUMBLE_SCALE = 65535;

  private static final Field LEFT_RUMBLE = rumbleField("m_leftRumble");
  private static final Field RIGHT_RUMBLE = rumbleField("m_rightRumble");
  private static final Field LEFT_TRIGGER_RUMBLE = rumbleField("m_leftTriggerRumble");
  private static final Field RIGHT_TRIGGER_RUMBLE = rumbleField("m_rightTriggerRumble");

  private final List<RumbleUtil.RumbleRequest> requests = new ArrayList<>();
  private CommandGenericHID driver;
  private CommandGenericHID operator;

  @BeforeAll
  static void initializeHal() {
    HAL.initialize();
  }

  @BeforeEach
  void setUp() {
    driver = new CommandGenericHID(0);
    operator = new CommandGenericHID(1);
    RumbleUtil.setDriverLoggingCallback(null);
    RumbleUtil.setOperatorLoggingCallback(null);
    RumbleUtil.setPerformanceLoggingCallback(null);
    RumbleUtil.setControllers(driver, operator);
  }

  @AfterEach
  void tearDown() {
    for (RumbleUtil.RumbleRequest request : requests) {
      RumbleUtil.stopDriverRumble(request);
      RumbleUtil.stopOperatorRumble(request);
    }
    requests.clear();
    RumbleUtil.setDriverLoggingCallback(null);
    RumbleUtil.setOperatorLoggingCallback(null);
    RumbleUtil.setPerformanceLoggingCallback(null);
  }

  private static Field rumbleField(String name) {
    try {
      Field field = GenericHID.class.getDeclaredField(name);
      field.setAccessible(true);
      return field;
    } catch (ReflectiveOperationException e) {
      throw new AssertionError(e);
    }
  }

  private static double readRumble(CommandGenericHID controller, Field field) {
    try {
      return field.getInt(controller.getHID()) / (double) RUMBLE_SCALE;
    } catch (ReflectiveOperationException e) {
      throw new AssertionError(e);
    }
  }

  private RumbleUtil.RumbleRequest requestDriver(RumbleUtil.RumbleRequest request) {
    RumbleUtil.requestDriverRumble(request);
    requests.add(request);
    return request;
  }

  private RumbleUtil.RumbleRequest requestOperator(RumbleUtil.RumbleRequest request) {
    RumbleUtil.requestOperatorRumble(request);
    requests.add(request);
    return request;
  }

  private RumbleUtil.RumbleRequest track(RumbleUtil.RumbleRequest request) {
    requests.add(request);
    return request;
  }

  private static void assertRumble(
      CommandGenericHID controller,
      double left,
      double right,
      double leftTrigger,
      double rightTrigger) {
    assertEquals(left, readRumble(controller, LEFT_RUMBLE), 1.0 / RUMBLE_SCALE);
    assertEquals(right, readRumble(controller, RIGHT_RUMBLE), 1.0 / RUMBLE_SCALE);
    assertEquals(leftTrigger, readRumble(controller, LEFT_TRIGGER_RUMBLE), 1.0 / RUMBLE_SCALE);
    assertEquals(rightTrigger, readRumble(controller, RIGHT_TRIGGER_RUMBLE), 1.0 / RUMBLE_SCALE);
  }

  @Test
  void elementsAreArbitratedIndependently() {
    requestDriver(new RumbleUtil.RumbleRequest(0.2, 0.0, 0.4, 0.0, 2));
    requestDriver(new RumbleUtil.RumbleRequest(0.0, 0.8, 0.0, 0.6, 5));

    assertRumble(driver, 0.2, 0.8, 0.4, 0.6);

    requestDriver(new RumbleUtil.RumbleRequest(0.9, 0.0, 0.0, 0.0, 4));
    assertRumble(driver, 0.9, 0.8, 0.4, 0.6);
  }

  @Test
  void stoppingHigherPriorityRequestRestoresLowerPriorityElement() {
    requestDriver(new RumbleUtil.RumbleRequest(0.3, 0, 1));
    requestDriver(new RumbleUtil.RumbleRequest(0, 0.6, 1));
    var highLeft = requestDriver(new RumbleUtil.RumbleRequest(0.9, 0, 5));

    assertRumble(driver, 0.9, 0.6, 0.0, 0.0);

    RumbleUtil.stopDriverRumble(highLeft);
    assertRumble(driver, 0.3, 0.6, 0.0, 0.0);
  }

  @Test
  void equalPriorityUsesNewestPerElement() {
    requestDriver(new RumbleUtil.RumbleRequest(0.2, 0.4, 5));
    var second = requestDriver(new RumbleUtil.RumbleRequest(0.8, 0.0, 5));

    assertRumble(driver, 0.8, 0.4, 0.0, 0.0);

    RumbleUtil.stopDriverRumble(second);
    assertRumble(driver, 0.2, 0.4, 0.0, 0.0);
  }

  @Test
  void zeroIntensityDoesNotGovernElement() {
    requestDriver(new RumbleUtil.RumbleRequest(0.3, 0.4, 1));
    requestDriver(new RumbleUtil.RumbleRequest(0.9, 0.0, 5));

    assertRumble(driver, 0.9, 0.4, 0.0, 0.0);
  }

  @Test
  void governAllHoldsZeroIntensityElements() {
    requestDriver(new RumbleUtil.RumbleRequest(0.3, 0.4, 0.5, 0.6, 1));
    var governAll = requestDriver(new RumbleUtil.RumbleRequest(0.7, 0.0, 0.0, 0.2, 5, true));

    assertRumble(driver, 0.7, 0.0, 0.0, 0.2);

    RumbleUtil.stopDriverRumble(governAll);
    assertRumble(driver, 0.3, 0.4, 0.5, 0.6);
  }

  @Test
  void governAllStillLosesOnlyElementsClaimedByHigherPriorityRequest() {
    requestDriver(new RumbleUtil.RumbleRequest(0.0, 0.4, 0.5, 0.6, 1));
    requestDriver(new RumbleUtil.RumbleRequest(0.0, 0.0, 0.0, 0.0, 2, true));
    var higher = requestDriver(new RumbleUtil.RumbleRequest(0.8, 0.0, 0.0, 0.0, 5));

    assertRumble(driver, 0.8, 0.0, 0.0, 0.0);

    RumbleUtil.stopDriverRumble(higher);
    assertRumble(driver, 0.0, 0.0, 0.0, 0.0);
  }

  @Test
  void newerEqualPriorityRequestWinsOverGovernAllElement() {
    requestDriver(new RumbleUtil.RumbleRequest(0.0, 0.0, 0.0, 0.0, 5, true));
    requestDriver(new RumbleUtil.RumbleRequest(0.8, 0.0, 0.0, 0.0, 5));

    assertRumble(driver, 0.8, 0.0, 0.0, 0.0);
  }

  @Test
  void updateDriverRumbleReplacesRequest() {
    var oldRequest = requestDriver(new RumbleUtil.RumbleRequest(0.2, 0.0, 1));
    var newRequest = track(new RumbleUtil.RumbleRequest(0.7, 0.4, 0.3, 0.6, 1));

    RumbleUtil.updateDriverRumble(oldRequest, newRequest);

    assertRumble(driver, 0.7, 0.4, 0.3, 0.6);

    RumbleUtil.stopDriverRumble(oldRequest);
    assertRumble(driver, 0.7, 0.4, 0.3, 0.6);

    RumbleUtil.stopDriverRumble(newRequest);
    assertRumble(driver, 0.0, 0.0, 0.0, 0.0);
  }

  @Test
  void updatingRequestKeepsItsQueuePositionForTies() {
    var first = requestDriver(new RumbleUtil.RumbleRequest(0.2, 0.0, 5));
    var second = requestDriver(new RumbleUtil.RumbleRequest(0.8, 0.0, 5));
    var replacement = track(new RumbleUtil.RumbleRequest(0.4, 0.0, 5));

    RumbleUtil.updateDriverRumble(first, replacement);
    assertRumble(driver, 0.8, 0.0, 0.0, 0.0);

    RumbleUtil.stopDriverRumble(second);
    assertRumble(driver, 0.4, 0.0, 0.0, 0.0);
  }

  @Test
  void updateDriverRumbleIgnoresMissingOrNullRequests() {
    var active = requestDriver(new RumbleUtil.RumbleRequest(0.3, 0.0, 1));
    var missing = new RumbleUtil.RumbleRequest(0.9, 0.0, 2);

    RumbleUtil.updateDriverRumble(missing, new RumbleUtil.RumbleRequest(0.7, 0.0, 2));
    RumbleUtil.updateDriverRumble(active, null);
    RumbleUtil.updateDriverRumble(null, new RumbleUtil.RumbleRequest(0.7, 0.0, 1));

    assertRumble(driver, 0.3, 0.0, 0.0, 0.0);

    RumbleUtil.stopDriverRumble(active);
    assertRumble(driver, 0.0, 0.0, 0.0, 0.0);
  }

  @Test
  void updateOperatorRumbleReplacesRequest() {
    var oldRequest = requestOperator(new RumbleUtil.RumbleRequest(0.2, 0.0, 1));
    var newRequest = track(new RumbleUtil.RumbleRequest(0.6, 0.5, 2));

    RumbleUtil.updateOperatorRumble(oldRequest, newRequest);

    assertRumble(operator, 0.6, 0.5, 0.0, 0.0);
    assertRumble(driver, 0.0, 0.0, 0.0, 0.0);
  }

  @Test
  void setControllersClearsOldControllersAndAppliesQueueToNewOnes() {
    requestDriver(new RumbleUtil.RumbleRequest(0.6, 0.0, 1));
    requestOperator(new RumbleUtil.RumbleRequest(0.0, 0.5, 1));

    assertRumble(driver, 0.6, 0.0, 0.0, 0.0);
    assertRumble(operator, 0.0, 0.5, 0.0, 0.0);

    var newDriver = new CommandGenericHID(2);
    var newOperator = new CommandGenericHID(3);
    RumbleUtil.setControllers(newDriver, newOperator);

    assertRumble(driver, 0.0, 0.0, 0.0, 0.0);
    assertRumble(operator, 0.0, 0.0, 0.0, 0.0);
    assertRumble(newDriver, 0.6, 0.0, 0.0, 0.0);
    assertRumble(newOperator, 0.0, 0.5, 0.0, 0.0);
  }

  @Test
  void commandControllerOverloadAllowsNullControllers() {
    requestDriver(new RumbleUtil.RumbleRequest(0.4, 0.0, 1));
    requestOperator(new RumbleUtil.RumbleRequest(0.0, 0.5, 1));

    try {
      assertDoesNotThrow(() -> RumbleUtil.setControllers(driver, null));
      assertRumble(driver, 0.4, 0.0, 0.0, 0.0);
      assertRumble(operator, 0.0, 0.0, 0.0, 0.0);

      RumbleUtil.setControllers(driver, operator);
      assertDoesNotThrow(() -> RumbleUtil.setControllers(null, operator));
      assertRumble(driver, 0.0, 0.0, 0.0, 0.0);
      assertRumble(operator, 0.0, 0.5, 0.0, 0.0);
    } finally {
      RumbleUtil.setControllers(driver, operator);
    }
  }

  @Test
  void operatorRequestsDoNotAffectDriverController() {
    requestDriver(new RumbleUtil.RumbleRequest(0.3, 0.4, 1));
    requestOperator(new RumbleUtil.RumbleRequest(0.8, 0.0, 2));

    assertRumble(driver, 0.3, 0.4, 0.0, 0.0);
    assertRumble(operator, 0.8, 0.0, 0.0, 0.0);
  }

  @Test
  void loggingSnapshotSortsByPriorityAndKeepsInsertionOrderForTies() {
    List<RumbleUtil.RumbleRequest[]> snapshots = new ArrayList<>();
    RumbleUtil.setDriverLoggingCallback(snapshots::add);

    var low = requestDriver(new RumbleUtil.RumbleRequest(0.1, 0, 1));
    var highOld = requestDriver(new RumbleUtil.RumbleRequest(0.9, 0, 5));
    var highNew = requestDriver(new RumbleUtil.RumbleRequest(0.8, 0, 5));

    RumbleUtil.RumbleRequest[] queue = snapshots.getLast();
    assertArrayEquals(new RumbleUtil.RumbleRequest[] {highOld, highNew, low}, queue);
  }

  @Test
  void performanceLoggingCallbackRunsOnRumbleUpdates() {
    var calls = new AtomicInteger();
    RumbleUtil.setPerformanceLoggingCallback(calls::incrementAndGet);

    var request = requestDriver(new RumbleUtil.RumbleRequest(0.5, 1));
    assertEquals(1, calls.get());

    RumbleUtil.stopDriverRumble(request);
    assertEquals(2, calls.get());
  }
}
