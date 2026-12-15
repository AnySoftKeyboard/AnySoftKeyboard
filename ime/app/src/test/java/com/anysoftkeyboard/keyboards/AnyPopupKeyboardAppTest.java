package com.anysoftkeyboard.keyboards;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;
import static com.anysoftkeyboard.keyboards.ExternalAnyKeyboardAppTest.SIMPLE_KeyboardDimens;

import android.os.Build;
import androidx.annotation.NonNull;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.MyShadowPaint;
import com.anysoftkeyboard.addons.DefaultAddOn;
import com.anysoftkeyboard.utils.EmojiUtils;
import com.menny.android.anysoftkeyboard.R;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
@Config(shadows = MyShadowPaint.class)
public class AnyPopupKeyboardAppTest {

  @NonNull
  private AnyPopupKeyboard createAnyPopupKeyboard(
      int keyboardResId, EmojiUtils.SkinTone skinTone, EmojiUtils.Gender gender) {
    return new AnyPopupKeyboard(
        new DefaultAddOn(getApplicationContext(), getApplicationContext()),
        getApplicationContext(),
        keyboardResId,
        SIMPLE_KeyboardDimens,
        "POP_KEYBOARD",
        skinTone,
        gender);
  }

  @Test
  public void testKeyboardResourceConstructor() throws Exception {
    AnyPopupKeyboard keyboard =
        createAnyPopupKeyboard(
            com.anysoftkeyboard.addons.quicktext.R.xml.quick_text_unicode_emoticons, null, null);
    Assert.assertEquals("POP_KEYBOARD", keyboard.getKeyboardName());

    Assert.assertEquals(98, keyboard.getKeys().size());
  }

  @Test
  @Config(sdk = Build.VERSION_CODES.M)
  public void testKeyboardResourceConstructorReadsTags() throws Exception {
    AnyPopupKeyboard keyboard =
        createAnyPopupKeyboard(
            com.anysoftkeyboard.addons.quicktext.R.xml.quick_text_unicode_emoticons, null, null);

    Assert.assertArrayEquals(
        "face,grin".split(","),
        ((AnyKeyboard.AnyKey) keyboard.getKeys().get(0)).getKeyTags().toArray());
    Assert.assertArrayEquals(
        "eye,face,grin,smile".split(","),
        ((AnyKeyboard.AnyKey) keyboard.getKeys().get(1)).getKeyTags().toArray());
  }

  @Test
  @Config(sdk = Build.VERSION_CODES.N)
  public void testKeyboardResourceConstructorReadsTagsWithExtension() throws Exception {
    AnyPopupKeyboard keyboard =
        createAnyPopupKeyboard(
            com.anysoftkeyboard.addons.quicktext.R.xml.quick_text_unicode_emoticons, null, null);

    Assert.assertArrayEquals(
        "grinning,face,grinning_face".split(","),
        ((AnyKeyboard.AnyKey) keyboard.getKeys().get(0)).getKeyTags().toArray());
  }

  @Test
  public void testEmptyCodes() {
    AnyPopupKeyboard keyboard =
        createAnyPopupKeyboard(R.xml.keyboard_with_keys_with_no_codes, null, null);
    for (int keyIndex = 0; keyIndex < keyboard.getKeys().size(); keyIndex++) {
      Assert.assertEquals(0, keyboard.getKeys().get(keyIndex).getCodeAtIndex(0, false));
    }

    for (int keyIndex = 0; keyIndex < keyboard.getKeys().size(); keyIndex++) {
      Assert.assertEquals(0, keyboard.getKeys().get(keyIndex).getCodeAtIndex(0, true));
    }
  }

  @Test
  @Config(sdk = Build.VERSION_CODES.N)
  public void testKeyboardSwitchesSkinTone() throws Exception {
    AnyPopupKeyboard keyboardWithGeneric =
        createAnyPopupKeyboard(
            com.anysoftkeyboard.addons.quicktext.R.xml.quick_text_unicode_people, null, null);
    Assert.assertEquals("\uD83D\uDC85", keyboardWithGeneric.getKeys().get(1).text);
    Assert.assertEquals("\uD83D\uDC85", keyboardWithGeneric.getKeys().get(1).label);

    AnyPopupKeyboard keyboardWithSkinTone =
        createAnyPopupKeyboard(
            com.anysoftkeyboard.addons.quicktext.R.xml.quick_text_unicode_people,
            EmojiUtils.SkinTone.Fitzpatrick_2,
            null);

    Assert.assertEquals("\uD83D\uDC85\uD83C\uDFFB", keyboardWithSkinTone.getKeys().get(1).text);
    Assert.assertEquals("\uD83D\uDC85\uD83C\uDFFB", keyboardWithSkinTone.getKeys().get(1).label);
  }

  @Test
  @Config(sdk = Build.VERSION_CODES.N)
  public void testKeyboardWithGenderButNoSkinToneDoesNotCrash() throws Exception {
    AnyPopupKeyboard keyboardWithGender =
        createAnyPopupKeyboard(
            com.anysoftkeyboard.addons.quicktext.R.xml.quick_text_unicode_people,
            null,
            EmojiUtils.Gender.Woman);

    Assert.assertEquals("\uD83D\uDC85", keyboardWithGender.getKeys().get(1).text);
    Assert.assertEquals("\uD83D\uDC85", keyboardWithGender.getKeys().get(1).label);
  }

  @Test
  @Config(sdk = Build.VERSION_CODES.M)
  public void testHidesKeysWithNoGlyph() throws Exception {
    AnyPopupKeyboard keyboard =
        createAnyPopupKeyboard(
            com.anysoftkeyboard.addons.quicktext.R.xml.quick_text_unicode_people, null, null);

    MyShadowPaint.addStringWithoutGlyph(keyboard.getKeys().get(2).text.toString());

    keyboard =
        createAnyPopupKeyboard(
            com.anysoftkeyboard.addons.quicktext.R.xml.quick_text_unicode_people, null, null);

    Assert.assertTrue(keyboard.getKeys().get(0).width > 0);
    Assert.assertTrue(keyboard.getKeys().get(0).text.length() > 0);
    Assert.assertFalse(keyboard.getKeys().get(2).width > 0);
    Assert.assertEquals("", keyboard.getKeys().get(2).text);
  }

  @Test
  @Config(sdk = Build.VERSION_CODES.M)
  public void testDoesNotHideKeysWithJustText() throws Exception {
    MyShadowPaint.addStringWithoutGlyph("(* ^ ω ^) ");
    AnyPopupKeyboard keyboard =
        createAnyPopupKeyboard(
            com.anysoftkeyboard.addons.quicktext.R.xml.popup_kaomoji, null, null);
    Assert.assertEquals("(* ^ ω ^) ", keyboard.getKeys().get(0).text);
  }
}
