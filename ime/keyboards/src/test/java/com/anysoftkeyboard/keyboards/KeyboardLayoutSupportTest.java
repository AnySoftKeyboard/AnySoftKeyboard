package com.anysoftkeyboard.keyboards;

import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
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
    Assert.assertArrayEquals(new int[] {99, 100}, KeyboardLayoutSupport.parseCSV("99,,bad,100,"));
  }

  @Test
  public void testGetKeyCodesFromTypedArray() {
    TypedArray typedArray = Mockito.mock(TypedArray.class);
    Mockito.doReturn(null).when(typedArray).peekValue(0);
    Assert.assertArrayEquals(
        new int[0], KeyboardLayoutSupport.getKeyCodesFromTypedArray(typedArray, 0));

    TypedValue intValue = new TypedValue();
    intValue.type = TypedValue.TYPE_INT_DEC;
    intValue.data = 65;
    Mockito.doReturn(intValue).when(typedArray).peekValue(1);
    Assert.assertArrayEquals(
        new int[] {65}, KeyboardLayoutSupport.getKeyCodesFromTypedArray(typedArray, 1));

    TypedValue hexValue = new TypedValue();
    hexValue.type = TypedValue.TYPE_INT_HEX;
    hexValue.data = 0x20;
    Mockito.doReturn(hexValue).when(typedArray).peekValue(2);
    Assert.assertArrayEquals(
        new int[] {0x20}, KeyboardLayoutSupport.getKeyCodesFromTypedArray(typedArray, 2));

    TypedValue stringValue = Mockito.spy(new TypedValue());
    stringValue.type = TypedValue.TYPE_STRING;
    Mockito.doReturn("a,98").when(stringValue).coerceToString();
    Mockito.doReturn(stringValue).when(typedArray).peekValue(3);
    Assert.assertArrayEquals(
        new int[] {'a', 98}, KeyboardLayoutSupport.getKeyCodesFromTypedArray(typedArray, 3));

    TypedValue nullStringValue = Mockito.spy(new TypedValue());
    nullStringValue.type = TypedValue.TYPE_STRING;
    Mockito.doReturn(null).when(nullStringValue).coerceToString();
    Mockito.doReturn(nullStringValue).when(typedArray).peekValue(4);
    Assert.assertArrayEquals(
        new int[0], KeyboardLayoutSupport.getKeyCodesFromTypedArray(typedArray, 4));

    TypedValue unknownValue = new TypedValue();
    unknownValue.type = TypedValue.TYPE_FLOAT;
    Mockito.doReturn(unknownValue).when(typedArray).peekValue(5);
    Assert.assertArrayEquals(
        new int[0], KeyboardLayoutSupport.getKeyCodesFromTypedArray(typedArray, 5));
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
