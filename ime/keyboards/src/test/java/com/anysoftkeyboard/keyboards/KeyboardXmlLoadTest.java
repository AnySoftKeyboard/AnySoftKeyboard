package com.anysoftkeyboard.keyboards;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;

import android.content.Context;
import android.content.res.XmlResourceParser;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.addons.AddOn;
import com.anysoftkeyboard.addons.DefaultAddOn;
import com.anysoftkeyboard.api.KeyCodes;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class KeyboardXmlLoadTest {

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

  @Test
  public void testLoadKeyboardFromXmlNormalMode() {
    final Context context = getApplicationContext();
    final DefaultAddOn addOn = new DefaultAddOn(context, context);
    TestXmlKeyboard keyboard =
        new TestXmlKeyboard(
            addOn, context, R.xml.test_keyboard, Keyboard.KEYBOARD_ROW_MODE_NORMAL, 1.5f);
    keyboard.loadKeyboard(TEST_DIMENS);

    Assert.assertFalse(keyboard.autoCap);
    Assert.assertTrue(keyboard.showPreview);
    Assert.assertEquals(2, keyboard.getKeys().size());

    Keyboard.Key firstKey = keyboard.getKeys().get(0);
    Assert.assertEquals('a', firstKey.getPrimaryCode());
    Assert.assertEquals('b', firstKey.getMultiTapCode(1));
    Assert.assertEquals("a", firstKey.label.toString());
    Assert.assertEquals(60, firstKey.height); // 40 * 1.5
    Assert.assertTrue(firstKey.showPreview);

    Keyboard.Key shiftKey = keyboard.getKeys().get(1);
    Assert.assertEquals(KeyCodes.SHIFT, shiftKey.getPrimaryCode());
    Assert.assertTrue(shiftKey.modifier);
    Assert.assertFalse(shiftKey.showPreview);
    Assert.assertSame(shiftKey, keyboard.getShiftKey());
    Assert.assertEquals(1, keyboard.getModifierKeys().size());

    int[] nearest = keyboard.getNearestKeysIndices(10, 20);
    Assert.assertTrue(nearest.length > 0);
  }

  @Test
  public void testLoadKeyboardFiltersRowsByMode() {
    final Context context = getApplicationContext();
    final DefaultAddOn addOn = new DefaultAddOn(context, context);
    TestXmlKeyboard urlKeyboard =
        new TestXmlKeyboard(
            addOn, context, R.xml.test_keyboard, Keyboard.KEYBOARD_ROW_MODE_URL, 1.0f);
    urlKeyboard.loadKeyboard(TEST_DIMENS);

    Assert.assertEquals(1, urlKeyboard.getKeys().size());
    Assert.assertEquals('/', urlKeyboard.getKeys().get(0).getPrimaryCode());
    Assert.assertEquals(".com", urlKeyboard.getKeys().get(0).text.toString());
  }

  @Test
  public void testLoadSharedPopupXmlResources() {
    final Context context = getApplicationContext();
    final DefaultAddOn addOn = new DefaultAddOn(context, context);
    final int[] popupXmls = {
      R.xml.popup_domains,
      R.xml.ext_symbols,
      R.xml.popup_one_row,
      R.xml.popup_two_rows,
      R.xml.popup_three_rows
    };
    final int[] expectedCounts = {4, 40, 1, 2, 3};

    for (int i = 0; i < popupXmls.length; i++) {
      TestXmlKeyboard keyboard =
          new TestXmlKeyboard(
              addOn, context, popupXmls[i], Keyboard.KEYBOARD_ROW_MODE_NORMAL, 1.0f);
      keyboard.loadKeyboard(TEST_DIMENS);
      Assert.assertEquals(expectedCounts[i], keyboard.getKeys().size());
    }
  }

  @Test
  public void testCondenserLoadsResourcePercentages() {
    final Context context = getApplicationContext();
    final DefaultAddOn addOn = new DefaultAddOn(context, context);
    ExternalAnyKeyboard keyboard =
        new ExternalAnyKeyboard(
            addOn,
            context,
            R.xml.test_keyboard,
            R.xml.test_keyboard,
            "test",
            0,
            0,
            "en",
            "",
            "",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    keyboard.loadKeyboard(TEST_DIMENS);
    int originalWidth = keyboard.getKeys().get(0).width;

    KeyboardCondenser condenser = new KeyboardCondenser(context, keyboard);
    Assert.assertTrue(condenser.setCondensedKeys(CondenseType.Split, TEST_DIMENS));
    Assert.assertTrue(keyboard.getKeys().get(0).width < originalWidth);
    Assert.assertTrue(condenser.setCondensedKeys(CondenseType.None, TEST_DIMENS));
    Assert.assertEquals(originalWidth, keyboard.getKeys().get(0).width);
  }

  @Test
  public void testAnyKeyboardExposesCondenseType() {
    final Context context = getApplicationContext();
    final DefaultAddOn addOn = new DefaultAddOn(context, context);
    ExternalAnyKeyboard keyboard =
        new ExternalAnyKeyboard(
            addOn,
            context,
            R.xml.test_keyboard,
            R.xml.test_keyboard,
            "test",
            0,
            0,
            "en",
            "",
            "",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    keyboard.loadKeyboard(TEST_DIMENS);

    Assert.assertEquals(CondenseType.None, keyboard.getCondenseType());
    for (CondenseType type :
        new CondenseType[] {
          CondenseType.Split,
          CondenseType.CompactToLeft,
          CondenseType.CompactToRight,
          CondenseType.None
        }) {
      keyboard.setCondensedKeys(type);
      Assert.assertEquals(type, keyboard.getCondenseType());
    }
  }

  private static class TestXmlKeyboard extends Keyboard {
    TestXmlKeyboard(
        AddOn keyboardAddOn,
        Context askContext,
        int xmlLayoutResId,
        int modeId,
        float heightFactor) {
      super(keyboardAddOn, askContext, xmlLayoutResId, modeId, heightFactor);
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
      return new Key(resourceMapping, keyboardContext, parent, keyboardDimens, x, y, parser) {};
    }
  }
}
