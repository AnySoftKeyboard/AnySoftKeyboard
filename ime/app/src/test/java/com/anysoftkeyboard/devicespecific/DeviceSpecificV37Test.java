package com.anysoftkeyboard.devicespecific;

import android.view.inputmethod.InputMethodSubtype;
import org.junit.Assert;
import org.junit.Test;
import org.mockito.Mockito;

public class DeviceSpecificV37Test {

  @Test
  public void testSetsSubtypeShortLabelWhenLocaleNotEmpty() {
    final InputMethodSubtype.InputMethodSubtypeBuilder mockBuilder =
        Mockito.mock(InputMethodSubtype.InputMethodSubtypeBuilder.class, Mockito.RETURNS_SELF);
    final DeviceSpecificV37 deviceSpecific =
        new DeviceSpecificV37() {
          @Override
          protected InputMethodSubtype.InputMethodSubtypeBuilder createSubtypeBuilder() {
            return mockBuilder;
          }
        };

    Assert.assertEquals("DeviceSpecificV37", deviceSpecific.getApiLevel());

    deviceSpecific.buildAndFillSubtypeBuilder("en", "id-en", "English");
    Mockito.verify(mockBuilder).setSubtypeLocale("en");
    Mockito.verify(mockBuilder).setLanguageTag("en");
    Mockito.verify(mockBuilder).setSubtypeNameOverride("English");
    Mockito.verify(mockBuilder).setSubtypeShortLabel("en");

    Mockito.reset(mockBuilder);
    Mockito.doReturn(mockBuilder).when(mockBuilder).setSubtypeNameResId(Mockito.anyInt());
    Mockito.doReturn(mockBuilder).when(mockBuilder).setSubtypeId(Mockito.anyInt());
    Mockito.doReturn(mockBuilder).when(mockBuilder).setIsAsciiCapable(Mockito.anyBoolean());
    Mockito.doReturn(mockBuilder).when(mockBuilder).setSubtypeLocale(Mockito.any());
    Mockito.doReturn(mockBuilder).when(mockBuilder).setSubtypeMode(Mockito.any());
    Mockito.doReturn(mockBuilder).when(mockBuilder).setSubtypeExtraValue(Mockito.any());
    Mockito.doReturn(mockBuilder).when(mockBuilder).setLanguageTag(Mockito.any());
    Mockito.doReturn(mockBuilder).when(mockBuilder).setSubtypeNameOverride(Mockito.any());

    deviceSpecific.buildAndFillSubtypeBuilder("", "id-empty", "Empty");
    Mockito.verify(mockBuilder, Mockito.never()).setSubtypeShortLabel(Mockito.any());
  }
}
