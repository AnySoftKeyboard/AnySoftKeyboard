package com.anysoftkeyboard.touchoffset;

import androidx.annotation.NonNull;

/**
 * Provides a 2D touch offset for keyboard-content coordinates on the touch hot path.
 *
 * <p>All coordinates and offsets are in <b>keyboard-content coordinates</b> (view padding and
 * static vertical correction already applied), in pixels. Corrected position = input position +
 * offset.
 */
public interface TouchOffsetProvider {

  /**
   * Writes the offset for the given keyboard-content position into {@code outOffset} as {@code
   * {offsetX, offsetY}}. Implementations must not allocate.
   */
  void getOffset(float rawX, float rawY, @NonNull float[] outOffset);
}
