package com.anysoftkeyboard.keyboards.views;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;

import android.content.Context;
import androidx.annotation.NonNull;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.addons.DefaultAddOn;
import com.anysoftkeyboard.keyboards.AnyKeyboard;
import com.anysoftkeyboard.keyboards.AnyPopupKeyboard;
import com.anysoftkeyboard.keyboards.Keyboard;
import com.anysoftkeyboard.keyboards.KeyboardDimens;
import com.anysoftkeyboard.touchoffset.KeyInfo;
import com.anysoftkeyboard.touchoffset.TouchOffsetCalibrator;
import com.menny.android.anysoftkeyboard.AnyApplication;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class KeyDetectorTest {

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
  public void testBypassWhenProviderIsNullAndAfterClearing() {
    Assert.assertNull(mDetector.getTouchOffsetProvider());
    final Keyboard.Key aKey = findKey('a');
    final Keyboard.Key sKey = findKey('s');
    final int x = Keyboard.Key.getCenterX(aKey);
    final int y = Keyboard.Key.getCenterY(aKey);

    final int[] baselineNearby = mDetector.newCodeArray().clone();
    final int baselineIndex = mDetector.getKeyIndexAndNearbyCodes(x, y, baselineNearby);
    Assert.assertEquals('a', mKeyboard.getKeys().get(baselineIndex).getPrimaryCode());
    Assert.assertEquals('a', baselineNearby[0]);

    final int dx = Keyboard.Key.getCenterX(sKey) - x;
    mDetector.setTouchOffsetProvider(
        (rawX, rawY, outOffset) -> {
          outOffset[0] = dx;
          outOffset[1] = 0f;
        });
    final int shiftedIndex = mDetector.getKeyIndexAndNearbyCodes(x, y, mDetector.newCodeArray());
    Assert.assertEquals('s', mKeyboard.getKeys().get(shiftedIndex).getPrimaryCode());

    mDetector.setTouchOffsetProvider(null);
    Assert.assertNull(mDetector.getTouchOffsetProvider());
    final int[] clearedNearby = mDetector.newCodeArray();
    final int clearedIndex = mDetector.getKeyIndexAndNearbyCodes(x, y, clearedNearby);
    Assert.assertEquals(baselineIndex, clearedIndex);
    Assert.assertArrayEquals(baselineNearby, clearedNearby);
  }

  @Test
  public void testBypassWhenCalibratorIsUnconfiguredOrDisabled() {
    final Keyboard.Key aKey = findKey('a');
    final int x = Keyboard.Key.getCenterX(aKey);
    final int y = Keyboard.Key.getCenterY(aKey);
    final int[] baselineNearby = mDetector.newCodeArray().clone();
    final int baselineIndex = mDetector.getKeyIndexAndNearbyCodes(x, y, baselineNearby);

    final TouchOffsetCalibrator calibrator = new TouchOffsetCalibrator();
    mDetector.setTouchOffsetProvider(calibrator);
    final int[] unconfiguredNearby = mDetector.newCodeArray();
    Assert.assertEquals(
        baselineIndex, mDetector.getKeyIndexAndNearbyCodes(x, y, unconfiguredNearby));
    Assert.assertArrayEquals(baselineNearby, unconfiguredNearby);

    calibrator.configureProfile("test", mKeyboard.getMinWidth(), mKeyboard.getHeight(), 200f, 300f);
    final Keyboard.Key sKey = findKey('s');
    final KeyInfo aInfo = toKeyInfo(aKey);
    for (int i = 0; i < 40; i++) {
      calibrator.recordTap(Keyboard.Key.getCenterX(sKey), Keyboard.Key.getCenterY(sKey), aInfo);
      calibrator.commitWord("a", "a", codePoint -> aInfo);
    }

    calibrator.setEnabled(false);
    final int[] disabledNearby = mDetector.newCodeArray();
    Assert.assertEquals(baselineIndex, mDetector.getKeyIndexAndNearbyCodes(x, y, disabledNearby));
    Assert.assertArrayEquals(baselineNearby, disabledNearby);
  }

  @Test
  public void testStaticCorrectionAppliedBeforeQueryingOffsetProvider() {
    final int correctionX = -15;
    final int correctionY = -25;
    mDetector.setCorrection(correctionX, correctionY);

    final float[] capturedQuery = new float[2];
    mDetector.setTouchOffsetProvider(
        (rawX, rawY, outOffset) -> {
          capturedQuery[0] = rawX;
          capturedQuery[1] = rawY;
          outOffset[0] = 5.4f;
          outOffset[1] = -3.6f;
        });

    final int rawViewX = 215;
    final int rawViewY = 175;
    Assert.assertEquals(200, mDetector.toKeyboardContentX(rawViewX));
    Assert.assertEquals(150, mDetector.toKeyboardContentY(rawViewY));

    final int[] outCoords = new int[2];
    mDetector.getCorrectedTouchCoordinates(rawViewX, rawViewY, outCoords);

    Assert.assertEquals(200f, capturedQuery[0], 0f);
    Assert.assertEquals(150f, capturedQuery[1], 0f);
    Assert.assertEquals(205, outCoords[0]);
    Assert.assertEquals(146, outCoords[1]);
  }

  @Test
  public void testLearned2DOffsetShiftsHorizontalAndVerticalDetectionAndNearbyCodes() {
    final Keyboard.Key wKey = findKey('w');
    final Keyboard.Key aKey = findKey('a');
    final Keyboard.Key sKey = findKey('s');

    final int sCenterX = Keyboard.Key.getCenterX(sKey);
    final int sCenterY = Keyboard.Key.getCenterY(sKey);
    final int aCenterX = Keyboard.Key.getCenterX(aKey);
    final int aCenterY = Keyboard.Key.getCenterY(aKey);
    final int wCenterX = Keyboard.Key.getCenterX(wKey);
    final int wCenterY = Keyboard.Key.getCenterY(wKey);

    // Horizontal shift from 'a' onto 's'
    mDetector.setTouchOffsetProvider(
        (rawX, rawY, outOffset) -> {
          outOffset[0] = sCenterX - aCenterX;
          outOffset[1] = 0f;
        });
    final int[] horizontalNearby = mDetector.newCodeArray();
    final int horizontalIndex =
        mDetector.getKeyIndexAndNearbyCodes(aCenterX, aCenterY, horizontalNearby);
    Assert.assertEquals('s', mKeyboard.getKeys().get(horizontalIndex).getPrimaryCode());
    Assert.assertEquals('s', horizontalNearby[0]);

    // Vertical + horizontal shift from 'w' onto 's'
    mDetector.setTouchOffsetProvider(
        (rawX, rawY, outOffset) -> {
          outOffset[0] = sCenterX - wCenterX;
          outOffset[1] = sCenterY - wCenterY;
        });
    final int[] verticalNearby = mDetector.newCodeArray();
    final int verticalIndex =
        mDetector.getKeyIndexAndNearbyCodes(wCenterX, wCenterY, verticalNearby);
    Assert.assertEquals('s', mKeyboard.getKeys().get(verticalIndex).getPrimaryCode());
    Assert.assertEquals('s', verticalNearby[0]);

    // Compare nearbyCodes ordering against an unshifted touch at 's' center
    final int[] verticalNearbyCopy = verticalNearby.clone();
    mDetector.setTouchOffsetProvider(null);
    final int[] expectedAtS = mDetector.newCodeArray();
    mDetector.getKeyIndexAndNearbyCodes(sCenterX, sCenterY, expectedAtS);
    Assert.assertArrayEquals(expectedAtS, verticalNearbyCopy);
  }

  @Test
  public void testTrainedTouchOffsetCalibratorCompensatesBorderTap() {
    final Keyboard.Key aKey = findKey('a');
    final Keyboard.Key sKey = findKey('s');
    final int driftX = (sKey.x - Keyboard.Key.getCenterX(aKey)) + 6;
    final int driftY = 12;

    final TouchOffsetCalibrator calibrator = new TouchOffsetCalibrator();
    calibrator.configureProfile(
        "en", mKeyboard.getMinWidth(), mKeyboard.getHeight(), Math.abs(driftX) + 20f, 200f);
    final KeyInfo aInfo = toKeyInfo(aKey);
    for (int i = 0; i < 40; i++) {
      calibrator.recordTap(aInfo.getCenterX() + driftX, aInfo.getCenterY() + driftY, aInfo);
      calibrator.commitWord("a", "a", codePoint -> aInfo);
    }

    // Without calibration, tapping past 'a' right edge hits 's'.
    final int driftedTapX = Math.round(aInfo.getCenterX() + driftX);
    final int driftedTapY = Math.round(aInfo.getCenterY() + driftY);
    final int uncalibratedIndex =
        mDetector.getKeyIndexAndNearbyCodes(driftedTapX, driftedTapY, null);
    Assert.assertEquals('s', mKeyboard.getKeys().get(uncalibratedIndex).getPrimaryCode());

    // With learned offset attached, the same drifted tap resolves back to 'a'.
    mDetector.setTouchOffsetProvider(calibrator);
    final int[] nearby = mDetector.newCodeArray();
    final int calibratedIndex =
        mDetector.getKeyIndexAndNearbyCodes(driftedTapX, driftedTapY, nearby);
    Assert.assertEquals('a', mKeyboard.getKeys().get(calibratedIndex).getPrimaryCode());
    Assert.assertEquals('a', nearby[0]);
  }

  @Test
  public void testMiniKeyboardKeyDetectorUnaffectedWhenNoProviderAttached() {
    final Context context = getApplicationContext();
    final AnyPopupKeyboard popupKeyboard =
        new AnyPopupKeyboard(new DefaultAddOn(context, context), context, "abc", TEST_DIMENS, "");
    final MiniKeyboardKeyDetector miniDetector = new MiniKeyboardKeyDetector(40f);
    final Keyboard.Key[] miniKeys = miniDetector.setKeyboard(popupKeyboard, null);
    miniDetector.setCorrection(-10f, -10f);

    Assert.assertNull(miniDetector.getTouchOffsetProvider());
    final Keyboard.Key target = miniKeys[1];
    final int rawX = Keyboard.Key.getCenterX(target) + 10;
    final int rawY = Keyboard.Key.getCenterY(target) + 10;
    final int[] codes = miniDetector.newCodeArray();
    final int index = miniDetector.getKeyIndexAndNearbyCodes(rawX, rawY, codes);
    Assert.assertEquals(1, index);
    Assert.assertEquals(target.getPrimaryCode(), codes[0]);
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

  @Test
  public void testNonFiniteProviderOffsetsFallBackToZero() {
    mDetector.setCorrection(-10f, -20f);
    final int[] outCoords = new int[2];

    mDetector.setTouchOffsetProvider(
        (rawX, rawY, outOffset) -> {
          outOffset[0] = Float.POSITIVE_INFINITY;
          outOffset[1] = Float.NEGATIVE_INFINITY;
        });
    mDetector.getCorrectedTouchCoordinates(210, 170, outCoords);
    Assert.assertEquals(200, outCoords[0]);
    Assert.assertEquals(150, outCoords[1]);

    mDetector.setTouchOffsetProvider(
        (rawX, rawY, outOffset) -> {
          outOffset[0] = Float.NaN;
          outOffset[1] = 4.6f;
        });
    mDetector.getCorrectedTouchCoordinates(210, 170, outCoords);
    Assert.assertEquals(200, outCoords[0]);
    Assert.assertEquals(155, outCoords[1]);

    mDetector.setTouchOffsetProvider(
        (rawX, rawY, outOffset) -> {
          outOffset[0] = -3.6f;
          outOffset[1] = Float.NaN;
        });
    mDetector.getCorrectedTouchCoordinates(210, 170, outCoords);
    Assert.assertEquals(196, outCoords[0]);
    Assert.assertEquals(150, outCoords[1]);
  }

  @NonNull
  private AnyKeyboard.AnyKey findKey(int code) {
    for (Keyboard.Key key : mKeyboard.getKeys()) {
      if (key.getPrimaryCode() == code) return (AnyKeyboard.AnyKey) key;
    }
    throw new AssertionError("Missing key for code " + code);
  }

  private static KeyInfo toKeyInfo(Keyboard.Key key) {
    return new KeyInfo() {
      @Override
      public float getCenterX() {
        return Keyboard.Key.getCenterX(key);
      }

      @Override
      public float getCenterY() {
        return Keyboard.Key.getCenterY(key);
      }

      @Override
      public float getWidth() {
        return key.width;
      }

      @Override
      public int getCodePoint() {
        return key.getPrimaryCode();
      }
    };
  }
}
