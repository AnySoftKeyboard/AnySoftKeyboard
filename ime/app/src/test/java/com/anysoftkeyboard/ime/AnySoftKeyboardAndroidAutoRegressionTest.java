package com.anysoftkeyboard.ime;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;

import android.app.Application;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.inputmethodservice.AbstractInputMethodService;
import android.os.IBinder;
import android.util.DisplayMetrics;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethod;
import com.anysoftkeyboard.AnySoftKeyboardBaseTest;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.TestableAnySoftKeyboard;
import com.anysoftkeyboard.keyboards.AnyKeyboard;
import com.anysoftkeyboard.keyboards.views.AnyKeyboardViewBase;
import com.anysoftkeyboard.rx.TestRxSchedulers;
import com.anysoftkeyboard.theme.KeyboardTheme;
import com.anysoftkeyboard.theme.KeyboardThemeFactory;
import com.menny.android.anysoftkeyboard.AnyApplication;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ServiceController;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class AnySoftKeyboardAndroidAutoRegressionTest extends AnySoftKeyboardBaseTest {

  private static void applyDisplayConfig(
      Resources res, int widthPx, int heightPx, float density, int dpi, int widthDp, int heightDp) {
    final Configuration cfg = new Configuration(res.getConfiguration());
    cfg.orientation =
        widthPx > heightPx
            ? Configuration.ORIENTATION_LANDSCAPE
            : Configuration.ORIENTATION_PORTRAIT;
    cfg.densityDpi = dpi;
    cfg.screenWidthDp = widthDp;
    cfg.screenHeightDp = heightDp;
    cfg.smallestScreenWidthDp = Math.min(widthDp, heightDp);
    final DisplayMetrics dm = new DisplayMetrics();
    dm.setTo(res.getDisplayMetrics());
    dm.widthPixels = widthPx;
    dm.heightPixels = heightPx;
    dm.density = density;
    dm.scaledDensity = density;
    dm.densityDpi = dpi;
    res.updateConfiguration(cfg, dm);
  }

  private static TestableAnySoftKeyboard bindAndShowService(
      ServiceController<TestableAnySoftKeyboard> controller) {
    final TestableAnySoftKeyboard svc = controller.create().get();
    final AbstractInputMethodService.AbstractInputMethodImpl imeInterface =
        svc.onCreateInputMethodInterface();
    imeInterface.createSession(
        session -> {
          svc.setInputSession(session);
          session.toggleSoftInput(InputMethod.SHOW_EXPLICIT, 0);
        });
    final EditorInfo editorInfo = TestableAnySoftKeyboard.createEditorInfoTextWithSuggestions();
    imeInterface.attachToken(Mockito.mock(IBinder.class));
    imeInterface.showSoftInput(InputMethod.SHOW_EXPLICIT, null);
    imeInterface.startInput(svc.getTestInputConnection(), editorInfo);
    TestRxSchedulers.drainAllTasks();
    svc.showWindow(true);
    return svc;
  }

  @Test
  public void testDegenerateTeardownThenRebindPreservesFullKeyboardHeightAndHiddenFallbackTheme() {
    final Application app = getApplicationContext();
    applyDisplayConfig(app.getResources(), 1080, 2340, 3.0f, 480, 360, 780);
    applyDisplayConfig(mAnySoftKeyboardUnderTest.getResources(), 1080, 2340, 3.0f, 480, 360, 780);
    mAnySoftKeyboardUnderTest.onConfigurationChanged(
        new Configuration(mAnySoftKeyboardUnderTest.getResources().getConfiguration()));

    final KeyboardThemeFactory themeFactory = AnyApplication.getKeyboardThemeFactory(app);
    final KeyboardTheme activeTheme = themeFactory.getEnabledAddOn();
    final KeyboardTheme fallbackTheme = themeFactory.getFallbackTheme();
    Assert.assertNotNull(fallbackTheme);

    final int healthyNormalKeyHeight =
        ((AnyKeyboardViewBase) mAnySoftKeyboardUnderTest.getInputView())
            .getThemedKeyboardDimens()
            .getNormalKeyHeight();
    final AnyKeyboard healthyKeyboard = mAnySoftKeyboardUnderTest.getCurrentKeyboardForTests();
    Assert.assertNotNull(healthyKeyboard);
    final int healthyKeyboardHeight = healthyKeyboard.getHeight();
    Assert.assertTrue(healthyNormalKeyHeight > 0);
    Assert.assertTrue(healthyKeyboardHeight > 0);

    // Exact Android 17 teardown configuration sent to outgoing IME service before onDestroy()
    final Configuration teardownConfig =
        new Configuration(mAnySoftKeyboardUnderTest.getResources().getConfiguration());
    teardownConfig.orientation = Configuration.ORIENTATION_PORTRAIT;
    teardownConfig.densityDpi = 160;
    teardownConfig.fontScale = 1.0f;
    teardownConfig.smallestScreenWidthDp = 1;
    teardownConfig.screenWidthDp = 1;
    teardownConfig.screenHeightDp = 1;

    mAnySoftKeyboardUnderTest.onConfigurationChanged(teardownConfig);
    mAnySoftKeyboardController.destroy();

    // Neither active theme nor hidden fallback theme may be poisoned to 1x1 / 160 dpi
    Assert.assertEquals(
        480, activeTheme.getPackageContext().getResources().getConfiguration().densityDpi);
    Assert.assertEquals(
        360, activeTheme.getPackageContext().getResources().getConfiguration().screenWidthDp);
    Assert.assertEquals(
        480, fallbackTheme.getPackageContext().getResources().getConfiguration().densityDpi);
    Assert.assertEquals(
        360, fallbackTheme.getPackageContext().getResources().getConfiguration().screenWidthDp);

    // Bind a new service on healthy 480 dpi display without calling onConfigurationChanged()
    final ServiceController<TestableAnySoftKeyboard> newController =
        Robolectric.buildService(TestableAnySoftKeyboard.class);
    final TestableAnySoftKeyboard newService = bindAndShowService(newController);
    try {
      final int reboundKeyHeight =
          ((AnyKeyboardViewBase) newService.getInputView())
              .getThemedKeyboardDimens()
              .getNormalKeyHeight();
      final int reboundKeyboardHeight = newService.getCurrentKeyboardForTests().getHeight();
      Assert.assertEquals(healthyNormalKeyHeight, reboundKeyHeight);
      Assert.assertEquals(healthyKeyboardHeight, reboundKeyboardHeight);
    } finally {
      newController.destroy();
    }
  }

  @Test
  public void testNewServiceOnCreateResyncsAddOnsFromStaleSecondaryDisplayConfig() {
    final Application app = getApplicationContext();
    applyDisplayConfig(app.getResources(), 1080, 2340, 3.0f, 480, 360, 780);
    applyDisplayConfig(mAnySoftKeyboardUnderTest.getResources(), 1080, 2340, 3.0f, 480, 360, 780);
    mAnySoftKeyboardUnderTest.onConfigurationChanged(
        new Configuration(mAnySoftKeyboardUnderTest.getResources().getConfiguration()));

    final int healthyNormalKeyHeight =
        ((AnyKeyboardViewBase) mAnySoftKeyboardUnderTest.getInputView())
            .getThemedKeyboardDimens()
            .getNormalKeyHeight();

    // Simulate a previous service session on a valid 160 dpi secondary/car display
    final Configuration secondaryDisplayConfig =
        new Configuration(mAnySoftKeyboardUnderTest.getResources().getConfiguration());
    secondaryDisplayConfig.orientation = Configuration.ORIENTATION_LANDSCAPE;
    secondaryDisplayConfig.densityDpi = 160;
    secondaryDisplayConfig.screenWidthDp = 800;
    secondaryDisplayConfig.screenHeightDp = 480;
    secondaryDisplayConfig.smallestScreenWidthDp = 480;
    ((AnyApplication) app).setNewConfigurationToAllAddOns(secondaryDisplayConfig);

    mAnySoftKeyboardController.destroy();

    final KeyboardThemeFactory themeFactory = AnyApplication.getKeyboardThemeFactory(app);
    final KeyboardTheme activeTheme = themeFactory.getEnabledAddOn();
    final KeyboardTheme fallbackTheme = themeFactory.getFallbackTheme();
    Assert.assertEquals(
        160, activeTheme.getPackageContext().getResources().getConfiguration().densityDpi);

    // New service binds on primary 480 dpi display; Android does not fire onConfigurationChanged()
    final ServiceController<TestableAnySoftKeyboard> newController =
        Robolectric.buildService(TestableAnySoftKeyboard.class);
    final TestableAnySoftKeyboard newService = bindAndShowService(newController);
    try {
      Assert.assertEquals(
          480, activeTheme.getPackageContext().getResources().getConfiguration().densityDpi);
      Assert.assertEquals(
          480, fallbackTheme.getPackageContext().getResources().getConfiguration().densityDpi);
      final int reboundKeyHeight =
          ((AnyKeyboardViewBase) newService.getInputView())
              .getThemedKeyboardDimens()
              .getNormalKeyHeight();
      Assert.assertEquals(healthyNormalKeyHeight, reboundKeyHeight);
    } finally {
      newController.destroy();
    }
  }

  @Test
  public void testNewServiceOnCreateFallsBackToHealthyAppConfigWhenServiceConfigIsDegenerate() {
    final Application app = getApplicationContext();
    applyDisplayConfig(app.getResources(), 1080, 2340, 3.0f, 480, 360, 780);
    // Start add-ons on a stale 320 dpi config so we verify onCreate() syncs them to 480 dpi app
    // config rather than leaving 320 dpi or poisoning to 1x1.
    final Configuration stale320DpiConfig =
        new Configuration(app.getResources().getConfiguration());
    stale320DpiConfig.densityDpi = 320;
    stale320DpiConfig.screenWidthDp = 540;
    stale320DpiConfig.screenHeightDp = 960;
    stale320DpiConfig.smallestScreenWidthDp = 540;
    ((AnyApplication) app).setNewConfigurationToAllAddOns(stale320DpiConfig);
    mAnySoftKeyboardController.destroy();

    final ServiceController<DegenerateServiceResourcesTestableIme> controller =
        Robolectric.buildService(DegenerateServiceResourcesTestableIme.class);
    controller.create();
    try {
      final KeyboardThemeFactory themeFactory = AnyApplication.getKeyboardThemeFactory(app);
      Assert.assertEquals(
          480,
          themeFactory
              .getEnabledAddOn()
              .getPackageContext()
              .getResources()
              .getConfiguration()
              .densityDpi);
      Assert.assertEquals(
          360,
          themeFactory
              .getFallbackTheme()
              .getPackageContext()
              .getResources()
              .getConfiguration()
              .screenWidthDp);
    } finally {
      controller.destroy();
    }
  }

  @Test
  public void testDensityOrScreenSizeChangeWithoutOrientationChangeFlushesKeyboards() {
    // Hide the window so InputMethodService does not recreate InputView; we want to verify
    // AnySoftKeyboardBase/KeyboardSwitchedListener itself flushes caches on density/size changes.
    simulateFinishInputFlow();
    mAnySoftKeyboardUnderTest.getKeyboardSwitcherForTests().verifyKeyboardsFlushed();

    final Configuration sameOrientationDensityChange =
        new Configuration(mAnySoftKeyboardUnderTest.getResources().getConfiguration());
    sameOrientationDensityChange.densityDpi = 320;
    mAnySoftKeyboardUnderTest.onConfigurationChanged(sameOrientationDensityChange);
    mAnySoftKeyboardUnderTest.getKeyboardSwitcherForTests().verifyKeyboardsFlushed();

    final Configuration sameOrientationSizeChange = new Configuration(sameOrientationDensityChange);
    sameOrientationSizeChange.screenWidthDp = 600;
    mAnySoftKeyboardUnderTest.onConfigurationChanged(sameOrientationSizeChange);
    mAnySoftKeyboardUnderTest.getKeyboardSwitcherForTests().verifyKeyboardsFlushed();
  }

  @Test
  public void testSimultaneousOrientationAndDensityChangeReappliesThemeAndFlushesKeyboards() {
    Mockito.reset(mAnySoftKeyboardUnderTest.getInputView());
    mAnySoftKeyboardUnderTest.getKeyboardSwitcherForTests().verifyKeyboardsFlushed();

    final Resources svcRes = mAnySoftKeyboardUnderTest.getResources();
    applyDisplayConfig(svcRes, 2340, 1080, 2.0f, 320, 1170, 540);
    mAnySoftKeyboardUnderTest.onConfigurationChanged(svcRes.getConfiguration());

    mAnySoftKeyboardUnderTest.getKeyboardSwitcherForTests().verifyKeyboardsFlushed();
    Mockito.verify(mAnySoftKeyboardUnderTest.getInputView(), Mockito.atLeastOnce())
        .setKeyboardTheme(Mockito.any());
  }

  public static class DegenerateServiceResourcesTestableIme extends TestableAnySoftKeyboard {
    private Resources mDegenerateResources;

    @Override
    public Resources getResources() {
      if (mDegenerateResources == null) {
        final Resources baseRes = super.getResources();
        final Configuration degenerateCfg = new Configuration(baseRes.getConfiguration());
        degenerateCfg.densityDpi = 160;
        degenerateCfg.screenWidthDp = 1;
        degenerateCfg.screenHeightDp = 1;
        degenerateCfg.smallestScreenWidthDp = 1;
        final DisplayMetrics degenerateDm = new DisplayMetrics();
        degenerateDm.setTo(baseRes.getDisplayMetrics());
        degenerateDm.widthPixels = 0;
        degenerateDm.heightPixels = 0;
        degenerateDm.density = 1.0f;
        degenerateDm.densityDpi = 160;
        mDegenerateResources = new Resources(baseRes.getAssets(), degenerateDm, degenerateCfg);
      }
      return mDegenerateResources;
    }
  }
}
