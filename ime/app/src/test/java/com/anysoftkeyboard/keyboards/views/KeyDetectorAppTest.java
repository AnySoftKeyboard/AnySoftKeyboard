package com.anysoftkeyboard.keyboards.views;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;

import android.content.Context;
import androidx.annotation.NonNull;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.keyboards.AnyKeyboard;
import com.anysoftkeyboard.keyboards.Keyboard;
import com.anysoftkeyboard.keyboards.KeyboardDimens;
import com.menny.android.anysoftkeyboard.AnyApplication;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class KeyDetectorAppTest {

  private static final KeyboardDimens TEST_DIMENS =
      new KeyboardDimens() {
        @Override
        public int getKeyboardMaxWidth() {
          return 1080;
        }

        @Override
        public float getKeyHorizontalGap() {
          return 4f;
        }

        @Override
        public float getRowVerticalGap() {
          return 6f;
        }

        @Override
        public int getNormalKeyHeight() {
          return 120;
        }

        @Override
        public int getSmallKeyHeight() {
          return 90;
        }

        @Override
        public int getLargeKeyHeight() {
          return 150;
        }

        @Override
        public float getPaddingBottom() {
          return 0f;
        }
      };

  private AnyKeyboard mKeyboard;
  private ProximityKeyDetector mDetector;

  @Before
  public void setUp() {
    final Context context = getApplicationContext();
    mKeyboard =
        AnyApplication.getKeyboardFactory(context)
            .getEnabledAddOn()
            .createKeyboard(Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    mKeyboard.loadKeyboard(TEST_DIMENS);

    mDetector = new ProximityKeyDetector();
    mDetector.setKeyboard(mKeyboard, mKeyboard.getShiftKey());
    mDetector.setProximityCorrectionEnabled(true);
    int dimensionSum = 0;
    for (Keyboard.Key key : mKeyboard.getKeys()) {
      dimensionSum += Math.min(key.width, key.height) + key.gap;
    }
    mDetector.setProximityThreshold((int) (dimensionSum * 1.4f / mKeyboard.getKeys().size()));
  }

  @Test
  public void testPointerTrackerPreservesRawCoordinatesAndAvoidsDoubleShift() {
    final Keyboard.Key aKey = findKey('a');
    final AnyKeyboard.AnyKey sKey = findKey('s');
    final int aX = Keyboard.Key.getCenterX(aKey);
    final int aY = Keyboard.Key.getCenterY(aKey);
    final int shiftX = Keyboard.Key.getCenterX(sKey) - aX;
    final int shiftY = Keyboard.Key.getCenterY(sKey) - aY;

    mDetector.setTouchOffsetProvider(
        (rawX, rawY, outOffset) -> {
          outOffset[0] = shiftX;
          outOffset[1] = shiftY;
        });

    final PointerTracker.UIProxy proxy = Mockito.mock(PointerTracker.UIProxy.class);
    final AnyKeyboardViewBase.KeyPressTimingHandler handler =
        Mockito.mock(AnyKeyboardViewBase.KeyPressTimingHandler.class);
    final OnKeyboardActionListener listener = Mockito.mock(OnKeyboardActionListener.class);
    Mockito.when(listener.onGestureTypingInputStart(anyInt(), anyInt(), any(), Mockito.anyLong()))
        .thenReturn(true);

    final PointerTracker.SharedPointerTrackersData sharedData =
        new PointerTracker.SharedPointerTrackersData();
    final PointerTracker tracker = new PointerTracker(0, handler, mDetector, proxy, 10, sharedData);
    tracker.setKeyboard(mKeyboard.getKeys().toArray(new Keyboard.Key[0]));
    tracker.setOnKeyboardActionListener(listener);

    tracker.onDownEvent(aX, aY, 100L);
    Assert.assertEquals(aX, tracker.getLastX());
    Assert.assertEquals(aY, tracker.getLastY());
    Mockito.verify(listener).onPress('s');
    Mockito.verify(listener).onFirstDownKey('s');
    Mockito.verify(listener).onGestureTypingInputStart(eq(aX), eq(aY), same(sKey), eq(100L));

    tracker.onMoveEvent(aX + 2, aY + 1, 150L);
    Assert.assertEquals(aX + 2, tracker.getLastX());
    Assert.assertEquals(aY + 1, tracker.getLastY());
    Mockito.verify(listener).onGestureTypingInput(eq(aX + 2), eq(aY + 1), eq(150L));

    // Forced release path (e.g. PointerQueue.releaseAllPointersOlderThan) passes lastX/lastY
    // directly to onUpEvent; must shift only once to 's' and not double-shift onto 'd'.
    Mockito.when(listener.onGestureTypingInputDone()).thenReturn(false);
    tracker.onUpEvent(tracker.getLastX(), tracker.getLastY(), 250L);
    Mockito.verify(listener).onKey(eq((int) 's'), same(sKey), anyInt(), any(), eq(true));
  }

  @NonNull
  private AnyKeyboard.AnyKey findKey(int code) {
    for (Keyboard.Key key : mKeyboard.getKeys()) {
      if (key.getPrimaryCode() == code) return (AnyKeyboard.AnyKey) key;
    }
    throw new AssertionError("Missing key for code " + code);
  }
}
