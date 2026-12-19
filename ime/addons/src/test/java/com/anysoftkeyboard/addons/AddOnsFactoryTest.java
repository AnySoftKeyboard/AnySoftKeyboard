package com.anysoftkeyboard.addons;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.util.AttributeSet;
import androidx.annotation.StringRes;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.test.SharedPrefsHelper;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowPackageManager;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class AddOnsFactoryTest {

  private static final int STABLE_THEMES_COUNT = 4;
  private static final int UNSTABLE_THEMES_COUNT = 1;

  @Test(expected = IllegalArgumentException.class)
  public void testMustSupplyPrefix() throws Exception {
    new AddOnsFactory.SingleAddOnsFactory<TestAddOn>(
        getApplicationContext(),
        SharedPrefsHelper.getSharedPreferences(),
        "ASK_KT",
        "com.anysoftkeyboard.plugin.TEST",
        "com.anysoftkeyboard.plugindata.TEST",
        "TestAddOns",
        "TestAddOn",
        "" /*empty pref-prefix*/,
        R.xml.test_add_ons,
        R.string.test_default_test_addon_id,
        true,
        true) {

      @Override
      public void setAddOnEnabled(String addOnId, boolean enabled) {}

      @Override
      protected TestAddOn createConcreteAddOn(
          Context askContext,
          Context context,
          int apiVersion,
          CharSequence prefId,
          CharSequence name,
          CharSequence description,
          boolean isHidden,
          int sortIndex,
          AttributeSet attrs) {
        return null;
      }
    };
  }

  @Test(expected = IllegalArgumentException.class)
  public void testMustSupplyBuiltInAddOnsList() throws Exception {
    new AddOnsFactory.SingleAddOnsFactory<TestAddOn>(
        getApplicationContext(),
        SharedPrefsHelper.getSharedPreferences(),
        "ASK_KT",
        "com.anysoftkeyboard.plugin.TEST",
        "com.anysoftkeyboard.plugindata.TEST",
        "TestAddOns",
        "TestAddOn",
        "test",
        0,
        R.string.test_default_test_addon_id,
        true,
        true) {

      @Override
      public void setAddOnEnabled(String addOnId, boolean enabled) {}

      @Override
      protected TestAddOn createConcreteAddOn(
          Context askContext,
          Context context,
          int apiVersion,
          CharSequence prefId,
          CharSequence name,
          CharSequence description,
          boolean isHidden,
          int sortIndex,
          AttributeSet attrs) {
        return null;
      }
    };
  }

  @Test(expected = IllegalStateException.class)
  public void testMustSupplyNoneEmptyBuiltIns() throws Exception {
    AddOnsFactory.SingleAddOnsFactory<TestAddOn> singleAddOnsFactory =
        new AddOnsFactory.SingleAddOnsFactory<>(
            getApplicationContext(),
            SharedPrefsHelper.getSharedPreferences(),
            "ASK_KT",
            "com.anysoftkeyboard.plugin.TEST",
            "com.anysoftkeyboard.plugindata.TEST",
            "TestAddOns",
            "TestAddOn",
            "test",
            R.xml.test_add_ons_empty,
            R.string.test_default_test_addon_id,
            true,
            true) {

          @Override
          public void setAddOnEnabled(String addOnId, boolean enabled) {}

          @Override
          protected TestAddOn createConcreteAddOn(
              Context askContext,
              Context context,
              int apiVersion,
              CharSequence prefId,
              CharSequence name,
              CharSequence description,
              boolean isHidden,
              int sortIndex,
              AttributeSet attrs) {
            return null;
          }
        };

    Assert.assertNotNull(singleAddOnsFactory.getAllAddOns());
  }

  @Test
  public void testGetAllAddOns() throws Exception {
    TestableAddOnsFactory factory = new TestableAddOnsFactory(true);
    List<TestAddOn> list = factory.getAllAddOns();
    Assert.assertTrue(list.size() > 0);

    HashSet<String> seenIds = new HashSet<>();
    for (AddOn addOn : list) {
      Assert.assertNotNull(addOn);
      Assert.assertFalse(seenIds.contains(addOn.getId()));
      seenIds.add(addOn.getId());
    }
  }

  @Test
  public void testFiltersDebugAddOnOnReleaseBuilds() throws Exception {
    TestableAddOnsFactory factory = new TestableAddOnsFactory(false);
    List<TestAddOn> list = factory.getAllAddOns();
    Assert.assertEquals(STABLE_THEMES_COUNT, list.size());
  }

  @Test
  public void testDoesNotFiltersDebugAddOnOnDebugBuilds() throws Exception {
    TestableAddOnsFactory factory = new TestableAddOnsFactory(true);
    List<TestAddOn> list = factory.getAllAddOns();
    // right now, we have 3 themes that are marked as dev.
    Assert.assertEquals(STABLE_THEMES_COUNT + UNSTABLE_THEMES_COUNT, list.size());
  }

  @Test
  public void testHiddenAddOnsAreNotReturned() throws Exception {
    TestableAddOnsFactory factory = new TestableAddOnsFactory(false);
    List<TestAddOn> list = factory.getAllAddOns();
    final String hiddenThemeId = "2774f99e-fb4a-49fa-b8d0-4083f762253c";
    // ensuring we can get this hidden theme by calling it specifically
    final AddOn hiddenAddOn = factory.getAddOnById(hiddenThemeId);
    Assert.assertNotNull(hiddenAddOn);
    Assert.assertEquals(hiddenThemeId, hiddenAddOn.getId());
    // ensuring the hidden theme is not in the list of all themes
    for (TestAddOn addOn : list) {
      Assert.assertNotEquals(hiddenThemeId, addOn.getId());
      Assert.assertNotSame(hiddenAddOn, addOn);
      Assert.assertNotEquals(hiddenAddOn.getId(), addOn.getId());
    }
  }

  @Test(expected = UnsupportedOperationException.class)
  public void testGetAllAddOnsReturnsUnmodifiableList() throws Exception {
    TestableAddOnsFactory factory = new TestableAddOnsFactory(true);
    List<TestAddOn> list = factory.getAllAddOns();

    list.remove(0);
  }

  @Test
  public void testOnlyOneEnabledAddOnWhenSingleSelection() throws Exception {
    TestableSingleAddOnsFactory factory = new TestableSingleAddOnsFactory();
    Assert.assertEquals(1, factory.getEnabledAddOns().size());
    TestAddOn initialAddOn = factory.getEnabledAddOns().get(0);
    Assert.assertSame(initialAddOn, factory.getEnabledAddOn());

    factory.setAddOnEnabled(factory.getAllAddOns().get(3).getId(), true);
    Assert.assertEquals(1, factory.getEnabledAddOns().size());
    TestAddOn secondAddOn = factory.getEnabledAddOns().get(0);
    Assert.assertSame(secondAddOn, factory.getEnabledAddOn());
    Assert.assertNotEquals(secondAddOn.getId(), initialAddOn.getId());

    // disabling the enabled add on should re-enabled the default
    factory.setAddOnEnabled(secondAddOn.getId(), false);
    Assert.assertEquals(1, factory.getEnabledAddOns().size());
    TestAddOn reEnabledAddOn = factory.getEnabledAddOns().get(0);
    Assert.assertSame(reEnabledAddOn, factory.getEnabledAddOn());
    Assert.assertNotEquals(secondAddOn.getId(), reEnabledAddOn.getId());
    Assert.assertEquals(initialAddOn.getId(), reEnabledAddOn.getId());

    // but disabling default does not change
    factory.setAddOnEnabled(reEnabledAddOn.getId(), false);
    Assert.assertEquals(1, factory.getEnabledAddOns().size());
    TestAddOn fallbackAddOn = factory.getEnabledAddOns().get(0);
    Assert.assertSame(fallbackAddOn, factory.getEnabledAddOn());
    Assert.assertEquals(fallbackAddOn.getId(), initialAddOn.getId());
  }

  @Test
  public void testManyEnabledAddOnWhenMultiSelection() throws Exception {
    TestableMultiAddOnsFactory factory = new TestableMultiAddOnsFactory();
    Assert.assertEquals(1, factory.getEnabledAddOns().size());
    TestAddOn initialAddOn = factory.getEnabledAddOns().get(0);
    Assert.assertSame(initialAddOn, factory.getEnabledAddOn());

    factory.setAddOnEnabled(factory.getAllAddOns().get(3).getId(), true);
    Assert.assertEquals(2, factory.getEnabledAddOns().size());
    TestAddOn firstAddOn = factory.getEnabledAddOns().get(0);
    TestAddOn secondAddOn = factory.getEnabledAddOns().get(1);
    Assert.assertSame(firstAddOn, factory.getEnabledAddOn());

    Assert.assertEquals(firstAddOn.getId(), initialAddOn.getId());
    Assert.assertEquals(secondAddOn.getId(), factory.getAllAddOns().get(3).getId());

    factory.setAddOnEnabled(secondAddOn.getId(), false);
    Assert.assertEquals(1, factory.getEnabledAddOns().size());
    TestAddOn enableAddOn = factory.getEnabledAddOns().get(0);
    Assert.assertSame(enableAddOn, factory.getEnabledAddOn());
    Assert.assertEquals(firstAddOn.getId(), enableAddOn.getId());

    // but disabling keeps the default
    factory.setAddOnEnabled(firstAddOn.getId(), false);
    Assert.assertEquals(1, factory.getEnabledAddOns().size());
    TestAddOn fallbackAddOn = factory.getEnabledAddOns().get(0);
    Assert.assertSame(fallbackAddOn, factory.getEnabledAddOn());
    Assert.assertEquals(fallbackAddOn.getId(), initialAddOn.getId());
    // and even if we try to disable, it still enabled
    factory.setAddOnEnabled(initialAddOn.getId(), false);
    Assert.assertEquals(1, factory.getEnabledAddOns().size());
    TestAddOn defaultAddOn = factory.getEnabledAddOns().get(0);
    Assert.assertSame(defaultAddOn, factory.getEnabledAddOn());
    Assert.assertEquals(defaultAddOn.getId(), initialAddOn.getId());
  }

  @Test
  public void testSetNewConfiguration() {
    TestableSingleAddOnsFactory factory = new TestableSingleAddOnsFactory();

    var originalContext = factory.getEnabledAddOn().getPackageContext();
    Assert.assertEquals(1, originalContext.getResources().getConfiguration().orientation);

    var newConfig = new Configuration(getApplicationContext().getResources().getConfiguration());
    newConfig.orientation = 2;

    AddOnsFactory.onConfigurationChanged(newConfig, factory);

    var updatedContext = factory.getEnabledAddOn().getPackageContext();
    Assert.assertEquals(2, updatedContext.getResources().getConfiguration().orientation);
    Assert.assertNotSame(originalContext, updatedContext);
  }

  @Test
  public void testSetNewConfigurationUpdatesHiddenAddOnsToo() {
    TestableSingleAddOnsFactory factory = new TestableSingleAddOnsFactory();
    final String hiddenId = "2774f99e-fb4a-49fa-b8d0-4083f762253c";
    final AddOn visibleAddOn = factory.getEnabledAddOn();
    final AddOn hiddenAddOn = factory.getAddOnById(hiddenId);
    Assert.assertNotNull(hiddenAddOn);

    final Configuration newConfig =
        new Configuration(getApplicationContext().getResources().getConfiguration());
    newConfig.orientation = Configuration.ORIENTATION_LANDSCAPE;
    newConfig.densityDpi = 480;
    newConfig.screenWidthDp = 411;
    newConfig.screenHeightDp = 914;
    newConfig.smallestScreenWidthDp = 411;

    AddOnsFactory.onConfigurationChanged(newConfig, factory);

    Assert.assertEquals(
        480, visibleAddOn.getPackageContext().getResources().getConfiguration().densityDpi);
    Assert.assertEquals(
        480, hiddenAddOn.getPackageContext().getResources().getConfiguration().densityDpi);
    Assert.assertEquals(
        Configuration.ORIENTATION_LANDSCAPE,
        hiddenAddOn.getPackageContext().getResources().getConfiguration().orientation);
  }

  @Test
  public void testOnConfigurationChangedIgnoresDegenerateConfiguration() {
    TestableSingleAddOnsFactory factory = new TestableSingleAddOnsFactory();
    final String hiddenId = "2774f99e-fb4a-49fa-b8d0-4083f762253c";
    final AddOn visibleAddOn = factory.getEnabledAddOn();
    final AddOn hiddenAddOn = factory.getAddOnById(hiddenId);
    Assert.assertNotNull(hiddenAddOn);

    final Configuration healthyConfig =
        new Configuration(getApplicationContext().getResources().getConfiguration());
    healthyConfig.densityDpi = 480;
    healthyConfig.screenWidthDp = 411;
    healthyConfig.screenHeightDp = 914;
    healthyConfig.smallestScreenWidthDp = 411;
    AddOnsFactory.onConfigurationChanged(healthyConfig, factory);

    final Configuration teardownConfig = new Configuration(healthyConfig);
    teardownConfig.densityDpi = 160;
    teardownConfig.screenWidthDp = 1;
    teardownConfig.screenHeightDp = 1;
    teardownConfig.smallestScreenWidthDp = 1;
    AddOnsFactory.onConfigurationChanged(teardownConfig, factory);

    Assert.assertEquals(
        480, visibleAddOn.getPackageContext().getResources().getConfiguration().densityDpi);
    Assert.assertEquals(
        480, hiddenAddOn.getPackageContext().getResources().getConfiguration().densityDpi);
  }

  @Test
  public void testSyncConfigurationNoOpsWhenUnchangedAndResetsAfterOverride() {
    TestableSingleAddOnsFactory factory = new TestableSingleAddOnsFactory();
    final AddOn visibleAddOn = factory.getEnabledAddOn();
    final Context basePackageContext = visibleAddOn.getPackageContext();
    final Configuration baseConfig =
        new Configuration(getApplicationContext().getResources().getConfiguration());

    // Initial sync with matching baseConfig must keep the original base context
    AddOnsFactory.syncConfiguration(baseConfig, factory);
    Assert.assertSame(basePackageContext, visibleAddOn.getPackageContext());

    // Apply an override configuration (e.g. secondary display)
    final Configuration secondaryConfig = new Configuration(baseConfig);
    secondaryConfig.densityDpi = 480;
    secondaryConfig.screenWidthDp = 411;
    secondaryConfig.screenHeightDp = 914;
    secondaryConfig.smallestScreenWidthDp = 411;
    AddOnsFactory.syncConfiguration(secondaryConfig, factory);
    Assert.assertNotSame(basePackageContext, visibleAddOn.getPackageContext());
    Assert.assertEquals(
        480, visibleAddOn.getPackageContext().getResources().getConfiguration().densityDpi);

    // Repeating same override is a no-op
    final Context overriddenContext = visibleAddOn.getPackageContext();
    AddOnsFactory.syncConfiguration(new Configuration(secondaryConfig), factory);
    Assert.assertSame(overriddenContext, visibleAddOn.getPackageContext());

    // Syncing back to baseConfig restores basePackageContext
    AddOnsFactory.syncConfiguration(baseConfig, factory);
    Assert.assertSame(basePackageContext, visibleAddOn.getPackageContext());
  }

  @Test
  public void testFindsOtherInputMethodPackages() {
    final Context context = getApplicationContext();
    Assert.assertTrue(AddOnsFactory.getOtherInputMethodPackages(context).isEmpty());

    final Intent inputMethodIntent = new Intent("android.view.InputMethod");
    final ShadowPackageManager shadowPackageManager = Shadows.shadowOf(context.getPackageManager());
    shadowPackageManager.addResolveInfoForIntent(
        inputMethodIntent, inputMethodService("com.example.other.keyboard"));
    shadowPackageManager.addResolveInfoForIntent(
        inputMethodIntent, inputMethodService(context.getPackageName()));

    Assert.assertEquals(
        Collections.singleton("com.example.other.keyboard"),
        AddOnsFactory.getOtherInputMethodPackages(context));
  }

  private static ResolveInfo inputMethodService(String packageName) {
    final ResolveInfo resolveInfo = new ResolveInfo();
    resolveInfo.serviceInfo = new ServiceInfo();
    resolveInfo.serviceInfo.packageName = packageName;
    resolveInfo.serviceInfo.name = packageName + ".SoftKeyboard";
    return resolveInfo;
  }

  public static void clearFactoryCache(AddOnsFactory<?> factory) {
    factory.clearAddOnList();
  }

  private static class TestAddOn extends AddOnImpl {
    TestAddOn(
        Context askContext,
        Context packageContext,
        int apiVersion,
        CharSequence id,
        CharSequence name,
        CharSequence description,
        boolean isHidden,
        int sortIndex) {
      super(askContext, packageContext, apiVersion, id, name, description, isHidden, sortIndex);
    }
  }

  private static class TestableAddOnsFactory extends AddOnsFactory<TestAddOn> {

    private TestableAddOnsFactory(boolean isDevBuild) {
      this(R.string.test_default_test_addon_id, isDevBuild);
    }

    private TestableAddOnsFactory(@StringRes int defaultAddOnId, boolean isDevBuild) {
      super(
          getApplicationContext(),
          SharedPrefsHelper.getSharedPreferences(),
          "ASK_KT",
          "com.anysoftkeyboard.plugin.TEST",
          "com.anysoftkeyboard.plugindata.TEST",
          "TestAddOns",
          "TestAddOn",
          "test_",
          R.xml.test_add_ons,
          defaultAddOnId,
          true,
          isDevBuild);
    }

    @Override
    public void setAddOnEnabled(String addOnId, boolean enabled) {
      SharedPreferences.Editor editor = mSharedPreferences.edit();
      setAddOnEnableValueInPrefs(editor, addOnId, enabled);
      editor.apply();
    }

    @Override
    protected TestAddOn createConcreteAddOn(
        Context askContext,
        Context context,
        int apiVersion,
        CharSequence prefId,
        CharSequence name,
        CharSequence description,
        boolean isHidden,
        int sortIndex,
        AttributeSet attrs) {
      return new TestAddOn(
          askContext, context, apiVersion, prefId, name, description, isHidden, sortIndex);
    }
  }

  private static class TestableSingleAddOnsFactory
      extends AddOnsFactory.SingleAddOnsFactory<TestAddOn> {
    protected TestableSingleAddOnsFactory() {
      super(
          getApplicationContext(),
          SharedPrefsHelper.getSharedPreferences(),
          "ASK_KT",
          "com.anysoftkeyboard.plugin.TEST",
          "com.anysoftkeyboard.plugindata.TEST",
          "TestAddOns",
          "TestAddOn",
          "test_",
          R.xml.test_add_ons,
          R.string.test_default_test_addon_id,
          true,
          true);
    }

    @Override
    protected TestAddOn createConcreteAddOn(
        Context askContext,
        Context context,
        int apiVersion,
        CharSequence prefId,
        CharSequence name,
        CharSequence description,
        boolean isHidden,
        int sortIndex,
        AttributeSet attrs) {
      return new TestAddOn(
          askContext, context, apiVersion, prefId, name, description, isHidden, sortIndex);
    }
  }

  private static class TestableMultiAddOnsFactory
      extends AddOnsFactory.MultipleAddOnsFactory<TestAddOn> {
    protected TestableMultiAddOnsFactory() {
      super(
          getApplicationContext(),
          SharedPrefsHelper.getSharedPreferences(),
          "ASK_KT",
          "com.anysoftkeyboard.plugin.TEST",
          "com.anysoftkeyboard.plugindata.TEST",
          "TestAddOns",
          "TestAddOn",
          "test_",
          R.xml.test_add_ons,
          R.string.test_default_test_addon_id,
          true,
          true);
    }

    @Override
    protected TestAddOn createConcreteAddOn(
        Context askContext,
        Context context,
        int apiVersion,
        CharSequence prefId,
        CharSequence name,
        CharSequence description,
        boolean isHidden,
        int sortIndex,
        AttributeSet attrs) {
      return new TestAddOn(
          askContext, context, apiVersion, prefId, name, description, isHidden, sortIndex);
    }
  }
}
