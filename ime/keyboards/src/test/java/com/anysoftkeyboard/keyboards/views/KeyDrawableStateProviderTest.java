package com.anysoftkeyboard.keyboards.views;

import com.anysoftkeyboard.AnySoftKeyboardPlainTestRunner;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AnySoftKeyboardPlainTestRunner.class)
public class KeyDrawableStateProviderTest {

  @Test
  public void testDrawableStates() {
    KeyDrawableStateProvider provider = new KeyDrawableStateProvider(11, 22, 33, 44, 55);

    Assert.assertArrayEquals(new int[] {}, provider.KEY_STATE_NORMAL);
    Assert.assertArrayEquals(new int[] {android.R.attr.state_pressed}, provider.KEY_STATE_PRESSED);
    Assert.assertArrayEquals(new int[] {11}, provider.KEY_STATE_FUNCTIONAL_NORMAL);
    Assert.assertArrayEquals(
        new int[] {11, android.R.attr.state_pressed}, provider.KEY_STATE_FUNCTIONAL_PRESSED);

    Assert.assertArrayEquals(new int[] {}, provider.DRAWABLE_STATE_MODIFIER_NORMAL);
    Assert.assertArrayEquals(
        new int[] {android.R.attr.state_pressed}, provider.DRAWABLE_STATE_MODIFIER_PRESSED);
    Assert.assertArrayEquals(
        new int[] {android.R.attr.state_checked}, provider.DRAWABLE_STATE_MODIFIER_LOCKED);

    Assert.assertArrayEquals(new int[] {}, provider.DRAWABLE_STATE_ACTION_NORMAL);
    Assert.assertArrayEquals(new int[] {33}, provider.DRAWABLE_STATE_ACTION_DONE);
    Assert.assertArrayEquals(new int[] {44}, provider.DRAWABLE_STATE_ACTION_SEARCH);
    Assert.assertArrayEquals(new int[] {55}, provider.DRAWABLE_STATE_ACTION_GO);

    Assert.assertArrayEquals(new int[] {22}, provider.KEY_STATE_ACTION_NORMAL);
    Assert.assertArrayEquals(
        new int[] {22, android.R.attr.state_pressed}, provider.KEY_STATE_ACTION_PRESSED);
  }
}
