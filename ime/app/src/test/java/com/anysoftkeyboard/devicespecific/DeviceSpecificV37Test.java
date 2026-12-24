package com.anysoftkeyboard.devicespecific;

import android.view.inputmethod.InputMethodSubtype;
import org.junit.Assert;
import org.junit.Test;
import org.mockito.Mockito;

public class DeviceSpecificV37Test {

  private static DeviceSpecificV37 createDeviceSpecific(
      InputMethodSubtype.InputMethodSubtypeBuilder mockBuilder) {
    return new DeviceSpecificV37() {
      @Override
      protected InputMethodSubtype.InputMethodSubtypeBuilder createSubtypeBuilder() {
        return mockBuilder;
      }
    };
  }

  @Test
  public void testSetsSubtypeShortLabelWhenLocaleNotEmpty() {
    final InputMethodSubtype.InputMethodSubtypeBuilder mockBuilder =
        Mockito.mock(InputMethodSubtype.InputMethodSubtypeBuilder.class, Mockito.RETURNS_SELF);
    final DeviceSpecificV37 deviceSpecific = createDeviceSpecific(mockBuilder);

    Assert.assertEquals("DeviceSpecificV37", deviceSpecific.getApiLevel());

    deviceSpecific.buildAndFillSubtypeBuilder("en", "id-en", "English");
    Mockito.verify(mockBuilder).setSubtypeLocale("en");
    Mockito.verify(mockBuilder).setLanguageTag("en");
    Mockito.verify(mockBuilder).setSubtypeNameOverride("English");
    Mockito.verify(mockBuilder).setSubtypeShortLabel("en");
  }

  @Test
  public void testDoesNotSetSubtypeShortLabelWhenLocaleEmpty() {
    final InputMethodSubtype.InputMethodSubtypeBuilder mockBuilder =
        Mockito.mock(InputMethodSubtype.InputMethodSubtypeBuilder.class, Mockito.RETURNS_SELF);
    final DeviceSpecificV37 deviceSpecific = createDeviceSpecific(mockBuilder);

    deviceSpecific.buildAndFillSubtypeBuilder("", "id-empty", "Empty");
    Mockito.verify(mockBuilder, Mockito.never()).setSubtypeShortLabel(Mockito.any());
  }
}
