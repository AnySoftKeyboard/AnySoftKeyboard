package com.anysoftkeyboard.keyboards.views;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import com.anysoftkeyboard.keyboards.AnyKeyboard;
import com.anysoftkeyboard.keyboards.Keyboard;
import com.anysoftkeyboard.prefs.AnimationsLevel;
import com.anysoftkeyboard.rx.GenericOnError;
import com.anysoftkeyboard.touchoffset.android.TouchOffsetOverlayDrawer;
import com.menny.android.anysoftkeyboard.AnyApplication;
import java.lang.ref.WeakReference;

/** Will render the keyboard view but will not provide ANY interactivity. */
public class DemoAnyKeyboardView extends AnyKeyboardView {
  private final TypingSimulator mTypingSimulator;
  private final TouchOffsetOverlayAnimator mOverlayAnimator;
  @Nullable private OnViewBitmapReadyListener mOnViewBitmapReadyListener = null;
  private float mKeyboardScale = 1f;
  @Nullable private TouchOffsetOverlayDrawer mTouchOffsetOverlayDrawer;
  @Nullable private float[] mTouchOffsetOverlayState;
  private float mTouchOffsetOverlayMaxOffsetPx;
  private float mOverlayProgress = 1f;

  public DemoAnyKeyboardView(Context context, AttributeSet attrs) {
    this(context, attrs, 0);
  }

  public DemoAnyKeyboardView(Context context, AttributeSet attrs, int defStyle) {
    super(context, attrs, defStyle);
    mTypingSimulator = new TypingSimulator(this);
    mOverlayAnimator = new TouchOffsetOverlayAnimator(this);
    mDisposables.add(
        mAnimationLevelSubject.subscribe(
            level -> mOverlayAnimator.setAnimationsEnabled(level != AnimationsLevel.None),
            GenericOnError.onError("DemoAnyKeyboardView.mAnimationLevelSubject")));

    // CHECKSTYLE:OFF: RawGetKeyboardTheme
    setKeyboardTheme(AnyApplication.getKeyboardThemeFactory(getContext()).getEnabledAddOn());
    // CHECKSTYLE:ON: RawGetKeyboardTheme
  }

  /**
   * Always the screen width, since {@link #onMeasure} and {@link #onDraw} scale the keyboard down
   * to the view. The current width of a reused view would shrink the keys but not the text.
   */
  @Override
  protected int getThemeKeyboardWidth() {
    return getResources().getDisplayMetrics().widthPixels;
  }

  @Override
  protected boolean shouldResizeKeyboardOnSizeChanged() {
    return false;
  }

  @Override
  protected boolean isTouchOffsetCalibrationSupported() {
    return false;
  }

  /**
   * Sets a read-only touch-offset field state to draw over the keyboard preview, or {@code null} to
   * clear the overlay.
   */
  public void setTouchOffsetOverlayState(@Nullable float[] state, float maxOffsetPx) {
    mTouchOffsetOverlayState = state == null ? null : state.clone();
    mTouchOffsetOverlayMaxOffsetPx = maxOffsetPx;
    if (state != null && mTouchOffsetOverlayDrawer == null) {
      mTouchOffsetOverlayDrawer =
          new TouchOffsetOverlayDrawer(getResources().getDisplayMetrics().density);
    }
    mOverlayAnimator.onStateUpdated(state != null);
    invalidate();
  }

  @VisibleForTesting
  public float getTouchOffsetOverlayProgress() {
    return mOverlayProgress;
  }

  private void setOverlayProgress(float progress) {
    if (Float.compare(mOverlayProgress, progress) != 0) {
      mOverlayProgress = progress;
      invalidate();
    }
  }

  @VisibleForTesting
  public float getKeyboardScale() {
    return mKeyboardScale;
  }

