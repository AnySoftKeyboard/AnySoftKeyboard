package com.anysoftkeyboard.keyboards;

import android.content.Context;
import android.content.res.XmlResourceParser;
import com.anysoftkeyboard.AnySoftKeyboardPlainTestRunner;
import com.anysoftkeyboard.addons.AddOn;
import com.anysoftkeyboard.api.KeyCodes;
import com.anysoftkeyboard.keyboards.views.KeyDrawableStateProvider;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;

@RunWith(AnySoftKeyboardPlainTestRunner.class)
public class KeyboardTest {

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
  public void testGetPrefKeyForEnabledRowMode() {
    Assert.assertEquals(
        R.string.settings_key_support_keyboard_type_state_row_type_2,
        Keyboard.getPrefKeyForEnabledRowMode(Keyboard.KEYBOARD_ROW_MODE_IM));
    Assert.assertEquals(
        R.string.settings_key_support_keyboard_type_state_row_type_3,
        Keyboard.getPrefKeyForEnabledRowMode(Keyboard.KEYBOARD_ROW_MODE_URL));
    Assert.assertEquals(
        R.string.settings_key_support_keyboard_type_state_row_type_4,
        Keyboard.getPrefKeyForEnabledRowMode(Keyboard.KEYBOARD_ROW_MODE_EMAIL));
    Assert.assertEquals(
        R.string.settings_key_support_keyboard_type_state_row_type_5,
        Keyboard.getPrefKeyForEnabledRowMode(Keyboard.KEYBOARD_ROW_MODE_PASSWORD));
  }

  @Test(expected = RuntimeException.class)
  public void testGetPrefKeyForEnabledRowModeRejectsNormal() {
    Keyboard.getPrefKeyForEnabledRowMode(Keyboard.KEYBOARD_ROW_MODE_NORMAL);
  }

  @Test(expected = RuntimeException.class)
  public void testGetPrefKeyForEnabledRowModeRejectsNone() {
    Keyboard.getPrefKeyForEnabledRowMode(Keyboard.KEYBOARD_ROW_MODE_NONE);
  }

  @Test
  public void testRowIsValidForMode() {
    TestKeyboard keyboard =
        new TestKeyboard(mMockAddOn, mMockContext, Keyboard.KEYBOARD_ROW_MODE_IM);
    Keyboard.Row row = new Keyboard.Row(keyboard);
    row.mode = Keyboard.KEYBOARD_ROW_MODE_NONE;
    Assert.assertTrue(row.isRowValidForMode(Keyboard.KEYBOARD_ROW_MODE_NORMAL));
    Assert.assertTrue(row.isRowValidForMode(Keyboard.KEYBOARD_ROW_MODE_IM));

    row.mode = Keyboard.KEYBOARD_ROW_MODE_IM;
    Assert.assertTrue(row.isRowValidForMode(Keyboard.KEYBOARD_ROW_MODE_IM));
    Assert.assertFalse(row.isRowValidForMode(Keyboard.KEYBOARD_ROW_MODE_URL));
  }

  @Test
  public void testKeyGeometryStateAndMultiTap() {
    TestKeyboard keyboard =
        new TestKeyboard(mMockAddOn, mMockContext, Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    Keyboard.Row row = new Keyboard.Row(keyboard);
    TestKey key = new TestKey(row, TEST_DIMENS);
    key.x = 10;
    key.y = 20;
    key.width = 40;
    key.height = 30;
    key.gap = 4;
    key.edgeFlags = Keyboard.EDGE_LEFT | Keyboard.EDGE_TOP;

    Assert.assertEquals(30, Keyboard.Key.getCenterX(key));
    Assert.assertEquals(50, Keyboard.Key.getEndX(key));
    Assert.assertEquals(35, Keyboard.Key.getCenterY(key));
    Assert.assertEquals(50, Keyboard.Key.getEndY(key));

    Assert.assertTrue(key.isInside(25, 30));
    Assert.assertTrue(key.isInside(0, 0)); // left & top edge extend to 0
    Assert.assertFalse(key.isInside(55, 30)); // right edge is not set
    Assert.assertFalse(key.isInside(25, 55)); // bottom edge is not set

    Assert.assertEquals(0, key.squaredDistanceFrom(25, 30));
    Assert.assertEquals(25, key.squaredDistanceFrom(55, 30));
    Assert.assertEquals(16, key.squaredDistanceFrom(25, 54));

    KeyDrawableStateProvider provider = new KeyDrawableStateProvider(1, 2, 3, 4, 5);
    Assert.assertArrayEquals(provider.KEY_STATE_NORMAL, key.getCurrentDrawableState(provider));
    key.onPressed();
    Assert.assertArrayEquals(provider.KEY_STATE_PRESSED, key.getCurrentDrawableState(provider));
    key.onReleased();
    Assert.assertArrayEquals(provider.KEY_STATE_NORMAL, key.getCurrentDrawableState(provider));

    Assert.assertEquals(0, key.getPrimaryCode());
    Assert.assertEquals(0, key.getCodesCount());
    Assert.assertEquals(KeyCodes.SPACE, key.getMultiTapCode(0));

    key.setCodes(new int[] {'a', 'b', 'c'});
    Assert.assertEquals('a', key.getPrimaryCode());
    Assert.assertEquals(3, key.getCodesCount());
    Assert.assertEquals('a', key.getCodeAtIndex(0, false));
    Assert.assertEquals('b', key.getMultiTapCode(1));
    Assert.assertEquals('a', key.getMultiTapCode(3));
    Assert.assertEquals('a', key.getMultiTapCode(-1));

    keyboard.getKeys().add(key);
    keyboard.resetDimensions();
    Assert.assertEquals(54, keyboard.getMinWidth());
    Assert.assertEquals(50, keyboard.getHeight());

    Assert.assertTrue(keyboard.setShifted(true));
    Assert.assertTrue(keyboard.isShifted());
    Assert.assertFalse(keyboard.setShifted(true));

    Assert.assertArrayEquals(new int[0], keyboard.getNearestKeysIndices(-1, 10));
    Assert.assertArrayEquals(new int[0], keyboard.getNearestKeysIndices(10, 50));
  }

  private static class TestKeyboard extends Keyboard {
    TestKeyboard(AddOn addOn, Context context, int mode) {
      super(addOn, context, 0, mode, 1.0f);
    }

    @Override
    protected Key createKeyFromXml(
        AddOn.AddOnResourceMapping resourceMapping,
        Context askContext,
        Context keyboardContext,
        Row parent,
        KeyboardDimens keyboardDimens,
        int x,
        int y,
        XmlResourceParser parser) {
      return new TestKey(parent, keyboardDimens);
    }
  }

  private static class TestKey extends Keyboard.Key {
    TestKey(Keyboard.Row parent, KeyboardDimens dimens) {
      super(parent, dimens);
    }

    void setCodes(int[] codes) {
      mCodes = codes;
    }
  }
}
