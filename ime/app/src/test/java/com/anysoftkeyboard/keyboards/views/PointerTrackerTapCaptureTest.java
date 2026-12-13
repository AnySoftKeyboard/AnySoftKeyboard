package com.anysoftkeyboard.keyboards.views;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;

import android.content.Context;
import androidx.annotation.NonNull;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.api.KeyCodes;
import com.anysoftkeyboard.keyboards.AnyKeyboard;
import com.anysoftkeyboard.keyboards.Keyboard;
import com.anysoftkeyboard.keyboards.KeyboardDimens;
import com.menny.android.anysoftkeyboard.AnyApplication;
import java.util.ArrayList;
import java.util.List;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class PointerTrackerTapCaptureTest {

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

  private static final class RecordedTap {
    final int contentX;
    final int contentY;
    final Keyboard.Key key;
    final int codePoint;

    RecordedTap(int contentX, int contentY, Keyboard.Key key, int codePoint) {
      this.contentX = contentX;
      this.contentY = contentY;
      this.key = key;
      this.codePoint = codePoint;
    }
  }

  private AnyKeyboard mKeyboard;
  private ProximityKeyDetector mDetector;
  private PointerTracker.UIProxy mProxy;
  private AnyKeyboardViewBase.KeyPressTimingHandler mHandler;
  private OnKeyboardActionListener mListener;
  private PointerTracker.SharedPointerTrackersData mSharedData;
  private PointerTracker mTracker;
  private List<RecordedTap> mRecordedTaps;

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

    mProxy = Mockito.mock(PointerTracker.UIProxy.class);
    mHandler = Mockito.mock(AnyKeyboardViewBase.KeyPressTimingHandler.class);
    mListener = Mockito.mock(OnKeyboardActionListener.class);
    mSharedData = new PointerTracker.SharedPointerTrackersData();
    mSharedData.delayBeforeKeyRepeatStart = 350;
    mSharedData.longPressKeyTimeout = 350;
    mSharedData.multiTapKeyTimeout = 700;
    Assert.assertNull(mSharedData.tapListener);

    mRecordedTaps = new ArrayList<>();
    mSharedData.tapListener =
        (rawContentX, rawContentY, key, codePoint) ->
            mRecordedTaps.add(new RecordedTap(rawContentX, rawContentY, key, codePoint));

    mTracker = new PointerTracker(0, mHandler, mDetector, mProxy, 10, mSharedData);
    mTracker.setKeyboard(mKeyboard.getKeys().toArray(new Keyboard.Key[0]));
    mTracker.setOnKeyboardActionListener(mListener);
  }

  @Test
  public void testCapturesUnshiftedContentCoordinatesWithActiveTouchOffset() {
    final int paddingLeft = 14;
    final int paddingTop = 10;
    final int verticalCorrection = -8;
    mDetector.setCorrection(-paddingLeft, -paddingTop + verticalCorrection);

    final Keyboard.Key aKey = findKey('a');
    final Keyboard.Key sKey = findKey('s');
    final int aCenterX = Keyboard.Key.getCenterX(aKey);
    final int aCenterY = Keyboard.Key.getCenterY(aKey);
    final int shiftX = Keyboard.Key.getCenterX(sKey) - aCenterX;
    final int shiftY = Keyboard.Key.getCenterY(sKey) - aCenterY;

    mDetector.setTouchOffsetProvider(
        (rawX, rawY, outOffset) -> {
          outOffset[0] = shiftX;
          outOffset[1] = shiftY;
        });

    // View coordinates that map to 'a' center in content space after static correction only.
    final int viewX = aCenterX + paddingLeft;
    final int viewY = aCenterY + paddingTop - verticalCorrection;
    mTracker.onDownEvent(viewX, viewY, 100L);
    mTracker.onUpEvent(viewX, viewY, 140L);

    Assert.assertEquals(1, mRecordedTaps.size());
    RecordedTap tap = mRecordedTaps.get(0);
    // Learned offset shifted key detection to 's', while recorded tap stays unshifted at 'a'.
    Assert.assertSame(sKey, tap.key);
    Assert.assertEquals('s', tap.codePoint);
    Assert.assertEquals(aCenterX, tap.contentX);
    Assert.assertEquals(aCenterY, tap.contentY);
    Assert.assertEquals(viewX, mTracker.getLastX());
    Assert.assertEquals(viewY, mTracker.getLastY());
  }

  @Test
  public void testSkipsGestureTypingSwipe() {
    Mockito.when(mListener.onGestureTypingInputStart(anyInt(), anyInt(), any(), anyLong()))
        .thenReturn(true);
    Mockito.when(mListener.onGestureTypingInputDone()).thenReturn(true);

    final Keyboard.Key aKey = findKey('a');
    final Keyboard.Key sKey = findKey('s');
    mTracker.onDownEvent(Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), 100L);
    mTracker.onMoveEvent(Keyboard.Key.getCenterX(sKey), Keyboard.Key.getCenterY(sKey), 150L);
    mTracker.onUpEvent(Keyboard.Key.getCenterX(sKey), Keyboard.Key.getCenterY(sKey), 200L);

    Assert.assertTrue(mRecordedTaps.isEmpty());

    // Even if onGestureTypingInputDone returns false, gesture swipes must not record a tap.
    Mockito.when(mListener.onGestureTypingInputDone()).thenReturn(false);
    mTracker.onDownEvent(Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), 300L);
    mTracker.onMoveEvent(Keyboard.Key.getCenterX(sKey), Keyboard.Key.getCenterY(sKey), 350L);
    mTracker.onUpEvent(Keyboard.Key.getCenterX(sKey), Keyboard.Key.getCenterY(sKey), 400L);

    Assert.assertTrue(mRecordedTaps.isEmpty());
  }

  @Test
  public void testSkipsSpacebarCursorSlide() {
    mSharedData.spaceBarSlideMovesCursor = true;
    mSharedData.spaceBarSlideStepPx = 20;
    final Keyboard.Key spaceKey = findKey(KeyCodes.SPACE);
    final int startX = Keyboard.Key.getCenterX(spaceKey);
    final int startY = Keyboard.Key.getCenterY(spaceKey);

    mTracker.onDownEvent(startX, startY, 100L);
    mTracker.onMoveEvent(startX + 45, startY, 150L);
    mTracker.onUpEvent(startX + 45, startY, 200L);

    Assert.assertTrue(mRecordedTaps.isEmpty());
  }

  @Test
  public void testSkipsAlreadyProcessedAndRepeatableKeys() {
    final Keyboard.Key aKey = findKey('a');
    mTracker.onDownEvent(Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), 100L);
    mTracker.setAlreadyProcessed();
    mTracker.onUpEvent(Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), 150L);
    Assert.assertTrue(mRecordedTaps.isEmpty());

    final Keyboard.Key deleteKey = findKey(KeyCodes.DELETE);
    mTracker.onDownEvent(
        Keyboard.Key.getCenterX(deleteKey), Keyboard.Key.getCenterY(deleteKey), 300L);
    mTracker.repeatKey(mKeyboard.getKeys().indexOf(deleteKey));
    mTracker.onUpEvent(
        Keyboard.Key.getCenterX(deleteKey), Keyboard.Key.getCenterY(deleteKey), 500L);
    Assert.assertTrue(mRecordedTaps.isEmpty());
  }

  @Test
  public void testSkipsMultiCodeMultiTapButRecordsRepeatedSingleCodeKey() {
    final Keyboard.Key aKey = findKey('a');
    final int aX = Keyboard.Key.getCenterX(aKey);
    final int aY = Keyboard.Key.getCenterY(aKey);

    // Double-tapping a single-code letter key within multiTapKeyTimeout (e.g. "book") records both.
    mTracker.onDownEvent(aX, aY, 100L);
    mTracker.onUpEvent(aX, aY, 130L);
    mTracker.onDownEvent(aX, aY, 200L);
    mTracker.onUpEvent(aX, aY, 230L);
    Assert.assertEquals(2, mRecordedTaps.size());
    mRecordedTaps.clear();

    // Multi-code key cycling must be skipped.
    final Keyboard.Key multiTapKey = Mockito.spy(findKey('s'));
    Mockito.doReturn(3).when(multiTapKey).getCodesCount();
    Mockito.doReturn((int) 's').when(multiTapKey).getMultiTapCode(0);
    Mockito.doReturn((int) 'z').when(multiTapKey).getMultiTapCode(1);
    final Keyboard.Key[] keysWithMultiTap = mKeyboard.getKeys().toArray(new Keyboard.Key[0]);
    final int sIndex = mKeyboard.getKeys().indexOf(findKey('s'));
    keysWithMultiTap[sIndex] = multiTapKey;
    mTracker.setKeyboard(keysWithMultiTap);

    final int sX = Keyboard.Key.getCenterX(multiTapKey);
    final int sY = Keyboard.Key.getCenterY(multiTapKey);
    mTracker.onDownEvent(sX, sY, 1000L);
    mTracker.onUpEvent(sX, sY, 1030L);
    mTracker.onDownEvent(sX, sY, 1100L);
    mTracker.onUpEvent(sX, sY, 1130L);
    Assert.assertTrue(mRecordedTaps.isEmpty());
  }

  @Test
  public void testSkipsTypedTextTextAndControlKeys() {
    final Keyboard.Key typedTextKey = Mockito.spy(findKey('q'));
    typedTextKey.typedText = "qu";
    final Keyboard.Key shiftedTypedTextKey = Mockito.spy(findKey('w'));
    shiftedTypedTextKey.shiftedTypedText = "WH";
    final Keyboard.Key textKey = Mockito.spy(findKey('e'));
    textKey.text = ".com";

    final Keyboard.Key[] keys = mKeyboard.getKeys().toArray(new Keyboard.Key[0]);
    keys[mKeyboard.getKeys().indexOf(findKey('q'))] = typedTextKey;
    keys[mKeyboard.getKeys().indexOf(findKey('w'))] = shiftedTypedTextKey;
    keys[mKeyboard.getKeys().indexOf(findKey('e'))] = textKey;
    mTracker.setKeyboard(keys);

    tapKey(typedTextKey, 100L);
    tapKey(textKey, 200L);
    mKeyboard.setShifted(true);
    mDetector.setKeyboard(mKeyboard, mKeyboard.getShiftKey());
    mKeyboard.getShiftKey().pressed = true;
    tapKey(shiftedTypedTextKey, 300L);
    mKeyboard.getShiftKey().pressed = false;
    mKeyboard.setShifted(false);

    tapKey(findKey(KeyCodes.SPACE), 400L);
    tapKey(findKey(KeyCodes.ENTER), 500L);
    tapKey(findKey(KeyCodes.SHIFT), 600L);

    Assert.assertTrue(mRecordedTaps.isEmpty());
  }

  @Test
  public void testCompositionWithTouchTrajectoryCorrectionEnabledAndDisabled() {
    final Keyboard.Key gKey = findKey('g');
    final Keyboard.Key hKey = findKey('h');
    final int startX = gKey.x + gKey.width - 2;
    final int startY = Keyboard.Key.getCenterY(gKey);
    // 12px past gKey boundary: within 15px fast-tap bounce threshold when enabled, outside 10px
    // static threshold when disabled.
    final int bounceUpX = gKey.x + gKey.width + 12;

    mSharedData.applyTouchTrajectoryCorrection = true;
    mTracker.onDownEvent(startX, startY, 100L);
    mTracker.onUpEvent(bounceUpX, startY, 140L);
    Assert.assertEquals(1, mRecordedTaps.size());
    Assert.assertEquals('g', mRecordedTaps.get(0).codePoint);
    Assert.assertEquals(startX, mRecordedTaps.get(0).contentX);
    mRecordedTaps.clear();

    // Fast tap blending (20px past gKey boundary -> 0.6 * startX + 0.4 * blendUpX).
    final int blendUpX = gKey.x + gKey.width + 20;
    final int expectedBlendedX = Math.round(0.6f * startX + 0.4f * blendUpX);
    mTracker.onDownEvent(startX, startY, 200L);
    mTracker.onUpEvent(blendUpX, startY, 240L);
    Assert.assertEquals(1, mRecordedTaps.size());
    Assert.assertSame(hKey, mRecordedTaps.get(0).key);
    Assert.assertEquals('h', mRecordedTaps.get(0).codePoint);
    Assert.assertEquals(expectedBlendedX, mRecordedTaps.get(0).contentX);
    mRecordedTaps.clear();

    // With trajectory correction disabled, the 12px move goes directly to hKey at raw up X.
    mSharedData.applyTouchTrajectoryCorrection = false;
    mTracker.onDownEvent(startX, startY, 300L);
    mTracker.onUpEvent(bounceUpX, startY, 340L);
    Assert.assertEquals(1, mRecordedTaps.size());
    Assert.assertSame(hKey, mRecordedTaps.get(0).key);
    Assert.assertEquals('h', mRecordedTaps.get(0).codePoint);
    Assert.assertEquals(bounceUpX, mRecordedTaps.get(0).contentX);
  }

  private void tapKey(@NonNull Keyboard.Key key, long downTime) {
    final int x = Keyboard.Key.getCenterX(key);
    final int y = Keyboard.Key.getCenterY(key);
    mTracker.onDownEvent(x, y, downTime);
    mTracker.onUpEvent(x, y, downTime + 30L);
  }

  @NonNull
  private Keyboard.Key findKey(int code) {
    for (Keyboard.Key key : mKeyboard.getKeys()) {
      if (key.getPrimaryCode() == code) return key;
    }
    throw new AssertionError("Missing key for code " + code);
  }
}
