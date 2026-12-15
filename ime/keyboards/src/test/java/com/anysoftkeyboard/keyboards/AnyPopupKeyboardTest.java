package com.anysoftkeyboard.keyboards;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;
import static com.anysoftkeyboard.keyboards.ExternalAnyKeyboardTest.SIMPLE_KeyboardDimens;

import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.MyShadowPaint;
import com.anysoftkeyboard.addons.DefaultAddOn;
import com.anysoftkeyboard.keyboards.views.MiniKeyboardKeyDetector;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
@Config(shadows = MyShadowPaint.class)
public class AnyPopupKeyboardTest {

  private void assertKeyValues(AnyPopupKeyboard keyboard, int primaryCode, int y) {
    assertKeyValues(keyboard, primaryCode, y, -1);
  }

  private void assertKeyValues(AnyPopupKeyboard keyboard, int primaryCode, int y, int x) {
    final Keyboard.Key key =
        keyboard.getKeys().stream()
            .filter(k -> k.getPrimaryCode() == primaryCode)
            .findFirst()
            .orElseThrow(() -> new RuntimeException("Failed to find character " + primaryCode));
    Assert.assertEquals("Y mismatch", y, key.y);
    if (x != -1) Assert.assertEquals("X mismatch", x, key.x);
  }

  @Test
  public void testPopupKeyboardMetadata() {
    AnyPopupKeyboard keyboard =
        new AnyPopupKeyboard(
            new DefaultAddOn(getApplicationContext(), getApplicationContext()),
            getApplicationContext(),
            "abc",
            SIMPLE_KeyboardDimens,
            "POP_KEYBOARD");
    Assert.assertFalse(keyboard.isAlphabetKeyboard());
    Assert.assertTrue(keyboard.keyboardSupportShift());
    Assert.assertNull(keyboard.getDefaultDictionaryLocale());
    Assert.assertEquals(-1, keyboard.getKeyboardIconResId());
    Assert.assertEquals("keyboard_popup", keyboard.getKeyboardId());
    Assert.assertEquals(0, keyboard.getSentenceSeparators().length);
  }

  @Test
  public void testKeyboardPopupCharacterStringConstructor() throws Exception {
    AnyPopupKeyboard keyboard =
        new AnyPopupKeyboard(
            new DefaultAddOn(getApplicationContext(), getApplicationContext()),
            getApplicationContext(),
            "ûūùú",
            SIMPLE_KeyboardDimens,
            "POP_KEYBOARD");

    Assert.assertEquals("POP_KEYBOARD", keyboard.getKeyboardName());

    Assert.assertEquals(4, keyboard.getKeys().size());
    int row0Y = (int) SIMPLE_KeyboardDimens.getRowVerticalGap();
    assertKeyValues(keyboard, 'û', row0Y);
    assertKeyValues(keyboard, 'ū', row0Y);
    assertKeyValues(keyboard, 'ù', row0Y);
    assertKeyValues(keyboard, 'ú', row0Y);
    Assert.assertEquals(
        1, // one row
        keyboard.getKeys().stream().map(k -> k.y).distinct().count());
  }

  @Test
  public void testKeyboardPopupCharacterStringTwoRowsConstructor() throws Exception {
    AnyPopupKeyboard keyboard =
        new AnyPopupKeyboard(
            new DefaultAddOn(getApplicationContext(), getApplicationContext()),
            getApplicationContext(),
            "qwertyuio",
            SIMPLE_KeyboardDimens,
            "POP_KEYBOARD");

    Assert.assertEquals("POP_KEYBOARD", keyboard.getKeyboardName());

    Assert.assertEquals(9, keyboard.getKeys().size());
    Assert.assertEquals(
        2, // two rows
        keyboard.getKeys().stream().map(k -> k.y).distinct().count());
    int vGap = (int) SIMPLE_KeyboardDimens.getRowVerticalGap();
    int keyHeight = (int) SIMPLE_KeyboardDimens.getNormalKeyHeight();
    // NOTE: the first characters in the list are in the bottom row!
    // yuio
    // qwert
    assertKeyValues(keyboard, 'y', vGap);
    assertKeyValues(keyboard, 'o', vGap);
    assertKeyValues(keyboard, 'q', vGap + keyHeight + vGap);
    assertKeyValues(keyboard, 't', vGap + keyHeight + vGap);
  }