  @Override
  public void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
    AnyKeyboard keyboard = getKeyboard();
    if (keyboard == null) {
      super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    } else {
      final int fullWidth = keyboard.getMinWidth() + getPaddingLeft() + getPaddingRight();
      int width = fullWidth;
      if (MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED
          && MeasureSpec.getSize(widthMeasureSpec) < fullWidth) {
        width = MeasureSpec.getSize(widthMeasureSpec);
        mKeyboardScale = fullWidth > 0 ? ((float) width) / fullWidth : 1f;
      } else {
        mKeyboardScale = 1f;
      }
      int height = keyboard.getHeight() + getPaddingTop() + getPaddingBottom();
      setMeasuredDimension(width, (int) Math.ceil(height * mKeyboardScale));
    }
  }

  @Override
  public void onDraw(Canvas canvas) {
    final int saveCount = canvas.save();
    canvas.scale(mKeyboardScale, mKeyboardScale);
    super.onDraw(canvas);
    final AnyKeyboard keyboard = getKeyboard();
    if (keyboard != null && mTouchOffsetOverlayState != null && mTouchOffsetOverlayDrawer != null) {
      final int overlaySave = canvas.save();
      canvas.translate(getPaddingLeft(), getPaddingTop());
      mTouchOffsetOverlayDrawer.draw(
          canvas,
          keyboard.getMinWidth(),
          keyboard.getHeight(),
          mTouchOffsetOverlayState,
          mTouchOffsetOverlayMaxOffsetPx,
          mOverlayProgress);
      canvas.restoreToCount(overlaySave);
    }
    canvas.restoreToCount(saveCount);
  }

  @Override
  public boolean onTouchEvent(@NonNull MotionEvent me) {
    // not handling ANY touch event.
    return false;
  }

  private void simulateKeyTouchEvent(char keyChar, boolean isDownEvent) {
    final AnyKeyboard keyboard = getKeyboard();
    if (keyboard == null) return;

    for (Keyboard.Key key : keyboard.getKeys()) {
      if (key.getPrimaryCode() == keyChar) {
        final long eventTime = SystemClock.uptimeMillis();
        final long downEventTime = eventTime - (isDownEvent ? 0 : TypingSimulator.KEY_DOWN_DELAY);
        MotionEvent motionEvent =
            MotionEvent.obtain(
                downEventTime,
                eventTime,
                isDownEvent ? MotionEvent.ACTION_DOWN : MotionEvent.ACTION_UP,
                Keyboard.Key.getCenterX(key),
                Keyboard.Key.getCenterY(key),
                0);
        super.onTouchEvent(motionEvent);
        motionEvent.recycle();
      }
    }
  }

  private void simulateCancelTouchEvent() {
    final long eventTime = SystemClock.uptimeMillis();
    MotionEvent motionEvent =
        MotionEvent.obtain(eventTime, eventTime, MotionEvent.ACTION_CANCEL, 0, 0, 0);
    super.onTouchEvent(motionEvent);
    motionEvent.recycle();
  }

  public void setOnViewBitmapReadyListener(@NonNull OnViewBitmapReadyListener listener) {
    mOnViewBitmapReadyListener = listener;
  }

  @Override
  protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
    super.onLayout(changed, left, top, right, bottom);
    final OnViewBitmapReadyListener listener = mOnViewBitmapReadyListener;
    if (changed && listener != null && getWidth() > 0 && getHeight() > 0) {
      final Bitmap bitmap = generateBitmapFromView();
      if (bitmap != null) {
        listener.onViewBitmapReady(bitmap);
      }
    }
  }

  private Bitmap generateBitmapFromView() {
    Bitmap b = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(b);
    draw(c);
    return b;
  }

  public void setSimulatedTypingText(@Nullable String textToSimulate) {
    if (TextUtils.isEmpty(textToSimulate)) {
      mTypingSimulator.stopSimulating();
    } else {
      mTypingSimulator.startSimulating(textToSimulate);
    }
  }

  @Override
  protected void onDetachedFromWindow() {
    super.onDetachedFromWindow();
    mTypingSimulator.onViewDetach();
    mOverlayAnimator.onViewDetach();
  }

  @Override
  public void onStartTemporaryDetach() {
    super.onStartTemporaryDetach();
    mTypingSimulator.onViewDetach();
    mOverlayAnimator.onViewDetach();
  }

  @Override
  public void onFinishTemporaryDetach() {
    super.onFinishTemporaryDetach();
    mTypingSimulator.onViewAttach();
    mOverlayAnimator.onViewAttach();
  }

  @Override
  protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    mTypingSimulator.onViewAttach();
    mOverlayAnimator.onViewAttach();
  }

  @Override
  public void onViewNotRequired() {
    mTypingSimulator.stopSimulating();
    mOverlayAnimator.onViewDetach();
    super.onViewNotRequired();
  }

  private static boolean areSystemAnimatorsEnabled(@NonNull Context context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      return ValueAnimator.areAnimatorsEnabled();
    }
    return Settings.Global.getFloat(
            context.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        > 0f;
  }

  private static final class TouchOffsetOverlayAnimator extends Handler {
    private static final long INITIAL_PAUSE_MS = 300L;
    private static final long ANIMATION_DURATION_MS = 2000L;
    private static final long HOLD_DURATION_MS = 5000L;
    private static final long FRAME_INTERVAL_MS = 16L;

    private static final int MSG_START_GROWTH = 201;
    private static final int MSG_ANIMATE_FRAME = 202;
    private static final int MSG_RESET_AND_PAUSE = 203;

    private final WeakReference<DemoAnyKeyboardView> mViewRef;
    private final Interpolator mInterpolator = new DecelerateInterpolator();
    private long mAnimationStartMs;
    private boolean mIsAttached;
    private boolean mHasOverlayState;
    private boolean mAnimationsEnabled = true;

    private TouchOffsetOverlayAnimator(@NonNull DemoAnyKeyboardView view) {
      super(Looper.getMainLooper());
      mViewRef = new WeakReference<>(view);
    }

    void onStateUpdated(boolean hasState) {
      mHasOverlayState = hasState;
      syncLoopState();
    }

    void setAnimationsEnabled(boolean enabled) {
      if (mAnimationsEnabled == enabled) {
        return;
      }
      mAnimationsEnabled = enabled;
      syncLoopState();
    }

    void onViewAttach() {
      if (mIsAttached) {
        return;
      }
      mIsAttached = true;
      syncLoopState();
    }

    void onViewDetach() {
      if (!mIsAttached) {
        return;
      }
      mIsAttached = false;
      syncLoopState();
    }

    private boolean shouldRunLoop() {
      final DemoAnyKeyboardView view = mViewRef.get();
      return view != null
          && mIsAttached
          && mHasOverlayState
          && mAnimationsEnabled
          && areSystemAnimatorsEnabled(view.getContext());
    }

    private void syncLoopState() {
      removeMessages(MSG_START_GROWTH);
      removeMessages(MSG_ANIMATE_FRAME);
      removeMessages(MSG_RESET_AND_PAUSE);
      final DemoAnyKeyboardView target = mViewRef.get();
      if (target == null) {
        return;
      }
      if (shouldRunLoop()) {
        target.setOverlayProgress(0f);
        sendEmptyMessageDelayed(MSG_START_GROWTH, INITIAL_PAUSE_MS);
      } else {
        target.setOverlayProgress(1f);
      }
    }

    @Override
    public void handleMessage(@NonNull Message msg) {
      if (!shouldRunLoop()) {
        return;
      }
      final DemoAnyKeyboardView target = mViewRef.get();
      if (target == null) {
        return;
      }
      switch (msg.what) {
        case MSG_START_GROWTH:
          mAnimationStartMs = SystemClock.elapsedRealtime();
          sendEmptyMessageDelayed(MSG_ANIMATE_FRAME, FRAME_INTERVAL_MS);
          break;
        case MSG_ANIMATE_FRAME:
          final long elapsedMs = SystemClock.elapsedRealtime() - mAnimationStartMs;
          if (elapsedMs >= ANIMATION_DURATION_MS) {
            target.setOverlayProgress(1f);
            sendEmptyMessageDelayed(MSG_RESET_AND_PAUSE, HOLD_DURATION_MS);
          } else {
            final float fraction =
                Math.max(0f, Math.min(1f, elapsedMs / (float) ANIMATION_DURATION_MS));
            target.setOverlayProgress(mInterpolator.getInterpolation(fraction));
            sendEmptyMessageDelayed(MSG_ANIMATE_FRAME, FRAME_INTERVAL_MS);
          }
          break;
        case MSG_RESET_AND_PAUSE:
          target.setOverlayProgress(0f);
          sendEmptyMessageDelayed(MSG_START_GROWTH, INITIAL_PAUSE_MS);
          break;
        default:
          super.handleMessage(msg);
          break;
      }
    }
  }

  private static class TypingSimulator extends Handler {
    private static final long INITIAL_DELAY = 512;
    private static final long NEXT_KEY_DELAY = 256;
    private static final long NEXT_KEY_SPACE_DELAY = 512;
    private static final long NEXT_CYCLE_DELAY = 1024;
    private static final long KEY_DOWN_DELAY = 128;

    private static final int PRESS_MESSAGE = 109;
    private static final int RELEASE_MESSAGE = 110;
    private static final int CANCEL_MESSAGE = 111;

    private final WeakReference<DemoAnyKeyboardView> mDemoAnyKeyboardViewWeakReference;
    @NonNull private String mTextToSimulate = "";
    private int mSimulationIndex = 0;
    private boolean mIsEnabled;

    private TypingSimulator(@NonNull DemoAnyKeyboardView keyboardView) {
      super(Looper.getMainLooper());
      mDemoAnyKeyboardViewWeakReference = new WeakReference<>(keyboardView);
    }

    public void startSimulating(@NonNull String textToSimulate) {
      stopSimulating();
      mTextToSimulate = textToSimulate;
      if (!TextUtils.isEmpty(mTextToSimulate)) {
        sendMessageDelayed(obtainMessage(PRESS_MESSAGE), INITIAL_DELAY);
      }
    }

    public void stopSimulating() {
      clearPressMessages();
      mTextToSimulate = "";
      mSimulationIndex = 0;
    }

    private void clearPressMessages() {
      removeMessages(PRESS_MESSAGE);
      removeMessages(RELEASE_MESSAGE);
      removeMessages(CANCEL_MESSAGE);
    }

    @Override
    public void handleMessage(Message msg) {
      DemoAnyKeyboardView keyboardView = mDemoAnyKeyboardViewWeakReference.get();
      if (keyboardView == null || mTextToSimulate.length() == 0) return;
      final char keyToSimulate = mTextToSimulate.charAt(mSimulationIndex);
      switch (msg.what) {
        case PRESS_MESSAGE:
          if (mIsEnabled) keyboardView.simulateKeyTouchEvent(keyToSimulate, true);
          if (mIsEnabled) {
            sendMessageDelayed(obtainMessage(RELEASE_MESSAGE), KEY_DOWN_DELAY);
          }
          break;
        case RELEASE_MESSAGE:
          // sending RELEASE even if we are disabled
          keyboardView.simulateKeyTouchEvent(keyToSimulate, false);
          mSimulationIndex++;
          if (mSimulationIndex == mTextToSimulate.length()) {
            mSimulationIndex = 0;
            if (mIsEnabled) {
              sendMessageDelayed(obtainMessage(PRESS_MESSAGE), NEXT_CYCLE_DELAY);
            }
          } else {
            if (mIsEnabled) {
              sendMessageDelayed(
                  obtainMessage(PRESS_MESSAGE),
                  (keyToSimulate == ' ') ? NEXT_KEY_SPACE_DELAY : NEXT_KEY_DELAY);
            }
          }
          break;
        case CANCEL_MESSAGE:
          keyboardView.simulateCancelTouchEvent();
          keyboardView.resetInputView();
          break;
        default:
          super.handleMessage(msg);
          break;
      }
    }

    public void onViewDetach() {
      if (!mIsEnabled) return;

      mIsEnabled = false;
      clearPressMessages();
      sendMessage(obtainMessage(CANCEL_MESSAGE));
    }

    public void onViewAttach() {
      if (mIsEnabled) return;
      mIsEnabled = true;
      startSimulating(mTextToSimulate);
    }
  }

  public interface OnViewBitmapReadyListener {
    void onViewBitmapReady(Bitmap bitmap);
  }
}
