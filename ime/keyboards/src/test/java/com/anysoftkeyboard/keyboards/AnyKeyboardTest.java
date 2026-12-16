package com.anysoftkeyboard.keyboards;

import android.content.Context;
import android.content.res.XmlResourceParser;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.anysoftkeyboard.AnySoftKeyboardPlainTestRunner;
import com.anysoftkeyboard.addons.AddOn;
import com.anysoftkeyboard.api.KeyCodes;
import com.anysoftkeyboard.keyboards.views.KeyDrawableStateProvider;
import java.util.Locale;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;

@RunWith(AnySoftKeyboardPlainTestRunner.class)
public class AnyKeyboardTest {

  private static final KeyboardDimens TEST_DIMENS =
      new KeyboardDimens() {
        @Override
        public int getKeyboardMaxWidth() {
          return 200;
        }

        @Override
        public float getKeyHorizontalGap() {
          return 4;
        }

        @Override
        public float getRowVerticalGap() {
          return 6;
        }

        @Override
        public int getNormalKeyHeight() {
          return 40;
        }

        @Override
        public int getSmallKeyHeight() {
          return 30;
        }

        @Override
        public int getLargeKeyHeight() {
          return 50;
        }

        @Override
        public float getPaddingBottom() {
          return 0;
        }
      };

  private AddOn mMockAddOn;
  private Context mMockContext;

  @Before
  public void setUp() {
    mMockAddOn = Mockito.mock(AddOn.class);
    Mockito.doReturn(Mockito.mock(AddOn.AddOnResourceMapping.class))
        .when(mMockAddOn)
        .getResourceMapping();
    mMockContext = Mockito.mock(Context.class);
  }

  @Test
  public void testNoOpProviderDefaults() {
    AnyKeyboard.KeyboardAddOnProvider noOp = AnyKeyboard.KeyboardAddOnProvider.NO_OP;
    Assert.assertNull(noOp.getTopRowPlugin());
    Assert.assertNull(noOp.getBottomRowPlugin());
    Assert.assertFalse(noOp.hasMultipleAlphabets());
    Assert.assertEquals(1.0f, noOp.getKeyboardHeightFactor(), 0.001f);
    Assert.assertEquals(".com", noOp.getDefaultDomain());
    Assert.assertFalse(noOp.alwaysHideLanguageKey());
    Assert.assertFalse(noOp.disallowGenericRowOverride());
  }

  @Test
  public void testShiftAndControlStateTransitions() {
    TestAnyKeyboard keyboard = new TestAnyKeyboard(mMockAddOn, mMockContext);
    Keyboard.Row row = new Keyboard.Row(keyboard);
    AnyKeyboard.AnyKey shiftKey = new AnyKeyboard.AnyKey(row, TEST_DIMENS);
    shiftKey.mCodes = new int[] {KeyCodes.SHIFT};
    AnyKeyboard.AnyKey ctrlKey = new AnyKeyboard.AnyKey(row, TEST_DIMENS);
    ctrlKey.mCodes = new int[] {KeyCodes.CTRL};

    // Without shift or control keys present, shift/control remain false.
    Assert.assertFalse(keyboard.keyboardSupportShift());
    Assert.assertFalse(keyboard.setShifted(true));
    Assert.assertFalse(keyboard.isShifted());
    Assert.assertFalse(keyboard.setShiftLocked(true));
    Assert.assertFalse(keyboard.isShiftLocked());
    Assert.assertFalse(keyboard.setControl(true));
    Assert.assertFalse(keyboard.isControl());
    Assert.assertEquals(CondenseType.None, keyboard.getCondenseType());

    keyboard.setModifierKeys(shiftKey, ctrlKey);
    Assert.assertTrue(keyboard.keyboardSupportShift());

    Assert.assertTrue(keyboard.setShifted(true));
    Assert.assertTrue(keyboard.isShifted());
    Assert.assertFalse(keyboard.isShiftLocked());
    Assert.assertFalse(keyboard.setShifted(true));

    Assert.assertTrue(keyboard.setShiftLocked(true));
    Assert.assertTrue(keyboard.isShiftLocked());
    Assert.assertTrue(keyboard.isShifted());
    Assert.assertTrue(keyboard.setShiftLocked(false));
    Assert.assertFalse(keyboard.isShiftLocked());
    Assert.assertTrue(keyboard.isShifted());

    Assert.assertTrue(keyboard.setShifted(false));
    Assert.assertFalse(keyboard.isShifted());

    Assert.assertTrue(keyboard.setControl(true));
    Assert.assertTrue(keyboard.isControl());
    Assert.assertFalse(keyboard.setControl(true));
    Assert.assertTrue(keyboard.setControl(false));
    Assert.assertFalse(keyboard.isControl());
  }

  @Test
  public void testWordLettersAndKeyDisableEnable() {
    TestAnyKeyboard keyboard = new TestAnyKeyboard(mMockAddOn, mMockContext);
    Assert.assertTrue(keyboard.isStartOfWordLetter('a'));
    Assert.assertFalse(keyboard.isStartOfWordLetter('\''));
    Assert.assertTrue(keyboard.isInnerWordLetter('a'));
    Assert.assertTrue(keyboard.isInnerWordLetter(AnyKeyboard.QUOTE));
    Assert.assertTrue(keyboard.isInnerWordLetter(AnyKeyboard.CURLY_QUOTE));
    Assert.assertFalse(keyboard.isInnerWordLetter(' '));
    Assert.assertEquals(Locale.ROOT, keyboard.getLocale());

    Keyboard.Row row = new Keyboard.Row(keyboard);
    AnyKeyboard.AnyKey key = new AnyKeyboard.AnyKey(row, TEST_DIMENS);
    key.x = 0;
    key.y = 0;
    key.width = 50;
    key.height = 40;
    key.mCodes = new int[] {'a'};
    key.mShiftedCodes = new int[] {'A'};

    Assert.assertEquals('a', key.getCodeAtIndex(0, false));
    Assert.assertEquals('A', key.getCodeAtIndex(0, true));
    key.enable();
    Assert.assertTrue(key.isInside(25, 20));
    key.disable();
    Assert.assertFalse(key.isInside(25, 20));
    key.enable();
    Assert.assertTrue(key.isInside(25, 20));

    KeyDrawableStateProvider provider = new KeyDrawableStateProvider(1, 2, 3, 4, 5);
    Assert.assertArrayEquals(provider.KEY_STATE_NORMAL, key.getCurrentDrawableState(provider));
  }