  @Test
  public void testKeyboardPopupCharacterStringThreeRowsConstructor() throws Exception {
    AnyPopupKeyboard keyboard =
        new AnyPopupKeyboard(
            new DefaultAddOn(getApplicationContext(), getApplicationContext()),
            getApplicationContext(),
            "qwertasdfgzxc",
            SIMPLE_KeyboardDimens,
            "POP_KEYBOARD");

    Assert.assertEquals("POP_KEYBOARD", keyboard.getKeyboardName());

    Assert.assertEquals(13, keyboard.getKeys().size());
    Assert.assertEquals(3, keyboard.getKeys().stream().map(k -> k.y).distinct().count());
    int vGap = (int) SIMPLE_KeyboardDimens.getRowVerticalGap();
    int keyHeight = (int) SIMPLE_KeyboardDimens.getNormalKeyHeight();
    // NOTE: the first characters in the list are in the bottom row!
    // zxc
    // asdfg
    // qwert
    assertKeyValues(keyboard, 'z', vGap);
    assertKeyValues(keyboard, 'x', vGap);
    assertKeyValues(keyboard, 'c', vGap);
    assertKeyValues(keyboard, 'a', vGap + keyHeight + vGap);
    assertKeyValues(keyboard, 's', vGap + keyHeight + vGap);
    assertKeyValues(keyboard, 'd', vGap + keyHeight + vGap);
    assertKeyValues(keyboard, 'f', vGap + keyHeight + vGap);
    assertKeyValues(keyboard, 'g', vGap + keyHeight + vGap);
    assertKeyValues(keyboard, 'q', vGap + keyHeight + vGap + keyHeight + vGap);
    assertKeyValues(keyboard, 'w', vGap + keyHeight + vGap + keyHeight + vGap);
    assertKeyValues(keyboard, 'e', vGap + keyHeight + vGap + keyHeight + vGap);
    assertKeyValues(keyboard, 'r', vGap + keyHeight + vGap + keyHeight + vGap);
    assertKeyValues(keyboard, 't', vGap + keyHeight + vGap + keyHeight + vGap);
  }

  @Test
  public void testKeyboardPopupSupportsMirrorOneRow() throws Exception {
    String popupCharacters = "qwert";
    AnyPopupKeyboard keyboard =
        new AnyPopupKeyboard(
            new DefaultAddOn(getApplicationContext(), getApplicationContext()),
            getApplicationContext(),
            popupCharacters,
            SIMPLE_KeyboardDimens,
            "POP_KEYBOARD");
    int vGap = (int) SIMPLE_KeyboardDimens.getRowVerticalGap();
    int hGap = (int) SIMPLE_KeyboardDimens.getKeyHorizontalGap();
    // Each key is 10% of keyboard width (48px), minus the horizontal gap
    final int keyWidth =
        (int)
            (SIMPLE_KeyboardDimens.getKeyboardMaxWidth() / 10
                - SIMPLE_KeyboardDimens.getKeyHorizontalGap());

    assertKeyValues(keyboard, 'q', vGap, hGap / 2);
    assertKeyValues(keyboard, 'w', vGap, hGap + keyWidth);
    assertKeyValues(keyboard, 'e', vGap, 2 * hGap + 2 * keyWidth);
    assertKeyValues(keyboard, 'r', vGap, 3 * hGap + 3 * keyWidth);
    assertKeyValues(keyboard, 't', vGap, 4 * hGap + 4 * keyWidth);

    keyboard.mirrorKeys();
    // same order, mirrored X position
    // Mirrored using formula: newX = keyboardWidth - oldX - keyWidth
    // All keys have half-gap before every key
    assertKeyValues(keyboard, 'q', vGap, 4 * hGap + 4 * keyWidth);
    assertKeyValues(keyboard, 'w', vGap, 3 * hGap + hGap / 2 + 3 * keyWidth);
    assertKeyValues(keyboard, 'e', vGap, 2 * hGap + hGap / 2 + 2 * keyWidth);
    assertKeyValues(keyboard, 'r', vGap, hGap + hGap / 2 + keyWidth);
    assertKeyValues(keyboard, 't', vGap, hGap / 2);
  }

