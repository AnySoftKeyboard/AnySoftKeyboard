package com.anysoftkeyboard.keyboards;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;
import static com.anysoftkeyboard.keyboards.ExternalAnyKeyboardAppTest.SIMPLE_KeyboardDimens;

import android.content.Context;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.addons.AddOn;
import com.anysoftkeyboard.addons.DefaultAddOn;
import com.anysoftkeyboard.keyboardextensions.KeyboardExtension;
import com.menny.android.anysoftkeyboard.AnyApplication;
import com.menny.android.anysoftkeyboard.R;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class GenericKeyboardAppTest {

  private AddOn mDefaultAddOn;
  private Context mContext;
  private KeyboardExtension mTopRow;
  private KeyboardExtension mBottomRow;

  @Before
  public void setup() {
    mContext = getApplicationContext();
    mDefaultAddOn = new DefaultAddOn(mContext, mContext);
    mTopRow = AnyApplication.getTopRowFactory(mContext).getEnabledAddOn();
    mBottomRow = AnyApplication.getBottomRowFactory(mContext).getEnabledAddOn();
  }

  @Test
  public void testDoNotShowPasswordTopRow() {
    GenericKeyboard keyboard =
        new GenericKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.symbols,
            R.xml.symbols,
            "test",
            "test",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    keyboard.loadKeyboard(SIMPLE_KeyboardDimens, mTopRow, mBottomRow);

    Assert.assertEquals(-2, keyboard.getKeys().get(0).getPrimaryCode());

    keyboard =
        new GenericKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.symbols,
            R.xml.symbols,
            "test",
            "test",
            Keyboard.KEYBOARD_ROW_MODE_PASSWORD);
    keyboard.loadKeyboard(SIMPLE_KeyboardDimens, mTopRow, mBottomRow);

    Assert.assertEquals(-2, keyboard.getKeys().get(0).getPrimaryCode());
  }

  @Test
  public void testDoNotShowAlphabetScopedTopRowOnSymbolsKeyboard() {
    KeyboardExtension numberTopRow =
        AnyApplication.getTopRowFactory(mContext)
            .getAddOnById("1fae0220-ded6-11e0-9572-0800200c9a66");
    Assert.assertNotNull(numberTopRow);

    GenericKeyboard keyboard =
        new GenericKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.symbols,
            R.xml.symbols,
            "test",
            "test",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    keyboard.loadKeyboard(SIMPLE_KeyboardDimens, numberTopRow, mBottomRow);

    Assert.assertEquals(49, keyboard.getKeys().get(0).getPrimaryCode());
    Assert.assertEquals(33, keyboard.getKeys().get(10).getPrimaryCode());
  }
}