  @Test
  public void testKeyboardAddOnPropertiesIntegration() {
    FakeCapabilityAddOn addOn = new FakeCapabilityAddOn(false, true, true, "vrs");
    TestAnyKeyboard keyboard = new TestAnyKeyboard(addOn, mMockContext);

    Assert.assertFalse(keyboard.supportsGestureTyping());
    Assert.assertTrue(keyboard.isRadicalKeyboard());
    Assert.assertTrue(keyboard.isRadicalKeyCode('a'));
    Assert.assertFalse(keyboard.isRadicalKeyCode('*'));
    Assert.assertTrue(keyboard.isAsciiOnlyPopups());
    Assert.assertEquals("vrs", keyboard.getRadicalCandidateSelectorKeys());

    TestAnyKeyboard defaultKeyboard = new TestAnyKeyboard(mMockAddOn, mMockContext);
    Assert.assertTrue(defaultKeyboard.supportsGestureTyping());
    Assert.assertFalse(defaultKeyboard.isRadicalKeyboard());
    Assert.assertFalse(defaultKeyboard.isRadicalKeyCode('a'));
    Assert.assertFalse(defaultKeyboard.isAsciiOnlyPopups());
    Assert.assertNull(defaultKeyboard.getRadicalCandidateSelectorKeys());
  }

  private static class TestAnyKeyboard extends AnyKeyboard {
    private Key mTestShiftKey;
    private Key mTestControlKey;

    TestAnyKeyboard(@NonNull AddOn addOn, @NonNull Context context) {
      super(addOn, context, 0, KEYBOARD_ROW_MODE_NORMAL);
    }

    void setModifierKeys(Key shiftKey, Key controlKey) {
      mTestShiftKey = shiftKey;
      mTestControlKey = controlKey;
    }

    @Override
    public boolean keyboardSupportShift() {
      return mTestShiftKey != null;
    }

    @Override
    public boolean setControl(boolean control) {
      if (mTestControlKey == null) return false;
      // Delegate through Key reflection-free by storing state in a simple field override
      if (control == mControlActive) return false;
      mControlActive = control;
      return true;
    }

    @Override
    public boolean isControl() {
      return mTestControlKey != null && mControlActive;
    }

    private boolean mControlActive = false;

    @Override
    public boolean isAlphabetKeyboard() {
      return true;
    }

    @Override
    public String getDefaultDictionaryLocale() {
      return "en";
    }

    @Override
    public char[] getSentenceSeparators() {
      return new char[0];
    }

    @NonNull
    @Override
    public CharSequence getKeyboardName() {
      return "test";
    }

    @Override
    public int getKeyboardIconResId() {
      return 0;
    }

    @NonNull
    @Override
    public String getKeyboardId() {
      return "test";
    }

    @Override
    protected Key createKeyFromXml(
        @NonNull AddOn.AddOnResourceMapping resourceMapping,
        Context askContext,
        Context keyboardContext,
        Row parent,
        KeyboardDimens keyboardDimens,
        int x,
        int y,
        XmlResourceParser parser) {
      return new AnyKey(parent, keyboardDimens);
    }
  }

  private static class FakeCapabilityAddOn implements AddOn, AnyKeyboard.KeyboardAddOnProperties {
    private final boolean mSupportsGesture;
    private final boolean mHasRadical;
    private final boolean mAsciiOnly;
    private final String mSelectorKeys;
    private final AddOnResourceMapping mMapping = Mockito.mock(AddOnResourceMapping.class);

    FakeCapabilityAddOn(
        boolean supportsGesture, boolean hasRadical, boolean asciiOnly, String selectorKeys) {
      mSupportsGesture = supportsGesture;
      mHasRadical = hasRadical;
      mAsciiOnly = asciiOnly;
      mSelectorKeys = selectorKeys;
    }

    @Override
    public boolean supportsGestureTyping() {
      return mSupportsGesture;
    }

    @Override
    public boolean getHasRadicalInput() {
      return mHasRadical;
    }

    @Override
    public boolean isRadicalKeyCode(int keyCode) {
      return keyCode >= 'a' && keyCode <= 'z';
    }

    @Override
    public boolean getAsciiOnlyPopups() {
      return mAsciiOnly;
    }

    @Nullable
    @Override
    public String getRadicalCandidateSelectorKeys() {
      return mSelectorKeys;
    }

    @Override
    public Context getPackageContext() {
      return null;
    }

    @Override
    public int getApiVersion() {
      return 1;
    }

    @Override
    public String getId() {
      return "fake";
    }

    @Override
    public String getName() {
      return "fake";
    }

    @Override
    public CharSequence getDescription() {
      return "fake";
    }

    @Override
    public String getPackageName() {
      return "com.anysoftkeyboard.keyboards";
    }

    @Override
    public int getSortIndex() {
      return 0;
    }

    @NonNull
    @Override
    public AddOnResourceMapping getResourceMapping() {
      return mMapping;
    }
  }
}
