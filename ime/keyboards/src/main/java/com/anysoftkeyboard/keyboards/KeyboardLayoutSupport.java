package com.anysoftkeyboard.keyboards;

import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import com.anysoftkeyboard.base.utils.Logger;
import java.util.StringTokenizer;

public class KeyboardLayoutSupport {
  private static final String TAG = "ASKKbdSupport";
  private static final TypedValue codesValue = new TypedValue();

  @VisibleForTesting
  static int[] parseCSV(String value) {
    int count = 0;
    int lastIndex = 0;
    if (value.length() > 0) {
      count++;
      while ((lastIndex = value.indexOf(",", lastIndex + 1)) > 0) {
        count++;
      }
    }
    int[] values = new int[count];
    count = 0;
    StringTokenizer st = new StringTokenizer(value, ",");
    while (st.hasMoreTokens()) {
      String nextToken = st.nextToken();
      try {
        // Issue 395
        // default behavior
        if (nextToken.length() != 1) {
          values[count++] = Integer.parseInt(nextToken);
        } else {
          // length == 1, assume a char!
          values[count++] = (int) nextToken.charAt(0);
        }
      } catch (NumberFormatException nfe) {
        Logger.e(TAG, "Error parsing keycodes " + value);
      }
    }
    return values;
  }

  public static void updateDrawableBounds(@Nullable Drawable icon) {
    if (icon == null) return;
    icon.setBounds(0, 0, icon.getIntrinsicWidth(), icon.getIntrinsicHeight());
  }

  @NonNull
  public static int[] getKeyCodesFromTypedArray(TypedArray typedArray, int index) {
    typedArray.getValue(index, codesValue);

    if (codesValue.type == TypedValue.TYPE_INT_DEC || codesValue.type == TypedValue.TYPE_INT_HEX) {
      return new int[] {codesValue.data};
    } else if (codesValue.type == TypedValue.TYPE_STRING) {
      return parseCSV(codesValue.coerceToString().toString());
    } else {
      Logger.w(TAG, "Unknown mCodes values!");
      return new int[0];
    }
  }

  public static int getKeyHeightFromHeightCode(
      KeyboardDimens keyboardDimens, int heightCode, float heightFactor) {
    int height;
    switch (heightCode) {
      case -1:
        height = keyboardDimens.getNormalKeyHeight();
        break;
      case -2:
        height = keyboardDimens.getSmallKeyHeight();
        break;
      case -3:
        height = keyboardDimens.getLargeKeyHeight();
        break;
      default:
        height = heightCode >= 0 ? heightCode : keyboardDimens.getNormalKeyHeight();
        break;
    }

    return (int) (height * heightFactor);
  }
}
