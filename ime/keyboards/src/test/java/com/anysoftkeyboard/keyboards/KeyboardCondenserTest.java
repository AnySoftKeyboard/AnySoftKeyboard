package com.anysoftkeyboard.keyboards;

import android.content.Context;
import com.anysoftkeyboard.AnySoftKeyboardPlainTestRunner;
import com.anysoftkeyboard.addons.AddOn;
import com.anysoftkeyboard.api.KeyCodes;
import java.util.ArrayList;
import java.util.List;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;

@RunWith(AnySoftKeyboardPlainTestRunner.class)
public class KeyboardCondenserTest {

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

  private List<Keyboard.Key> mKeys;
  private AnyKeyboard mKeyboard;
  private Keyboard.Row mRow;

  @Before
  public void setUp() {
    AddOn mockAddOn = Mockito.mock(AddOn.class);
    Mockito.doReturn(Mockito.mock(AddOn.AddOnResourceMapping.class))
        .when(mockAddOn)
        .getResourceMapping();
    Context mockContext = Mockito.mock(Context.class);

    mKeys = new ArrayList<>();
    mKeyboard =
        new AnyKeyboard(mockAddOn, mockContext, 0, Keyboard.KEYBOARD_ROW_MODE_NORMAL) {
          @Override
          public boolean isAlphabetKeyboard() {
            return true;
          }

          @Override
          public String getDefaultDictionaryLocale() {
            return "en";
          }

          @Override
          public char[] getSentenceSeparators() {
            return new char[0];
          }

          @Override
          public CharSequence getKeyboardName() {
            return "test";
          }

          @Override
          public int getKeyboardIconResId() {
            return 0;
          }

          @Override
          public String getKeyboardId() {
            return "test";
          }

          @Override
          public List<Key> getKeys() {
            return mKeys;
          }

          @Override
          public int getMinWidth() {
            return 200;
          }
        };
    mRow = new Keyboard.Row(mKeyboard);
  }

  private Keyboard.Key createKey(int code, int x, int y, int width) {
    AnyKeyboard.AnyKey key = new AnyKeyboard.AnyKey(mRow, TEST_DIMENS);
    key.mCodes = new int[] {code};
    key.x = x;
    key.y = y;
    key.width = width;
    key.height = 40;
    return key;
  }

  @Test
  public void testSplitCompactAndRestore() {
    Keyboard.Key leftKey = createKey('a', 0, 0, 50);
    Keyboard.Key spaceKey = createKey(KeyCodes.SPACE, 50, 0, 100);
    Keyboard.Key rightKey = createKey('b', 150, 0, 50);
    Keyboard.Key row2Left = createKey('c', 0, 46, 100);
    Keyboard.Key row2Right = createKey('d', 100, 46, 100);
    mKeys.add(leftKey);
    mKeys.add(spaceKey);
    mKeys.add(rightKey);
    mKeys.add(row2Left);
    mKeys.add(row2Right);

    KeyboardCondenser condenser = new KeyboardCondenser(mKeyboard, 0.8f, 0.6f);
    Assert.assertEquals(CondenseType.None, condenser.getCondenseType());

    // Same type as initial None is a no-op.
    Assert.assertFalse(condenser.setCondensedKeys(CondenseType.None, TEST_DIMENS));
    Assert.assertEquals(CondenseType.None, condenser.getCondenseType());

    // Split condenses keys and keeps them inside keyboard width.
    Assert.assertTrue(condenser.setCondensedKeys(CondenseType.Split, TEST_DIMENS));
    Assert.assertEquals(CondenseType.Split, condenser.getCondenseType());
    Assert.assertEquals(40, leftKey.width);
    Assert.assertEquals(40, rightKey.width);
    Assert.assertTrue(Keyboard.Key.getEndX(rightKey) <= 200);
    Assert.assertTrue(spaceKey.width < 100);

    // Re-applying Split is a no-op.
    Assert.assertFalse(condenser.setCondensedKeys(CondenseType.Split, TEST_DIMENS));
    Assert.assertEquals(CondenseType.Split, condenser.getCondenseType());

    // Switching to CompactToLeft uses edge factor.
    Assert.assertTrue(condenser.setCondensedKeys(CondenseType.CompactToLeft, TEST_DIMENS));
    Assert.assertEquals(CondenseType.CompactToLeft, condenser.getCondenseType());
    Assert.assertEquals(30, leftKey.width);
    Assert.assertEquals(60, row2Left.width);

    // Switching to CompactToRight pushes keys toward right edge.
    Assert.assertTrue(condenser.setCondensedKeys(CondenseType.CompactToRight, TEST_DIMENS));
    Assert.assertEquals(CondenseType.CompactToRight, condenser.getCondenseType());
    Assert.assertEquals(30, rightKey.width);
    Assert.assertTrue(leftKey.x > 0);

    // Restoring None puts all keys back to original geometry.
    Assert.assertTrue(condenser.setCondensedKeys(CondenseType.None, TEST_DIMENS));
    Assert.assertEquals(CondenseType.None, condenser.getCondenseType());
    Assert.assertEquals(0, leftKey.x);
    Assert.assertEquals(50, leftKey.width);
    Assert.assertEquals(50, spaceKey.x);
    Assert.assertEquals(100, spaceKey.width);
    Assert.assertEquals(150, rightKey.x);
    Assert.assertEquals(50, rightKey.width);
    Assert.assertEquals(0, row2Left.x);
    Assert.assertEquals(100, row2Left.width);
    Assert.assertEquals(100, row2Right.x);
    Assert.assertEquals(100, row2Right.width);
  }

  @Test
  public void testSkipsCondensingWhenFactorAboveThreshold() {
    mKeys.add(createKey('a', 0, 0, 100));
    KeyboardCondenser condenser = new KeyboardCondenser(mKeyboard, 0.98f, 0.98f);

    Assert.assertFalse(condenser.setCondensedKeys(CondenseType.Split, TEST_DIMENS));
    Assert.assertFalse(condenser.setCondensedKeys(CondenseType.CompactToLeft, TEST_DIMENS));
    Assert.assertEquals(CondenseType.None, condenser.getCondenseType());
    Assert.assertEquals(100, mKeys.get(0).width);
  }

  @Test(expected = IllegalStateException.class)
  public void testThrowsWhenKeyCountChangesBetweenCondenseCalls() {
    mKeys.add(createKey('a', 0, 0, 100));
    KeyboardCondenser condenser = new KeyboardCondenser(mKeyboard, 0.8f, 0.6f);

    Assert.assertTrue(condenser.setCondensedKeys(CondenseType.Split, TEST_DIMENS));
    mKeys.add(createKey('b', 100, 0, 100));
    condenser.setCondensedKeys(CondenseType.None, TEST_DIMENS);
  }
}
