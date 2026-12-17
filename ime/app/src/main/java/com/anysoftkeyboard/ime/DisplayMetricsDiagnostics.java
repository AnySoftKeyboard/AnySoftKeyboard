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

package com.anysoftkeyboard.ime;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Process;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.View;
import android.view.WindowManager;
import android.view.WindowMetrics;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.anysoftkeyboard.base.utils.Logger;
import com.anysoftkeyboard.keyboards.AnyKeyboard;
import com.anysoftkeyboard.keyboards.KeyboardDimens;
import com.anysoftkeyboard.theme.KeyboardTheme;
import com.menny.android.anysoftkeyboard.BuildConfig;
import java.util.Locale;

/**
 * Read-only debug-only diagnostics for tracing configuration, display, window metrics, and keyboard
 * theme dimension changes across Android Auto and multi-display transitions.
 */
public final class DisplayMetricsDiagnostics {

  public static final String TAG = "ASK_DIMENS_DIAG";

  private DisplayMetricsDiagnostics() {}

  /** Logs an {@link android.app.Application}-level lifecycle or configuration event. */
  public static void logAppEvent(
      @NonNull String event, @NonNull Context appContext, @Nullable Configuration newConfig) {
    if (!BuildConfig.DEBUG) return;
    try {
      Logger.i(
          TAG,
          "event=%s pid=%d newCfg=[%s] appRes=[%s] displays=[%s]",
          event,
          Process.myPid(),
          formatConfig(newConfig),
          formatContextRes(appContext),
          formatDisplays(appContext));
    } catch (RuntimeException e) {
      Logger.w(TAG, e, "Diagnostic logging failed");
    }
  }

  /**
   * Logs an {@link android.inputmethodservice.InputMethodService}-level lifecycle or config event.
   */
  public static void logImeEvent(
      @NonNull String event,
      @NonNull Context imeContext,
      @Nullable Configuration newConfig,
      @Nullable String extra) {
    if (!BuildConfig.DEBUG) return;
    try {
      Logger.i(
          TAG,
          "event=%s svc=%d extra=[%s] display=[%s] newCfg=[%s] svcRes=[%s] appRes=[%s] wm=[%s]"
              + " displays=[%s]",
          event,
          System.identityHashCode(imeContext),
          extra != null ? extra : "none",
          formatContextDisplay(imeContext),
          formatConfig(newConfig),
          formatContextRes(imeContext),
          formatContextRes(imeContext.getApplicationContext()),
          formatWindowMetrics(imeContext),
          formatDisplays(imeContext));
    } catch (RuntimeException e) {
      Logger.w(TAG, e, "Diagnostic logging failed");
    }
  }

  /**
   * Logs theme contexts, view resources, and resolved key dimensions in {@code setKeyboardTheme}.
   */
  public static void logThemeApplied(
      @NonNull View view,
      @NonNull KeyboardTheme theme,
      @Nullable KeyboardTheme fallbackTheme,
      boolean skippedSameTheme,
      @NonNull KeyboardDimens dimens,
      float keyTextSize,
      float labelTextSize,
      float keyboardNameTextSize,
      float keysHeightFactor,
      float displayDensity) {
    if (!BuildConfig.DEBUG) return;
    try {
      final Context fallbackCtx = fallbackTheme != null ? fallbackTheme.getPackageContext() : null;
      Logger.i(
          TAG,
          "event=View.setKeyboardTheme view=%d skippedSame=%b themeId=%s themeCtx=[%s]"
              + " fallbackCtx=[%s] viewRes=[%s] viewSize=%dx%d dimens=[maxW=%d normalH=%d smallH=%d"
              + " largeH=%d vGap=%.1f hGap=%.1f padB=%.1f] textSizes=[key=%.1f label=%.1f"
              + " kbdName=%.1f] heightFactor=%.2f viewDisplayDensity=%.2f",
          System.identityHashCode(view),
          skippedSameTheme,
          theme.getId(),
          formatContextRes(theme.getPackageContext()),
          formatContextRes(fallbackCtx),
          formatContextRes(view.getContext()),
          view.getWidth(),
          view.getHeight(),
          dimens.getKeyboardMaxWidth(),
          dimens.getNormalKeyHeight(),
          dimens.getSmallKeyHeight(),
          dimens.getLargeKeyHeight(),
          dimens.getRowVerticalGap(),
          dimens.getKeyHorizontalGap(),
          dimens.getPaddingBottom(),
          keyTextSize,
          labelTextSize,
          keyboardNameTextSize,
          keysHeightFactor,
          displayDensity);
    } catch (RuntimeException e) {
      Logger.w(TAG, e, "Diagnostic logging failed");
    }
  }

