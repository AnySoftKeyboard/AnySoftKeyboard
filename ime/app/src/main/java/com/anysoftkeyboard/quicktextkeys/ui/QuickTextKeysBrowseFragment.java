package com.anysoftkeyboard.quicktextkeys.ui;

import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.ItemTouchHelper;
import com.anysoftkeyboard.addons.AddOnsFactory;
import com.anysoftkeyboard.keyboards.AnyKeyboard;
import com.anysoftkeyboard.keyboards.AnyPopupKeyboard;
import com.anysoftkeyboard.keyboards.Keyboard;
import com.anysoftkeyboard.keyboards.KeyboardAddOnAndBuilder;
import com.anysoftkeyboard.keyboards.PopupListKeyboard;
import com.anysoftkeyboard.keyboards.views.DemoAnyKeyboardView;
import com.anysoftkeyboard.quicktextkeys.QuickTextKey;
import com.anysoftkeyboard.ui.settings.AbstractAddOnsBrowserFragment;
import com.menny.android.anysoftkeyboard.AnyApplication;
import com.menny.android.anysoftkeyboard.R;

public class QuickTextKeysBrowseFragment extends AbstractAddOnsBrowserFragment<QuickTextKey> {

  private DefaultSkinTonePrefTracker mSkinToneTracker;
  private DefaultGenderPrefTracker mGenderTracker;

  public QuickTextKeysBrowseFragment() {
    super(
        "QuickKey",
        R.string.quick_text_keys_order,
        false,
        false,
        true,
        ItemTouchHelper.UP | ItemTouchHelper.DOWN | ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT);
  }

  @Override
  public void onCreate(@Nullable Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);

    mSkinToneTracker = new DefaultSkinTonePrefTracker(AnyApplication.prefs(requireContext()));
    mGenderTracker = new DefaultGenderPrefTracker(AnyApplication.prefs(requireContext()));
  }

  @Override
  public void onDestroy() {
    mSkinToneTracker.dispose();
    mGenderTracker.dispose();
    super.onDestroy();
  }

  @NonNull
  @Override
  protected AddOnsFactory<QuickTextKey> getAddOnFactory() {
    return AnyApplication.getQuickTextKeyFactory(requireContext());
  }

  @Override
  protected void onTweaksOptionSelected() {
    Navigation.findNavController(requireView())
        .navigate(
            QuickTextKeysBrowseFragmentDirections
                .actionQuickTextKeysBrowseFragmentToQuickTextSettingsFragment());
  }

  @Override
  protected void applyAddOnToDemoKeyboardView(
      @NonNull QuickTextKey addOn, @NonNull DemoAnyKeyboardView demoKeyboardView) {
    AnyKeyboard keyboard;
    final AnyKeyboard.KeyboardAddOnProvider addOnProvider =
        KeyboardAddOnAndBuilder.createKeyboardAddOnProvider(requireContext());
    if (addOn.isPopupKeyboardUsed()) {
      keyboard =
          new AnyPopupKeyboard(
              addOn,
              requireContext(),
              addOn.getPopupKeyboardResId(),
              demoKeyboardView.getThemedKeyboardDimens(),
              addOn.getName(),
              mSkinToneTracker.getDefaultSkinTone(),
              mGenderTracker.getDefaultGender(),
              addOnProvider);
    } else {
      keyboard =
          new PopupListKeyboard(
              addOn,
              requireContext(),
              demoKeyboardView.getThemedKeyboardDimens(),
              addOn.getPopupListNames(),
              addOn.getPopupListValues(),
              addOn.getName(),
              addOnProvider);
    }
    keyboard.loadKeyboard(demoKeyboardView.getThemedKeyboardDimens());
    demoKeyboardView.setKeyboard(keyboard, null, null);

    final int keyboardViewMaxWidth =
        demoKeyboardView.getThemedKeyboardDimens().getKeyboardMaxWidth();
    if (keyboard.getMinWidth() > keyboardViewMaxWidth) {
      // fixing up the keyboard, so it will fit nicely in the width
      int currentY = 0;
      int xSub = 0;
      int rowsShown = 0;
      final int maxRowsToShow = 2;
      for (Keyboard.Key key : keyboard.getKeys()) {
        key.y = currentY;
        key.x -= xSub;
        if (Keyboard.Key.getEndX(key) > keyboardViewMaxWidth) {
          if (rowsShown < maxRowsToShow) {
            rowsShown++;
            currentY += key.height;
            xSub += key.x;
            key.y = currentY;
            key.x = 0;
          } else {
            break; // only showing maxRowsToShow rows
          }
        }
      }
      keyboard.resetDimensions();
    }
  }

  @Nullable
  @Override
  protected String getMarketSearchKeyword() {
    return "quick key";
  }

  @Override
  protected int getMarketSearchTitle() {
    return R.string.search_market_for_quick_key_addons;
  }
}
