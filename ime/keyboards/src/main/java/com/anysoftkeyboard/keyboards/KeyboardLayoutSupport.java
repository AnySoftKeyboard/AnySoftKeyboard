package com.anysoftkeyboard.keyboards;

import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import com.anysoftkeyboard.base.utils.Logger;
import java.util.Arrays;

public class KeyboardLayoutSupport {
  private static final String TAG = "ASKKbdSupport";

  @VisibleForTesting
  static int[] parseCSV(String value) {
    if (value.isEmpty()) {
      return new int[0];
    }
    final String[] tokens = value.split(",", -1);
    final int[] values = new int[tokens.length];
    int count = 0;
    for (String token : tokens) {
      if (token.isEmpty()) continue;
      try {
        // Issue 395: length == 1 assumes a single character literal.
        final int parsed = token.length() == 1 ? token.charAt(0) : Integer.parseInt(token);
        values[count++] = parsed;
      } catch (NumberFormatException nfe) {
        Logger.e(TAG, "Error parsing keycodes " + value);
      }
    }
    return count == values.length ? values : Arrays.copyOf(values, count);
  }

  public static void updateDrawableBounds(@Nullable Drawable icon) {
    if (icon == null) return;
    icon.setBounds(0, 0, icon.getIntrinsicWidth(), icon.getIntrinsicHeight());
  }

  @NonNull
  public static int[] getKeyCodesFromTypedArray(TypedArray typedArray, int index) {
    final TypedValue codesValue = typedArray.peekValue(index);
    if (codesValue == null) {
      Logger.w(TAG, "Unknown mCodes values!");
      return new int[0];
    }
    return switch (codesValue.type) {
      case TypedValue.TYPE_INT_DEC, TypedValue.TYPE_INT_HEX -> new int[] {codesValue.data};
      case TypedValue.TYPE_STRING -> {
        final CharSequence value = codesValue.coerceToString();
        yield value == null ? new int[0] : parseCSV(value.toString());
      }
      default -> {
        Logger.w(TAG, "Unknown mCodes values!");
        yield new int[0];
      }
    };
  }

  public static int getKeyHeightFromHeightCode(
      KeyboardDimens keyboardDimens, int heightCode, float heightFactor) {
    final int height =
        switch (heightCode) {
          case -1 -> keyboardDimens.getNormalKeyHeight();
          case -2 -> keyboardDimens.getSmallKeyHeight();
          case -3 -> keyboardDimens.getLargeKeyHeight();
          default -> heightCode >= 0 ? heightCode : keyboardDimens.getNormalKeyHeight();
        };

    return (int) (height * heightFactor);
  }
}
