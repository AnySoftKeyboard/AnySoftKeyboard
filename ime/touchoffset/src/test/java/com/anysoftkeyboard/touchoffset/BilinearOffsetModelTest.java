package com.anysoftkeyboard.touchoffset;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class BilinearOffsetModelTest {
  private static final float DELTA = 0.001f;

  // 3x2 grid: horizontal values of the top row, the bottom row, then all vertical values
  private static final float[] STATE = {1, 2, 3, 4, 5, 6, -1, -2, -3, -4, -5, -6};

  private final float[] mOut = new float[2];

  private static BilinearOffsetModel modelWithState() {
    final var model = new BilinearOffsetModel();
    assertTrue(model.restoreState(STATE));
    return model;
  }

  private void assertOffset(TouchOffsetModel model, float u, float v, float x, float y) {
    model.getOffset(u, v, mOut);
    assertEquals("x at " + u + "," + v, x, mOut[0], DELTA);
    assertEquals("y at " + u + "," + v, y, mOut[1], DELTA);
  }

  @Test
  public void testStartsWithZeroOffsets() {
    final var model = new BilinearOffsetModel();
    assertOffset(model, 0f, 0f, 0f, 0f);
    assertOffset(model, 0.3f, 0.7f, 0f, 0f);
    assertOffset(model, 1f, 1f, 0f, 0f);
  }

  @Test
  public void testInterpolatesCornersEdgesAndInterior() {
    final var model = modelWithState();
    assertOffset(model, 0f, 0f, 1f, -1f);
    assertOffset(model, 1f, 0f, 3f, -3f);
    assertOffset(model, 0f, 1f, 4f, -4f);
    assertOffset(model, 1f, 1f, 6f, -6f);
    assertOffset(model, 0.5f, 0f, 2f, -2f);
    assertOffset(model, 0.25f, 0f, 1.5f, -1.5f);
    assertOffset(model, 0f, 0.5f, 2.5f, -2.5f);
    assertOffset(model, 0.75f, 0.5f, 4f, -4f);
  }

  @Test
  public void testClampsOutOfBoundsPositions() {
    final var model = modelWithState();
    assertOffset(model, -3f, -3f, 1f, -1f);
    assertOffset(model, 7f, 7f, 6f, -6f);
    assertOffset(model, 0.5f, 2f, 5f, -5f);
    assertOffset(model, Float.NaN, Float.NaN, 1f, -1f);
  }

  @Test
  public void testIsContinuousAcrossCells() {
    final var model = new BilinearOffsetModel();
    assertTrue(model.restoreState(new float[] {0, 10, -10, 3, -7, 8, 0, 0, 0, 0, 0, 0}));
    model.getOffset(0.4999f, 0.3f, mOut);
    final float left = mOut[0];
    model.getOffset(0.5001f, 0.3f, mOut);
    assertEquals(left, mOut[0], 0.02f);
  }

  @Test
  public void testLearningMovesTapPositionByLearningRateEverywhere() {
    for (float u : new float[] {0f, 0.25f, 0.6f, 1f}) {
      final var model = new BilinearOffsetModel(3, 2, 0.5f, 0f);
      model.learn(u, 0.4f, 8f, -4f, true);
      assertOffset(model, u, 0.4f, 4f, -2f);
    }
  }

  @Test
  public void testLearningDistributesByBasisWeights() {
    final var model = new BilinearOffsetModel(2, 2, 0.5f, 0f);
    model.learn(0.25f, 0f, 10f, 0f, true);
    final float[] state = model.exportState();
    // weights 0.75 and 0.25 on the top row, nothing on the bottom row
    assertEquals(3f * state[1], state[0], DELTA);
    assertEquals(0f, state[2], DELTA);
    assertEquals(0f, state[3], DELTA);
  }

  @Test
  public void testHorizontalExclusionLeavesHorizontalValues() {
    final var model = new BilinearOffsetModel(3, 2, 0.5f, 0f);
    model.learn(0.5f, 0.5f, 10f, 10f, false);
    assertOffset(model, 0.5f, 0.5f, 0f, 5f);
  }

  @Test
  public void testHorizontalExclusionDoesNotDecayOrNudgeHorizontalOffsets() {
    final var model = new BilinearOffsetModel(3, 2, 0.5f, 0.1f);
    assertTrue(model.restoreState(STATE));
    model.learn(0.5f, 0.5f, 10f, 10f, false);
    final float[] state = model.exportState();
    for (int i = 0; i < 6; i++) {
      assertEquals("x control point " + i, STATE[i], state[i], 0f);
    }
    // vertical center started at -3.5, decayed by 0.1 to -3.15, error = 13.15, +0.5 * 13.15 = 3.425
    assertOffset(model, 0.5f, 0.5f, 3.5f, 3.425f);
  }

  @Test
  public void testDecayAppliesToUntouchedPoints() {
    final var model = new BilinearOffsetModel(3, 2, 0.5f, 0.1f);
    assertTrue(model.restoreState(STATE));
    model.learn(0f, 0f, 1f, -1f, true);
    assertOffset(model, 1f, 1f, 5.4f, -5.4f);
  }

  @Test
  public void testErrorIsComputedAfterDecay() {
    final var model = new BilinearOffsetModel(3, 2, 0.5f, 0.1f);
    assertTrue(model.restoreState(STATE));
    // At (0, 0), state starts at (1, -1). After decay: (0.9, -0.9).
    // Error relative to decayed state is (0.1, -0.1), so nudge moves it to (0.95, -0.95).
    model.learn(0f, 0f, 1f, -1f, true);
    assertOffset(model, 0f, 0f, 0.95f, -0.95f);
  }

  @Test
  public void testSingleNoisyTapSwingIsBounded() {
    final float maxOffset = 6f;
    final var fromZero = new BilinearOffsetModel();
    fromZero.setMaxOffset(maxOffset);
    fromZero.learn(0.5f, 0.5f, 25f, -25f, true);
    fromZero.getOffset(0.5f, 0.5f, mOut);
    assertTrue("x swing from zero: " + mOut[0], Math.abs(mOut[0]) <= maxOffset * 0.5f);
    assertTrue("y swing from zero: " + mOut[1], Math.abs(mOut[1]) <= maxOffset * 0.5f);

    // Worst-case interior point starting from the opposite cap.
    final var fromOppositeCap = new BilinearOffsetModel();
    fromOppositeCap.setMaxOffset(maxOffset);
    assertTrue(
        fromOppositeCap.restoreState(
            new float[] {-6f, -6f, -6f, -6f, -6f, -6f, 6f, 6f, 6f, 6f, 6f, 6f}));
    fromOppositeCap.learn(0.1464f, 0.2929f, 25f, -25f, true);
    final float[] updated = fromOppositeCap.exportState();
    for (int i = 0; i < 6; i++) {
      assertTrue("x control point swing at " + i, Math.abs(updated[i] + 6f) <= maxOffset * 0.5f);
      assertTrue(
          "y control point swing at " + i, Math.abs(updated[i + 6] - 6f) <= maxOffset * 0.5f);
    }
  }

  @Test
  public void testClampsToMaxOffset() {
    final var model = modelWithState();
    model.setMaxOffset(2.5f);
    assertOffset(model, 1f, 1f, 2.5f, -2.5f);
    for (int i = 0; i < 100; i++) model.learn(0.3f, 0.6f, 50f, -50f, true);
    assertOffset(model, 0.3f, 0.6f, 2.5f, -2.5f);
  }

  @Test
  public void testExportIsACopyAndRestoreRoundTrips() {
    final var model = modelWithState();
    final float[] exported = model.exportState();
    assertArrayEquals(STATE, exported, 0f);
    exported[0] = 100f;
    assertArrayEquals(STATE, model.exportState(), 0f);
    model.reset();
    assertArrayEquals(new float[STATE.length], model.exportState(), 0f);
  }

  @Test
  public void testRestoreRejectsBadState() {
    final var model = modelWithState();
    assertFalse(model.restoreState(new float[3]));
    final float[] notFinite = STATE.clone();
    notFinite[5] = Float.NaN;
    assertFalse(model.restoreState(notFinite));
    assertArrayEquals(STATE, model.exportState(), 0f);
  }

  @Test
  public void testRejectsBadArguments() {
    assertThrows(IllegalArgumentException.class, () -> new BilinearOffsetModel(1, 2, 0.1f, 0f));
    assertThrows(IllegalArgumentException.class, () -> new BilinearOffsetModel(2, 1, 0.1f, 0f));
    assertThrows(IllegalArgumentException.class, () -> new BilinearOffsetModel(2, 2, 0f, 0f));
    assertThrows(IllegalArgumentException.class, () -> new BilinearOffsetModel(2, 2, 0.1f, 1f));
    final var model = new BilinearOffsetModel();
    assertThrows(IllegalArgumentException.class, () -> model.setMaxOffset(-1));
    assertThrows(IllegalArgumentException.class, () -> model.setMaxOffset(Float.NaN));
    assertThrows(IllegalArgumentException.class, () -> model.setMaxOffset(Float.POSITIVE_INFINITY));
    assertThrows(IllegalArgumentException.class, () -> model.setMaxOffset(Float.NEGATIVE_INFINITY));
  }

  @Test
  public void testLearnIgnoresNonFiniteInputsWithoutMutatingState() {
    final var model = modelWithState();
    final float[] expected = model.exportState();

    model.learn(Float.NaN, 0.5f, 1f, 1f, true);
    model.learn(0.5f, Float.POSITIVE_INFINITY, 1f, 1f, true);
    model.learn(0.5f, 0.5f, 1f, Float.NEGATIVE_INFINITY, true);
    model.learn(0.5f, 0.5f, Float.NaN, 1f, true);
    model.learn(0.5f, 0.5f, Float.POSITIVE_INFINITY, 1f, true);
    model.learn(0.5f, 0.5f, 1f, Float.NaN, false);
    assertArrayEquals(expected, model.exportState(), 0f);

    // When horizontal learning is disabled, non-finite targetOffsetX is ignored and Y learns.
    final var verticalOnly = new BilinearOffsetModel(3, 2, 0.5f, 0f);
    verticalOnly.learn(0.5f, 0.5f, Float.NaN, 8f, false);
    assertOffset(verticalOnly, 0.5f, 0.5f, 0f, 4f);
  }

  @Test
  public void testLookupDoesNotAllocate() {
    final var model = modelWithState();
    final Runnable lookups =
        () -> {
          for (int i = 0; i < 100_000; i++) model.getOffset((i % 100) / 100f, 0.5f, mOut);
        };
    lookups.run(); // warm-up
    // less than one byte per lookup: any per-call object is far more
    assertTrue(AllocationMeter.allocatedBytes(lookups) < 50_000);
  }
}
