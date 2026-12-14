package com.anysoftkeyboard.touchoffset;

import androidx.annotation.NonNull;

/**
 * A grid of control points across the keyboard, with bilinear interpolation between them. The field
 * is continuous everywhere, and a small change of the keyboard size moves it only a little.
 *
 * <p>Each tap updates the four control points around it, in proportion to their bilinear weights.
 * The update is normalized by the sum of the squared weights. Thus, the offset at the tap position
 * moves by {@code learningRate} of the remaining error in all regions of the keyboard (before decay
 * and clamping).
 *
 * <p>Each update also decays <b>all</b> control points toward zero. Thus, offsets in regions which
 * are no longer typed (for example, after a change of grip) do not stay forever.
 */
public final class BilinearOffsetModel implements TouchOffsetModel {

  public static final int DEFAULT_COLUMNS = 3;
  public static final int DEFAULT_ROWS = 2;
  public static final float DEFAULT_LEARNING_RATE = 0.15f;
  public static final float DEFAULT_DECAY = 0.002f;

  private final int mColumns;
  private final int mRows;
  private final float mLearningRate;
  private final float mDecay;
  // row-major control points
  private final float[] mOffsetsX;
  private final float[] mOffsetsY;
  private float mMaxOffset = Float.MAX_VALUE;

  public BilinearOffsetModel() {
    this(DEFAULT_COLUMNS, DEFAULT_ROWS, DEFAULT_LEARNING_RATE, DEFAULT_DECAY);
  }

  /**
   * @param columns number of control points along the width, at least 2.
   * @param rows number of control points along the height, at least 2.
   * @param learningRate part of the remaining error to correct on each tap, in {@code (0, 1]}.
   * @param decay part of each offset to remove on each tap, in {@code [0, 1)}.
   */
  public BilinearOffsetModel(int columns, int rows, float learningRate, float decay) {
    if (columns < 2 || rows < 2) {
      throw new IllegalArgumentException("The grid must be at least 2x2.");
    }
    if (!(learningRate > 0f && learningRate <= 1f)) {
      throw new IllegalArgumentException("learningRate must be in (0, 1].");
    }
    if (!(decay >= 0f && decay < 1f)) {
      throw new IllegalArgumentException("decay must be in [0, 1).");
    }
    mColumns = columns;
    mRows = rows;
    mLearningRate = learningRate;
    mDecay = decay;
    mOffsetsX = new float[columns * rows];
    mOffsetsY = new float[columns * rows];
  }

  @Override
  public void getOffset(float u, float v, @NonNull float[] outOffset) {
    final float gridX = toGrid(u, mColumns);
    final float gridY = toGrid(v, mRows);
    final int column = Math.min((int) gridX, mColumns - 2);
    final int row = Math.min((int) gridY, mRows - 2);
    final float tx = gridX - column;
    final float ty = gridY - row;
    final int topLeft = row * mColumns + column;

    outOffset[0] = interpolate(mOffsetsX, topLeft, tx, ty);
    outOffset[1] = interpolate(mOffsetsY, topLeft, tx, ty);
  }

  @Override
  public void learn(
      float u, float v, float targetOffsetX, float targetOffsetY, boolean learnHorizontal) {
    if (!Float.isFinite(u)
        || !Float.isFinite(v)
        || !Float.isFinite(targetOffsetY)
        || (learnHorizontal && !Float.isFinite(targetOffsetX))) {
      return;
    }
    final float gridX = toGrid(u, mColumns);
    final float gridY = toGrid(v, mRows);
    final int column = Math.min((int) gridX, mColumns - 2);
    final int row = Math.min((int) gridY, mRows - 2);
    final float tx = gridX - column;
    final float ty = gridY - row;
    final int topLeft = row * mColumns + column;
    final int bottomLeft = topLeft + mColumns;

    final float w00 = (1f - tx) * (1f - ty);
    final float w10 = tx * (1f - ty);
    final float w01 = (1f - tx) * ty;
    final float w11 = tx * ty;
    final float step = mLearningRate / (w00 * w00 + w10 * w10 + w01 * w01 + w11 * w11);

    // the errors are relative to the state before this tap
    final float errorX =
        learnHorizontal ? targetOffsetX - interpolate(mOffsetsX, topLeft, tx, ty) : 0f;
    final float errorY = targetOffsetY - interpolate(mOffsetsY, topLeft, tx, ty);

    for (int index = 0; index < mOffsetsX.length; index++) {
      mOffsetsX[index] *= 1f - mDecay;
      mOffsetsY[index] *= 1f - mDecay;
    }

    nudge(topLeft, step * w00, errorX, errorY);
    nudge(topLeft + 1, step * w10, errorX, errorY);
    nudge(bottomLeft, step * w01, errorX, errorY);
    nudge(bottomLeft + 1, step * w11, errorX, errorY);
  }

  @Override
  public void setMaxOffset(float maxOffsetPx) {
    if (!Float.isFinite(maxOffsetPx) || maxOffsetPx < 0f) {
      throw new IllegalArgumentException("maxOffsetPx must be finite and not negative.");
    }
    mMaxOffset = maxOffsetPx;
    for (int index = 0; index < mOffsetsX.length; index++) {
      mOffsetsX[index] = clamp(mOffsetsX[index]);
      mOffsetsY[index] = clamp(mOffsetsY[index]);
    }
  }

  @Override
  public void reset() {
    for (int index = 0; index < mOffsetsX.length; index++) {
      mOffsetsX[index] = 0f;
      mOffsetsY[index] = 0f;
    }
  }

  /** The state is all horizontal control points (row-major), then all vertical ones. */
  @NonNull
  @Override
  public float[] exportState() {
    final float[] state = new float[mOffsetsX.length + mOffsetsY.length];
    System.arraycopy(mOffsetsX, 0, state, 0, mOffsetsX.length);
    System.arraycopy(mOffsetsY, 0, state, mOffsetsX.length, mOffsetsY.length);
    return state;
  }

  @Override
  public boolean restoreState(@NonNull float[] state) {
    if (state.length != mOffsetsX.length + mOffsetsY.length) return false;
    for (float value : state) {
      if (!Float.isFinite(value)) return false;
    }
    for (int index = 0; index < mOffsetsX.length; index++) {
      mOffsetsX[index] = clamp(state[index]);
      mOffsetsY[index] = clamp(state[mOffsetsX.length + index]);
    }
    return true;
  }

  private void nudge(int index, float gain, float errorX, float errorY) {
    mOffsetsX[index] = clamp(mOffsetsX[index] + gain * errorX);
    mOffsetsY[index] = clamp(mOffsetsY[index] + gain * errorY);
  }

  private float clamp(float value) {
    return Math.max(-mMaxOffset, Math.min(mMaxOffset, value));
  }

  private float interpolate(float[] points, int topLeft, float tx, float ty) {
    final int bottomLeft = topLeft + mColumns;
    final float top = points[topLeft] + (points[topLeft + 1] - points[topLeft]) * tx;
    final float bottom = points[bottomLeft] + (points[bottomLeft + 1] - points[bottomLeft]) * tx;
    return top + (bottom - top) * ty;
  }

  /** Maps a normalized position to grid units. NaN maps to zero. */
  private static float toGrid(float normalized, int points) {
    if (!(normalized > 0f)) return 0f;
    return Math.min(normalized, 1f) * (points - 1);
  }
}
