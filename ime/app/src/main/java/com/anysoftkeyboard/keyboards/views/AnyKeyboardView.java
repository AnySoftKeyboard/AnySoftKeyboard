/*
 * Copyright (c) 2016 Menny Even-Danan
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.anysoftkeyboard.keyboards.views;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Point;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.util.SparseArray;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.animation.Animation;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.anysoftkeyboard.addons.AddOn;
import com.anysoftkeyboard.api.KeyCodes;
import com.anysoftkeyboard.base.utils.Logger;
import com.anysoftkeyboard.gesturetyping.GestureTrailTheme;
import com.anysoftkeyboard.gesturetyping.GestureTypingPathDraw;
import com.anysoftkeyboard.gesturetyping.GestureTypingPathDrawHelper;
import com.anysoftkeyboard.ime.InputViewBinder;
import com.anysoftkeyboard.keyboardextensions.KeyboardExtension;
import com.anysoftkeyboard.keyboards.AnyKeyboard;
import com.anysoftkeyboard.keyboards.AnyKeyboard.AnyKey;
import com.anysoftkeyboard.keyboards.ExternalAnyKeyboard;
import com.anysoftkeyboard.keyboards.Keyboard;
import com.anysoftkeyboard.keyboards.Keyboard.Row;
import com.anysoftkeyboard.prefs.AnimationsLevel;
import com.anysoftkeyboard.prefs.RxSharedPrefs;
import com.anysoftkeyboard.rx.GenericOnError;
import com.anysoftkeyboard.theme.KeyboardTheme;
import com.anysoftkeyboard.touchoffset.KeyCenterLookup;
import com.anysoftkeyboard.touchoffset.KeyInfo;
import com.anysoftkeyboard.touchoffset.TouchOffsetCalibrator;
import com.anysoftkeyboard.touchoffset.TouchOffsetProvider;
import com.anysoftkeyboard.touchoffset.android.TouchOffsetPersistence;
import com.menny.android.anysoftkeyboard.AnyApplication;
import com.menny.android.anysoftkeyboard.BuildConfig;
import com.menny.android.anysoftkeyboard.R;
import java.util.ArrayList;
import java.util.List;
import net.evendanan.pixel.MainChild;

public class AnyKeyboardView extends AnyKeyboardViewWithExtraDraw
    implements InputViewBinder, ActionsStripSupportedChild, MainChild {

  private static final int DELAY_BEFORE_POPPING_UP_EXTENSION_KBD = 35; // milliseconds
  private static final String TAG = "ASKKbdView";
  private static final float TOUCH_OFFSET_MAX_OFFSET_DP = 6f;
  private static final float TOUCH_OFFSET_MAX_OUTLIER_DP = 25f;
  private final int mExtensionKeyboardPopupOffset;
  private final TouchOffsetCalibrator mTouchOffsetCalibrator = new TouchOffsetCalibrator();
  @Nullable private final TouchOffsetPersistence mTouchOffsetPersistence;
  private final MutableKeyInfo mReusableTapKeyInfo = new MutableKeyInfo();
  private final MutableKeyInfo mReusableLookupKeyInfo = new MutableKeyInfo();
  private final SparseArray<Keyboard.Key> mKeysByNormalizedCode = new SparseArray<>();
  private KeyCenterLookup mKeyCenterLookup = this::findKeyInfo;
  private PointerTracker.TapListener mTapListener = this::onRawTap;
  private boolean mTouchOffsetCalibrationEnabled;
  @Nullable private String mActiveTouchOffsetProfileKey;
  private final Point mFirstTouchPoint = new Point(0, 0);
  private final GestureDetector mGestureDetector;
  private final int mWatermarkDimen;
  private final int mWatermarkMargin;
  private final int mMinimumKeyboardBottomPadding;
  private final List<Drawable> mWatermarks = new ArrayList<>();
  private AnimationsLevel mAnimationLevel;
  private boolean mExtensionVisible = false;
  private int mExtensionKeyboardYActivationPoint;
  private int mExtensionKeyboardYDismissPoint;
  private int mDismissYValue = Integer.MAX_VALUE;
  private Keyboard.Key mExtensionKey;
  private Keyboard.Key mUtilityKey;
  private Keyboard.Key mSpaceBarKey = null;
  private boolean mIsFirstDownEventInsideSpaceBar = false;
  private Animation mInAnimation;
  // List of motion events for tracking gesture typing
  private GestureTypingPathDraw mGestureDrawingHelper;
  private boolean mGestureTypingPathShouldBeDrawn = false;
  private boolean mIsStickyExtensionKeyboard;
  private int mExtraBottomOffset;
  private int mWatermarkEdgeX = 0;
  private long mExtensionKeyboardAreaEntranceTime = -1;
  private boolean mDismissTriggeredByCurrentTouch;

  public AnyKeyboardView(Context context, AttributeSet attrs) {
    this(context, attrs, 0);
  }

  public AnyKeyboardView(Context context, AttributeSet attrs, int defStyle) {
    super(context, attrs, defStyle);

    mWatermarkDimen = getResources().getDimensionPixelOffset(R.dimen.watermark_size);
    mWatermarkMargin = getResources().getDimensionPixelOffset(R.dimen.watermark_margin);
    mMinimumKeyboardBottomPadding = mWatermarkDimen + mWatermarkMargin;
    mExtraBottomOffset = mMinimumKeyboardBottomPadding;
    mGestureDetector =
        AnyApplication.getDeviceSpecific()
            .createGestureDetector(getContext(), new AskGestureEventsListener(this));
    mGestureDetector.setIsLongpressEnabled(false);

    mExtensionKeyboardPopupOffset = 0;
    mDisposables.add(
        AnyApplication.prefs(context)
            .getBoolean(
                R.string.settings_key_extension_keyboard_enabled,
                R.bool.settings_default_extension_keyboard_enabled)
            .asObservable()
            .subscribe(
                enabled -> {
                  if (enabled) {
                    mExtensionKeyboardYActivationPoint =
                        getResources()
                            .getDimensionPixelOffset(R.dimen.extension_keyboard_reveal_point);
                  } else {
                    mExtensionKeyboardYActivationPoint = Integer.MIN_VALUE;
                  }
                },
                GenericOnError.onError("settings_key_extension_keyboard_enabled")));

    mInAnimation = null;

    mDisposables.add(
        mAnimationLevelSubject.subscribe(
            value -> mAnimationLevel = value, GenericOnError.onError("mAnimationLevelSubject")));
    mDisposables.add(
        AnyApplication.prefs(context)
            .getBoolean(
                R.string.settings_key_is_sticky_extesion_keyboard,
                R.bool.settings_default_is_sticky_extesion_keyboard)
            .asObservable()
            .subscribe(
                sticky -> mIsStickyExtensionKeyboard = sticky,
                GenericOnError.onError("settings_key_is_sticky_extesion_keyboard")));
    if (isTouchOffsetCalibrationSupported()) {
      final RxSharedPrefs prefs = AnyApplication.prefs(context);
      mTouchOffsetPersistence =
          new TouchOffsetPersistence(
              context,
              prefs,
              prefs.getBoolean(
                  R.string.settings_key_touch_offset_calibration,
                  R.bool.settings_default_touch_offset_calibration),
              mTouchOffsetCalibrator);
      mDisposables.add(mTouchOffsetPersistence);
      mDisposables.add(
          mTouchOffsetPersistence
              .getIsActive()
              .subscribe(
                  this::onTouchOffsetCalibrationEnabledChanged,
                  GenericOnError.onError("settings_key_touch_offset_calibration")));
    } else {
      mTouchOffsetPersistence = null;
    }
  }

  /**
   * Returns whether this view participates in live touch-offset calibration and persistence.
   * Preview-only views override this to {@code false}.
   */
  protected boolean isTouchOffsetCalibrationSupported() {
    return true;
  }

  @Override
  public void setBottomOffset(int extraBottomOffset) {
    mExtraBottomOffset = Math.max(extraBottomOffset, mMinimumKeyboardBottomPadding);
    setPadding(
        getPaddingLeft(),
        getPaddingTop(),
        getPaddingRight(),
        (int) Math.max(mExtraBottomOffset, getThemedKeyboardDimens().getPaddingBottom()));
    requestLayout();
  }

  @Override
  public void setPadding(int left, int top, int right, int bottom) {
    // this will ensure that even if something is setting the padding (say, in setTheme
    // function)
    // we will still keep the bottom-offset requirement.
    super.setPadding(left, top, right, Math.max(mExtraBottomOffset, bottom));
  }

  @Override
  public void setKeyboardTheme(@NonNull KeyboardTheme theme) {
    super.setKeyboardTheme(theme);

    mExtensionKeyboardYDismissPoint = getThemedKeyboardDimens().getNormalKeyHeight();

    final Context themeContext = resolveThemeContext(theme);
    if (themeContext != null) {
      mGestureDrawingHelper =
          GestureTypingPathDrawHelper.create(
              this::invalidate,
              GestureTrailTheme.fromThemeResource(
                  getContext(),
                  themeContext,
                  theme.getResourceMapping(),
                  theme.getGestureTrailThemeResId()));
    }
  }

  @Override
  protected KeyDetector createKeyDetector(final float slide) {
    return new ProximityKeyDetector();
  }

  /**
   * Attaches or clears the {@link TouchOffsetProvider} used by the main keyboard's key detector.
   * Popup mini-keyboards are not affected.
   */
  public void setTouchOffsetProvider(@Nullable TouchOffsetProvider provider) {
    getKeyDetector().setTouchOffsetProvider(provider);
  }

  /**
   * Returns the {@link TouchOffsetCalibrator} owned by this main keyboard view so higher-level IME
   * components can commit or invalidate buffered words.
   */
  @NonNull
  public TouchOffsetCalibrator getTouchOffsetCalibrator() {
    return mTouchOffsetCalibrator;
  }

  /** Returns {@code true} if personalized touch offset calibration is currently enabled. */
  public boolean isTouchOffsetCalibrationEnabled() {
    return mTouchOffsetCalibrationEnabled;
  }

  private void onTouchOffsetCalibrationEnabledChanged(boolean enabled) {
    mTouchOffsetCalibrationEnabled = enabled;
    mTouchOffsetCalibrator.setEnabled(enabled);
    mSharedPointerTrackersData.tapListener = enabled ? mTapListener : null;
    if (enabled) {
      if (getKeyDetector().getTouchOffsetProvider() == null) {
        getKeyDetector().setTouchOffsetProvider(mTouchOffsetCalibrator);
      }
    } else if (getKeyDetector().getTouchOffsetProvider() == mTouchOffsetCalibrator) {
      getKeyDetector().setTouchOffsetProvider(null);
    }
    Logger.d(
        TAG,
        "TouchOffset: enabledChanged=%s hasTapListener=%s activeProfile=%s",
        enabled,
        mSharedPointerTrackersData.tapListener != null,
        mActiveTouchOffsetProfileKey);
  }

  private void onRawTap(
      int rawContentX, int rawContentY, @NonNull Keyboard.Key key, int codePoint) {
    if (!mTouchOffsetCalibrationEnabled) return;
    final AnyKeyboard keyboard = getKeyboard();
    final boolean innerWordLetter = keyboard != null && keyboard.isInnerWordLetter(codePoint);
    if (!innerWordLetter) {
      if (BuildConfig.DEBUG) {
        Logger.d(
            TAG,
            "TouchOffset: onRawTap ignored (hasKeyboard=%s innerWord=%s)",
            keyboard != null,
            false);
      }
      return;
    }
    final float centerX = key.x + (key.width / 2f);
    final float centerY = key.y + (key.height / 2f);
    mReusableTapKeyInfo.set(centerX, centerY, key.width, codePoint);
    mTouchOffsetCalibrator.recordTap(rawContentX, rawContentY, mReusableTapKeyInfo);
    if (BuildConfig.DEBUG) {
      Logger.d(
          TAG,
          "TouchOffset: onRawTap raw=(%d,%d) center=(%.1f,%.1f) err=(%.1f,%.1f)",
          rawContentX,
          rawContentY,
          centerX,
          centerY,
          centerX - rawContentX,
          centerY - rawContentY);
    }
  }

  @Override
  public void commitTouchOffsetWord(
      @NonNull CharSequence typedWord, @NonNull CharSequence committedWord) {
    if (!mTouchOffsetCalibrationEnabled || getKeyboard() == null) {
      if (BuildConfig.DEBUG) {
        Logger.d(
            TAG,
            "TouchOffset: commitTouchOffsetWord skipped enabled=%s hasKeyboard=%s",
            mTouchOffsetCalibrationEnabled,
            getKeyboard() != null);
      }
      mTouchOffsetCalibrator.invalidateWord();
      return;
    }
    final boolean stateChanged =
        mTouchOffsetCalibrator.commitWord(typedWord, committedWord, mKeyCenterLookup);
    if (BuildConfig.DEBUG) {
      Logger.d(
          TAG,
          "TouchOffset: commitTouchOffsetWord profile=%s typedLen=%d committedLen=%d"
              + " stateChanged=%s",
          mActiveTouchOffsetProfileKey,
          typedWord.length(),
          committedWord.length(),
          stateChanged);
    }
    if (mTouchOffsetPersistence != null && stateChanged) {
      mTouchOffsetPersistence.markDirty();
    }
  }

  @Override
  public void invalidateTouchOffsetWord() {
    if (mTouchOffsetCalibrationEnabled) {
      Logger.d(TAG, "TouchOffset: invalidateTouchOffsetWord");
    }
    mTouchOffsetCalibrator.invalidateWord();
  }

  @Override
  public void flushTouchOffsetProfiles() {
    Logger.d(
        TAG,
        "TouchOffset: flushTouchOffsetProfiles hasPersistence=%s",
        mTouchOffsetPersistence != null);
    if (mTouchOffsetPersistence != null) {
      mTouchOffsetPersistence.flush();
    }
  }

  @Nullable
  private KeyInfo findKeyInfo(int codePoint) {
    if (getKeyboard() == null) return null;
    final Keyboard.Key key = mKeysByNormalizedCode.get(normalizeLetterCodePoint(codePoint));
    if (key == null) return null;
    mReusableLookupKeyInfo.set(
        key.x + (key.width / 2f), key.y + (key.height / 2f), key.width, key.getPrimaryCode());
    return mReusableLookupKeyInfo;
  }

  private static int normalizeLetterCodePoint(int codePoint) {
    return Character.toLowerCase(Character.toUpperCase(codePoint));
  }

  private void configureTouchOffsetProfile(@Nullable AnyKeyboard keyboard) {
    configureTouchOffsetProfile(keyboard, getResources().getConfiguration().orientation);
  }

  private void configureTouchOffsetProfile(@Nullable AnyKeyboard keyboard, int orientation) {
    if (!isTouchOffsetCalibrationSupported() || keyboard == null) {
      mActiveTouchOffsetProfileKey = null;
      mTouchOffsetCalibrator.invalidateWord();
      return;
    }
    final int viewContentWidth = Math.max(0, getWidth() - getPaddingLeft() - getPaddingRight());
    final int viewContentHeight = Math.max(0, getHeight() - getPaddingTop() - getPaddingBottom());
    final float keyboardWidthPx =
        keyboard.getMinWidth() > 0 ? keyboard.getMinWidth() : viewContentWidth;
    final float keyboardHeightPx =
        keyboard.getHeight() > 0 ? keyboard.getHeight() : viewContentHeight;
    final float density = Math.max(0f, getResources().getDisplayMetrics().density);
    final float maxOffsetPx = TOUCH_OFFSET_MAX_OFFSET_DP * density;
    final float maxOutlierPx = TOUCH_OFFSET_MAX_OUTLIER_DP * density;
    final String profileKey = buildTouchOffsetProfileKey(orientation, keyboard);
    mActiveTouchOffsetProfileKey = profileKey;
    mTouchOffsetCalibrator.configureProfile(
        profileKey, keyboardWidthPx, keyboardHeightPx, maxOffsetPx, maxOutlierPx);
  }

  @NonNull
  static String buildTouchOffsetProfileKey(
      @NonNull Resources resources, @NonNull AnyKeyboard keyboard) {
    return buildTouchOffsetProfileKey(resources.getConfiguration().orientation, keyboard);
  }

  @NonNull
  static String buildTouchOffsetProfileKey(int orientation, @NonNull AnyKeyboard keyboard) {
    final String orientationName =
        orientation == Configuration.ORIENTATION_LANDSCAPE ? "landscape" : "portrait";
    return orientationName + ":" + keyboard.getCondenseType().name();
  }

  @Override
  protected boolean onLongPress(
      AddOn keyboardAddOn, Keyboard.Key key, boolean isSticky, @NonNull PointerTracker tracker) {
    if (mAnimationLevel == AnimationsLevel.None) {
      mMiniKeyboardPopup.setAnimationStyle(0);
    } else if (mExtensionVisible
        && mMiniKeyboardPopup.getAnimationStyle() != R.style.ExtensionKeyboardAnimation) {
      mMiniKeyboardPopup.setAnimationStyle(R.style.ExtensionKeyboardAnimation);
    } else if (!mExtensionVisible
        && mMiniKeyboardPopup.getAnimationStyle() != R.style.MiniKeyboardAnimation) {
      mMiniKeyboardPopup.setAnimationStyle(R.style.MiniKeyboardAnimation);
    }
    return super.onLongPress(keyboardAddOn, key, isSticky, tracker);
  }

  @Override
  protected void setKeyboard(@NonNull AnyKeyboard newKeyboard, float verticalCorrection) {
    mExtensionKey = null;
    mExtensionVisible = false;

    mUtilityKey = null;
    super.setKeyboard(newKeyboard, verticalCorrection);
    setProximityCorrectionEnabled(true);

    // Index keys by normalized primary code for fast lookup and locate the space-bar in one pass.
    // First matching key wins when duplicate primary codes exist.
    final List<Keyboard.Key> keys = newKeyboard.getKeys();
    mKeysByNormalizedCode.clear();
    mSpaceBarKey = null;
    for (int i = 0, count = keys.size(); i < count; i++) {
      final Keyboard.Key aKey = keys.get(i);
      final int primaryCode = aKey.getPrimaryCode();
      if (mSpaceBarKey == null && primaryCode == KeyCodes.SPACE) {
        mSpaceBarKey = aKey;
      }
      if (primaryCode > 0) {
        final int normalizedCode = normalizeLetterCodePoint(primaryCode);
        if (mKeysByNormalizedCode.indexOfKey(normalizedCode) < 0) {
          mKeysByNormalizedCode.put(normalizedCode, aKey);
        }
      }
    }

    final Keyboard.Key lastKey = newKeyboard.getKeys().get(newKeyboard.getKeys().size() - 1);
    mWatermarkEdgeX = Keyboard.Key.getEndX(lastKey);
    updateDismissYValue(newKeyboard);
    // Rebind to `this` on keyboard attach so spied views in tests do not dispatch to an unattached
    // pre-spy instance.
    mKeyCenterLookup = this::findKeyInfo;
    mTapListener = this::onRawTap;
    mSharedPointerTrackersData.tapListener =
        (isTouchOffsetCalibrationSupported() && mTouchOffsetCalibrationEnabled)
            ? mTapListener
            : null;
    configureTouchOffsetProfile(newKeyboard);
  }

  /**
   * The Y coordinate (in this view's coordinates) below which a downward drag dismisses the
   * keyboard. Anchored to the keyboard's bottom edge plus a small margin, but always clamped inside
   * the view's touchable area so the gesture stays reachable even when the bottom padding is tiny
   * (e.g. edge-to-edge on newer Android where the nav bar doesn't add padding).
   */
  private void updateDismissYValue(@Nullable AnyKeyboard keyboard) {
    final int keyboardBottom = getPaddingTop() + (keyboard != null ? keyboard.getHeight() : 0);
    final int margin = getResources().getDimensionPixelOffset(R.dimen.dismiss_keyboard_point);
    int dismissY = keyboardBottom + margin;
    final int viewHeight = getHeight();
    if (viewHeight > 0) {
      // keep at least 1px of touchable space below the keys, but never beyond the view bottom
      dismissY = Math.min(dismissY, viewHeight - 1);
      dismissY = Math.max(dismissY, keyboardBottom);
    }
    mDismissYValue = dismissY;
  }

  @Override
  public void onSizeChanged(int w, int h, int oldw, int oldh) {
    super.onSizeChanged(w, h, oldw, oldh);
    // the touchable area changed (rotation, insets, nav bar) - re-anchor the dismiss line
    updateDismissYValue(getKeyboard());
  }

  @Override
  protected void onConfigurationChanged(Configuration newConfig) {
    super.onConfigurationChanged(newConfig);
    if (getKeyboard() != null) {
      configureTouchOffsetProfile(getKeyboard(), newConfig.orientation);
    }
  }

  @Override
  protected int getKeyboardStyleResId(KeyboardTheme theme) {
    return theme.getThemeResId();
  }

  @Override
  protected int getKeyboardIconsStyleResId(KeyboardTheme theme) {
    return theme.getIconsThemeResId();
  }

  @Override
  protected final boolean isFirstDownEventInsideSpaceBar() {
    return mIsFirstDownEventInsideSpaceBar;
  }

  @Override
  public boolean onTouchEvent(@NonNull MotionEvent me) {
    if (getKeyboard() == null) {
      // I mean, if there isn't any keyboard I'm handling, what's the point?
      return false;
    }

    if (areTouchesDisabled(me)) {
      mGestureTypingPathShouldBeDrawn = false;
      return super.onTouchEvent(me);
    }

    final int action = me.getActionMasked();

    PointerTracker pointerTracker = getPointerTracker(me);
    mGestureTypingPathShouldBeDrawn = pointerTracker.isInGestureTyping();
    mGestureDrawingHelper.handleTouchEvent(me);
    // Gesture detector must be enabled only when mini-keyboard is not
    // on the screen.
    if (!mMiniKeyboardPopup.isShowing()
        && !mGestureTypingPathShouldBeDrawn
        && mGestureDetector.onTouchEvent(me)) {
      Logger.d(TAG, "Gesture detected!");
      mKeyPressTimingHandler.cancelAllMessages();
      dismissAllKeyPreviews();
      return true;
    }

    if (action == MotionEvent.ACTION_DOWN) {
      mGestureTypingPathShouldBeDrawn = false;
      mDismissTriggeredByCurrentTouch = false;

      mFirstTouchPoint.x = (int) me.getX();
      mFirstTouchPoint.y = (int) me.getY();
      mIsFirstDownEventInsideSpaceBar =
          mSpaceBarKey != null && mSpaceBarKey.isInside(mFirstTouchPoint.x, mFirstTouchPoint.y);
    } else if (action != MotionEvent.ACTION_MOVE) {
      mGestureTypingPathShouldBeDrawn = false;
    }

    // If the motion event is outside (up or down) the keyboard and it's a MOVE event
    // coming even before the first MOVE event into the extension/bottom area.
    // The touch must have started on the keyboard itself (at or above the dismiss
    // line): touches starting in the bottom system-padding area are taps on dead
    // space, not swipe-down-to-hide gestures. Only fire once per touch, since a
    // single swipe generates many MOVE events.
    if (action == MotionEvent.ACTION_MOVE
        && !mDismissTriggeredByCurrentTouch
        && me.getY() > mDismissYValue
        && mFirstTouchPoint.y <= mDismissYValue) {
      mDismissTriggeredByCurrentTouch = true;
      MotionEvent cancel =
          MotionEvent.obtain(
              me.getDownTime(),
              me.getEventTime(),
              MotionEvent.ACTION_CANCEL,
              me.getX(),
              me.getY(),
              0);
      super.onTouchEvent(cancel);
      mGestureDetector.onTouchEvent(cancel);
      cancel.recycle();
      mKeyboardActionListener.onSwipeDown();
      // Touch handled
      return true;
    }
    if (!mIsFirstDownEventInsideSpaceBar
        && me.getY() < mExtensionKeyboardYActivationPoint
        && !mMiniKeyboardPopup.isShowing()
        && !mExtensionVisible
        && action == MotionEvent.ACTION_MOVE) {
      if (mExtensionKeyboardAreaEntranceTime <= 0) {
        mExtensionKeyboardAreaEntranceTime = SystemClock.uptimeMillis();
      }

      if (SystemClock.uptimeMillis() - mExtensionKeyboardAreaEntranceTime
          > DELAY_BEFORE_POPPING_UP_EXTENSION_KBD) {
        KeyboardExtension extKbd = ((ExternalAnyKeyboard) getKeyboard()).getExtensionLayout();
        if (extKbd == null || extKbd.getKeyboardResId() == AddOn.INVALID_RES_ID) {
          Logger.i(TAG, "No extension keyboard");
          return super.onTouchEvent(me);
        } else {
          // telling the main keyboard that the last touch was
          // canceled
          MotionEvent cancel =
              MotionEvent.obtain(
                  me.getDownTime(),
                  me.getEventTime(),
                  MotionEvent.ACTION_CANCEL,
                  me.getX(),
                  me.getY(),
                  0);
          super.onTouchEvent(cancel);
          cancel.recycle();

          mExtensionVisible = true;
          dismissAllKeyPreviews();
          if (mExtensionKey == null) {
            mExtensionKey = new AnyKey(new Row(getKeyboard()), getThemedKeyboardDimens());
            mExtensionKey.edgeFlags = 0;
            mExtensionKey.height = 1;
            mExtensionKey.width = 1;
            mExtensionKey.popupResId = extKbd.getKeyboardResId();
            mExtensionKey.externalResourcePopupLayout = mExtensionKey.popupResId != 0;
            mExtensionKey.x = getWidth() / 2;
            mExtensionKey.y = mExtensionKeyboardPopupOffset;
          }
          // so the popup will be right above your finger.
          mExtensionKey.x = ((int) me.getX());

          onLongPress(extKbd, mExtensionKey, mIsStickyExtensionKeyboard, getPointerTracker(me));
          return true;
        }
      } else {
        return super.onTouchEvent(me);
      }
    } else if (mExtensionVisible && me.getY() > mExtensionKeyboardYDismissPoint) {
      // closing the popup
      dismissPopupKeyboard();
      return true;
    } else {
      return super.onTouchEvent(me);
    }
  }

  @Override
  protected void onUpEvent(PointerTracker tracker, int x, int y, long eventTime) {
    super.onUpEvent(tracker, x, y, eventTime);
    mIsFirstDownEventInsideSpaceBar = false;
  }

  @Override
  protected void onCancelEvent(PointerTracker tracker) {
    super.onCancelEvent(tracker);
    mIsFirstDownEventInsideSpaceBar = false;
  }

  @Override
  public boolean dismissPopupKeyboard() {
    mExtensionKeyboardAreaEntranceTime = -1;
    mExtensionVisible = false;
    return super.dismissPopupKeyboard();
  }

  public void openUtilityKeyboard() {
    dismissAllKeyPreviews();
    if (mUtilityKey == null) {
      mUtilityKey = new AnyKey(new Row(getKeyboard()), getThemedKeyboardDimens());
      mUtilityKey.edgeFlags = Keyboard.EDGE_BOTTOM;
      mUtilityKey.height = 0;
      mUtilityKey.width = 0;
      mUtilityKey.popupResId = R.xml.ext_kbd_utility_utility;
      mUtilityKey.externalResourcePopupLayout = false;
      mUtilityKey.x = getWidth() / 2;
      mUtilityKey.y =
          getHeight() - getPaddingBottom() - getThemedKeyboardDimens().getSmallKeyHeight();
    }
    showMiniKeyboardForPopupKey(mDefaultAddOn, mUtilityKey, true);
  }

  public void requestInAnimation(Animation animation) {
    if (mAnimationLevel != AnimationsLevel.None) {
      mInAnimation = animation;
    } else {
      mInAnimation = null;
    }
  }

  @Override
  public void onDraw(Canvas canvas) {
    final boolean keyboardChanged = mKeyboardChanged;
    super.onDraw(canvas);
    // switching animation
    if (mAnimationLevel != AnimationsLevel.None && keyboardChanged && (mInAnimation != null)) {
      startAnimation(mInAnimation);
      mInAnimation = null;
    }

    if (mGestureTypingPathShouldBeDrawn) {
      mGestureDrawingHelper.draw(canvas);
    }

    // showing any requested watermark
    float watermarkX = mWatermarkEdgeX;
    final float watermarkY = getHeight() - mWatermarkDimen - mWatermarkMargin;
    for (Drawable watermark : mWatermarks) {
      watermarkX -= (mWatermarkDimen + mWatermarkMargin);
      canvas.translate(watermarkX, watermarkY);
      watermark.draw(canvas);
      canvas.translate(-watermarkX, -watermarkY);
    }
  }

  @Override
  public boolean resetInputView() {
    mTouchOffsetCalibrator.invalidateWord();
    return super.resetInputView();
  }

  @Override
  public void onViewNotRequired() {
    if (mTouchOffsetPersistence != null) {
      mTouchOffsetPersistence.flush();
    }
    mSharedPointerTrackersData.tapListener = null;
    mTouchOffsetCalibrator.invalidateWord();
    super.onViewNotRequired();
  }

  @Override
  public void setWatermark(@NonNull List<Drawable> watermarks) {
    mWatermarks.clear();
    mWatermarks.addAll(watermarks);
    for (Drawable watermark : mWatermarks) {
      watermark.setBounds(0, 0, mWatermarkDimen, mWatermarkDimen);
    }
    invalidate();
  }

  private static final class MutableKeyInfo implements KeyInfo {
    private float mCenterX;
    private float mCenterY;
    private float mWidth;
    private int mCodePoint;

    void set(float centerX, float centerY, float width, int codePoint) {
      mCenterX = centerX;
      mCenterY = centerY;
      mWidth = width;
      mCodePoint = codePoint;
    }

    @Override
    public float getCenterX() {
      return mCenterX;
    }

    @Override
    public float getCenterY() {
      return mCenterY;
    }

    @Override
    public float getWidth() {
      return mWidth;
    }

    @Override
    public int getCodePoint() {
      return mCodePoint;
    }
  }
}
