package com.anysoftkeyboard.touchoffset;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public class TouchOffsetFieldSamplerTest {

  private static final float DELTA = 0.0001f;

  @Test
  public void testZeroStateProducesSixInsetNodesWithZeroDrift() {
    final List<TouchOffsetFieldSampler.SampleNode> nodes =
        TouchOffsetFieldSampler.sample(new float[TouchOffsetFieldSampler.EXPECTED_STATE_LENGTH]);

    assertEquals(TouchOffsetFieldSampler.NODE_COUNT, nodes.size());

    final float[] expectedU = {1f / 6f, 3f / 6f, 5f / 6f, 1f / 6f, 3f / 6f, 5f / 6f};
    final float[] expectedV = {1f / 4f, 1f / 4f, 1f / 4f, 3f / 4f, 3f / 4f, 3f / 4f};

    for (int i = 0; i < nodes.size(); i++) {
      final TouchOffsetFieldSampler.SampleNode node = nodes.get(i);
      assertEquals(expectedU[i], node.getU(), DELTA);
      assertEquals(expectedV[i], node.getV(), DELTA);
      assertEquals(0, Float.compare(0f, node.getDriftX()));
      assertEquals(0, Float.compare(0f, node.getDriftY()));
    }
  }

  @Test
  public void testSamplesInterpolateAndNegateCorrectionOffsetsIntoThumbDrift() {
    final BilinearOffsetModel model = new BilinearOffsetModel();
    // 3x2 grid: X offsets top [0, 6, 12], bottom [-6, 0, 6]; Y offsets top [4, 4, 4], bottom [-4,
    // -4, -4].
    final float[] state = {
      0f, 6f, 12f,
      -6f, 0f, 6f,
      4f, 4f, 4f,
      -4f, -4f, -4f
    };
    assertTrue(model.restoreState(state));

    final List<TouchOffsetFieldSampler.SampleNode> nodes = TouchOffsetFieldSampler.sample(state);
    assertEquals(TouchOffsetFieldSampler.NODE_COUNT, nodes.size());

    final float[] correction = new float[2];
    for (TouchOffsetFieldSampler.SampleNode node : nodes) {
      model.getOffset(node.getU(), node.getV(), correction);
      assertEquals(-correction[0], node.getDriftX(), DELTA);
      assertEquals(-correction[1], node.getDriftY(), DELTA);
    }

    // Verify specific inset samples:
    // Top-left (u=1/6 -> gridX=1/3, v=1/4 -> gridY=1/4):
    // X: top row at 1/3 is 2, bottom row at 1/3 is -4; 2 + (-4 - 2)*0.25 = 0.5 -> drift -0.5
    // Y: top=4, bottom=-4; 4 + (-8)*0.25 = 2 -> drift -2.0
    assertEquals(-0.5f, nodes.get(0).getDriftX(), DELTA);
    assertEquals(-2.0f, nodes.get(0).getDriftY(), DELTA);

    // Bottom-right (u=5/6 -> gridX=5/3 (tx=2/3 in cell 1), v=3/4 -> gridY=3/4):
    // X: top row at 5/3 is 10, bottom row at 5/3 is 4; 10 + (4 - 10)*0.75 = 5.5 -> drift -5.5
    // Y: top=4, bottom=-4; 4 + (-8)*0.75 = -2 -> drift +2.0
    assertEquals(-5.5f, nodes.get(5).getDriftX(), DELTA);
    assertEquals(2.0f, nodes.get(5).getDriftY(), DELTA);
  }

  @Test
  public void testInvalidNullWrongLengthOrNonFiniteStateReturnsEmptyList() {
    assertTrue(TouchOffsetFieldSampler.sample(null).isEmpty());
    assertTrue(TouchOffsetFieldSampler.sample(new float[0]).isEmpty());
    assertTrue(
        TouchOffsetFieldSampler.sample(new float[TouchOffsetFieldSampler.EXPECTED_STATE_LENGTH - 1])
            .isEmpty());
    assertTrue(
        TouchOffsetFieldSampler.sample(new float[TouchOffsetFieldSampler.EXPECTED_STATE_LENGTH + 1])
            .isEmpty());

    final float[] withNaN = new float[TouchOffsetFieldSampler.EXPECTED_STATE_LENGTH];
    withNaN[3] = Float.NaN;
    assertTrue(TouchOffsetFieldSampler.sample(withNaN).isEmpty());

    final float[] withInf = new float[TouchOffsetFieldSampler.EXPECTED_STATE_LENGTH];
    withInf[11] = Float.POSITIVE_INFINITY;
    assertTrue(TouchOffsetFieldSampler.sample(withInf).isEmpty());

    final float[] withNegInf = new float[TouchOffsetFieldSampler.EXPECTED_STATE_LENGTH];
    withNegInf[0] = Float.NEGATIVE_INFINITY;
    assertTrue(TouchOffsetFieldSampler.sample(withNegInf).isEmpty());
  }
}
