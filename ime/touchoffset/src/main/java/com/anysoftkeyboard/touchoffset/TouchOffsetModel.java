package com.anysoftkeyboard.touchoffset;

import androidx.annotation.NonNull;

/**
 * A spatial field of touch offsets across the keyboard.
 *
 * <p>Positions are normalized: {@code u} and {@code v} are in {@code [0, 1]} across the width and
 * the height of the keyboard content. Offsets are in pixels. An offset is the value to <b>add</b>
 * to a raw touch coordinate to get the corrected coordinate.
 */
public interface TouchOffsetModel {

  /**
   * Writes the offset at the given position into {@code outOffset} as {@code {x, y}}. This is on
   * the touch hot path: implementations must not allocate. Positions out of {@code [0, 1]} are
   * clamped.
   */
  void getOffset(float u, float v, @NonNull float[] outOffset);

  /**
   * Moves the field toward one observed tap.
   *
   * @param u normalized horizontal position of the raw tap.
   * @param v normalized vertical position of the raw tap.
   * @param targetOffsetX the offset which would put the tap on the center of the intended key.
   * @param targetOffsetY same, for the vertical axis.
   * @param learnHorizontal false if the tap gives no horizontal information (wide keys). In this
   *     case, {@code targetOffsetX} is ignored.
   */
  void learn(float u, float v, float targetOffsetX, float targetOffsetY, boolean learnHorizontal);

  /** Sets the maximum magnitude of each offset axis, and clamps the current state to it. */
  void setMaxOffset(float maxOffsetPx);

  /** Sets all offsets to zero. */
  void reset();

  /** Returns a copy of the model state. The format is private to the implementation. */
  @NonNull
  float[] exportState();

  /**
   * Restores a state which {@link #exportState()} returned.
   *
   * @return false if the state does not fit this model. In this case, the model does not change.
   */
  boolean restoreState(@NonNull float[] state);
}
