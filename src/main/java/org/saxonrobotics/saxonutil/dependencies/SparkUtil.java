// Copyright (c) 2021-2026 Littleton Robotics
// http://github.com/Mechanical-Advantage
//
// Use of this source code is governed by a BSD license
// that can be found in the AdvantageKit-License.md file
// at the root directory of this project.

package org.saxonrobotics.saxonutil.dependencies;

import com.revrobotics.REVLibError;
import com.revrobotics.util.Signal;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.Supplier;

public class SparkUtil {
  private SparkUtil() {
    /* This utility class should not be instantiated */
  }

  /** Temporary error flag for the current updateInputs cycle. */
  public static boolean sparkStickyFault = false;

  /** Processes a value from a Spark only if the signal is valid. */
  public static void ifOk(Supplier<Signal<Double>> supplier, DoubleConsumer consumer) {
    Signal<Double> signal = supplier.get();
    if (signal.isValid()) {
      consumer.accept(signal.get());
    } else {
      sparkStickyFault = true;
    }
  }

  /** Processes values from a Spark only if every signal is valid. */
  @SafeVarargs
  public static void ifOk(Consumer<double[]> consumer, Supplier<Signal<Double>>... suppliers) {
    double[] values = new double[suppliers.length];
    for (int i = 0; i < suppliers.length; i++) {
      Signal<Double> signal = suppliers[i].get();
      if (!signal.isValid()) {
        sparkStickyFault = true;
        return;
      }
      values[i] = signal.get();
    }
    consumer.accept(values);
  }

  /** Attempts to run the command until no error is produced. */
  public static void tryUntilOk(int maxAttempts, Supplier<REVLibError> command) {
    for (int i = 0; i < maxAttempts; i++) {
      var error = command.get();
      if (error == REVLibError.kOk) {
        break;
      } else {
        sparkStickyFault = true;
      }
    }
  }
}
