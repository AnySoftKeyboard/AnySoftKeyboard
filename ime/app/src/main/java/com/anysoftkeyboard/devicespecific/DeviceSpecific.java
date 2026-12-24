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

package com.anysoftkeyboard.devicespecific;

import android.app.Dialog;
import android.content.Context;
import android.inputmethodservice.InputMethodService;
import android.os.IBinder;
import android.os.Vibrator;
import android.view.GestureDetector;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.anysoftkeyboard.keyboards.KeyboardAddOnAndBuilder;
import java.util.List;

public interface DeviceSpecific {

  String getApiLevel();

  GestureDetector createGestureDetector(Context appContext, AskOnGestureListener listener);

  void commitCorrectionToInputConnection(
      InputConnection ic, int wordOffsetInInput, CharSequence oldWord, CharSequence newWord);

  void reportInputMethodSubtypes(
      @NonNull InputMethodManager inputMethodManager,
      @NonNull String imeId,
      @NonNull List<KeyboardAddOnAndBuilder> builders);

  boolean reportCurrentInputMethodSubtypes(
      @NonNull InputMethodService inputMethodService,
      @NonNull InputMethodManager inputMethodManager,
      @NonNull String imeId,
      @Nullable IBinder token,
      @Nullable String keyboardLocale,
      @NonNull CharSequence keyboardId,
      @Nullable CharSequence keyboardName);

  Clipboard createClipboard(@NonNull Context applicationContext);

  PressVibrator createPressVibrator(@NonNull Vibrator vibe);

  @Nullable
  Object registerBackGestureHandler(
      @NonNull Dialog window, @NonNull Runnable onBackInvokedRunnable);

  void unregisterBackGestureHandler(@NonNull Dialog window, @NonNull Object callbackToken);
}
