/*
 * Copyright (c) 2016 Menny Even-Danan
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

package com.anysoftkeyboard.devicespecific;

import android.app.Dialog;
import android.inputmethodservice.InputMethodService;
import android.os.IBinder;
import android.text.TextUtils;
import android.view.inputmethod.CorrectionInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodSubtype;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.anysoftkeyboard.base.utils.Logger;
import com.anysoftkeyboard.keyboards.KeyboardAddOnAndBuilder;
import java.util.ArrayList;
import java.util.List;

// Unsupported API level
public abstract class DeviceSpecificV15 implements DeviceSpecific {
  @Override
  public String getApiLevel() {
    return "DeviceSpecificV15";
  }

  @Override
  public void commitCorrectionToInputConnection(
      InputConnection ic, int wordOffsetInInput, CharSequence oldWord, CharSequence newWord) {
    ic.commitText(newWord, 1);
    CorrectionInfo correctionInfo = new CorrectionInfo(wordOffsetInInput, oldWord, newWord);
    ic.commitCorrection(correctionInfo);
  }

  @Override
  public void reportInputMethodSubtypes(
      @NonNull InputMethodManager inputMethodManager,
      @NonNull String imeId,
      @NonNull List<KeyboardAddOnAndBuilder> builders) {
    final List<InputMethodSubtype> subtypes = buildInputMethodSubtypes(builders);
    inputMethodManager.setAdditionalInputMethodSubtypes(
        imeId, subtypes.toArray(new InputMethodSubtype[0]));
  }

  @NonNull
  protected List<InputMethodSubtype> buildInputMethodSubtypes(
      @NonNull List<KeyboardAddOnAndBuilder> builders) {
    List<InputMethodSubtype> subtypes = new ArrayList<>();
    for (KeyboardAddOnAndBuilder builder : builders) {
      Logger.d(
          "reportInputMethodSubtypes",
          "reportInputMethodSubtypes for %s with locale %s",
          builder.getId(),
          builder.getKeyboardLocale());
      final String locale = builder.getKeyboardLocale();
      if (TextUtils.isEmpty(locale)) continue;
      InputMethodSubtype subtype = createSubtype(locale, builder.getId(), builder.getName());
      Logger.d(
          "reportInputMethodSubtypes",
          "created subtype for %s with hash %s",
          builder.getId(),
          subtype);
      subtypes.add(subtype);
    }
    return subtypes;
  }

  @Override
  public boolean reportCurrentInputMethodSubtypes(
      @NonNull InputMethodService inputMethodService,
      @NonNull InputMethodManager inputMethodManager,
      @NonNull String imeId,
      @Nullable IBinder token,
      @Nullable String keyboardLocale,
      @NonNull CharSequence keyboardId,
      @Nullable CharSequence keyboardName) {
    if (!TextUtils.isEmpty(keyboardLocale) && token != null) {
      inputMethodManager.setInputMethodAndSubtype(
          token, imeId, createSubtype(keyboardLocale, keyboardId, keyboardName));
      return true;
    }
    return false;
  }

  protected InputMethodSubtype createSubtype(
      @NonNull String locale,
      @NonNull CharSequence keyboardId,
      @Nullable CharSequence keyboardName) {
    return new InputMethodSubtype(0, 0, locale, "", keyboardId.toString(), false, false);
  }

  @Override
  @Nullable
  public Object registerBackGestureHandler(
      @NonNull Dialog window, @NonNull Runnable onBackInvokedRunnable) {
    return null;
  }

  @Override
  public void unregisterBackGestureHandler(@NonNull Dialog window, @NonNull Object callbackToken) {}
}
