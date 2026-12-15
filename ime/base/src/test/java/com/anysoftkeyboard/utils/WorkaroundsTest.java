package com.anysoftkeyboard.utils;

import com.anysoftkeyboard.AnySoftKeyboardPlainTestRunner;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AnySoftKeyboardPlainTestRunner.class)
public class WorkaroundsTest {

  @Test
  public void testIsRightToLeftCharacter() {
    Assert.assertTrue(Workarounds.isRightToLeftCharacter('\u05D0')); // Hebrew Alef
    Assert.assertTrue(Workarounds.isRightToLeftCharacter('\u0627')); // Arabic Alef
    Assert.assertTrue(Workarounds.isRightToLeftCharacter('\u202B')); // RLE
    Assert.assertTrue(Workarounds.isRightToLeftCharacter('\u202E')); // RLO

    Assert.assertFalse(Workarounds.isRightToLeftCharacter('a'));
    Assert.assertFalse(Workarounds.isRightToLeftCharacter('Z'));
    Assert.assertFalse(Workarounds.isRightToLeftCharacter('1'));
    Assert.assertFalse(Workarounds.isRightToLeftCharacter(' '));
  }
}
