/*
 * Copyright (c) 2013 Menny Even-Danan
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.anysoftkeyboard.keyboards.views;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.anysoftkeyboard.keyboards.AnyKeyboard;
import com.anysoftkeyboard.keyboards.Keyboard;
import com.anysoftkeyboard.touchoffset.TouchOffsetProvider;
import java.util.Arrays;

public abstract class KeyDetector {
  public static final int NOT_A_KEY = -1;

  @Nullable protected AnyKeyboard mKeyboard;

  private final int[] mNearByCodes;
  private final float[] mOffsetScratch = new float[2];
  private final int[] mCorrectedTouchScratch = new int[2];
  @NonNull private Keyboard.Key[] mKeys = new Keyboard.Key[0];

  private int mCorrectionX;

  private int mCorrectionY;

  @Nullable private TouchOffsetProvider mTouchOffsetProvider;

  protected boolean mProximityCorrectOn;

  protected int mProximityThresholdSquare;
  @Nullable private Keyboard.Key mShiftKey;

  protected KeyDetector() {
    mNearByCodes = new int[getMaxNearbyKeys()];
  }

  public Keyboard.Key[] setKeyboard(AnyKeyboard keyboard, @Nullable Keyboard.Key shiftKey) {
    mShiftKey = shiftKey;
    mKeyboard = keyboard;

    if (keyboard == null) return mKeys = new Keyboard.Key[0];
    return mKeys = mKeyboard.getKeys().toArray(new Keyboard.Key[0]);
  }

  public void setCorrection(float correctionX, float correctionY) {
    mCorrectionX = (int) correctionX;
    mCorrectionY = (int) correctionY;
  }

  /**
   * Attaches or clears the {@link TouchOffsetProvider} used to adjust touch coordinates after
   * static correction.
   */
  public void setTouchOffsetProvider(@Nullable TouchOffsetProvider provider) {
    mTouchOffsetProvider = provider;
  }

  /** Returns the currently attached {@link TouchOffsetProvider}, or {@code null} if bypassed. */
  @Nullable
  public TouchOffsetProvider getTouchOffsetProvider() {
    return mTouchOffsetProvider;
  }

  /**
   * Converts a raw view X coordinate to a keyboard-content X coordinate by applying static
   * correction without any learned offset.
   */
  public int toKeyboardContentX(int rawX) {
    return rawX + mCorrectionX;
  }

  /**
   * Converts a raw view Y coordinate to a keyboard-content Y coordinate by applying static
   * correction without any learned offset.
   */
  public int toKeyboardContentY(int rawY) {
    return rawY + mCorrectionY;
  }

  /**
   * Transforms raw view coordinates {@code (x, y)} into corrected keyboard-content coordinates
   * written into {@code outCoordinates} as {@code {correctedX, correctedY}}. Static correction is
   * applied first, followed by the attached {@link TouchOffsetProvider} if present.
   */
  public void getCorrectedTouchCoordinates(int x, int y, @NonNull int[] outCoordinates) {
    final int contentX = toKeyboardContentX(x);
    final int contentY = toKeyboardContentY(y);
    final TouchOffsetProvider provider = mTouchOffsetProvider;
    if (provider != null) {
      mOffsetScratch[0] = 0f;
      mOffsetScratch[1] = 0f;
      provider.getOffset(contentX, contentY, mOffsetScratch);
      final float offsetX = Float.isFinite(mOffsetScratch[0]) ? mOffsetScratch[0] : 0f;
      final float offsetY = Float.isFinite(mOffsetScratch[1]) ? mOffsetScratch[1] : 0f;
      outCoordinates[0] = contentX + Math.round(offsetX);
      outCoordinates[1] = contentY + Math.round(offsetY);
    } else {
      outCoordinates[0] = contentX;
      outCoordinates[1] = contentY;
    }
  }

  /**
   * Returns a shared internal {@code {correctedX, correctedY}} buffer populated by {@link
   * #getCorrectedTouchCoordinates(int, int, int[])}. Callers on the UI thread must consume the
   * values before the next call.
   */
  @NonNull
  protected int[] getCorrectedTouchCoordinates(int x, int y) {
    getCorrectedTouchCoordinates(x, y, mCorrectedTouchScratch);
    return mCorrectedTouchScratch;
  }

  protected Keyboard.Key[] getKeys() {
    return mKeys;
  }

  public void setProximityCorrectionEnabled(boolean enabled) {
    mProximityCorrectOn = enabled;
  }

  public void setProximityThreshold(int threshold) {
    mProximityThresholdSquare = threshold * threshold;
  }

  /**
   * Allocates array that can hold all key indices returned by {@link #getKeyIndexAndNearbyCodes}
   * method. The maximum size of the array should be computed by {@link #getMaxNearbyKeys}.
   *
   * @return Allocates and returns an array that can hold all key indices returned by {@link
   *     #getKeyIndexAndNearbyCodes} method. All elements in the returned array are initialized by
   *     {@link KeyDetector#NOT_A_KEY} value.
   */
  public int[] newCodeArray() {
    Arrays.fill(mNearByCodes, NOT_A_KEY);
    return mNearByCodes;
  }

  /**
   * Computes maximum size of the array that can contain all nearby key indices returned by {@link
   * #getKeyIndexAndNearbyCodes}.
   *
   * @return Returns maximum size of the array that can contain all nearby key indices returned by
   *     {@link #getKeyIndexAndNearbyCodes}.
   */
  protected abstract int getMaxNearbyKeys();

  /**
   * Finds all possible nearby key indices around a touch event point and returns the nearest key
   * index. The algorithm to determine the nearby keys depends on the threshold set by {@link
   * #setProximityThreshold(int)} and the mode set by {@link
   * #setProximityCorrectionEnabled(boolean)}.
   *
   * @param x The x-coordinate of a touch point
   * @param y The y-coordinate of a touch point
   * @param allKeys All nearby key indices are returned in this array
   * @return The nearest key index
   */
  public abstract int getKeyIndexAndNearbyCodes(int x, int y, @Nullable int[] allKeys);

  public boolean isKeyShifted(@NonNull Keyboard.Key key) {
    if (mKeyboard == null) return false;
    AnyKeyboard.AnyKey anyKey = (AnyKeyboard.AnyKey) key;
    return mKeyboard.keyboardSupportShift()
        && ((mShiftKey != null && mShiftKey.pressed)
            || (anyKey.isShiftCodesAlways() && mKeyboard.isShifted()));
  }
}
