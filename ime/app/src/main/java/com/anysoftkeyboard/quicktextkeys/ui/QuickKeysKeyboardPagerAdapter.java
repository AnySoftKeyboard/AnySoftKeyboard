package com.anysoftkeyboard.quicktextkeys.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.viewpager.widget.PagerAdapter;
import com.anysoftkeyboard.addons.DefaultAddOn;
import com.anysoftkeyboard.keyboards.AnyKeyboard;
import com.anysoftkeyboard.keyboards.AnyPopupKeyboard;
import com.anysoftkeyboard.keyboards.Keyboard;
import com.anysoftkeyboard.keyboards.KeyboardAddOnAndBuilder;
import com.anysoftkeyboard.keyboards.PopupListKeyboard;
import com.anysoftkeyboard.keyboards.views.AnyKeyboardViewWithMiniKeyboard;
import com.anysoftkeyboard.keyboards.views.OnKeyboardActionListener;
import com.anysoftkeyboard.keyboards.views.QuickKeysKeyboardView;
import com.anysoftkeyboard.overlay.OverlayData;
import com.anysoftkeyboard.overlay.OverlayDataImpl;
import com.anysoftkeyboard.quicktextkeys.HistoryQuickTextKey;
import com.anysoftkeyboard.quicktextkeys.QuickTextKey;
import com.anysoftkeyboard.theme.KeyboardTheme;
import com.menny.android.anysoftkeyboard.R;
import java.util.List;
import net.evendanan.pixel.ScrollViewWithDisable;
import net.evendanan.pixel.ViewPagerWithDisable;

