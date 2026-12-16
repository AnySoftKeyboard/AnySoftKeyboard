package com.anysoftkeyboard.touchoffset;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Samples a persisted {@link BilinearOffsetModel} state at 6 inset regional anchor nodes, exposing
 * thumb-landing drift vectors {@code (-dx, -dy)}.
 */
public final class TouchOffsetFieldSampler {

  public static final int COLUMNS = BilinearOffsetModel.DEFAULT_COLUMNS;
  public static final int ROWS = BilinearOffsetModel.DEFAULT_ROWS;
  public static final int EXPECTED_STATE_LENGTH = COLUMNS * ROWS * 2;
  public static final int NODE_COUNT = COLUMNS * ROWS;

  private static final float[] ANCHOR_U = {1f / 6f, 3f / 6f, 5f / 6f};
  private static final float[] ANCHOR_V = {1f / 4f, 3f / 4f};

  /** Immutable sample at a single inset region anchor. */
  public static final class SampleNode {
    private final float mAnchorU;
    private final float mAnchorV;
    private final float mDriftX;
    private final float mDriftY;

    SampleNode(float u, float v, float driftX, float driftY) {
      mAnchorU = u;
      mAnchorV = v;
      mDriftX = driftX;
      mDriftY = driftY;
    }

    /** Normalized horizontal anchor coordinate in {@code [0, 1]}. */
    public float getU() {
      return mAnchorU;
    }

    /** Normalized vertical anchor coordinate in {@code [0, 1]}. */
    public float getV() {
      return mAnchorV;
    }

    /** Horizontal thumb-landing drift ({@code -correctionDx}) in pixels. */
    public float getDriftX() {
      return mDriftX;
    }

    /** Vertical thumb-landing drift ({@code -correctionDy}) in pixels. */
    public float getDriftY() {
      return mDriftY;
    }
  }

  private TouchOffsetFieldSampler() {}

  /**
   * Restores {@code state} into a {@link BilinearOffsetModel} and samples the 6 inset regional
   * anchors {@code u in {1/6, 3/6, 5/6}} and {@code v in {1/4, 3/4}} in row-major order.
   *
   * @return an unmodifiable list of 6 {@link SampleNode} instances, or an empty list if {@code
   *     state} is null, has an unexpected length, or contains non-finite values.
   */
  @NonNull
  public static List<SampleNode> sample(@Nullable float[] state) {
    if (state == null) {
      return Collections.emptyList();
    }
    final BilinearOffsetModel model = new BilinearOffsetModel();
    if (!model.restoreState(state)) {
      return Collections.emptyList();
    }
    final List<SampleNode> nodes = new ArrayList<>(NODE_COUNT);
    final float[] correction = new float[2];
    for (float v : ANCHOR_V) {
      for (float u : ANCHOR_U) {
        model.getOffset(u, v, correction);
        nodes.add(
            new SampleNode(u, v, negateZeroSafe(correction[0]), negateZeroSafe(correction[1])));
      }
    }
    return Collections.unmodifiableList(nodes);
  }

  private static float negateZeroSafe(float value) {
    return value == 0f ? 0f : -value;
  }
}
