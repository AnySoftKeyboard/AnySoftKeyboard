package com.anysoftkeyboard.ime;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;

import android.annotation.TargetApi;
import android.content.ComponentName;
import android.os.Build;
import android.os.IBinder;
import android.text.TextUtils;
import android.view.inputmethod.InputMethodSubtype;
import com.anysoftkeyboard.AddOnTestUtils;
import com.anysoftkeyboard.AnySoftKeyboardBaseTest;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.addons.AddOn;
import com.anysoftkeyboard.api.KeyCodes;
import com.anysoftkeyboard.keyboards.KeyboardAddOnAndBuilder;
import com.menny.android.anysoftkeyboard.AnyApplication;
import com.menny.android.anysoftkeyboard.InputMethodServiceShadow;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.util.ReflectionHelpers;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class AnySoftKeyboardKeyboardSubtypeTest extends AnySoftKeyboardBaseTest {

  @Test
  public void testSubtypeReported() {
    ArgumentCaptor<InputMethodSubtype> subtypeArgumentCaptor =
        ArgumentCaptor.forClass(InputMethodSubtype.class);
    Mockito.verify(mAnySoftKeyboardUnderTest.getInputMethodManager())
        .setInputMethodAndSubtype(
            Mockito.notNull(),
            Mockito.eq(
                new ComponentName(
                        "com.menny.android.anysoftkeyboard",
                        "com.menny.android.anysoftkeyboard.SoftKeyboard")
                    .flattenToShortString()),
            subtypeArgumentCaptor.capture());
    final InputMethodSubtype subtypeArgumentCaptorValue = subtypeArgumentCaptor.getValue();
    Assert.assertNotNull(subtypeArgumentCaptorValue);
    Assert.assertEquals("en", subtypeArgumentCaptorValue.getLocale());
    Assert.assertEquals(
        "c7535083-4fe6-49dc-81aa-c5438a1a343a", subtypeArgumentCaptorValue.getExtraValue());
  }

  @TargetApi(Build.VERSION_CODES.ICE_CREAM_SANDWICH)
  @Test
  public void testAvailableSubtypesReported() {
    Mockito.reset(mAnySoftKeyboardUnderTest.getInputMethodManager());
    ArgumentCaptor<InputMethodSubtype[]> subtypesCaptor =
        ArgumentCaptor.forClass(InputMethodSubtype[].class);
    final List<KeyboardAddOnAndBuilder> keyboardBuilders =
        AnyApplication.getKeyboardFactory(getApplicationContext()).getAllAddOns();
    mAnySoftKeyboardUnderTest.onAvailableKeyboardsChanged(keyboardBuilders);

    Mockito.verify(mAnySoftKeyboardUnderTest.getInputMethodManager())
        .setAdditionalInputMethodSubtypes(
            Mockito.eq(
                new ComponentName(
                        "com.menny.android.anysoftkeyboard",
                        "com.menny.android.anysoftkeyboard.SoftKeyboard")
                    .flattenToShortString()),
            subtypesCaptor.capture());

    InputMethodSubtype[] reportedSubtypes = subtypesCaptor.getValue();
    Assert.assertNotNull(reportedSubtypes);
    Assert.assertEquals(13, keyboardBuilders.size());
    Assert.assertEquals(11, reportedSubtypes.length);
    final int[] expectedSubtypeId =
        new int[] {
          1912895432,
          -1829357470,
          390463609,
          1819490062,
          1618259652,
          -517805346,
          -611797928,
          -1601329810,
          -1835196376,
          -2134687081,
          244898541
        };
    Assert.assertEquals(reportedSubtypes.length, expectedSubtypeId.length);
    int reportedIndex = 0;
    for (KeyboardAddOnAndBuilder builder : keyboardBuilders) {
      if (!TextUtils.isEmpty(builder.getKeyboardLocale())) {
        InputMethodSubtype subtype = reportedSubtypes[reportedIndex];
        Assert.assertEquals(builder.getKeyboardLocale(), subtype.getLocale());
        Assert.assertEquals(builder.getId(), subtype.getExtraValue());
        Assert.assertEquals("keyboard", subtype.getMode());
        Assert.assertEquals(
            "Expected different subtypeid for " + builder.getId() + " " + reportedIndex,
            expectedSubtypeId[reportedIndex],
            ReflectionHelpers.<Integer>getField(subtype, "mSubtypeId").intValue());

        reportedIndex++;
      }
    }
    Assert.assertEquals(reportedIndex, reportedSubtypes.length);
  }

  @TargetApi(Build.VERSION_CODES.N)
  @Test
  @Config(sdk = Build.VERSION_CODES.N)
  public void testAvailableSubtypesReportedWithLanguageTag() {
    Mockito.reset(mAnySoftKeyboardUnderTest.getInputMethodManager());

    ArgumentCaptor<InputMethodSubtype[]> subtypesCaptor =
        ArgumentCaptor.forClass(InputMethodSubtype[].class);
    final List<KeyboardAddOnAndBuilder> keyboardBuilders =
        AnyApplication.getKeyboardFactory(getApplicationContext()).getAllAddOns();
    mAnySoftKeyboardUnderTest.onAvailableKeyboardsChanged(keyboardBuilders);

    Mockito.verify(mAnySoftKeyboardUnderTest.getInputMethodManager())
        .setAdditionalInputMethodSubtypes(
            Mockito.eq(
                new ComponentName(
                        "com.menny.android.anysoftkeyboard",
                        "com.menny.android.anysoftkeyboard.SoftKeyboard")
                    .flattenToShortString()),
            subtypesCaptor.capture());

    InputMethodSubtype[] reportedSubtypes = subtypesCaptor.getValue();
    Assert.assertNotNull(reportedSubtypes);

    int reportedIndex = 0;
    for (KeyboardAddOnAndBuilder builder : keyboardBuilders) {
      if (!TextUtils.isEmpty(builder.getKeyboardLocale())) {
        InputMethodSubtype subtype = reportedSubtypes[reportedIndex];
        Assert.assertEquals(builder.getKeyboardLocale(), subtype.getLocale());
        Assert.assertEquals(builder.getKeyboardLocale(), subtype.getLanguageTag());
        reportedIndex++;
      }
    }
    Assert.assertEquals(reportedIndex, reportedSubtypes.length);
  }

  @TargetApi(Build.VERSION_CODES.KITKAT)
  @Test
  public void testKeyboardSwitchedOnCurrentInputMethodSubtypeChanged() {
    // enabling ALL keyboards for this test
    for (int i = 0;
        i < AnyApplication.getKeyboardFactory(getApplicationContext()).getAllAddOns().size();
        i++) {
      AddOnTestUtils.ensureKeyboardAtIndexEnabled(i, true);
    }

    final KeyboardAddOnAndBuilder keyboardBuilder =
        AnyApplication.getKeyboardFactory(getApplicationContext()).getEnabledAddOns().get(1);

    Mockito.reset(mAnySoftKeyboardUnderTest.getInputMethodManager());
    InputMethodSubtype subtype =
        new InputMethodSubtype.InputMethodSubtypeBuilder()
            .setSubtypeExtraValue(keyboardBuilder.getId().toString())
            .setSubtypeLocale(keyboardBuilder.getKeyboardLocale())
            .build();
    mAnySoftKeyboardUnderTest.simulateCurrentSubtypeChanged(subtype);
    ArgumentCaptor<InputMethodSubtype> subtypeArgumentCaptor =
        ArgumentCaptor.forClass(InputMethodSubtype.class);
    Mockito.verify(mAnySoftKeyboardUnderTest.getInputMethodManager())
        .setInputMethodAndSubtype(
            Mockito.notNull(),
            Mockito.eq(
                new ComponentName(
                        "com.menny.android.anysoftkeyboard",
                        "com.menny.android.anysoftkeyboard.SoftKeyboard")
                    .flattenToShortString()),
            subtypeArgumentCaptor.capture());
    final InputMethodSubtype subtypeArgumentCaptorValue = subtypeArgumentCaptor.getValue();
    Assert.assertNotNull(subtypeArgumentCaptorValue);
    Assert.assertEquals(
        keyboardBuilder.getKeyboardLocale(), subtypeArgumentCaptorValue.getLocale());
    Assert.assertEquals(keyboardBuilder.getId(), subtypeArgumentCaptorValue.getExtraValue());
  }

  @TargetApi(Build.VERSION_CODES.KITKAT)
  @Test
  public void testKeyboardDoesNotSwitchOnCurrentSubtypeReported() {
    // enabling ALL keyboards for this test
    for (int i = 0;
        i < AnyApplication.getKeyboardFactory(getApplicationContext()).getAllAddOns().size();
        i++) {
      AddOnTestUtils.ensureKeyboardAtIndexEnabled(i, true);
    }
    simulateOnStartInputFlow();

    // switching to the next keyboard
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.MODE_ALPHABET);
    final KeyboardAddOnAndBuilder keyboardBuilder =
        AnyApplication.getKeyboardFactory(getApplicationContext()).getEnabledAddOns().get(1);
    // ensuring keyboard was changed
    Assert.assertSame(
        keyboardBuilder.getId(),
        mAnySoftKeyboardUnderTest.getCurrentKeyboardForTests().getKeyboardId().toString());

    // now simulating the report from the OS
    mAnySoftKeyboardUnderTest.simulateCurrentSubtypeChanged(
        new InputMethodSubtype.InputMethodSubtypeBuilder()
            .setSubtypeExtraValue(keyboardBuilder.getId().toString())
            .setSubtypeLocale(keyboardBuilder.getKeyboardLocale())
            .build());

    // ensuring the keyboard WAS NOT changed
    Assert.assertSame(
        keyboardBuilder.getId(),
        mAnySoftKeyboardUnderTest.getCurrentKeyboardForTests().getKeyboardId().toString());
  }

  @TargetApi(Build.VERSION_CODES.KITKAT)
  @Test
  public void testKeyboardDoesNotSwitchOnDelayedSubtypeReported() {
    // enabling ALL keyboards for this test
    for (int i = 0;
        i < AnyApplication.getKeyboardFactory(getApplicationContext()).getAllAddOns().size();
        i++) {
      AddOnTestUtils.ensureKeyboardAtIndexEnabled(i, true);
    }

    simulateOnStartInputFlow();
    // switching to the next keyboard
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.MODE_ALPHABET);
    final KeyboardAddOnAndBuilder keyboardBuilderOne =
        AnyApplication.getKeyboardFactory(getApplicationContext()).getEnabledAddOns().get(1);
    // ensuring keyboard was changed
    Assert.assertSame(
        keyboardBuilderOne.getId(),
        mAnySoftKeyboardUnderTest.getCurrentKeyboardForTests().getKeyboardId().toString());

    // NOT reporting, and performing another language change
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.MODE_ALPHABET);
    // ensuring keyboard was changed
    final KeyboardAddOnAndBuilder keyboardBuilderTwo =
        AnyApplication.getKeyboardFactory(getApplicationContext()).getEnabledAddOns().get(2);
    Assert.assertSame(
        keyboardBuilderTwo.getId(),
        mAnySoftKeyboardUnderTest.getCurrentKeyboardForTests().getKeyboardId().toString());

    // now simulating the report from the OS for the first change
    mAnySoftKeyboardUnderTest.simulateCurrentSubtypeChanged(
        new InputMethodSubtype.InputMethodSubtypeBuilder()
            .setSubtypeExtraValue(keyboardBuilderOne.getId().toString())
            .setSubtypeLocale(keyboardBuilderOne.getKeyboardLocale())
            .build());

    // ensuring the keyboard WAS NOT changed
    Assert.assertSame(
        keyboardBuilderTwo.getId(),
        mAnySoftKeyboardUnderTest.getCurrentKeyboardForTests().getKeyboardId().toString());
  }

  @TargetApi(Build.VERSION_CODES.KITKAT)
  @Test
  public void testKeyboardDoesSwitchIfNoDelayedSubtypeReported() {
    // enabling ALL keyboards for this test
    for (int i = 0;
        i < AnyApplication.getKeyboardFactory(getApplicationContext()).getAllAddOns().size();
        i++) {
      AddOnTestUtils.ensureKeyboardAtIndexEnabled(i, true);
    }

    simulateOnStartInputFlow();
    // switching to the next keyboard
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.MODE_ALPHABET);
    final KeyboardAddOnAndBuilder keyboardBuilderOne =
        AnyApplication.getKeyboardFactory(getApplicationContext()).getEnabledAddOns().get(1);
    mAnySoftKeyboardUnderTest.simulateCurrentSubtypeChanged(
        new InputMethodSubtype.InputMethodSubtypeBuilder()
            .setSubtypeExtraValue(keyboardBuilderOne.getId().toString())
            .setSubtypeLocale(keyboardBuilderOne.getKeyboardLocale())
            .build());
    // ensuring keyboard was changed
    Assert.assertSame(
        keyboardBuilderOne.getId(),
        mAnySoftKeyboardUnderTest.getCurrentKeyboardForTests().getKeyboardId().toString());

    // NOT reporting, and performing another language change
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.MODE_ALPHABET);
    final KeyboardAddOnAndBuilder keyboardBuilderTwo =
        AnyApplication.getKeyboardFactory(getApplicationContext()).getEnabledAddOns().get(2);
    mAnySoftKeyboardUnderTest.simulateCurrentSubtypeChanged(
        new InputMethodSubtype.InputMethodSubtypeBuilder()
            .setSubtypeExtraValue(keyboardBuilderTwo.getId().toString())
            .setSubtypeLocale(keyboardBuilderTwo.getKeyboardLocale())
            .build());
    // ensuring keyboard was changed
    Assert.assertSame(
        keyboardBuilderTwo.getId(),
        mAnySoftKeyboardUnderTest.getCurrentKeyboardForTests().getKeyboardId().toString());

    // and changing again (loop the keyboard)
    final KeyboardAddOnAndBuilder keyboardBuilderZero =
        AnyApplication.getKeyboardFactory(getApplicationContext()).getEnabledAddOn();
    mAnySoftKeyboardUnderTest.simulateCurrentSubtypeChanged(
        new InputMethodSubtype.InputMethodSubtypeBuilder()
            .setSubtypeExtraValue(keyboardBuilderZero.getId().toString())
            .setSubtypeLocale(keyboardBuilderZero.getKeyboardLocale())
            .build());
    // ensuring keyboard was changed
    Assert.assertSame(
        keyboardBuilderZero.getId(),
        mAnySoftKeyboardUnderTest.getCurrentKeyboardForTests().getKeyboardId().toString());
  }

  @TargetApi(Build.VERSION_CODES.KITKAT)
  @Test
  public void testKeyboardSwitchOnUserSubtypeChanged() {
    // enabling ALL keyboards for this test
    for (int i = 0;
        i < AnyApplication.getKeyboardFactory(getApplicationContext()).getAllAddOns().size();
        i++) {
      AddOnTestUtils.ensureKeyboardAtIndexEnabled(i, true);
    }

    simulateOnStartInputFlow();
    // switching to the next keyboard
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.MODE_ALPHABET);
    final KeyboardAddOnAndBuilder keyboardBuilderOne =
        AnyApplication.getKeyboardFactory(getApplicationContext()).getEnabledAddOns().get(1);
    // ensuring keyboard was changed
    Assert.assertSame(
        keyboardBuilderOne.getId(),
        mAnySoftKeyboardUnderTest.getCurrentKeyboardForTests().getKeyboardId().toString());
    // now simulating the report from the OS for the first change
    mAnySoftKeyboardUnderTest.simulateCurrentSubtypeChanged(
        new InputMethodSubtype.InputMethodSubtypeBuilder()
            .setSubtypeExtraValue(keyboardBuilderOne.getId().toString())
            .setSubtypeLocale(keyboardBuilderOne.getKeyboardLocale())
            .build());

    // simulating a user subtype switch
    final KeyboardAddOnAndBuilder keyboardBuilderTwo =
        AnyApplication.getKeyboardFactory(getApplicationContext()).getEnabledAddOns().get(2);
    mAnySoftKeyboardUnderTest.simulateCurrentSubtypeChanged(
        new InputMethodSubtype.InputMethodSubtypeBuilder()
            .setSubtypeExtraValue(keyboardBuilderTwo.getId().toString())
            .setSubtypeLocale(keyboardBuilderTwo.getKeyboardLocale())
            .build());

    Assert.assertSame(
        keyboardBuilderTwo.getId(),
        mAnySoftKeyboardUnderTest.getCurrentKeyboardForTests().getKeyboardId().toString());

    // and changing again (loop the keyboard)
    final KeyboardAddOnAndBuilder nextKeyboard =
        AnyApplication.getKeyboardFactory(getApplicationContext()).getEnabledAddOns().get(3);
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.MODE_ALPHABET);
    // ensuring keyboard was changed
    Assert.assertSame(
        nextKeyboard.getId(),
        mAnySoftKeyboardUnderTest.getCurrentKeyboardForTests().getKeyboardId().toString());
  }

  @TargetApi(Build.VERSION_CODES.P)
  @Test
  @Config(sdk = Build.VERSION_CODES.P)
  public void testSwitchInputMethodUsedOnApi28Plus() {
    final String expectedImeId =
        new ComponentName(
                "com.menny.android.anysoftkeyboard",
                "com.menny.android.anysoftkeyboard.SoftKeyboard")
            .flattenToShortString();
    Mockito.verify(mAnySoftKeyboardUnderTest.getInputMethodManager(), Mockito.never())
        .setInputMethodAndSubtype(Mockito.any(), Mockito.any(), Mockito.any());

    final InputMethodServiceShadow serviceShadow = Shadow.extract(mAnySoftKeyboardUnderTest);
    final InputMethodServiceShadow.SwitchCall lastCall =
        serviceShadow.getLastSwitchInputMethodCall();
    Assert.assertNotNull(lastCall);
    Assert.assertEquals(expectedImeId, lastCall.id);
    Assert.assertNotNull(lastCall.subtype);
    Assert.assertEquals("en", lastCall.subtype.getLocale());
    Assert.assertEquals("en", lastCall.subtype.getLanguageTag());
    Assert.assertEquals("c7535083-4fe6-49dc-81aa-c5438a1a343a", lastCall.subtype.getExtraValue());
    Assert.assertNotEquals(
        0, ReflectionHelpers.<Integer>getField(lastCall.subtype, "mSubtypeId").intValue());
  }

  @TargetApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
  @Test
  @Config(sdk = Build.VERSION_CODES.UPSIDE_DOWN_CAKE, shadows = ShadowWindowContextController.class)
  public void testAvailableSubtypesReportedAndExplicitlyEnabledOnApi34() {
    final String expectedImeId =
        new ComponentName(
                "com.menny.android.anysoftkeyboard",
                "com.menny.android.anysoftkeyboard.SoftKeyboard")
            .flattenToShortString();
    Mockito.reset(mAnySoftKeyboardUnderTest.getInputMethodManager());

    final List<KeyboardAddOnAndBuilder> keyboardBuilders =
        AnyApplication.getKeyboardFactory(getApplicationContext()).getAllAddOns();
    mAnySoftKeyboardUnderTest.onAvailableKeyboardsChanged(keyboardBuilders);

    ArgumentCaptor<InputMethodSubtype[]> subtypesCaptor =
        ArgumentCaptor.forClass(InputMethodSubtype[].class);
    Mockito.verify(mAnySoftKeyboardUnderTest.getInputMethodManager())
        .setAdditionalInputMethodSubtypes(Mockito.eq(expectedImeId), subtypesCaptor.capture());

    ArgumentCaptor<int[]> enabledIdsCaptor = ArgumentCaptor.forClass(int[].class);
    Mockito.verify(mAnySoftKeyboardUnderTest.getInputMethodManager())
        .setExplicitlyEnabledInputMethodSubtypes(
            Mockito.eq(expectedImeId), enabledIdsCaptor.capture());

    final InputMethodSubtype[] reportedSubtypes = subtypesCaptor.getValue();
    final int[] explicitlyEnabledIds = enabledIdsCaptor.getValue();
    Assert.assertNotNull(reportedSubtypes);
    Assert.assertNotNull(explicitlyEnabledIds);
    Assert.assertEquals(11, reportedSubtypes.length);
    Assert.assertEquals(reportedSubtypes.length, explicitlyEnabledIds.length);

    final Set<Integer> uniqueHashes = new HashSet<>();
    final Set<String> uniqueNames = new HashSet<>();
    int reportedIndex = 0;
    for (KeyboardAddOnAndBuilder builder : keyboardBuilders) {
      if (!TextUtils.isEmpty(builder.getKeyboardLocale())) {
        final InputMethodSubtype subtype = reportedSubtypes[reportedIndex];
        Assert.assertEquals(builder.getKeyboardLocale(), subtype.getLocale());
        Assert.assertEquals(builder.getKeyboardLocale(), subtype.getLanguageTag());
        Assert.assertEquals(builder.getId(), subtype.getExtraValue());
        Assert.assertEquals("keyboard", subtype.getMode());
        Assert.assertEquals(builder.getName(), subtype.getNameOverride().toString());
        Assert.assertNotEquals(
            0, ReflectionHelpers.<Integer>getField(subtype, "mSubtypeId").intValue());
        Assert.assertEquals(subtype.hashCode(), explicitlyEnabledIds[reportedIndex]);
        uniqueHashes.add(subtype.hashCode());
        uniqueNames.add(subtype.getNameOverride().toString());
        reportedIndex++;
      }
    }
    Assert.assertEquals(reportedIndex, reportedSubtypes.length);
    Assert.assertEquals(reportedSubtypes.length, uniqueHashes.size());
    Assert.assertTrue(uniqueNames.size() > 1);
  }

  @TargetApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
  @Test
  @Config(sdk = Build.VERSION_CODES.UPSIDE_DOWN_CAKE, shadows = ShadowWindowContextController.class)
  public void testActiveSubtypeMatchesRegisteredSubtypeOnApi34() {
    final String expectedImeId =
        new ComponentName(
                "com.menny.android.anysoftkeyboard",
                "com.menny.android.anysoftkeyboard.SoftKeyboard")
            .flattenToShortString();
    AddOnTestUtils.ensureKeyboardAtIndexEnabled(1, true);
    Mockito.reset(mAnySoftKeyboardUnderTest.getInputMethodManager());

    final List<KeyboardAddOnAndBuilder> enabledBuilders =
        AnyApplication.getKeyboardFactory(getApplicationContext()).getEnabledAddOns();
    Assert.assertTrue(enabledBuilders.size() >= 2);
    mAnySoftKeyboardUnderTest.onAvailableKeyboardsChanged(enabledBuilders);

    ArgumentCaptor<InputMethodSubtype[]> subtypesCaptor =
        ArgumentCaptor.forClass(InputMethodSubtype[].class);
    Mockito.verify(mAnySoftKeyboardUnderTest.getInputMethodManager())
        .setAdditionalInputMethodSubtypes(Mockito.eq(expectedImeId), subtypesCaptor.capture());
    final InputMethodSubtype[] registered = subtypesCaptor.getValue();

    final InputMethodServiceShadow serviceShadow = Shadow.extract(mAnySoftKeyboardUnderTest);
    serviceShadow.clearSwitchInputMethodCalls();

    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.MODE_ALPHABET);
    final KeyboardAddOnAndBuilder secondBuilder = enabledBuilders.get(1);
    Assert.assertEquals(
        secondBuilder.getId(),
        mAnySoftKeyboardUnderTest.getCurrentKeyboardForTests().getKeyboardId());

    Mockito.verify(mAnySoftKeyboardUnderTest.getInputMethodManager(), Mockito.never())
        .setInputMethodAndSubtype(Mockito.any(), Mockito.any(), Mockito.any());
    final InputMethodServiceShadow.SwitchCall switchCall =
        serviceShadow.getLastSwitchInputMethodCall();
    Assert.assertNotNull(switchCall);
    Assert.assertEquals(expectedImeId, switchCall.id);
    Assert.assertEquals(registered[1], switchCall.subtype);
    Assert.assertEquals(registered[1].hashCode(), switchCall.subtype.hashCode());
    Assert.assertEquals(secondBuilder.getName(), switchCall.subtype.getNameOverride().toString());
  }

  @TargetApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
  @Test
  @Config(sdk = Build.VERSION_CODES.UPSIDE_DOWN_CAKE, shadows = ShadowWindowContextController.class)
  public void testConsecutiveOsSubtypeSwitchesOnApi34() {
    for (int i = 0;
        i < AnyApplication.getKeyboardFactory(getApplicationContext()).getAllAddOns().size();
        i++) {
      AddOnTestUtils.ensureKeyboardAtIndexEnabled(i, true);
    }
    simulateOnStartInputFlow();

    final List<KeyboardAddOnAndBuilder> enabled =
        AnyApplication.getKeyboardFactory(getApplicationContext()).getEnabledAddOns();
    final KeyboardAddOnAndBuilder first = enabled.get(1);
    final KeyboardAddOnAndBuilder second = enabled.get(2);

    final InputMethodServiceShadow serviceShadow = Shadow.extract(mAnySoftKeyboardUnderTest);
    serviceShadow.clearSwitchInputMethodCalls();

    mAnySoftKeyboardUnderTest.simulateCurrentSubtypeChanged(
        new InputMethodSubtype.InputMethodSubtypeBuilder()
            .setSubtypeExtraValue(first.getId())
            .setSubtypeLocale(first.getKeyboardLocale())
            .build());
    Assert.assertEquals(
        first.getId(), mAnySoftKeyboardUnderTest.getCurrentKeyboardForTests().getKeyboardId());
    Assert.assertEquals(
        first.getName(),
        serviceShadow.getLastSwitchInputMethodCall().subtype.getNameOverride().toString());

    // Immediately switch again via OS switcher without an intermediate OS echo callback
    mAnySoftKeyboardUnderTest.simulateCurrentSubtypeChanged(
        new InputMethodSubtype.InputMethodSubtypeBuilder()
            .setSubtypeExtraValue(second.getId())
            .setSubtypeLocale(second.getKeyboardLocale())
            .build());
    Assert.assertEquals(
        second.getId(), mAnySoftKeyboardUnderTest.getCurrentKeyboardForTests().getKeyboardId());
    Assert.assertEquals(
        second.getName(),
        serviceShadow.getLastSwitchInputMethodCall().subtype.getNameOverride().toString());
  }

  @TargetApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
  @Test
  @Config(sdk = Build.VERSION_CODES.UPSIDE_DOWN_CAKE, shadows = ShadowWindowContextController.class)
  public void testEnablingAndDisablingKeyboardUpdatesReportedSubtypesOnApi34() {
    final String expectedImeId =
        new ComponentName(
                "com.menny.android.anysoftkeyboard",
                "com.menny.android.anysoftkeyboard.SoftKeyboard")
            .flattenToShortString();
    Mockito.reset(mAnySoftKeyboardUnderTest.getInputMethodManager());

    AddOnTestUtils.ensureKeyboardAtIndexEnabled(1, true);
    ArgumentCaptor<int[]> enabledCaptor = ArgumentCaptor.forClass(int[].class);
    Mockito.verify(mAnySoftKeyboardUnderTest.getInputMethodManager())
        .setAdditionalInputMethodSubtypes(Mockito.eq(expectedImeId), Mockito.any());
    Mockito.verify(mAnySoftKeyboardUnderTest.getInputMethodManager())
        .setExplicitlyEnabledInputMethodSubtypes(
            Mockito.eq(expectedImeId), enabledCaptor.capture());
    Assert.assertEquals(2, enabledCaptor.getValue().length);

    Mockito.reset(mAnySoftKeyboardUnderTest.getInputMethodManager());
    AddOnTestUtils.ensureKeyboardAtIndexEnabled(1, false);
    ArgumentCaptor<int[]> reducedCaptor = ArgumentCaptor.forClass(int[].class);
    Mockito.verify(mAnySoftKeyboardUnderTest.getInputMethodManager())
        .setAdditionalInputMethodSubtypes(Mockito.eq(expectedImeId), Mockito.any());
    Mockito.verify(mAnySoftKeyboardUnderTest.getInputMethodManager())
        .setExplicitlyEnabledInputMethodSubtypes(
            Mockito.eq(expectedImeId), reducedCaptor.capture());
    Assert.assertEquals(1, reducedCaptor.getValue().length);
  }

  @TargetApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
  @Test
  @Config(sdk = Build.VERSION_CODES.UPSIDE_DOWN_CAKE, shadows = ShadowWindowContextController.class)
  public void testZeroHashKeyboardIdDoesNotProduceZeroSubtypeId() {
    final KeyboardAddOnAndBuilder zeroHashBuilder =
        new KeyboardAddOnAndBuilder(
            getApplicationContext(),
            getApplicationContext(),
            1,
            "",
            "Zero Hash Layout",
            com.anysoftkeyboard.language.english.pack.R.xml.qwerty,
            com.anysoftkeyboard.language.english.pack.R.xml.qwerty,
            "en",
            com.anysoftkeyboard.language.english.pack.R.drawable.ic_status_english,
            AddOn.INVALID_RES_ID,
            null,
            ".",
            "",
            false,
            1,
            false,
            null,
            null,
            false,
            false,
            false);

    Mockito.reset(mAnySoftKeyboardUnderTest.getInputMethodManager());
    mAnySoftKeyboardUnderTest.onAvailableKeyboardsChanged(List.of(zeroHashBuilder));

    ArgumentCaptor<InputMethodSubtype[]> subtypesCaptor =
        ArgumentCaptor.forClass(InputMethodSubtype[].class);
    Mockito.verify(mAnySoftKeyboardUnderTest.getInputMethodManager())
        .setAdditionalInputMethodSubtypes(Mockito.anyString(), subtypesCaptor.capture());
    final InputMethodSubtype[] subtypes = subtypesCaptor.getValue();
    Assert.assertEquals(1, subtypes.length);
    Assert.assertEquals(
        1, ReflectionHelpers.<Integer>getField(subtypes[0], "mSubtypeId").intValue());
    Assert.assertEquals(1, subtypes[0].hashCode());
    Assert.assertEquals("Zero Hash Layout", subtypes[0].getNameOverride().toString());
  }

  @Test
  public void testNullTokenRollsBackExpectedSubtypeStateOnApi24() {
    for (int i = 0;
        i < AnyApplication.getKeyboardFactory(getApplicationContext()).getAllAddOns().size();
        i++) {
      AddOnTestUtils.ensureKeyboardAtIndexEnabled(i, true);
    }
    simulateOnStartInputFlow();

    final List<KeyboardAddOnAndBuilder> enabled =
        AnyApplication.getKeyboardFactory(getApplicationContext()).getEnabledAddOns();
    final KeyboardAddOnAndBuilder second = enabled.get(1);
    final KeyboardAddOnAndBuilder third = enabled.get(2);

    final IBinder originalToken =
        mAnySoftKeyboardUnderTest.getWindow().getWindow().getAttributes().token;
    mAnySoftKeyboardUnderTest.getWindow().getWindow().getAttributes().token = null;
    Mockito.reset(mAnySoftKeyboardUnderTest.getInputMethodManager());

    // Switching while token == null skips setInputMethodAndSubtype and must not leave
    // mExpectedSubtypeChangeKeyboardId stuck waiting for an OS callback.
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.MODE_ALPHABET);
    Assert.assertEquals(
        second.getId(), mAnySoftKeyboardUnderTest.getCurrentKeyboardForTests().getKeyboardId());
    Mockito.verify(mAnySoftKeyboardUnderTest.getInputMethodManager(), Mockito.never())
        .setInputMethodAndSubtype(Mockito.any(), Mockito.any(), Mockito.any());

    // Restore token and verify a subsequent OS subtype change is still consumed.
    mAnySoftKeyboardUnderTest.getWindow().getWindow().getAttributes().token = originalToken;
    mAnySoftKeyboardUnderTest.simulateCurrentSubtypeChanged(
        new InputMethodSubtype.InputMethodSubtypeBuilder()
            .setSubtypeExtraValue(third.getId())
            .setSubtypeLocale(third.getKeyboardLocale())
            .build());
    Assert.assertEquals(
        third.getId(), mAnySoftKeyboardUnderTest.getCurrentKeyboardForTests().getKeyboardId());
    Mockito.verify(mAnySoftKeyboardUnderTest.getInputMethodManager())
        .setInputMethodAndSubtype(Mockito.eq(originalToken), Mockito.anyString(), Mockito.any());
  }

  @Implements(className = "android.window.WindowContextController")
  public static class ShadowWindowContextController {
    @Implementation
    protected void attachToWindowToken(IBinder token) {}
  }
}
