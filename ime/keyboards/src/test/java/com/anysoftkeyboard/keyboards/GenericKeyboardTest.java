package com.anysoftkeyboard.keyboards;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;
import static com.anysoftkeyboard.keyboards.ExternalAnyKeyboardTest.SIMPLE_KeyboardDimens;

import android.content.Context;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.addons.AddOn;
import com.anysoftkeyboard.addons.DefaultAddOn;
import com.anysoftkeyboard.keyboardextensions.KeyboardExtension;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class GenericKeyboardTest {

  private AddOn mDefaultAddOn;
  private Context mContext;
  private KeyboardExtension mBottomRow;

  @Before
  public void setup() {
    mContext = getApplicationContext();
    mDefaultAddOn = new DefaultAddOn(mContext, mContext);
    mBottomRow =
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
  }

  @Test
  public void testDoNotShowPasswordMode() {
    GenericKeyboard keyboard =
        new GenericKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.test_keyboard,
            R.xml.test_keyboard,
            "test",
            "test",
            Keyboard.KEYBOARD_ROW_MODE_PASSWORD);
    Assert.assertEquals(Keyboard.KEYBOARD_ROW_MODE_NORMAL, keyboard.getKeyboardMode());
  }

  @Test
  public void testKeyboardIdPassed() {
    GenericKeyboard keyboard =
        new GenericKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.test_keyboard,
            R.xml.test_keyboard,
            "test",
            "test",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    Assert.assertEquals("test", keyboard.getKeyboardId());
    Assert.assertNotEquals(keyboard.getKeyboardId(), mDefaultAddOn.getId());
  }

  @Test
  public void testIsNotAlphabetKeyboard() {
    GenericKeyboard keyboard =
        new GenericKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.test_keyboard,
            R.xml.test_keyboard,
            "test",
            "test",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    Assert.assertFalse(keyboard.isAlphabetKeyboard());
    Assert.assertEquals(KeyboardExtension.SCOPE_SYMBOLS, keyboard.getKeyboardScope());
  }

  @Test
  public void testDoNotShowAlphabetScopedTopRowOnSymbolsKeyboard() {
    KeyboardExtension alphabetOnlyTopRow =
        new KeyboardExtension(
            mContext,
            mContext,
            1,
            "alpha_top",
            "Alpha Top",
            R.xml.test_ext_kbd_row_with_symbols,
            KeyboardExtension.TYPE_TOP,
            KeyboardExtension.SCOPE_ALPHABET,
            "Alphabet-only top row",
            false,
            0);

    GenericKeyboard keyboard =
        new GenericKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.test_keyboard,
            R.xml.test_keyboard,
            "test",
            "test",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    keyboard.loadKeyboard(SIMPLE_KeyboardDimens, alphabetOnlyTopRow, mBottomRow);

    // Alphabet-scoped top row must be skipped; first key is 'a' (97) from test_keyboard.
    Assert.assertEquals('a', keyboard.getKeys().get(0).getPrimaryCode());
  }

  @Test
  public void testFalseShowPreviewAtRoot() throws Exception {
    GenericKeyboard anyKeyboard =
        new GenericKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.keyboard_with_false_show_preview_at_root,
            R.xml.keyboard_with_false_show_preview_at_root,
            "test",
            "test",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    anyKeyboard.loadKeyboard(SIMPLE_KeyboardDimens, null, mBottomRow);

    Assert.assertFalse(anyKeyboard.showPreview);
    Assert.assertEquals(52, anyKeyboard.getKeys().get(0).getPrimaryCode());
    Assert.assertFalse(anyKeyboard.getKeys().get(0).showPreview);
    Assert.assertEquals(53, anyKeyboard.getKeys().get(1).getPrimaryCode());
    Assert.assertFalse(anyKeyboard.getKeys().get(1).showPreview);
    Assert.assertEquals(54, anyKeyboard.getKeys().get(2).getPrimaryCode());
    Assert.assertTrue(anyKeyboard.getKeys().get(2).showPreview);
    Assert.assertEquals(47, anyKeyboard.getKeys().get(3).getPrimaryCode());
    Assert.assertFalse(anyKeyboard.getKeys().get(3).showPreview);
  }

  @Test
  public void testTrueShowPreviewAtRoot() throws Exception {
    GenericKeyboard anyKeyboard =
        new GenericKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.keyboard_with_true_show_preview_at_root,
            R.xml.keyboard_with_true_show_preview_at_root,
            "test",
            "test",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    anyKeyboard.loadKeyboard(SIMPLE_KeyboardDimens, null, mBottomRow);

    Assert.assertTrue(anyKeyboard.showPreview);
    Assert.assertTrue(anyKeyboard.getKeys().get(0).showPreview);
    Assert.assertFalse(anyKeyboard.getKeys().get(1).showPreview);
    Assert.assertTrue(anyKeyboard.getKeys().get(2).showPreview);
    Assert.assertTrue(anyKeyboard.getKeys().get(3).showPreview);
  }

  @Test
  public void testNoShowPreviewAtRoot() throws Exception {
    GenericKeyboard anyKeyboard =
        new GenericKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.keyboard_with_no_show_preview_at_root,
            R.xml.keyboard_with_no_show_preview_at_root,
            "test",
            "test",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    anyKeyboard.loadKeyboard(SIMPLE_KeyboardDimens, null, mBottomRow);

    Assert.assertTrue(anyKeyboard.showPreview);
    Assert.assertTrue(anyKeyboard.getKeys().get(0).showPreview);
    Assert.assertFalse(anyKeyboard.getKeys().get(1).showPreview);
    Assert.assertTrue(anyKeyboard.getKeys().get(2).showPreview);
    Assert.assertTrue(anyKeyboard.getKeys().get(3).showPreview);
  }
}
