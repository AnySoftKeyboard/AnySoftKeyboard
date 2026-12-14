package com.anysoftkeyboard.keyboards;

import android.graphics.drawable.Drawable;
import com.anysoftkeyboard.AnySoftKeyboardPlainTestRunner;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;

@RunWith(AnySoftKeyboardPlainTestRunner.class)
public class KeyboardLayoutSupportTest {

  private static final KeyboardDimens TEST_DIMENS =
      new KeyboardDimens() {
        @Override
        public int getKeyboardMaxWidth() {
          return 400;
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
          return 60;
        }

        @Override
        public float getPaddingBottom() {
          return 0;
        }
      };

  @Test
  public void testGetKeyHeightFromHeightCode() {
    Assert.assertEquals(
        40, KeyboardLayoutSupport.getKeyHeightFromHeightCode(TEST_DIMENS, -1, 1.0f));
    Assert.assertEquals(
        30, KeyboardLayoutSupport.getKeyHeightFromHeightCode(TEST_DIMENS, -2, 1.0f));
    Assert.assertEquals(
        60, KeyboardLayoutSupport.getKeyHeightFromHeightCode(TEST_DIMENS, -3, 1.0f));
    Assert.assertEquals(
        25, KeyboardLayoutSupport.getKeyHeightFromHeightCode(TEST_DIMENS, 25, 1.0f));
    Assert.assertEquals(
        40, KeyboardLayoutSupport.getKeyHeightFromHeightCode(TEST_DIMENS, -99, 1.0f));
    Assert.assertEquals(
        60, KeyboardLayoutSupport.getKeyHeightFromHeightCode(TEST_DIMENS, -1, 1.5f));
  }

  @Test
  public void testParseCSV() {
    Assert.assertArrayEquals(new int[0], KeyboardLayoutSupport.parseCSV(""));
    Assert.assertArrayEquals(new int[] {'a'}, KeyboardLayoutSupport.parseCSV("a"));
    Assert.assertArrayEquals(new int[] {99, 100, -5}, KeyboardLayoutSupport.parseCSV("99,100,-5"));
    Assert.assertArrayEquals(new int[] {'p', 'a', 'b'}, KeyboardLayoutSupport.parseCSV("p,a,b"));
  }

  @Test
  public void testUpdateDrawableBounds() {
    KeyboardLayoutSupport.updateDrawableBounds(null);

    Drawable drawable = Mockito.mock(Drawable.class);
    Mockito.doReturn(24).when(drawable).getIntrinsicWidth();
    Mockito.doReturn(32).when(drawable).getIntrinsicHeight();

    KeyboardLayoutSupport.updateDrawableBounds(drawable);
    Mockito.verify(drawable).setBounds(0, 0, 24, 32);
  }
}
