package com.anysoftkeyboard.keyboards;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;

import android.content.Context;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.addons.AddOn;
import com.anysoftkeyboard.addons.DefaultAddOn;
import com.anysoftkeyboard.api.KeyCodes;
import com.anysoftkeyboard.keyboardextensions.KeyboardExtension;
import com.anysoftkeyboard.keyboards.physical.HardKeyboardActionImpl;
import com.anysoftkeyboard.keyboards.views.KeyDrawableStateProvider;
import com.menny.android.anysoftkeyboard.AnyApplication;
import com.menny.android.anysoftkeyboard.R;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class ExternalAnyKeyboardAppTest {
  public static final KeyboardDimens SIMPLE_KeyboardDimens =
      new KeyboardDimens() {
        @Override
        public int getKeyboardMaxWidth() {
          return 480;
        }

        @Override
        public float getKeyHorizontalGap() {
          return 10;
        }

        @Override
        public float getRowVerticalGap() {
          return 10;
        }

        @Override
        public int getNormalKeyHeight() {
          return 5;
        }

        @Override
        public int getSmallKeyHeight() {
          return 4;
        }

        @Override
        public int getLargeKeyHeight() {
          return 6;
        }

        @Override
        public float getPaddingBottom() {
          return 0;
        }
      };

  private AddOn mDefaultAddOn;
  private Context mContext;

  @Before
  public void setup() {
    mContext = getApplicationContext();
    mDefaultAddOn = new DefaultAddOn(mContext, mContext);
  }

  @Test
  public void testGeneralProperties() throws Exception {
    AnyKeyboard keyboard =
        AnyApplication.getKeyboardFactory(getApplicationContext())
            .getEnabledAddOn()
            .createKeyboard(Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    Assert.assertNotNull(keyboard);
    Assert.assertTrue(keyboard instanceof ExternalAnyKeyboard);
    Assert.assertEquals("en", keyboard.getDefaultDictionaryLocale());
    Assert.assertEquals("English", keyboard.getKeyboardName());
    Assert.assertEquals("c7535083-4fe6-49dc-81aa-c5438a1a343a", keyboard.getKeyboardId());
    Assert.assertEquals(
        com.anysoftkeyboard.language.english.pack.R.drawable.ic_status_english,
        keyboard.getKeyboardIconResId());
    Assert.assertEquals(1, keyboard.getKeyboardMode());
  }

  @Test
  public void testLoadedKeyboard() throws Exception {
    AnyKeyboard keyboard =
        AnyApplication.getKeyboardFactory(getApplicationContext())
            .getEnabledAddOn()
            .createKeyboard(Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    Assert.assertNotNull(keyboard);
    keyboard.loadKeyboard(SIMPLE_KeyboardDimens);

    Assert.assertEquals(SIMPLE_KeyboardDimens.getKeyboardMaxWidth(), keyboard.getMinWidth());
    Assert.assertEquals(
        ExternalAnyKeyboardRowsTest.calculateKeyboardHeight(1, 4, 0, SIMPLE_KeyboardDimens),
        keyboard.getHeight());
    Assert.assertEquals(40, keyboard.getKeys().size());
    Assert.assertNotNull(keyboard.getShiftKey());
    Assert.assertEquals(KeyCodes.SHIFT, keyboard.getShiftKey().mCodes[0]);
  }

  @Test
  public void testDrawableState() throws Exception {
    AnyKeyboard keyboard =
        AnyApplication.getKeyboardFactory(getApplicationContext())
            .getEnabledAddOn()
            .createKeyboard(Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    Assert.assertNotNull(keyboard);
    keyboard.loadKeyboard(SIMPLE_KeyboardDimens);

    KeyDrawableStateProvider provider = new KeyDrawableStateProvider(1, 2, 3, 4, 5);
    AnyKeyboard.AnyKey key = (AnyKeyboard.AnyKey) keyboard.getKeys().get(4);
    Assert.assertFalse(key.isFunctional());
    Assert.assertArrayEquals(provider.KEY_STATE_NORMAL, key.getCurrentDrawableState(provider));
    key.onPressed();
    Assert.assertArrayEquals(provider.KEY_STATE_PRESSED, key.getCurrentDrawableState(provider));
    key.onReleased();
    Assert.assertArrayEquals(provider.KEY_STATE_NORMAL, key.getCurrentDrawableState(provider));

    AnyKeyboard.AnyKey shiftKey = (AnyKeyboard.AnyKey) keyboard.getShiftKey();
    Assert.assertNotNull(shiftKey);
    Assert.assertEquals(KeyCodes.SHIFT, shiftKey.getPrimaryCode());
    Assert.assertTrue(shiftKey.isFunctional());
    Assert.assertArrayEquals(
        provider.KEY_STATE_FUNCTIONAL_NORMAL, shiftKey.getCurrentDrawableState(provider));
    shiftKey.onPressed();
    Assert.assertArrayEquals(
        provider.KEY_STATE_FUNCTIONAL_PRESSED, shiftKey.getCurrentDrawableState(provider));
    shiftKey.onReleased();
    Assert.assertArrayEquals(
        provider.KEY_STATE_FUNCTIONAL_NORMAL, shiftKey.getCurrentDrawableState(provider));

    AnyKeyboard.AnyKey enterKey =
        (AnyKeyboard.AnyKey) keyboard.getKeys().get(keyboard.getKeys().size() - 1);
    Assert.assertNotNull(enterKey);
    Assert.assertEquals(KeyCodes.ENTER, enterKey.getPrimaryCode());
    Assert.assertTrue(enterKey.isFunctional());
    Assert.assertArrayEquals(
        provider.KEY_STATE_ACTION_NORMAL, enterKey.getCurrentDrawableState(provider));
    enterKey.onPressed();
    Assert.assertArrayEquals(
        provider.KEY_STATE_ACTION_PRESSED, enterKey.getCurrentDrawableState(provider));
    enterKey.onReleased();
    Assert.assertArrayEquals(
        provider.KEY_STATE_ACTION_NORMAL, enterKey.getCurrentDrawableState(provider));
  }

  @Test
  public void testInjectedKeyboardAddOnProviderControlsRowsAndLanguageKeyWithAppAddOns() {
    final KeyboardExtension topRow =
        AnyApplication.getTopRowFactory(mContext).getAllAddOns().get(0);
    final KeyboardExtension bottomRow =
        AnyApplication.getBottomRowFactory(mContext).getAllAddOns().get(3);
    final KeyboardExtension extKbd =
        AnyApplication.getKeyboardExtensionFactory(mContext).getEnabledAddOn();

    final ExternalAnyKeyboard singleAlphabetKeyboard =
        new ExternalAnyKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.keyboard_without_top_bottom_rows,
            R.xml.keyboard_without_top_bottom_rows,
            "test",
            R.drawable.sym_keyboard_notification_icon,
            0,
            "en",
            "",
            "",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL,
            extKbd,
            new AnyKeyboard.KeyboardAddOnProvider() {
              @Override
              public KeyboardExtension getTopRowPlugin() {
                return topRow;
              }

              @Override
              public KeyboardExtension getBottomRowPlugin() {
                return bottomRow;
              }

              @Override
              public boolean hasMultipleAlphabets() {
                return false;
              }
            });
    singleAlphabetKeyboard.loadKeyboard(SIMPLE_KeyboardDimens);

    Assert.assertSame(extKbd, singleAlphabetKeyboard.getExtensionLayout());
    Assert.assertFalse(
        singleAlphabetKeyboard.getKeys().stream()
            .anyMatch(k -> k.getPrimaryCode() == KeyCodes.MODE_ALPHABET));

    final ExternalAnyKeyboard multiAlphabetKeyboard =
        new ExternalAnyKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.keyboard_without_top_bottom_rows,
            R.xml.keyboard_without_top_bottom_rows,
            "test",
            R.drawable.sym_keyboard_notification_icon,
            0,
            "en",
            "",
            "",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL,
            null,
            new AnyKeyboard.KeyboardAddOnProvider() {
              @Override
              public KeyboardExtension getTopRowPlugin() {
                return topRow;
              }

              @Override
              public KeyboardExtension getBottomRowPlugin() {
                return bottomRow;
              }

              @Override
              public boolean hasMultipleAlphabets() {
                return true;
              }
            });
    multiAlphabetKeyboard.loadKeyboard(SIMPLE_KeyboardDimens);

    Assert.assertNull(multiAlphabetKeyboard.getExtensionLayout());
    Assert.assertTrue(
        multiAlphabetKeyboard.getKeys().stream()
            .anyMatch(k -> k.getPrimaryCode() == KeyCodes.MODE_ALPHABET));
  }

  @Test
  public void testHardKeyboardActionImplWithExternalKeyboard() {
    ExternalAnyKeyboard keyboard =
        new ExternalAnyKeyboard(
            mDefaultAddOn,
            mContext,
            com.anysoftkeyboard.keyboards.R.xml.keyboard_with_codes_as_letters,
            com.anysoftkeyboard.keyboards.R.xml.keyboard_with_codes_as_letters,
            "test",
            0,
            0,
            "en",
            "",
            "",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    HardKeyboardActionImpl action = new HardKeyboardActionImpl();
    keyboard.translatePhysicalCharacter(action, count -> {}, 5000);
    Assert.assertFalse(action.getKeyCodeWasChanged());
  }
}
