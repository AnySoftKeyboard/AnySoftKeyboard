package com.anysoftkeyboard.keyboards;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;
import static java.util.Arrays.asList;

import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.addons.DefaultAddOn;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class PopupListKeyboardTest {
  @Test
  public void testEmptyCodes() {
    PopupListKeyboard keyboard =
        new PopupListKeyboard(
            new DefaultAddOn(getApplicationContext(), getApplicationContext()),
            getApplicationContext(),
            ExternalAnyKeyboardTest.SIMPLE_KeyboardDimens,
            asList("one", "two", "three"),
            asList("v-one", "v-two", "v-three"),
            "POP_KEYBOARD");
    Assert.assertEquals(3, keyboard.getKeys().size());
    for (int keyIndex = 0; keyIndex < keyboard.getKeys().size(); keyIndex++) {
      Assert.assertEquals(0, keyboard.getKeys().get(keyIndex).getCodeAtIndex(0, false));
    }

    for (int keyIndex = 0; keyIndex < keyboard.getKeys().size(); keyIndex++) {
      Assert.assertEquals(0, keyboard.getKeys().get(keyIndex).getCodeAtIndex(0, true));
    }

    Assert.assertEquals(
        Keyboard.EDGE_LEFT, keyboard.getKeys().get(0).edgeFlags & Keyboard.EDGE_LEFT);
    Assert.assertEquals(
        Keyboard.EDGE_RIGHT, keyboard.getKeys().get(2).edgeFlags & Keyboard.EDGE_RIGHT);
    Assert.assertTrue(keyboard.getMinWidth() > 0);
  }
}