  @Test
  public void testKeyboardPopupSupportsMirrorOneRowNotFull() throws Exception {
    String popupCharacters = "qwe";
    AnyPopupKeyboard keyboard =
        new AnyPopupKeyboard(
            new DefaultAddOn(getApplicationContext(), getApplicationContext()),
            getApplicationContext(),
            popupCharacters,
            SIMPLE_KeyboardDimens,
            "POP_KEYBOARD");
    int vGap = (int) SIMPLE_KeyboardDimens.getRowVerticalGap();
    int hGap = (int) SIMPLE_KeyboardDimens.getKeyHorizontalGap();
    // Each key is 10% of keyboard width (48px), minus the horizontal gap
    final int keyWidth =
        (int)
            (SIMPLE_KeyboardDimens.getKeyboardMaxWidth() / 10
                - SIMPLE_KeyboardDimens.getKeyHorizontalGap());

    assertKeyValues(keyboard, 'q', vGap, hGap / 2);
    assertKeyValues(keyboard, 'w', vGap, hGap + keyWidth);
    assertKeyValues(keyboard, 'e', vGap, 2 * hGap + 2 * keyWidth);

    keyboard.mirrorKeys();
    // same order, mirrored X position
    // Mirrored using formula: newX = keyboardWidth - oldX - keyWidth
    // keyboardWidth = 3 keys (width 38 each) + 3 gaps (10 each) + 2 half-gaps (5
    // each) = 144
    assertKeyValues(keyboard, 'q', vGap, 2 * hGap + 2 * keyWidth);
    assertKeyValues(keyboard, 'w', vGap, hGap + hGap / 2 + keyWidth);
    assertKeyValues(keyboard, 'e', vGap, hGap / 2);
  }

  @Test
  public void testKeyboardPopupSupportsMirrorMultipleFullRows() throws Exception {
    String popupCharacters = "qwertasdfg";
    // asdfg
    // qwert
    AnyPopupKeyboard keyboard =
        new AnyPopupKeyboard(
            new DefaultAddOn(getApplicationContext(), getApplicationContext()),
            getApplicationContext(),
            popupCharacters,
            SIMPLE_KeyboardDimens,
            "POP_KEYBOARD");
    int vGap = (int) SIMPLE_KeyboardDimens.getRowVerticalGap();
    int keyHeight = (int) SIMPLE_KeyboardDimens.getNormalKeyHeight();
    int hGap = (int) SIMPLE_KeyboardDimens.getKeyHorizontalGap();
    // Each key is 10% of keyboard width (48px), minus the horizontal gap
    final int keyWidth =
        (int)
            (SIMPLE_KeyboardDimens.getKeyboardMaxWidth() / 10
                - SIMPLE_KeyboardDimens.getKeyHorizontalGap());

    Assert.assertEquals(10, keyboard.getKeys().size());
    assertKeyValues(keyboard, 'q', vGap + keyHeight + vGap, hGap / 2);
    assertKeyValues(keyboard, 'w', vGap + keyHeight + vGap, hGap + keyWidth);
    assertKeyValues(keyboard, 'e', vGap + keyHeight + vGap, 2 * hGap + 2 * keyWidth);
    assertKeyValues(keyboard, 'r', vGap + keyHeight + vGap, 3 * hGap + 3 * keyWidth);
    assertKeyValues(keyboard, 't', vGap + keyHeight + vGap, 4 * hGap + 4 * keyWidth);
    assertKeyValues(keyboard, 'a', vGap, hGap / 2);
    assertKeyValues(keyboard, 's', vGap, hGap + keyWidth);
    assertKeyValues(keyboard, 'd', vGap, 2 * hGap + 2 * keyWidth);
    assertKeyValues(keyboard, 'f', vGap, 3 * hGap + 3 * keyWidth);
    assertKeyValues(keyboard, 'g', vGap, 4 * hGap + 4 * keyWidth);

    keyboard.mirrorKeys();
    Assert.assertEquals(10, keyboard.getKeys().size());
    assertKeyValues(keyboard, 'q', vGap + keyHeight + vGap, 4 * hGap + 4 * keyWidth);
    assertKeyValues(keyboard, 'w', vGap + keyHeight + vGap, 3 * hGap + hGap / 2 + 3 * keyWidth);
    assertKeyValues(keyboard, 'e', vGap + keyHeight + vGap, 2 * hGap + hGap / 2 + 2 * keyWidth);
    assertKeyValues(keyboard, 'r', vGap + keyHeight + vGap, hGap + hGap / 2 + keyWidth);
    assertKeyValues(keyboard, 't', vGap + keyHeight + vGap, hGap / 2);
    assertKeyValues(keyboard, 'a', vGap, 4 * hGap + 4 * keyWidth);
    assertKeyValues(keyboard, 's', vGap, 3 * hGap + hGap / 2 + 3 * keyWidth);
    assertKeyValues(keyboard, 'd', vGap, 2 * hGap + hGap / 2 + 2 * keyWidth);
    assertKeyValues(keyboard, 'f', vGap, hGap + hGap / 2 + keyWidth);
    assertKeyValues(keyboard, 'g', vGap, hGap / 2);
  }

