package com.anysoftkeyboard.keyboards;

import com.anysoftkeyboard.AnySoftKeyboardPlainTestRunner;
import com.anysoftkeyboard.api.KeyCodes;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AnySoftKeyboardPlainTestRunner.class)
public class CondenseTypeTest {

  @Test
  public void testFromKeyCodeMappings() {
    Assert.assertEquals(CondenseType.Split, CondenseType.fromKeyCode(KeyCodes.SPLIT_LAYOUT));
    Assert.assertEquals(CondenseType.None, CondenseType.fromKeyCode(KeyCodes.MERGE_LAYOUT));
    Assert.assertEquals(
        CondenseType.CompactToRight, CondenseType.fromKeyCode(KeyCodes.COMPACT_LAYOUT_TO_RIGHT));
    Assert.assertEquals(
        CondenseType.CompactToLeft, CondenseType.fromKeyCode(KeyCodes.COMPACT_LAYOUT_TO_LEFT));
  }

  @Test(expected = IllegalArgumentException.class)
  public void testFromKeyCodeThrowsOnUnknownCode() {
    CondenseType.fromKeyCode('a');
  }
}
