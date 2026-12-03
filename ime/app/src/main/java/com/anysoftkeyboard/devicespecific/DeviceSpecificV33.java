/*
 * Copyright (c) 2026 Menny Even-Danan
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
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

@RequiresApi(33)
public class DeviceSpecificV33 extends DeviceSpecificV29 {
  @Override
  public String getApiLevel() {
    return "DeviceSpecificV33";
  }

  @Override
  @Nullable
  public Object registerBackGestureHandler(
      @NonNull Dialog window, @NonNull Runnable onBackInvokedRunnable) {
    if (window.getWindow() == null) return null;
    android.util.Log.i("ASKBACK", "V33 registerBackGestureHandler");
    OnBackInvokedCallback callback = onBackInvokedRunnable::run;
    window
        .getWindow()
        .getOnBackInvokedDispatcher()
        .registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback);
    return callback;
  }

  @Override
  public void unregisterBackGestureHandler(@NonNull Dialog window, @NonNull Object callbackToken) {
    if (window.getWindow() == null) return;
    android.util.Log.i("ASKBACK", "V33 unregisterBackGestureHandler");
    if (callbackToken instanceof OnBackInvokedCallback) {
      window
          .getWindow()
          .getOnBackInvokedDispatcher()
          .unregisterOnBackInvokedCallback((OnBackInvokedCallback) callbackToken);
    }
  }
}