  @Test
  public void testKeyboardPopupSupportsMirrorMultipleRowsNotFullBalanced() throws Exception {
    String popupCharacters = "qwertasd";
    // asd
    // qwert
    AnyPopupKeyboard keyboard =
        new AnyPopupKeyboard(
            new DefaultAddOn(getApplicationContext(), getApplicationContext()),
            getApplicationContext(),
            popupCharacters,
            SIMPLE_KeyboardDimens,
            "POP_KEYBOARD");
    int vGap = (int) SIMPLE_KeyboardDimens.getRowVerticalGap();
    int keyHeight = (int) SIMPLE_KeyboardDimens.getNormalKeyHeight();
    int hGap = (int) SIMPLE_KeyboardDimens.getKeyHorizontalGap();
    // Each key is 10% of keyboard width (48px), minus the horizontal gap
    final int keyWidth =
        (int)
            (SIMPLE_KeyboardDimens.getKeyboardMaxWidth() / 10
                - SIMPLE_KeyboardDimens.getKeyHorizontalGap());

    Assert.assertEquals(8, keyboard.getKeys().size());
    assertKeyValues(keyboard, 'q', vGap + keyHeight + vGap, hGap / 2);
    assertKeyValues(keyboard, 'w', vGap + keyHeight + vGap, hGap + keyWidth);
    assertKeyValues(keyboard, 'e', vGap + keyHeight + vGap, 2 * hGap + 2 * keyWidth);
    assertKeyValues(keyboard, 'r', vGap + keyHeight + vGap, 3 * hGap + 3 * keyWidth);
    assertKeyValues(keyboard, 't', vGap + keyHeight + vGap, 4 * hGap + 4 * keyWidth);
    assertKeyValues(keyboard, 'a', vGap, hGap / 2);
    assertKeyValues(keyboard, 's', vGap, hGap + keyWidth);
    assertKeyValues(keyboard, 'd', vGap, 2 * hGap + 2 * keyWidth);

    keyboard.mirrorKeys();
    Assert.assertEquals(8, keyboard.getKeys().size());
    assertKeyValues(keyboard, 'q', vGap + keyHeight + vGap, 4 * hGap + 4 * keyWidth);
    assertKeyValues(keyboard, 'w', vGap + keyHeight + vGap, 3 * hGap + hGap / 2 + 3 * keyWidth);
    assertKeyValues(keyboard, 'e', vGap + keyHeight + vGap, 2 * hGap + hGap / 2 + 2 * keyWidth);
    assertKeyValues(keyboard, 'r', vGap + keyHeight + vGap, hGap + hGap / 2 + keyWidth);
    assertKeyValues(keyboard, 't', vGap + keyHeight + vGap, hGap / 2);
    assertKeyValues(keyboard, 'a', vGap, 4 * hGap + 4 * keyWidth);
    assertKeyValues(keyboard, 's', vGap, 3 * hGap + hGap / 2 + 3 * keyWidth);
    assertKeyValues(keyboard, 'd', vGap, 2 * hGap + hGap / 2 + 2 * keyWidth);
  }

