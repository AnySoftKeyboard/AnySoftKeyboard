package com.anysoftkeyboard.keyboards;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import androidx.annotation.NonNull;
import com.menny.android.anysoftkeyboard.AnyApplication;
import com.menny.android.anysoftkeyboard.R;
import io.reactivex.Observable;

public class KeyboardSupport {

  public static void updateDrawableBounds(Drawable icon) {
    KeyboardLayoutSupport.updateDrawableBounds(icon);
  }

  @NonNull
  public static int[] getKeyCodesFromTypedArray(TypedArray typedArray, int index) {
    return KeyboardLayoutSupport.getKeyCodesFromTypedArray(typedArray, index);
  }

  public static int getKeyHeightFromHeightCode(
      KeyboardDimens keyboardDimens, int heightCode, float heightFactor) {
    return KeyboardLayoutSupport.getKeyHeightFromHeightCode(
        keyboardDimens, heightCode, heightFactor);
  }

  public static Observable<Float> getKeyboardHeightFactor(Context context) {
    final boolean landscape =
        context.getResources().getConfiguration().orientation
            == Configuration.ORIENTATION_LANDSCAPE;
    return AnyApplication.prefs(context)
        .getInteger(
            landscape
                ? R.string.settings_key_zoom_percent_in_landscape
                : R.string.settings_key_zoom_percent_in_portrait,
            landscape
                ? R.integer.settings_default_zoom_percent_in_landscape
                : R.integer.settings_default_zoom_percent_in_portrait)
        .asObservable()
        .map(percent -> ((float) percent) / 100f);
  }
}
