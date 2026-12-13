package com.anysoftkeyboard.touchoffset;

import java.lang.management.ManagementFactory;

final class AllocationMeter {
  private AllocationMeter() {}

  /** Bytes which the current thread allocated while it ran the action. */
  static long allocatedBytes(Runnable action) {
    final var bean = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    final long before = bean.getCurrentThreadAllocatedBytes();
    action.run();
    return bean.getCurrentThreadAllocatedBytes() - before;
  }
}
