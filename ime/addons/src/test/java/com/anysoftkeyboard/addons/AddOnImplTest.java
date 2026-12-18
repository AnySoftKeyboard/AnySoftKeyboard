package com.anysoftkeyboard.addons;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class AddOnImplTest {

  @Test
  public void testEquals() {
    TestableAddOn addOn1 = new TestableAddOn("id1", "name", 8);
    TestableAddOn addOn2 = new TestableAddOn("id2", "name", 8);
    TestableAddOn addOn11 = new TestableAddOn("id1", "name111", 8);
    TestableAddOn addOn1DifferentApiVersion = new TestableAddOn("id1", "name", 7);

    Assert.assertEquals(addOn1, addOn11);
    Assert.assertNotEquals(addOn1, addOn2);
    Assert.assertEquals(addOn1.hashCode(), addOn11.hashCode());
    Assert.assertNotEquals(addOn1.hashCode(), addOn2.hashCode());
    Assert.assertNotEquals(addOn1, addOn1DifferentApiVersion);

    Assert.assertNotEquals(new Object(), addOn1);
  }

  @Test
  public void testToString() {
    String toString = new TestableAddOn("id1", "name111", 8).toString();

    Assert.assertTrue(toString.contains("name111"));
    Assert.assertTrue(toString.contains("id1"));
    Assert.assertTrue(toString.contains("TestableAddOn"));
    Assert.assertTrue(toString.contains(getApplicationContext().getPackageName()));
    Assert.assertTrue(toString.contains("API-8"));
  }

  @Test
  public void testUsesLocalResourceMapper() {
    final AddOn.AddOnResourceMapping resourceMapping =
        new TestableAddOn("id1", "name111", 8).getResourceMapping();
    Assert.assertEquals(8, resourceMapping.getApiVersion());
    // always returns the same thing
    Assert.assertSame(
        com.anysoftkeyboard.api.R.styleable.KeyboardLayout_Key,
        resourceMapping.getRemoteStyleableArrayFromLocal(
            com.anysoftkeyboard.api.R.styleable.KeyboardLayout_Key));
    Assert.assertEquals(3355, resourceMapping.getLocalAttrId(3355));
    Assert.assertEquals(
        com.anysoftkeyboard.api.R.attr.keyDynamicEmblem,
        resourceMapping.getLocalAttrId(com.anysoftkeyboard.api.R.attr.keyDynamicEmblem));
  }

  @Test
  public void testUsesRemoteResourceMapper() {
    final Context remote = Mockito.spy(getApplicationContext());
    Mockito.doReturn("com.example.else").when(remote).getPackageName();
    final Resources remoteRes = Mockito.spy(remote.getResources());
    Mockito.doAnswer(
            invocation ->
                getApplicationContext()
                    .getResources()
                    .getIdentifier(
                        (String) invocation.getArguments()[0],
                        (String) invocation.getArguments()[1],
                        getApplicationContext().getPackageName()))
        .when(remoteRes)
        .getIdentifier(Mockito.anyString(), Mockito.anyString(), Mockito.anyString());
    Mockito.doReturn(remoteRes).when(remote).getResources();

    final AddOn.AddOnResourceMapping resourceMapping =
        new TestableAddOn(remote, "id1", "name111", 9).getResourceMapping();
    Assert.assertEquals(9, resourceMapping.getApiVersion());

    Assert.assertArrayEquals(
        com.anysoftkeyboard.api.R.styleable.KeyboardLayout_Key,
        resourceMapping.getRemoteStyleableArrayFromLocal(
            com.anysoftkeyboard.api.R.styleable.KeyboardLayout_Key));
    Assert.assertNotSame(
        com.anysoftkeyboard.api.R.styleable.KeyboardLayout_Key,
        resourceMapping.getRemoteStyleableArrayFromLocal(
            com.anysoftkeyboard.api.R.styleable.KeyboardLayout_Key));
    Assert.assertEquals(0, resourceMapping.getLocalAttrId(3355));
    Assert.assertEquals(
        com.anysoftkeyboard.api.R.attr.keyDynamicEmblem,
        resourceMapping.getLocalAttrId(com.anysoftkeyboard.api.R.attr.keyDynamicEmblem));
  }

  @Test
  public void testSetNewConfiguration() {
    var withLocal = new TestableAddOn("id1", "name111", 8);
    Assert.assertSame(getApplicationContext(), withLocal.getPackageContext());
    Assert.assertEquals(
        1, withLocal.getPackageContext().getResources().getConfiguration().orientation);

    var newConfig = getApplicationContext().getResources().getConfiguration();
    newConfig.orientation = 2;
    withLocal.setNewConfiguration(newConfig);
    Assert.assertNotSame(getApplicationContext(), withLocal.getPackageContext());
    Assert.assertEquals(
        getApplicationContext().getPackageName(), withLocal.getPackageContext().getPackageName());
    Assert.assertEquals(
        2, withLocal.getPackageContext().getResources().getConfiguration().orientation);
  }

  @Test
  public void testSetNewConfigurationOnRemote() throws Exception {
    final Context local = Mockito.spy(getApplicationContext());
    Mockito.doAnswer(
            invocation -> {
              final Context remote = Mockito.spy(getApplicationContext());
              Mockito.doReturn("com.example.else").when(remote).getPackageName();

              Mockito.doAnswer(
                      remoteInvocation -> {
                        final Resources remoteRes = Mockito.spy(remote.getResources());
                        Mockito.doReturn(remoteInvocation.getArguments()[0])
                            .when(remoteRes)
                            .getConfiguration();

                        return remote;
                      })
                  .when(remote)
                  .createConfigurationContext(Mockito.any());

              return remote;
            })
        .when(local)
        .createPackageContext(Mockito.any(), Mockito.anyInt());

    Mockito.doAnswer(
            invocation -> {
              final Resources res = Mockito.spy(local.getResources());
              Mockito.doReturn(invocation.getArguments()[0]).when(res).getConfiguration();

              return local;
            })
        .when(local)
        .createConfigurationContext(Mockito.any());

    final Context remote = Mockito.spy(getApplicationContext());
    Mockito.doReturn("com.example.else").when(remote).getPackageName();

    var addOnRemote = new TestableAddOn(local, remote, "id1", "name111", 8);
    Assert.assertNotSame(getApplicationContext(), addOnRemote.getPackageContext());
    Assert.assertSame(remote, addOnRemote.getPackageContext());

    Assert.assertEquals(
        1, addOnRemote.getPackageContext().getResources().getConfiguration().orientation);

    var newConfig = getApplicationContext().getResources().getConfiguration();
    newConfig.orientation = 2;
    addOnRemote.setNewConfiguration(newConfig);
    Assert.assertNotSame(remote, addOnRemote.getPackageContext());
    Assert.assertEquals(remote.getPackageName(), addOnRemote.getPackageContext().getPackageName());
    Assert.assertEquals(
        2, addOnRemote.getPackageContext().getResources().getConfiguration().orientation);
  }

  @Test
  public void testReturnsNullWhenNoSuchPackageAndDoesNotCrash() {
    final Context remote = Mockito.spy(getApplicationContext());
    Mockito.doReturn("com.example.else").when(remote).getPackageName();

    var addOnRemote = new TestableAddOn(remote, "id1", "name111", 8);
    Assert.assertSame(remote, addOnRemote.getPackageContext());

    addOnRemote.setNewConfiguration(
        new Configuration(getApplicationContext().getResources().getConfiguration()));
    Assert.assertNull(addOnRemote.getPackageContext());
  }

  @Test
  public void testSetNewConfigurationRejectsDegenerateConfigurationsAndAllowsPartialUndefined() {
    var addOn = new TestableAddOn("id1", "name111", 8);

    final Configuration validConfig =
        new Configuration(getApplicationContext().getResources().getConfiguration());
    validConfig.orientation = Configuration.ORIENTATION_LANDSCAPE;
    validConfig.densityDpi = 480;
    validConfig.screenWidthDp = 411;
    validConfig.screenHeightDp = 914;
    validConfig.smallestScreenWidthDp = 411;
    addOn.setNewConfiguration(validConfig);

    Assert.assertEquals(
        480, addOn.getPackageContext().getResources().getConfiguration().densityDpi);
    Assert.assertEquals(
        411, addOn.getPackageContext().getResources().getConfiguration().screenWidthDp);

    // Exact Android 17 teardown configuration: 1x1 @ 160 dpi
    final Configuration teardownConfig = new Configuration(validConfig);
    teardownConfig.orientation = Configuration.ORIENTATION_PORTRAIT;
    teardownConfig.densityDpi = 160;
    teardownConfig.screenWidthDp = 1;
    teardownConfig.screenHeightDp = 1;
    teardownConfig.smallestScreenWidthDp = 1;
    addOn.setNewConfiguration(teardownConfig);

    // Must remain on validConfig
    Assert.assertEquals(
        480, addOn.getPackageContext().getResources().getConfiguration().densityDpi);
    Assert.assertEquals(
        411, addOn.getPackageContext().getResources().getConfiguration().screenWidthDp);
    Assert.assertEquals(
        914, addOn.getPackageContext().getResources().getConfiguration().screenHeightDp);

    // Single degenerate bound must also be rejected
    final Configuration badHeight = new Configuration(validConfig);
    badHeight.screenHeightDp = 1;
    badHeight.densityDpi = 160;
    addOn.setNewConfiguration(badHeight);
    Assert.assertEquals(
        480, addOn.getPackageContext().getResources().getConfiguration().densityDpi);

    // Legitimate partial configuration with UNDEFINED (0) bounds must still be accepted
    final Configuration partialNightModeConfig = new Configuration();
    partialNightModeConfig.orientation = Configuration.ORIENTATION_PORTRAIT;
    partialNightModeConfig.uiMode = Configuration.UI_MODE_NIGHT_YES;
    addOn.setNewConfiguration(partialNightModeConfig);
    Assert.assertEquals(
        Configuration.ORIENTATION_PORTRAIT,
        addOn.getPackageContext().getResources().getConfiguration().orientation);
  }

  @Test
  public void testSetNewConfigurationDerivesFromImmutableBaseContext() {
    final Context baseContext = Mockito.spy(getApplicationContext());
    final Configuration baseConfig =
        new Configuration(baseContext.getResources().getConfiguration());
    baseConfig.densityDpi = 480;
    baseConfig.screenWidthDp = 411;
    baseConfig.screenHeightDp = 914;
    baseConfig.smallestScreenWidthDp = 411;

    final Context firstChild =
        Mockito.spy(getApplicationContext().createConfigurationContext(baseConfig));
    final Context secondChild =
        Mockito.spy(getApplicationContext().createConfigurationContext(baseConfig));
    Mockito.doReturn(firstChild, secondChild)
        .when(baseContext)
        .createConfigurationContext(Mockito.any());

    var addOn = new TestableAddOn(baseContext, baseContext, "id1", "name111", 8);

    final Configuration secondaryDisplayConfig = new Configuration(baseConfig);
    secondaryDisplayConfig.densityDpi = 160;
    secondaryDisplayConfig.screenWidthDp = 800;
    secondaryDisplayConfig.screenHeightDp = 480;
    secondaryDisplayConfig.smallestScreenWidthDp = 480;
    addOn.setNewConfiguration(secondaryDisplayConfig);
    Assert.assertSame(firstChild, addOn.getPackageContext());

    // Second call must derive from baseContext again rather than chaining on firstChild
    final Configuration restoredConfig = new Configuration(baseConfig);
    restoredConfig.orientation = Configuration.ORIENTATION_LANDSCAPE;
    addOn.setNewConfiguration(restoredConfig);

    Mockito.verify(baseContext, Mockito.times(2)).createConfigurationContext(Mockito.any());
    Mockito.verify(firstChild, Mockito.never()).createConfigurationContext(Mockito.any());
    Assert.assertSame(secondChild, addOn.getPackageContext());
  }

  @Test
  public void testSetNewConfigurationSkipsRedundantContextCreationAndResetRestoresBase() {
    final Context baseContext = Mockito.spy(getApplicationContext());
    final Configuration baseConfig = baseContext.getResources().getConfiguration();

    final Configuration overrideConfig = new Configuration(baseConfig);
    overrideConfig.densityDpi = 480;
    overrideConfig.screenWidthDp = 411;
    overrideConfig.screenHeightDp = 914;
    overrideConfig.smallestScreenWidthDp = 411;

    final Context childContext =
        Mockito.spy(getApplicationContext().createConfigurationContext(overrideConfig));
    Mockito.doReturn(childContext).when(baseContext).createConfigurationContext(Mockito.any());

    var addOn = new TestableAddOn(baseContext, baseContext, "id1", "name111", 8);

    // Distinct Configuration equal to baseConfig must reuse baseContext without wrapping
    addOn.setNewConfiguration(new Configuration(baseConfig));
    Mockito.verify(baseContext, Mockito.never()).createConfigurationContext(Mockito.any());
    Assert.assertSame(baseContext, addOn.getPackageContext());

    // Override config creates child context once, repeating same override reuses it
    addOn.setNewConfiguration(overrideConfig);
    addOn.setNewConfiguration(new Configuration(overrideConfig));
    Mockito.verify(baseContext, Mockito.times(1)).createConfigurationContext(Mockito.any());
    Assert.assertSame(childContext, addOn.getPackageContext());

    // Returning to a distinct Configuration equal to baseConfig restores baseContext
    addOn.setNewConfiguration(new Configuration(baseConfig));
    Mockito.verify(baseContext, Mockito.times(1)).createConfigurationContext(Mockito.any());
    Assert.assertSame(baseContext, addOn.getPackageContext());

    // resetConfiguration restores baseContext as well
    addOn.setNewConfiguration(overrideConfig);
    Assert.assertSame(childContext, addOn.getPackageContext());
    addOn.resetConfiguration();
    Assert.assertSame(baseContext, addOn.getPackageContext());
  }

  private static class TestableAddOn extends AddOnImpl {

    TestableAddOn(
        Context localContext,
        Context remoteContext,
        CharSequence id,
        CharSequence name,
        int apiVersion) {
      super(
          localContext,
          remoteContext,
          apiVersion,
          id,
          name,
          name.toString() + id.toString(),
          false,
          1);
    }

    TestableAddOn(Context remoteContext, CharSequence id, CharSequence name, int apiVersion) {
      this(getApplicationContext(), remoteContext, id, name, apiVersion);
    }

    TestableAddOn(CharSequence id, CharSequence name, int apiVersion) {
      this(getApplicationContext(), id, name, apiVersion);
    }
  }
}
