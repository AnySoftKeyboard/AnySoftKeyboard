package com.anysoftkeyboard.touchoffset;

/**
 * The key data which calibration needs. All coordinates are keyboard-content coordinates, in
 * pixels.
 *
 * <p>{@link TouchOffsetCalibrator} copies the values when it receives an instance, and keeps no
 * reference to it. A caller can thus reuse one instance.
 */
public interface KeyInfo {
  float getCenterX();

  float getCenterY();

  float getWidth();

  /** The primary code point of the key. Only letter code points calibrate. */
  int getCodePoint();
}
