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

import android.view.inputmethod.InputMethodSubtype;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

@RequiresApi(37)
public class DeviceSpecificV37 extends DeviceSpecificV34 {
  @Override
  public String getApiLevel() {
    return "DeviceSpecificV37";
  }

  @Override
  protected InputMethodSubtype.InputMethodSubtypeBuilder buildAndFillSubtypeBuilder(
      @NonNull String locale,
      @NonNull CharSequence keyboardId,
      @Nullable CharSequence keyboardName) {
    final InputMethodSubtype.InputMethodSubtypeBuilder builder =
        super.buildAndFillSubtypeBuilder(locale, keyboardId, keyboardName);
    if (locale != null && !locale.isEmpty()) {
      builder.setSubtypeShortLabel(locale);
    }
    return builder;
  }
}