/*package*/ class QuickKeysKeyboardPagerAdapter extends PagerAdapter {

  @NonNull private final Context mContext;
  @NonNull private final OnKeyboardActionListener mKeyboardActionListener;
  @NonNull private final LayoutInflater mLayoutInflater;
  @NonNull private final AnyPopupKeyboard[] mPopupKeyboards;
  @NonNull private final boolean[] mIsAutoFitKeyboards;
  @NonNull private final QuickTextKey[] mAddOns;
  private final DefaultAddOn mDefaultLocalAddOn;
  private final ViewPagerWithDisable mViewPager;
  private final DefaultSkinTonePrefTracker mDefaultSkinTonePrefTracker;
  private final DefaultGenderPrefTracker mDefaultGenderPrefTracker;
  private KeyboardTheme mKeyboardTheme;
  @Nullable private ColorStateList mKeyTextColor;
  @NonNull private OverlayData mOverlayData = new OverlayDataImpl();
  private int mBottomPadding;

  public QuickKeysKeyboardPagerAdapter(
      @NonNull Context context,
      @NonNull ViewPagerWithDisable ownerPager,
      @NonNull List<QuickTextKey> keyAddOns,
      @NonNull OnKeyboardActionListener keyboardActionListener,
      @NonNull DefaultSkinTonePrefTracker defaultSkinTonePrefTracker,
      @NonNull DefaultGenderPrefTracker defaultGenderPrefTracker,
      @NonNull KeyboardTheme keyboardTheme,
      int bottomPadding) {
    this(
        context,
        ownerPager,
        keyAddOns,
        keyboardActionListener,
        defaultSkinTonePrefTracker,
        defaultGenderPrefTracker,
        keyboardTheme,
        null,
        bottomPadding);
  }

  public QuickKeysKeyboardPagerAdapter(
      @NonNull Context context,
      @NonNull ViewPagerWithDisable ownerPager,
      @NonNull List<QuickTextKey> keyAddOns,
      @NonNull OnKeyboardActionListener keyboardActionListener,
      @NonNull DefaultSkinTonePrefTracker defaultSkinTonePrefTracker,
      @NonNull DefaultGenderPrefTracker defaultGenderPrefTracker,
      @NonNull KeyboardTheme keyboardTheme,
      @Nullable ColorStateList keyTextColor,
      int bottomPadding) {
    mViewPager = ownerPager;
    mDefaultLocalAddOn = new DefaultAddOn(context, context);
    mContext = context;
    mKeyboardActionListener = keyboardActionListener;
    mAddOns = keyAddOns.toArray(new QuickTextKey[0]);
    mPopupKeyboards = new AnyPopupKeyboard[mAddOns.length];
    mIsAutoFitKeyboards = new boolean[mAddOns.length];
    mLayoutInflater = LayoutInflater.from(context);
    mDefaultSkinTonePrefTracker = defaultSkinTonePrefTracker;
    mDefaultGenderPrefTracker = defaultGenderPrefTracker;
    mKeyboardTheme = keyboardTheme;
    mKeyTextColor = keyTextColor;
    mBottomPadding = bottomPadding;
  }

  @Override
  public int getCount() {
    return mPopupKeyboards.length;
  }

  @NonNull
  @Override
  public Object instantiateItem(@NonNull ViewGroup container, int position) {
    View root =
        mLayoutInflater.inflate(R.layout.quick_text_popup_autorowkeyboard_view, container, false);
    ScrollViewWithDisable scrollViewWithDisable =
        root.findViewById(R.id.scroll_root_for_quick_test_keyboard);
    scrollViewWithDisable.setPadding(
        scrollViewWithDisable.getPaddingLeft(),
        scrollViewWithDisable.getPaddingTop(),
        scrollViewWithDisable.getPaddingRight(),
        scrollViewWithDisable.getPaddingBottom() + mBottomPadding);
    container.addView(root);

    final QuickKeysKeyboardView keyboardView = root.findViewById(R.id.keys_container);
    keyboardView.setKeyboardTheme(mKeyboardTheme);
    if (mKeyTextColor != null) {
      keyboardView.setKeyTextColor(mKeyTextColor);
    }
    keyboardView.setThemeOverlay(mOverlayData);
    keyboardView.setOnPopupShownListener(
        new PopupKeyboardShownHandler(mViewPager, scrollViewWithDisable));
    keyboardView.setOnKeyboardActionListener(mKeyboardActionListener);
    QuickTextKey addOn = mAddOns[position];
    AnyPopupKeyboard keyboard = mPopupKeyboards[position];
    if (keyboard == null || position == 0 /*ALWAYS re-create history, in case it has changed*/) {
      final AnyKeyboard.KeyboardAddOnProvider addOnProvider =
          KeyboardAddOnAndBuilder.createKeyboardAddOnProvider(mContext);
      if (addOn.isPopupKeyboardUsed()) {
        keyboard =
            new AnyPopupKeyboard(
                addOn,
                mContext,
                addOn.getPopupKeyboardResId(),
                keyboardView.getThemedKeyboardDimens(),
                addOn.getName(),
                mDefaultSkinTonePrefTracker.getDefaultSkinTone(),
                mDefaultGenderPrefTracker.getDefaultGender(),
                addOnProvider);
      } else {
        keyboard =
            new PopupListKeyboard(
                mDefaultLocalAddOn,
                mContext,
                keyboardView.getThemedKeyboardDimens(),
                addOn.getPopupListNames(),
                addOn.getPopupListValues(),
                addOn.getName(),
                addOnProvider);
      }
      mPopupKeyboards[position] = keyboard;
      final int keyboardViewMaxWidth = keyboardView.getThemedKeyboardDimens().getKeyboardMaxWidth();
      mIsAutoFitKeyboards[position] =
          keyboard.getMinWidth() > keyboardViewMaxWidth || addOn instanceof HistoryQuickTextKey;
      if (mIsAutoFitKeyboards[position]) {
        // fixing up the keyboard, so it will fit nicely in the width
        int currentY = 0;
        int xSub = 0;
        for (Keyboard.Key key : keyboard.getKeys()) {
          key.y = currentY;
          key.x -= xSub;
          if (Keyboard.Key.getEndX(key) > keyboardViewMaxWidth) {
            currentY += key.height;
            xSub += key.x;
            key.y = currentY;
            key.x = 0;
          }
        }
        keyboard.resetDimensions();
      }
    }
    keyboardView.setKeyboard(keyboard);
    return root;
  }

  @Override
  public void destroyItem(ViewGroup container, int position, Object object) {
    View view = (View) object;
    container.removeView(view);
  }

  @Override
  public CharSequence getPageTitle(int position) {
    QuickTextKey key = mAddOns[position];
    return mContext
        .getResources()
        .getString(R.string.quick_text_tab_title_template, key.getKeyOutputText(), key.getName());
  }

  @Override
  public boolean isViewFromObject(View view, Object object) {
    return view == object;
  }

  @Override
  public int getItemPosition(@NonNull Object object) {
    return POSITION_NONE;
  }

  public void setKeyboardTheme(@NonNull KeyboardTheme theme) {
    mKeyboardTheme = theme;
    notifyDataSetChanged();
  }

  public void setKeyTextColor(@Nullable ColorStateList keyTextColor) {
    mKeyTextColor = keyTextColor;
    notifyDataSetChanged();
  }

  public void setThemeOverlay(@NonNull OverlayData overlayData) {
    mOverlayData = overlayData;
    notifyDataSetChanged();
  }

  private static class PopupKeyboardShownHandler
      implements AnyKeyboardViewWithMiniKeyboard.OnPopupShownListener {
    private final ViewPagerWithDisable mViewPager;
    private final ScrollViewWithDisable mScrollViewWithDisable;

    public PopupKeyboardShownHandler(
        ViewPagerWithDisable viewPager, ScrollViewWithDisable scrollViewWithDisable) {
      mViewPager = viewPager;
      mScrollViewWithDisable = scrollViewWithDisable;
    }

    @Override
    public void onPopupKeyboardShowingChanged(boolean showing) {
      mViewPager.setEnabled(!showing);
      mScrollViewWithDisable.setEnabled(!showing);
    }
  }
}
