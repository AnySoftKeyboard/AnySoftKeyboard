package com.anysoftkeyboard.ui.settings;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.DynamicDrawableSpan;
import android.text.style.ImageSpan;
import android.util.DisplayMetrics;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.annotation.VisibleForTesting;
import androidx.appcompat.widget.AppCompatButton;
import androidx.fragment.app.Fragment;
import com.anysoftkeyboard.base.utils.Logger;
import com.anysoftkeyboard.keyboards.AnyKeyboard;
import com.anysoftkeyboard.keyboards.CondenseType;
import com.anysoftkeyboard.keyboards.Keyboard;
import com.anysoftkeyboard.keyboards.KeyboardAddOnAndBuilder;
import com.anysoftkeyboard.keyboards.KeyboardDimens;
import com.anysoftkeyboard.keyboards.views.DemoAnyKeyboardView;
import com.anysoftkeyboard.rx.GenericOnError;
import com.anysoftkeyboard.rx.RxSchedulers;
import com.anysoftkeyboard.touchoffset.TouchOffsetFieldSampler;
import com.anysoftkeyboard.touchoffset.android.TouchOffsetOverlayDrawer;
import com.anysoftkeyboard.touchoffset.android.TouchOffsetPersistence;
import com.menny.android.anysoftkeyboard.AnyApplication;
import com.menny.android.anysoftkeyboard.R;
import io.reactivex.disposables.CompositeDisposable;
import io.reactivex.disposables.Disposable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.evendanan.pixel.UiUtils;

/** Displays persisted touch-offset drift fields per profile and allows resetting them. */
public class TouchOffsetInspectorFragment extends Fragment {

  private static final String TAG = "ASK_TouchOffsetInspect";
  private static final float TOUCH_OFFSET_MAX_OFFSET_DP = 6f;

  @NonNull private final CompositeDisposable mDisposables = new CompositeDisposable();
  @NonNull private final List<ProfileEntry> mProfiles = new ArrayList<>();
  @Nullable private Disposable mLoadDisposable;

  private View mContentContainer;
  private View mEmptyContainer;
  private TextView mEmptyMessageView;
  private LinearLayout mPillsContainer;
  @Nullable private DemoAnyKeyboardView mDemoKeyboardView;
  private View mResetProfileButton;
  private View mResetAllButton;
  private int mSelectedIndex = -1;
  private int mUnselectedPillTextColor = Color.BLACK;

  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    return inflater.inflate(R.layout.touch_offset_inspector_fragment, container, false);
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    super.onViewCreated(view, savedInstanceState);
    mContentContainer = view.findViewById(R.id.touch_offset_inspector_content);
    mEmptyContainer = view.findViewById(R.id.touch_offset_inspector_empty);
    mEmptyMessageView = view.findViewById(R.id.touch_offset_inspector_empty_message);
    mPillsContainer = view.findViewById(R.id.touch_offset_profile_pills);
    mDemoKeyboardView = view.findViewById(R.id.demo_keyboard_view);
    mResetProfileButton = view.findViewById(R.id.touch_offset_reset_profile_button);
    mResetAllButton = view.findViewById(R.id.touch_offset_reset_all_button);
    mUnselectedPillTextColor = resolveUnselectedPillTextColor(requireContext());

    mResetProfileButton.setOnClickListener(ignored -> onResetSelectedProfileClicked());
    mResetAllButton.setOnClickListener(ignored -> onResetAllClicked());

