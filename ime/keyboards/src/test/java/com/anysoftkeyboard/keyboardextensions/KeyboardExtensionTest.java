package com.anysoftkeyboard.keyboardextensions;

import android.content.Context;
import com.anysoftkeyboard.AnySoftKeyboardPlainTestRunner;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;

@RunWith(AnySoftKeyboardPlainTestRunner.class)
public class KeyboardExtensionTest {

  private Context mMockContext;

  @Before
  public void setUp() {
    mMockContext = Mockito.mock(Context.class);
    Mockito.when(mMockContext.getPackageName()).thenReturn("com.example.test");
  }

  @Test
  public void testDefaultScopeConstructor() {
    KeyboardExtension extension =
        new KeyboardExtension(
            mMockContext,
            mMockContext,
            1,
            "ext_id",
            "Extension Name",
            42,
            KeyboardExtension.TYPE_TOP,
            "Description",
            false,
            3);

    Assert.assertEquals(42, extension.getKeyboardResId());
    Assert.assertEquals(KeyboardExtension.TYPE_TOP, extension.getExtensionType());
    Assert.assertEquals(KeyboardExtension.SCOPE_ANY, extension.getExtensionScope());
    Assert.assertTrue(extension.isCompatible(KeyboardExtension.SCOPE_ALPHABET));
    Assert.assertTrue(extension.isCompatible(KeyboardExtension.SCOPE_SYMBOLS));
  }

  @Test
  public void testScopedConstructorAndCompatibility() {
    KeyboardExtension alphabetExtension =
        new KeyboardExtension(
            mMockContext,
            mMockContext,
            1,
            "ext_alpha",
            "Alphabet Row",
            100,
            KeyboardExtension.TYPE_BOTTOM,
            KeyboardExtension.SCOPE_ALPHABET,
            "Alphabet only",
            true,
            5);

    Assert.assertEquals(100, alphabetExtension.getKeyboardResId());
    Assert.assertEquals(KeyboardExtension.TYPE_BOTTOM, alphabetExtension.getExtensionType());
    Assert.assertEquals(KeyboardExtension.SCOPE_ALPHABET, alphabetExtension.getExtensionScope());
    Assert.assertTrue(alphabetExtension.isCompatible(KeyboardExtension.SCOPE_ALPHABET));
    Assert.assertFalse(alphabetExtension.isCompatible(KeyboardExtension.SCOPE_SYMBOLS));
  }

  @Test
  public void testEnsureValidTypeAcceptsValidValues() {
    Assert.assertEquals(
        KeyboardExtension.TYPE_BOTTOM,
        KeyboardExtension.ensureValidType(KeyboardExtension.TYPE_BOTTOM));
    Assert.assertEquals(
        KeyboardExtension.TYPE_TOP, KeyboardExtension.ensureValidType(KeyboardExtension.TYPE_TOP));
    Assert.assertEquals(
        KeyboardExtension.TYPE_EXTENSION,
        KeyboardExtension.ensureValidType(KeyboardExtension.TYPE_EXTENSION));
  }

  @Test(expected = RuntimeException.class)
  public void testEnsureValidTypeRejectsInvalidValue() {
    KeyboardExtension.ensureValidType(999);
  }
}
