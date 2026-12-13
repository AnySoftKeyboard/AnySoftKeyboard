package com.anysoftkeyboard.touchoffset;

import androidx.annotation.Nullable;

/** Finds keys on the current keyboard, by the character which they type. */
public interface KeyCenterLookup {
  /**
   * Returns the key which types the given code point (in either case), or null if the keyboard has
   * no such key.
   */
  @Nullable
  KeyInfo findKey(int codePoint);
}