  /** Logs keyboard dimensions and IME display metrics when a keyboard is bound to the view. */
  public static void logKeyboardSet(
      @NonNull Context imeContext, @NonNull String mode, @NonNull AnyKeyboard keyboard) {
    if (!BuildConfig.DEBUG) return;
    try {
      Logger.i(
          TAG,
          "event=IMS.setKeyboardForView svc=%d mode=%s kbdId=%s kbdSize=%dx%d display=[%s]"
              + " svcRes=[%s] wm=[%s]",
          System.identityHashCode(imeContext),
          mode,
          keyboard.getKeyboardId(),
          keyboard.getMinWidth(),
          keyboard.getHeight(),
          formatContextDisplay(imeContext),
          formatContextRes(imeContext),
          formatWindowMetrics(imeContext));
    } catch (RuntimeException e) {
      Logger.w(TAG, e, "Diagnostic logging failed");
    }
  }

  @NonNull
  private static String formatContextRes(@Nullable Context ctx) {
    if (ctx == null) return "null";
    final Resources res = ctx.getResources();
    if (res == null) return "res=null";
    return "cfg={"
        + formatConfig(res.getConfiguration())
        + "} dm={"
        + formatMetrics(res.getDisplayMetrics())
        + "}";
  }

  @NonNull
  private static String formatConfig(@Nullable Configuration c) {
    if (c == null) return "null";
    final int uiType = c.uiMode & Configuration.UI_MODE_TYPE_MASK;
    final int uiNight = c.uiMode & Configuration.UI_MODE_NIGHT_MASK;
    return String.format(
        Locale.US,
        "ori=%d dpi=%d font=%.2f sw=%d w=%d h=%d uiMode=0x%x(type=%d,night=%d) layout=0x%x",
        c.orientation,
        c.densityDpi,
        c.fontScale,
        c.smallestScreenWidthDp,
        c.screenWidthDp,
        c.screenHeightDp,
        c.uiMode,
        uiType,
        uiNight,
        c.screenLayout);
  }

  @NonNull
  private static String formatMetrics(@Nullable DisplayMetrics dm) {
    if (dm == null) return "null";
    final int stableDpi =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.N ? DisplayMetrics.DENSITY_DEVICE_STABLE : -1;
    return String.format(
        Locale.US,
        "w=%d h=%d den=%.3f dpi=%d sDen=%.3f stableDpi=%d",
        dm.widthPixels,
        dm.heightPixels,
        dm.density,
        dm.densityDpi,
        dm.scaledDensity,
        stableDpi);
  }

  @NonNull
  private static String formatContextDisplay(@NonNull Context ctx) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
      return "api<30";
    }
    try {
      final Display d = ctx.getDisplay();
      if (d == null) return "none";
      return String.format(
          Locale.US,
          "id=%d name=%s state=%d flags=0x%x",
          d.getDisplayId(),
          d.getName(),
          d.getState(),
          d.getFlags());
    } catch (RuntimeException e) {
      return "unsupported";
    }
  }

  @NonNull
  private static String formatWindowMetrics(@NonNull Context ctx) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
      return "api<30";
    }
    try {
      final WindowManager wm = ctx.getSystemService(WindowManager.class);
      if (wm == null) return "wm=null";
      final WindowMetrics max = wm.getMaximumWindowMetrics();
      final WindowMetrics cur = wm.getCurrentWindowMetrics();
      final Rect maxBounds = max.getBounds();
      final Rect curBounds = cur.getBounds();
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        return String.format(
            Locale.US,
            "max=%dx%d cur=%dx%d maxDen=%.3f curDen=%.3f",
            maxBounds.width(),
            maxBounds.height(),
            curBounds.width(),
            curBounds.height(),
            max.getDensity(),
            cur.getDensity());
      }
      return String.format(
          Locale.US,
          "max=%dx%d cur=%dx%d",
          maxBounds.width(),
          maxBounds.height(),
          curBounds.width(),
          curBounds.height());
    } catch (RuntimeException e) {
      return "err:" + e.getClass().getSimpleName();
    }
  }

  @NonNull
  private static String formatDisplays(@NonNull Context ctx) {
    try {
      final DisplayManager dm = ctx.getSystemService(DisplayManager.class);
      if (dm == null) return "dm=null";
      final Display[] displays = dm.getDisplays();
      if (displays == null || displays.length == 0) return "none";
      final StringBuilder sb = new StringBuilder();
      for (int i = 0; i < displays.length; i++) {
        if (i > 0) sb.append("; ");
        final Display d = displays[i];
        if (d == null) {
          sb.append("null");
          continue;
        }
        final Display.Mode mode = d.getMode();
        final String modeStr =
            mode != null ? mode.getPhysicalWidth() + "x" + mode.getPhysicalHeight() : "null";
        sb.append(
            String.format(
                Locale.US,
                "id=%d name=%s state=%d flags=0x%x mode=%s",
                d.getDisplayId(),
                d.getName(),
                d.getState(),
                d.getFlags(),
                modeStr));
      }
      return sb.toString();
    } catch (RuntimeException e) {
      return "err:" + e.getClass().getSimpleName();
    }
  }
}
