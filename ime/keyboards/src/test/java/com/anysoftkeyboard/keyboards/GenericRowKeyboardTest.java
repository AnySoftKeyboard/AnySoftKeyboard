package com.anysoftkeyboard.keyboards;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;
import static com.anysoftkeyboard.keyboards.ExternalAnyKeyboardTest.SIMPLE_KeyboardDimens;
import static com.anysoftkeyboard.keyboards.Keyboard.KEYBOARD_ROW_MODE_NORMAL;

import android.content.Context;
import androidx.annotation.XmlRes;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.api.KeyCodes;
import com.anysoftkeyboard.keyboardextensions.KeyboardExtension;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class GenericRowKeyboardTest {

  private Context mContext;

  @Before
  public void setup() {
    mContext = getApplicationContext();
  }

  private AnyKeyboard.GenericRowKeyboard createRowKeyboard(
      @XmlRes int rowXmlResId, boolean inAlphabetMode) {
    KeyboardExtension extension =
        new KeyboardExtension(
            mContext,
            mContext,
            1,
            "test_row",
            "Test Row",
            rowXmlResId,
            KeyboardExtension.TYPE_BOTTOM,
            "Test row extension",
            false,
            0);
    return new AnyKeyboard.GenericRowKeyboard(
        extension, mContext, SIMPLE_KeyboardDimens, inAlphabetMode, KEYBOARD_ROW_MODE_NORMAL);
  }

  @Test
  public void testHasPopupForSymbolsWhenFromAlphabetKeyboard() {
    AnyKeyboard.GenericRowKeyboard keyboard =
        createRowKeyboard(R.xml.test_ext_kbd_row_with_symbols, true);

    Keyboard.Key key =
        keyboard.getKeys().stream()
            .filter(k -> k.getPrimaryCode() == KeyCodes.MODE_SYMBOLS)
            .findFirst()
            .orElse(null);
    Assert.assertNotNull(key);
    Assert.assertEquals(R.xml.ext_symbols, key.popupResId);
    Assert.assertFalse(key.externalResourcePopupLayout);
  }

  @Test
  public void testHasPopupForChangeModeWhenFromAlphabetKeyboard() {
    AnyKeyboard.GenericRowKeyboard keyboard =
        createRowKeyboard(R.xml.test_ext_kbd_row_with_mode_change, true);

    Keyboard.Key key =
        keyboard.getKeys().stream()
            .filter(k -> k.getPrimaryCode() == KeyCodes.KEYBOARD_MODE_CHANGE)
            .findFirst()
            .orElse(null);
    Assert.assertNotNull(key);
    Assert.assertEquals(R.xml.ext_symbols, key.popupResId);
    Assert.assertFalse(key.externalResourcePopupLayout);
  }

  @Test
  public void testDoesNotHavePopupSymbolsWhenFromNonAlphabetKeyboard() {
    AnyKeyboard.GenericRowKeyboard keyboard =
        createRowKeyboard(R.xml.test_ext_kbd_row_with_symbols, false);

    Keyboard.Key key =
        keyboard.getKeys().stream()
            .filter(k -> k.getPrimaryCode() == KeyCodes.MODE_SYMBOLS)
            .findFirst()
            .orElse(null);
    Assert.assertNotNull(key);
    Assert.assertEquals(0, key.popupResId);
  }

  @Test
  public void testDoesNotHavePopupSymbolsWhenNoSymbolsKeyboard() {
    AnyKeyboard.GenericRowKeyboard keyboard =
        createRowKeyboard(R.xml.test_ext_kbd_row_without_symbols_or_mode_change, true);

    keyboard.getKeys().forEach(k -> Assert.assertNotEquals(R.xml.ext_symbols, k.popupResId));
  }

  @Test
  public void testDoesNotHavePopupSymbolsWhenNoSymbolsKeyboardInNonAlphabet() {
    AnyKeyboard.GenericRowKeyboard keyboard =
        createRowKeyboard(R.xml.test_ext_kbd_row_without_symbols_or_mode_change, false);

    keyboard.getKeys().forEach(k -> Assert.assertNotEquals(R.xml.ext_symbols, k.popupResId));
  }
}