    final TextView legendView = view.findViewById(R.id.touch_offset_inspector_legend);
    legendView.setText(buildLegendText());
  }

  @Override
  public void onStart() {
    super.onStart();
    UiUtils.setActivityTitle(this, R.string.touch_offset_inspector_title);
    loadProfiles();
  }

  @Override
  public void onStop() {
    if (mLoadDisposable != null) {
      mLoadDisposable.dispose();
      mLoadDisposable = null;
    }
    super.onStop();
  }

  @Override
  public void onDestroyView() {
    if (mLoadDisposable != null) {
      mLoadDisposable.dispose();
      mLoadDisposable = null;
    }
    mDisposables.clear();
    if (mDemoKeyboardView != null) {
      mDemoKeyboardView.onViewNotRequired();
      mDemoKeyboardView = null;
    }
    mPillsContainer = null;
    mContentContainer = null;
    mEmptyContainer = null;
    mEmptyMessageView = null;
    mResetProfileButton = null;
    mResetAllButton = null;
    super.onDestroyView();
  }

  private void loadProfiles() {
    Logger.d(TAG, "TouchOffset: inspector loadProfiles()");
    final Context context = requireContext();
    if (mLoadDisposable != null) {
      mLoadDisposable.dispose();
    }
    mLoadDisposable =
        TouchOffsetPersistence.loadPersistedProfiles(context, AnyApplication.prefs(context))
            .observeOn(RxSchedulers.mainThread())
            .subscribe(this::onProfilesLoaded, GenericOnError.onError("TouchOffsetInspector.load"));
  }

  private void onProfilesLoaded(@NonNull Map<String, float[]> loaded) {
    if (!isAdded() || getView() == null) {
      Logger.d(TAG, "TouchOffset: inspector onProfilesLoaded ignored (detached)");
      return;
    }
    mProfiles.clear();
    for (Map.Entry<String, float[]> entry : loaded.entrySet()) {
      final ProfileEntry parsed = parseProfileEntry(entry.getKey(), entry.getValue());
      if (parsed != null) {
        mProfiles.add(parsed);
      }
    }
    Logger.d(
        TAG,
        "TouchOffset: inspector loaded=%d keys=%s validNonZero=%d",
        loaded.size(),
        loaded.keySet(),
        mProfiles.size());
    Collections.sort(mProfiles, PROFILE_COMPARATOR);

    if (mProfiles.isEmpty()) {
      showEmptyState();
    } else {
      showProfileContent(0);
    }
  }

  private void showEmptyState() {
    mSelectedIndex = -1;
    mContentContainer.setVisibility(View.GONE);
    mEmptyContainer.setVisibility(View.VISIBLE);
    mPillsContainer.removeAllViews();
    if (mDemoKeyboardView != null) {
      mDemoKeyboardView.setTouchOffsetOverlayState(null, 0f);
    }
    final boolean calibrationEnabled =
        AnyApplication.prefs(requireContext())
            .getBoolean(
                R.string.settings_key_touch_offset_calibration,
                R.bool.settings_default_touch_offset_calibration)
            .get();
    mEmptyMessageView.setText(
        calibrationEnabled
            ? R.string.touch_offset_inspector_empty_enabled
            : R.string.touch_offset_inspector_empty_disabled);
  }

  private void showProfileContent(int indexToSelect) {
    mEmptyContainer.setVisibility(View.GONE);
    mContentContainer.setVisibility(View.VISIBLE);
    rebuildProfilePills();
    selectProfile(Math.max(0, Math.min(indexToSelect, mProfiles.size() - 1)));
  }

  private void rebuildProfilePills() {
    mPillsContainer.removeAllViews();
    final float density = getResources().getDisplayMetrics().density;
    final int horizontalPadPx = Math.round(14f * density);
    final int verticalPadPx = Math.round(6f * density);
    final int marginEndPx = Math.round(8f * density);

    for (int i = 0; i < mProfiles.size(); i++) {
      final int profileIndex = i;
      final ProfileEntry entry = mProfiles.get(i);
      final AppCompatButton pill = new AppCompatButton(requireContext());
      pill.setAllCaps(false);
      pill.setBackgroundResource(R.drawable.touch_offset_pill_background);
      pill.setText(entry.mLabel);
      pill.setMinHeight(0);
      pill.setMinimumHeight(0);
      pill.setMinWidth(0);
      pill.setMinimumWidth(0);
      pill.setPadding(horizontalPadPx, verticalPadPx, horizontalPadPx, verticalPadPx);

      final LinearLayout.LayoutParams params =
          new LinearLayout.LayoutParams(
              ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
      if (i < mProfiles.size() - 1) {
        params.setMargins(0, 0, marginEndPx, 0);
      }
      pill.setLayoutParams(params);
      pill.setOnClickListener(ignored -> selectProfile(profileIndex));
      mPillsContainer.addView(pill);
    }
  }

  private void selectProfile(int index) {
    if (index < 0 || index >= mProfiles.size() || mDemoKeyboardView == null) {
      return;
    }
    mSelectedIndex = index;
    for (int i = 0; i < mPillsContainer.getChildCount(); i++) {
      final View child = mPillsContainer.getChildAt(i);
      final boolean selected = i == index;
      child.setSelected(selected);
      if (child instanceof AppCompatButton button) {
        button.setTextColor(selected ? Color.WHITE : mUnselectedPillTextColor);
      }
    }

    final ProfileEntry selectedProfile = mProfiles.get(index);
    final Context context = requireContext();
    final KeyboardAddOnAndBuilder addOn =
        AnyApplication.getKeyboardFactory(context).getEnabledAddOn();
    if (addOn != null) {
      final AnyKeyboard keyboard = addOn.createKeyboard(Keyboard.KEYBOARD_ROW_MODE_NORMAL);
      final KeyboardDimens dimens = resolveKeyboardDimens(selectedProfile.mIsLandscape);
      keyboard.loadKeyboard(dimens);
      keyboard.setCondensedKeys(selectedProfile.mCondenseType);
      mDemoKeyboardView.setKeyboard(keyboard, null, null);
    }
    final float density = Math.max(0f, getResources().getDisplayMetrics().density);
    mDemoKeyboardView.setTouchOffsetOverlayState(
        selectedProfile.mState, TOUCH_OFFSET_MAX_OFFSET_DP * density);
  }

  @NonNull
  private KeyboardDimens resolveKeyboardDimens(boolean isLandscapeProfile) {
    final KeyboardDimens baseDimens = mDemoKeyboardView.getThemedKeyboardDimens();
    final DisplayMetrics metrics = getResources().getDisplayMetrics();
    if (isLandscapeProfile && metrics.widthPixels < metrics.heightPixels) {
      final int landscapeMaxWidth =
          Math.max(metrics.heightPixels, Math.round(baseDimens.getKeyboardMaxWidth() * 1.6f));
      return new ProfileKeyboardDimens(baseDimens, landscapeMaxWidth, 0.75f);
    }
    if (!isLandscapeProfile && metrics.widthPixels > metrics.heightPixels) {
      final int portraitMaxWidth = Math.min(baseDimens.getKeyboardMaxWidth(), metrics.heightPixels);
      return new ProfileKeyboardDimens(baseDimens, portraitMaxWidth, 1f / 0.75f);
    }
    return baseDimens;
  }

  private void onResetSelectedProfileClicked() {
    if (mSelectedIndex < 0 || mSelectedIndex >= mProfiles.size()) {
      return;
    }
    final int removedIndex = mSelectedIndex;
    final ProfileEntry target = mProfiles.get(removedIndex);
    final Context context = requireContext();
    mResetProfileButton.setEnabled(false);
    mDisposables.add(
        TouchOffsetPersistence.resetPersistedProfile(
                context, AnyApplication.prefs(context), target.mKey)
            .observeOn(RxSchedulers.mainThread())
            .subscribe(
                () -> {
                  if (!isAdded() || getView() == null) {
                    return;
                  }
                  mResetProfileButton.setEnabled(true);
                  mProfiles.remove(removedIndex);
                  Toast.makeText(
                          requireContext(),
                          R.string.touch_offset_calibration_reset_profile_toast,
                          Toast.LENGTH_SHORT)
                      .show();
                  if (mProfiles.isEmpty()) {
                    showEmptyState();
                  } else {
                    showProfileContent(Math.min(removedIndex, mProfiles.size() - 1));
                  }
                },
                throwable -> {
                  if (isAdded() && mResetProfileButton != null) {
                    mResetProfileButton.setEnabled(true);
                  }
                  GenericOnError.onError("TouchOffsetInspector.resetProfile").accept(throwable);
                }));
  }

  private void onResetAllClicked() {
    final Context context = requireContext();
    mResetAllButton.setEnabled(false);
    mDisposables.add(
        TouchOffsetPersistence.resetPersistedProfiles(context, AnyApplication.prefs(context))
            .observeOn(RxSchedulers.mainThread())
            .subscribe(
                () -> {
                  if (!isAdded() || getView() == null) {
                    return;
                  }
                  mResetAllButton.setEnabled(true);
                  mProfiles.clear();
                  Toast.makeText(
                          requireContext(),
                          R.string.touch_offset_calibration_reset_toast,
                          Toast.LENGTH_SHORT)
                      .show();
                  showEmptyState();
                },
                throwable -> {
                  if (isAdded() && mResetAllButton != null) {
                    mResetAllButton.setEnabled(true);
                  }
                  GenericOnError.onError("TouchOffsetInspector.resetAll").accept(throwable);
                }));
  }

  @Nullable
  private ProfileEntry parseProfileEntry(@NonNull String key, @Nullable float[] state) {
    if (!hasNonZeroLearnedOffsets(state)) {
      return null;
    }
    final int separatorIndex = key.indexOf(':');
    if (separatorIndex <= 0 || separatorIndex >= key.length() - 1) {
      return null;
    }
    final String orientationPart = key.substring(0, separatorIndex);
    final String condensePart = key.substring(separatorIndex + 1);
    final boolean isLandscape;
    if ("portrait".equals(orientationPart)) {
      isLandscape = false;
    } else if ("landscape".equals(orientationPart)) {
      isLandscape = true;
    } else {
      return null;
    }

    final CondenseType condenseType = parseCondenseType(condensePart);
    if (condenseType == null) {
      return null;
    }

    final String orientationLabel =
        getString(
            isLandscape
                ? R.string.touch_offset_profile_landscape
                : R.string.touch_offset_profile_portrait);
    final String condenseLabel = getString(condenseTypeLabelRes(condenseType));
    final String label =
        getString(R.string.touch_offset_profile_label_format, orientationLabel, condenseLabel);
    return new ProfileEntry(key, isLandscape, condenseType, label, state);
  }

  @Nullable
  private static CondenseType parseCondenseType(@NonNull String name) {
    for (CondenseType type : CondenseType.values()) {
      if (type.name().equals(name)) {
        return type;
      }
    }
    return null;
  }

  @StringRes
  private static int condenseTypeLabelRes(@NonNull CondenseType type) {
    switch (type) {
      case None:
        return R.string.touch_offset_profile_condense_none;
      case Split:
        return R.string.touch_offset_profile_condense_split;
      case CompactToLeft:
        return R.string.touch_offset_profile_condense_left;
      case CompactToRight:
        return R.string.touch_offset_profile_condense_right;
    }
    throw new IllegalArgumentException("Unsupported CondenseType: " + type);
  }

  private static int condenseSortRank(@NonNull CondenseType type) {
    switch (type) {
      case None:
        return 0;
      case Split:
        return 1;
      case CompactToLeft:
        return 2;
      case CompactToRight:
        return 3;
    }
    return Integer.MAX_VALUE;
  }

  private static boolean hasNonZeroLearnedOffsets(@Nullable float[] state) {
    if (TouchOffsetFieldSampler.sample(state).isEmpty()) {
      return false;
    }
    for (float value : state) {
      if (value != 0f) {
        return true;
      }
    }
    return false;
  }

  private CharSequence buildLegendText() {
    final float density = Math.max(1f, getResources().getDisplayMetrics().density);
    final int dotSizePx = Math.round(9f * density);
    final SpannableStringBuilder builder = new SpannableStringBuilder();
    builder.append(getString(R.string.touch_offset_inspector_legend)).append(' ');
    appendLegendItem(
        builder,
        TouchOffsetOverlayDrawer.COLOR_NEUTRAL_DOT,
        R.string.touch_offset_inspector_legend_centered,
        dotSizePx);
    builder.append("  ");
    appendLegendItem(
        builder,
        TouchOffsetOverlayDrawer.COLOR_LOW_DRIFT,
        R.string.touch_offset_inspector_legend_small,
        dotSizePx);
    builder.append("  ");
    appendLegendItem(
        builder,
        TouchOffsetOverlayDrawer.COLOR_MODERATE_DRIFT,
        R.string.touch_offset_inspector_legend_medium,
        dotSizePx);
    builder.append("  ");
    appendLegendItem(
        builder,
        TouchOffsetOverlayDrawer.COLOR_HIGH_DRIFT,
        R.string.touch_offset_inspector_legend_high,
        dotSizePx);
    return builder;
  }

  private void appendLegendItem(
      @NonNull SpannableStringBuilder builder,
      @ColorInt int color,
      @StringRes int labelRes,
      int dotSizePx) {
    final GradientDrawable dot = new GradientDrawable();
    dot.setShape(GradientDrawable.OVAL);
    dot.setColor(color);
    dot.setStroke(1, 0x55000000);
    dot.setBounds(0, 0, dotSizePx, dotSizePx);

    final int dotStart = builder.length();
    builder.append("●");
    builder.setSpan(
        new ImageSpan(dot, DynamicDrawableSpan.ALIGN_BASELINE),
        dotStart,
        dotStart + 1,
        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    builder.append('\u00A0').append(getString(labelRes));
  }

  private static int resolveUnselectedPillTextColor(@NonNull Context context) {
    final TypedArray typedArray =
        context.obtainStyledAttributes(new int[] {android.R.attr.textColorPrimary});
    try {
      return typedArray.getColor(0, Color.BLACK);
    } finally {
      typedArray.recycle();
    }
  }

  private static final Comparator<ProfileEntry> PROFILE_COMPARATOR =
      (left, right) -> {
        final int orientationCmp = Boolean.compare(left.mIsLandscape, right.mIsLandscape);
        if (orientationCmp != 0) {
          return orientationCmp;
        }
        return Integer.compare(
            condenseSortRank(left.mCondenseType), condenseSortRank(right.mCondenseType));
      };

  @VisibleForTesting
  static final class ProfileEntry {
    final String mKey;
    final boolean mIsLandscape;
    final CondenseType mCondenseType;
    final String mLabel;
    final float[] mState;

    ProfileEntry(
        @NonNull String key,
        boolean isLandscape,
        @NonNull CondenseType condenseType,
        @NonNull String label,
        @NonNull float[] state) {
      mKey = key;
      mIsLandscape = isLandscape;
      mCondenseType = condenseType;
      mLabel = label;
      mState = state;
    }
  }

  private static final class ProfileKeyboardDimens implements KeyboardDimens {
    private final KeyboardDimens mBase;
    private final int mMaxWidth;
    private final int mNormalKeyHeight;
    private final int mSmallKeyHeight;
    private final int mLargeKeyHeight;

    ProfileKeyboardDimens(@NonNull KeyboardDimens base, int maxWidth, float heightScale) {
      mBase = base;
      mMaxWidth = Math.max(1, maxWidth);
      mNormalKeyHeight = Math.max(1, Math.round(base.getNormalKeyHeight() * heightScale));
      mSmallKeyHeight = Math.max(1, Math.round(base.getSmallKeyHeight() * heightScale));
      mLargeKeyHeight = Math.max(1, Math.round(base.getLargeKeyHeight() * heightScale));
    }

    @Override
    public int getKeyboardMaxWidth() {
      return mMaxWidth;
    }

    @Override
    public float getKeyHorizontalGap() {
      return mBase.getKeyHorizontalGap();
    }

    @Override
    public float getRowVerticalGap() {
      return mBase.getRowVerticalGap();
    }

    @Override
    public int getNormalKeyHeight() {
      return mNormalKeyHeight;
    }

    @Override
    public int getSmallKeyHeight() {
      return mSmallKeyHeight;
    }

    @Override
    public int getLargeKeyHeight() {
      return mLargeKeyHeight;
    }

    @Override
    public float getPaddingBottom() {
      return mBase.getPaddingBottom();
    }
  }
}
