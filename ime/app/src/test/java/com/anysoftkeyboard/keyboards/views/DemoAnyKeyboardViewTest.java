package com.anysoftkeyboard.keyboards.views;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;

import android.view.View;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.keyboards.AnyKeyboard;
import com.anysoftkeyboard.keyboards.Keyboard;
import com.anysoftkeyboard.theme.KeyboardTheme;
import com.menny.android.anysoftkeyboard.AnyApplication;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class DemoAnyKeyboardViewTest {

  @Test
  public void testReusedViewLooksLikeNewViewAfterThemeChange() {
    final int cellWidth =
        getApplicationContext().getResources().getDisplayMetrics().widthPixels / 2;
    final KeyboardTheme enabledTheme =
        AnyApplication.getKeyboardThemeFactory(getApplicationContext()).getEnabledAddOn();
    final KeyboardTheme otherTheme =
        AnyApplication.getKeyboardThemeFactory(getApplicationContext()).getAllAddOns().stream()
            .filter(theme -> !theme.getId().equals(enabledTheme.getId()))
            .findFirst()
            .orElseThrow(AssertionError::new);

    final DemoAnyKeyboardView newView = new DemoAnyKeyboardView(getApplicationContext(), null);
    bind(newView, otherTheme, cellWidth);

    final DemoAnyKeyboardView reusedView = new DemoAnyKeyboardView(getApplicationContext(), null);
    bind(reusedView, enabledTheme, cellWidth);
    bind(reusedView, otherTheme, cellWidth);

    Assert.assertEquals(
        newView.getThemedKeyboardDimens().getKeyboardMaxWidth(),
        reusedView.getThemedKeyboardDimens().getKeyboardMaxWidth());
    Assert.assertEquals(newView.getKeyboardScale(), reusedView.getKeyboardScale(), 0.0001f);
    Assert.assertEquals(newView.getMeasuredHeight(), reusedView.getMeasuredHeight());
  }

  /** Same steps as the add-on browser takes when it binds a preview cell. */
  private static void bind(DemoAnyKeyboardView view, KeyboardTheme theme, int cellWidth) {
    view.setKeyboardTheme(theme);
    final AnyKeyboard keyboard =
        AnyApplication.getKeyboardFactory(getApplicationContext())
            .getEnabledAddOn()
            .createKeyboard(Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    keyboard.loadKeyboard(view.getThemedKeyboardDimens());
    view.setKeyboard(keyboard, null, null);
    view.measure(
        View.MeasureSpec.makeMeasureSpec(cellWidth, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
    view.layout(0, 0, view.getMeasuredWidth(), view.getMeasuredHeight());
  }
}
