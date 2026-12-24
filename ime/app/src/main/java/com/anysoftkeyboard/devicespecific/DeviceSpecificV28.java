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

import android.annotation.TargetApi;
import android.content.Context;
import android.inputmethodservice.InputMethodService;
import android.os.IBinder;
import android.text.TextUtils;
import android.view.inputmethod.InputMethodManager;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

@TargetApi(28)
public class DeviceSpecificV28 extends DeviceSpecificV26 {
  @Override
  public String getApiLevel() {
    return "DeviceSpecificV28";
  }

  @Override
  public Clipboard createClipboard(@NonNull Context applicationContext) {
    return new ClipboardV28(applicationContext);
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
    if (!TextUtils.isEmpty(keyboardLocale)) {
      inputMethodService.switchInputMethod(
          imeId, createSubtype(keyboardLocale, keyboardId, keyboardName));
      return true;
    }
    return false;
  }
}
