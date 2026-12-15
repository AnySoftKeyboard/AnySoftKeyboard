package com.anysoftkeyboard.keyboards;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;

import android.content.Context;
import android.text.TextUtils;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.addons.AddOn;
import com.anysoftkeyboard.addons.DefaultAddOn;
import com.anysoftkeyboard.api.KeyCodes;
import com.anysoftkeyboard.keyboardextensions.KeyboardExtension;
import java.util.ArrayList;
import java.util.List;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class ExternalAnyKeyboardTest {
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
  public void testCodesParsing() throws Exception {
    ExternalAnyKeyboard keyboard =
        new ExternalAnyKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.keyboard_with_codes_as_letters,
            R.xml.keyboard_with_codes_as_letters,
            "test",
            0,
            0,
            "en",
            "",
            "",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    keyboard.loadKeyboard(SIMPLE_KeyboardDimens);

    final Keyboard.Key keyZ = keyboard.getKeys().get(0);
    Assert.assertNotNull(keyZ);
    Assert.assertEquals((int) 'z', keyZ.getPrimaryCode());
    Assert.assertEquals((int) 'z', keyZ.getCodeAtIndex(0, false));
    Assert.assertEquals((int) 'Z', keyZ.getCodeAtIndex(0, true));
    Assert.assertEquals("1żžź", keyZ.popupCharacters.toString());
    Assert.assertEquals(R.xml.popup_one_row, keyZ.popupResId);

    final Keyboard.Key keyX = keyboard.getKeys().get(1);
    Assert.assertNotNull(keyX);
    Assert.assertEquals((int) 'x', keyX.getPrimaryCode());
    Assert.assertEquals((int) 'x', keyX.getCodeAtIndex(0, false));
    Assert.assertEquals((int) 'X', keyX.getCodeAtIndex(0, true));
    Assert.assertTrue(TextUtils.isEmpty(keyX.popupCharacters));
    Assert.assertEquals(0, keyX.popupResId);

    final AnyKeyboard.AnyKey keyMinus4 = (AnyKeyboard.AnyKey) keyboard.getKeys().get(3);
    Assert.assertNotNull(keyMinus4);
    Assert.assertEquals(-4, keyMinus4.getPrimaryCode());
    Assert.assertEquals(-4, keyMinus4.getCodeAtIndex(0, false));
    Assert.assertEquals(-4, keyMinus4.getCodeAtIndex(0, true));
    Assert.assertEquals("f", keyMinus4.popupCharacters.toString());
    Assert.assertEquals(R.xml.popup_one_row, keyMinus4.popupResId);
    Assert.assertTrue(keyMinus4.isFunctional());

    final AnyKeyboard.AnyKey keyMinus5 = (AnyKeyboard.AnyKey) keyboard.getKeys().get(4);
    Assert.assertNotNull(keyMinus5);
    Assert.assertEquals(-5, keyMinus5.getPrimaryCode());
    Assert.assertEquals(-5, keyMinus5.getCodeAtIndex(0, false));
    Assert.assertEquals(-5, keyMinus5.getCodeAtIndex(0, true));
    Assert.assertTrue(TextUtils.isEmpty(keyMinus5.popupCharacters));
    Assert.assertEquals(0, keyMinus5.popupResId);
    Assert.assertTrue(keyMinus5.isFunctional());

    final AnyKeyboard.AnyKey keyP = (AnyKeyboard.AnyKey) keyboard.getKeys().get(5);
    Assert.assertNotNull(keyP);
    Assert.assertEquals((int) 'p', keyP.getPrimaryCode());
    Assert.assertEquals('p', keyP.getCodeAtIndex(0, false));
    Assert.assertEquals('P', keyP.getCodeAtIndex(0, true));
    Assert.assertEquals('a', keyP.getCodeAtIndex(1, false));
    Assert.assertEquals('A', keyP.getCodeAtIndex(1, true));
    Assert.assertEquals('b', keyP.getCodeAtIndex(2, false));
    Assert.assertEquals('B', keyP.getCodeAtIndex(2, true));
    Assert.assertTrue(TextUtils.isEmpty(keyP.popupCharacters));
    Assert.assertEquals(0, keyP.popupResId);
    Assert.assertFalse(keyP.isFunctional());

    final AnyKeyboard.AnyKey key99 = (AnyKeyboard.AnyKey) keyboard.getKeys().get(6);
    Assert.assertNotNull(key99);
    Assert.assertEquals(99, key99.getPrimaryCode());
    Assert.assertEquals('c', key99.getCodeAtIndex(0, false));
    Assert.assertEquals('C', key99.getCodeAtIndex(0, true));
    Assert.assertEquals('d', key99.getCodeAtIndex(1, false));
    Assert.assertEquals('D', key99.getCodeAtIndex(1, true));
    Assert.assertEquals('e', key99.getCodeAtIndex(2, false));
    Assert.assertEquals('E', key99.getCodeAtIndex(2, true));
    Assert.assertEquals("ĥ", key99.popupCharacters.toString());
    Assert.assertEquals(R.xml.popup_one_row, key99.popupResId);
    Assert.assertFalse(key99.isFunctional());
  }

  @Test
  public void testInnerCharacters() {
    ExternalAnyKeyboard keyboard =
        new ExternalAnyKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.keyboard_with_codes_as_letters,
            R.xml.keyboard_with_codes_as_letters,
            "test",
            0,
            0,
            "en",
            "*&\uD83D\uDC71\u200D♂!️",
            "",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    keyboard.loadKeyboard(SIMPLE_KeyboardDimens);

    Assert.assertTrue(keyboard.isInnerWordLetter('a'));
    Assert.assertTrue(keyboard.isInnerWordLetter('b'));
    Assert.assertTrue(keyboard.isInnerWordLetter('\''));
    Assert.assertTrue(keyboard.isInnerWordLetter(AnyKeyboard.CURLY_QUOTE));
    Assert.assertTrue(keyboard.isInnerWordLetter('*'));
    Assert.assertTrue(keyboard.isInnerWordLetter('&'));
    Assert.assertTrue(keyboard.isInnerWordLetter(Character.codePointAt("\uD83D\uDC71\u200D♂️", 0)));
    Assert.assertTrue(keyboard.isInnerWordLetter('!'));
    Assert.assertTrue(keyboard.isInnerWordLetter('ಂ'));
    Assert.assertTrue(keyboard.isInnerWordLetter('\u032A'));

    Assert.assertFalse(keyboard.isInnerWordLetter(' '));
    Assert.assertFalse(keyboard.isInnerWordLetter('\n'));
    Assert.assertFalse(keyboard.isInnerWordLetter('\t'));
    Assert.assertFalse(keyboard.isInnerWordLetter('0'));
    Assert.assertFalse(keyboard.isInnerWordLetter('1'));
    Assert.assertFalse(keyboard.isInnerWordLetter('?'));
    Assert.assertFalse(keyboard.isInnerWordLetter('('));
    Assert.assertFalse(keyboard.isInnerWordLetter('.'));
    Assert.assertFalse(keyboard.isInnerWordLetter(','));
    Assert.assertFalse(keyboard.isInnerWordLetter(':'));
    Assert.assertFalse(keyboard.isInnerWordLetter('-'));
  }

  @Test
  public void testAutoCap() {
    ExternalAnyKeyboard keyboardAutocap =
        new ExternalAnyKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.keyboard_with_autocap,
            R.xml.keyboard_with_autocap,
            "test",
            0,
            0,
            "en",
            "",
            "",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    keyboardAutocap.loadKeyboard(SIMPLE_KeyboardDimens);

    ExternalAnyKeyboard keyboardFalseAutocap =
        new ExternalAnyKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.keyboard_with_false_autocap,
            R.xml.keyboard_with_false_autocap,
            "test",
            0,
            0,
            "en",
            "",
            "",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    keyboardFalseAutocap.loadKeyboard(SIMPLE_KeyboardDimens);

    ExternalAnyKeyboard keyboardDefault =
        new ExternalAnyKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.keyboard_with_codes_as_letters,
            R.xml.keyboard_with_codes_as_letters,
            "test",
            0,
            0,
            "en",
            "",
            "",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    keyboardDefault.loadKeyboard(SIMPLE_KeyboardDimens);

    Assert.assertTrue(keyboardAutocap.autoCap);
    Assert.assertFalse(keyboardFalseAutocap.autoCap);
    Assert.assertTrue(keyboardDefault.autoCap);
  }

  @Test
  public void testInjectedKeyboardAddOnProviderControlsRowsAndLanguageKey() {
    final KeyboardExtension bottomRow =
        new KeyboardExtension(
            mContext,
            mContext,
            1,
            "test_bottom_row",
            "Bottom Row",
            R.xml.test_ext_kbd_row_with_symbols,
            KeyboardExtension.TYPE_BOTTOM,
            KeyboardExtension.SCOPE_ANY,
            "Bottom row",
            false,
            0);
    final KeyboardExtension extKbd =
        new KeyboardExtension(
            mContext,
            mContext,
            1,
            "test_ext_kbd",
            "Ext",
            R.xml.test_keyboard,
            KeyboardExtension.TYPE_EXTENSION,
            KeyboardExtension.SCOPE_ANY,
            "Ext",
            false,
            0);

    final ExternalAnyKeyboard singleAlphabetKeyboard =
        new ExternalAnyKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.test_keyboard,
            R.xml.test_keyboard,
            "test",
            0,
            0,
            "en",
            "",
            "",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL,
            extKbd,
            new AnyKeyboard.KeyboardAddOnProvider() {
              @Override
              public KeyboardExtension getTopRowPlugin() {
                return null;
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
            R.xml.test_keyboard,
            R.xml.test_keyboard,
            "test",
            0,
            0,
            "en",
            "",
            "",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL,
            null,
            new AnyKeyboard.KeyboardAddOnProvider() {
              @Override
              public KeyboardExtension getTopRowPlugin() {
                return null;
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
  public void testHardKeyboardSequenceHandlerUsesHardKeyboardInputHandler() {
    HardKeyboardSequenceHandler handler = new HardKeyboardSequenceHandler();
    handler.addSequence(new int[] {'a', 'b'}, 'X');

    List<Integer> deletedCounts = new ArrayList<>();
    AnyKeyboard.HardKeyboardInputHandler fakeInputHandler = deletedCounts::add;

    Assert.assertEquals(0, handler.getCurrentCharacter('a', fakeInputHandler, 5000));
    Assert.assertTrue(deletedCounts.isEmpty());

    Assert.assertEquals('X', handler.getCurrentCharacter('b', fakeInputHandler, 5000));
    Assert.assertEquals(List.of(1), deletedCounts);

    ExternalAnyKeyboard keyboard =
        new ExternalAnyKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.keyboard_with_codes_as_letters,
            R.xml.keyboard_with_codes_as_letters,
            "test",
            0,
            0,
            "en",
            "",
            "",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL);

    final boolean[] changed = {false};
    AnyKeyboard.HardKeyboardAction fakeAction =
        new AnyKeyboard.HardKeyboardAction() {
          @Override
          public int getKeyCode() {
            return 'a';
          }

          @Override
          public boolean isAltActive() {
            return false;
          }

          @Override
          public boolean isShiftActive() {
            return false;
          }

          @Override
          public void setNewKeyCode(int keyCode) {
            changed[0] = true;
          }
        };
    keyboard.translatePhysicalCharacter(fakeAction, fakeInputHandler, 5000);
    Assert.assertFalse(changed[0]);
  }
}