  @Test
  public void testKeyboardPopupSupportsMirrorMultipleRowsNotFullNotBalanced() throws Exception {
    String popupCharacters = "qwertas";
    // as
    // qwert
    AnyPopupKeyboard keyboard =
        new AnyPopupKeyboard(
            new DefaultAddOn(getApplicationContext(), getApplicationContext()),
            getApplicationContext(),
            popupCharacters,
            SIMPLE_KeyboardDimens,
            "POP_KEYBOARD");
    int vGap = (int) SIMPLE_KeyboardDimens.getRowVerticalGap();
    int keyHeight = (int) SIMPLE_KeyboardDimens.getNormalKeyHeight();
    int hGap = (int) SIMPLE_KeyboardDimens.getKeyHorizontalGap();
    // Each key is 10% of keyboard width (48px), minus the horizontal gap
    final int keyWidth =
        (int)
            (SIMPLE_KeyboardDimens.getKeyboardMaxWidth() / 10
                - SIMPLE_KeyboardDimens.getKeyHorizontalGap());

    Assert.assertEquals(7, keyboard.getKeys().size());
    assertKeyValues(keyboard, 'q', vGap + keyHeight + vGap, hGap / 2);
    assertKeyValues(keyboard, 'w', vGap + keyHeight + vGap, hGap + keyWidth);
    assertKeyValues(keyboard, 'e', vGap + keyHeight + vGap, 2 * hGap + 2 * keyWidth);
    assertKeyValues(keyboard, 'r', vGap + keyHeight + vGap, 3 * hGap + 3 * keyWidth);
    assertKeyValues(keyboard, 't', vGap + keyHeight + vGap, 4 * hGap + 4 * keyWidth);
    assertKeyValues(keyboard, 'a', vGap, hGap / 2);
    assertKeyValues(keyboard, 's', vGap, hGap + keyWidth);

    keyboard.mirrorKeys();
    Assert.assertEquals(7, keyboard.getKeys().size());
    assertKeyValues(keyboard, 'q', vGap + keyHeight + vGap, 4 * hGap + 4 * keyWidth);
    assertKeyValues(keyboard, 'w', vGap + keyHeight + vGap, 3 * hGap + hGap / 2 + 3 * keyWidth);
    assertKeyValues(keyboard, 'e', vGap + keyHeight + vGap, 2 * hGap + hGap / 2 + 2 * keyWidth);
    assertKeyValues(keyboard, 'r', vGap + keyHeight + vGap, hGap + hGap / 2 + keyWidth);
    assertKeyValues(keyboard, 't', vGap + keyHeight + vGap, hGap / 2);
    assertKeyValues(keyboard, 'a', vGap, 4 * hGap + 4 * keyWidth);
    assertKeyValues(keyboard, 's', vGap, 3 * hGap + hGap / 2 + 3 * keyWidth);
  }

  @Test
  public void testMiniKeyboardKeyDetectorUnaffectedWhenNoProviderAttached() {
    final AnyPopupKeyboard popupKeyboard =
        new AnyPopupKeyboard(
            new DefaultAddOn(getApplicationContext(), getApplicationContext()),
            getApplicationContext(),
            "abc",
            SIMPLE_KeyboardDimens,
            "");
    final MiniKeyboardKeyDetector miniDetector = new MiniKeyboardKeyDetector(40f);
    final Keyboard.Key[] miniKeys = miniDetector.setKeyboard(popupKeyboard, null);
    miniDetector.setCorrection(-10f, -10f);

    Assert.assertNull(miniDetector.getTouchOffsetProvider());
    final Keyboard.Key target = miniKeys[1];
    final int rawX = Keyboard.Key.getCenterX(target) + 10;
    final int rawY = Keyboard.Key.getCenterY(target) + 10;
    final int[] codes = miniDetector.newCodeArray();
    final int index = miniDetector.getKeyIndexAndNearbyCodes(rawX, rawY, codes);
    Assert.assertEquals(1, index);
    Assert.assertEquals(target.getPrimaryCode(), codes[0]);
  }
}
