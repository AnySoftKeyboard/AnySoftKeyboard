package com.menny.android.anysoftkeyboard;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;

import android.content.ComponentName;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Looper;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.chewbacca.ChewbaccaUncaughtExceptionHandler;
import com.anysoftkeyboard.test.SharedPrefsHelper;
import io.reactivex.functions.Consumer;
import io.reactivex.plugins.RxJavaPlugins;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class AnyApplicationTest {

  @Test
  public void testSettingsAppIcon() {
    final PackageManager packageManager = getApplicationContext().getPackageManager();
    final ComponentName componentName =
        new ComponentName(getApplicationContext(), LauncherSettingsActivity.class);

    Assert.assertEquals(
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
        packageManager.getComponentEnabledSetting(componentName));

    SharedPrefsHelper.setPrefsValue(R.string.settings_key_show_settings_app, false);

    Assert.assertEquals(
        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
        packageManager.getComponentEnabledSetting(componentName));

    SharedPrefsHelper.setPrefsValue(R.string.settings_key_show_settings_app, true);

    Assert.assertEquals(
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
        packageManager.getComponentEnabledSetting(componentName));
  }

  @Test
  public void testSetupCrashHandlerWithChewbaccaDelegatesMainThreadOnly() {
    final Thread.UncaughtExceptionHandler originalHandler =
        Thread.getDefaultUncaughtExceptionHandler();
    final Consumer<? super Throwable> originalRxHandler = RxJavaPlugins.getErrorHandler();
    try {
      final Thread.UncaughtExceptionHandler fakeOsHandler =
          Mockito.mock(Thread.UncaughtExceptionHandler.class);
      Thread.setDefaultUncaughtExceptionHandler(fakeOsHandler);

      final AnyApplication app = getApplicationContext();
      final SharedPreferences sp =
          SharedPrefsHelper.setPrefsValue(R.string.settings_key_show_chewbacca, true);

      app.setupCrashHandler(sp);

      final Thread.UncaughtExceptionHandler installed = Thread.getDefaultUncaughtExceptionHandler();
      Assert.assertTrue(installed instanceof ChewbaccaUncaughtExceptionHandler);

      installed.uncaughtException(new Thread("worker"), new RuntimeException("bg error"));
      Mockito.verify(fakeOsHandler, Mockito.never())
          .uncaughtException(Mockito.any(), Mockito.any());

      final Thread mainThread = Looper.getMainLooper().getThread();
      final RuntimeException mainException = new RuntimeException("main error");
      installed.uncaughtException(mainThread, mainException);
      Mockito.verify(fakeOsHandler).uncaughtException(mainThread, mainException);
    } finally {
      Thread.setDefaultUncaughtExceptionHandler(originalHandler);
      RxJavaPlugins.setErrorHandler(originalRxHandler);
    }
  }

  @Test
  public void testSetupCrashHandlerWithoutChewbaccaDelegatesMainThreadOnly() throws Exception {
    final Thread.UncaughtExceptionHandler originalHandler =
        Thread.getDefaultUncaughtExceptionHandler();
    final Consumer<? super Throwable> originalRxHandler = RxJavaPlugins.getErrorHandler();
    try {
      final Thread.UncaughtExceptionHandler fakeOsHandler =
          Mockito.mock(Thread.UncaughtExceptionHandler.class);
      Thread.setDefaultUncaughtExceptionHandler(fakeOsHandler);

      final AnyApplication app = getApplicationContext();
      final SharedPreferences sp =
          SharedPrefsHelper.setPrefsValue(R.string.settings_key_show_chewbacca, false);

      app.setupCrashHandler(sp);

      final Thread.UncaughtExceptionHandler installed = Thread.getDefaultUncaughtExceptionHandler();
      Assert.assertNotNull(installed);
      Assert.assertFalse(installed instanceof ChewbaccaUncaughtExceptionHandler);

      installed.uncaughtException(new Thread("worker"), new RuntimeException("bg error"));
      Mockito.verify(fakeOsHandler, Mockito.never())
          .uncaughtException(Mockito.any(), Mockito.any());

      final Consumer<? super Throwable> rxErrorHandler = RxJavaPlugins.getErrorHandler();
      Assert.assertNotNull(rxErrorHandler);
      rxErrorHandler.accept(new RuntimeException("rx error"));
      Mockito.verify(fakeOsHandler, Mockito.never())
          .uncaughtException(Mockito.any(), Mockito.any());

      final Thread mainThread = Looper.getMainLooper().getThread();
      final RuntimeException mainException = new RuntimeException("main error");
      installed.uncaughtException(mainThread, mainException);
      Mockito.verify(fakeOsHandler).uncaughtException(mainThread, mainException);
    } finally {
      Thread.setDefaultUncaughtExceptionHandler(originalHandler);
      RxJavaPlugins.setErrorHandler(originalRxHandler);
    }
  }
}
