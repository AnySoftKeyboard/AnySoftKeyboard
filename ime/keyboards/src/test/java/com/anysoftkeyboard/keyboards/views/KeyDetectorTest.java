package com.anysoftkeyboard.keyboards.views;

import android.content.Context;
import android.content.res.XmlResourceParser;
import androidx.annotation.NonNull;
import com.anysoftkeyboard.AnySoftKeyboardPlainTestRunner;
import com.anysoftkeyboard.addons.AddOn;
import com.anysoftkeyboard.api.KeyCodes;
import com.anysoftkeyboard.keyboards.AnyKeyboard;
import com.anysoftkeyboard.keyboards.Keyboard;
import com.anysoftkeyboard.keyboards.KeyboardDimens;
import com.anysoftkeyboard.touchoffset.KeyInfo;
import com.anysoftkeyboard.touchoffset.TouchOffsetCalibrator;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;

@RunWith(AnySoftKeyboardPlainTestRunner.class)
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

  private TestAnyKeyboard mKeyboard;
  private TestAnyKey mKeyW;
  private TestAnyKey mKeyA;
  private TestAnyKey mKeyS;
  private TestAnyKey mSpaceKey;
  private TestAnyKey mShiftKey;
  private ProximityKeyDetector mDetector;

  @Before
  public void setUp() {
    final AddOn mockAddOn = Mockito.mock(AddOn.class);
    Mockito.doReturn(Mockito.mock(AddOn.AddOnResourceMapping.class))
        .when(mockAddOn)
        .getResourceMapping();
    final Context mockContext = Mockito.mock(Context.class);

    mKeyboard = new TestAnyKeyboard(mockAddOn, mockContext);
    final Keyboard.Row row = new Keyboard.Row(mKeyboard);
    row.rowEdgeFlags = 0;

    mKeyW = createKey(row, 104, 0, 100, 120, 4, 'w', 'W', false);
    mKeyA = createKey(row, 0, 126, 100, 120, 0, 'a', 'A', false);
    mKeyS = createKey(row, 104, 126, 100, 120, 4, 's', 'S', false);
    mSpaceKey = createKey(row, 0, 252, 204, 120, 0, KeyCodes.SPACE, KeyCodes.SPACE, false);
    mShiftKey = createKey(row, 208, 126, 100, 120, 4, KeyCodes.SHIFT, KeyCodes.SHIFT, false);

    mKeyboard.getKeys().add(mKeyW);
    mKeyboard.getKeys().add(mKeyA);
    mKeyboard.getKeys().add(mKeyS);
    mKeyboard.getKeys().add(mSpaceKey);
    mKeyboard.getKeys().add(mShiftKey);

    mDetector = new ProximityKeyDetector();
    mDetector.setKeyboard(mKeyboard, mShiftKey);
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
    final int x = Keyboard.Key.getCenterX(mKeyA);
    final int y = Keyboard.Key.getCenterY(mKeyA);

    final int[] baselineNearby = mDetector.newCodeArray().clone();
    final int baselineIndex = mDetector.getKeyIndexAndNearbyCodes(x, y, baselineNearby);
    Assert.assertEquals('a', mKeyboard.getKeys().get(baselineIndex).getPrimaryCode());
    Assert.assertEquals('a', baselineNearby[0]);

    final int dx = Keyboard.Key.getCenterX(mKeyS) - x;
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
    final int x = Keyboard.Key.getCenterX(mKeyA);
    final int y = Keyboard.Key.getCenterY(mKeyA);
    final int[] baselineNearby = mDetector.newCodeArray().clone();
    final int baselineIndex = mDetector.getKeyIndexAndNearbyCodes(x, y, baselineNearby);

    final TouchOffsetCalibrator calibrator = new TouchOffsetCalibrator();
    mDetector.setTouchOffsetProvider(calibrator);
    final int[] unconfiguredNearby = mDetector.newCodeArray();
    Assert.assertEquals(
        baselineIndex, mDetector.getKeyIndexAndNearbyCodes(x, y, unconfiguredNearby));
    Assert.assertArrayEquals(baselineNearby, unconfiguredNearby);

    calibrator.configureProfile("test", mKeyboard.getMinWidth(), mKeyboard.getHeight(), 200f, 300f);
    final KeyInfo aInfo = toKeyInfo(mKeyA);
    for (int i = 0; i < 40; i++) {
      calibrator.recordTap(Keyboard.Key.getCenterX(mKeyS), Keyboard.Key.getCenterY(mKeyS), aInfo);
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

  @Test
  public void testLearned2DOffsetShiftsHorizontalAndVerticalDetectionAndNearbyCodes() {
    final int sCenterX = Keyboard.Key.getCenterX(mKeyS);
    final int sCenterY = Keyboard.Key.getCenterY(mKeyS);
    final int aCenterX = Keyboard.Key.getCenterX(mKeyA);
    final int aCenterY = Keyboard.Key.getCenterY(mKeyA);
    final int wCenterX = Keyboard.Key.getCenterX(mKeyW);
    final int wCenterY = Keyboard.Key.getCenterY(mKeyW);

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
    final int driftX = (mKeyS.x - Keyboard.Key.getCenterX(mKeyA)) + 6;
    final int driftY = 12;

    final TouchOffsetCalibrator calibrator = new TouchOffsetCalibrator();
    calibrator.configureProfile(
        "en", mKeyboard.getMinWidth(), mKeyboard.getHeight(), Math.abs(driftX) + 20f, 200f);
    final KeyInfo aInfo = toKeyInfo(mKeyA);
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
  public void testProximityDetectorEdgeCasesAndSpaceHandling() {
    final ProximityKeyDetector detector = new ProximityKeyDetector();
    Assert.assertEquals(0, detector.setKeyboard(null, null).length);
    Assert.assertEquals(0, detector.getKeyIndexAndNearbyCodes(10, 10, detector.newCodeArray()));
    Assert.assertFalse(detector.isKeyShifted(mKeyA));

    detector.setKeyboard(mKeyboard, mShiftKey);
    detector.setProximityThreshold(150);
    detector.setProximityCorrectionEnabled(true);

    final int[] nearbyWithSpace = detector.newCodeArray();
    final int spaceIndex =
        detector.getKeyIndexAndNearbyCodes(
            Keyboard.Key.getCenterX(mSpaceKey),
            Keyboard.Key.getCenterY(mSpaceKey),
            nearbyWithSpace);
    Assert.assertEquals(KeyCodes.SPACE, mKeyboard.getKeys().get(spaceIndex).getPrimaryCode());
    Assert.assertEquals(KeyCodes.SPACE, nearbyWithSpace[nearbyWithSpace.length - 1]);

    // Functional keys (< SPACE) are not detected via proximity or added to nearby codes.
    detector.setProximityThreshold(10);
    final int[] shiftNearby = detector.newCodeArray();
    final int shiftIndex =
        detector.getKeyIndexAndNearbyCodes(
            Keyboard.Key.getCenterX(mShiftKey), Keyboard.Key.getCenterY(mShiftKey), shiftNearby);
    Assert.assertEquals(4, shiftIndex);
    Assert.assertEquals(KeyDetector.NOT_A_KEY, shiftNearby[0]);

    // When proximity correction is disabled, taps outside all keys return NOT_A_KEY.
    detector.setProximityCorrectionEnabled(false);
    Assert.assertEquals(KeyDetector.NOT_A_KEY, detector.getKeyIndexAndNearbyCodes(0, 0, null));
  }

  @Test
  public void testIsKeyShiftedWithShiftKeyAndAlwaysShiftFlag() {
    final Keyboard.Row row = new Keyboard.Row(mKeyboard);
    final TestAnyKey shiftAlwaysKey = createKey(row, 0, 0, 50, 50, 0, 'q', 'Q', true);

    Assert.assertFalse(mDetector.isKeyShifted(mKeyA));
    Assert.assertFalse(mDetector.isKeyShifted(shiftAlwaysKey));

    mShiftKey.pressed = true;
    Assert.assertTrue(mDetector.isKeyShifted(mKeyA));
    mShiftKey.pressed = false;

    mKeyboard.setTestShifted(true);
    Assert.assertFalse(mDetector.isKeyShifted(mKeyA));
    Assert.assertTrue(mDetector.isKeyShifted(shiftAlwaysKey));

    mKeyboard.setShiftSupported(false);
    mShiftKey.pressed = true;
    Assert.assertFalse(mDetector.isKeyShifted(mKeyA));
    Assert.assertFalse(mDetector.isKeyShifted(shiftAlwaysKey));
  }

  @Test
  public void testMiniKeyboardKeyDetectorSlideAllowanceAndShift() {
    final MiniKeyboardKeyDetector miniDetector = new MiniKeyboardKeyDetector(40f);
    miniDetector.setKeyboard(mKeyboard, null);
    miniDetector.setCorrection(-10f, -10f);

    final int rawX = Keyboard.Key.getCenterX(mKeyW) + 10;
    final int rawY = Keyboard.Key.getCenterY(mKeyW) + 10;
    final int[] codes = miniDetector.newCodeArray();
    Assert.assertEquals(1, codes.length);
    Assert.assertEquals(0, miniDetector.getKeyIndexAndNearbyCodes(rawX, rawY, codes));
    Assert.assertEquals('w', codes[0]);

    // Shifted parent keyboard shifts mini-keyboard key codes.
    mKeyboard.setTestShifted(true);
    final int[] shiftedCodes = miniDetector.newCodeArray();
    Assert.assertEquals(0, miniDetector.getKeyIndexAndNearbyCodes(rawX, rawY, shiftedCodes));
    Assert.assertEquals('W', shiftedCodes[0]);

    // Beyond slideAllowance on positive Y returns NOT_A_KEY.
    Assert.assertEquals(
        KeyDetector.NOT_A_KEY, miniDetector.getKeyIndexAndNearbyCodes(10, 500, null));

    // Top slide allowance (y < 0) allows sqrt(2) * slideAllowance (~56px) above top edge.
    miniDetector.setCorrection(0f, 0f);
    Assert.assertEquals(0, miniDetector.getKeyIndexAndNearbyCodes(150, -50, null));
    Assert.assertEquals(
        KeyDetector.NOT_A_KEY, miniDetector.getKeyIndexAndNearbyCodes(150, -60, null));
  }

  private static TestAnyKey createKey(
      Keyboard.Row row,
      int x,
      int y,
      int width,
      int height,
      int gap,
      int code,
      int shiftedCode,
      boolean shiftAlways) {
    TestAnyKey key = new TestAnyKey(row, TEST_DIMENS, code, shiftedCode, shiftAlways);
    key.x = x;
    key.y = y;
    key.width = width;
    key.height = height;
    key.gap = gap;
    key.enable();
    return key;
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

  private static class TestAnyKey extends AnyKeyboard.AnyKey {
    private final int mShiftedCode;
    private final boolean mShiftAlways;

    TestAnyKey(
        Keyboard.Row row, KeyboardDimens dimens, int code, int shiftedCode, boolean shiftAlways) {
      super(row, dimens);
      mCodes = new int[] {code};
      mShiftedCode = shiftedCode;
      mShiftAlways = shiftAlways;
    }

    @Override
    public int getCodeAtIndex(int index, boolean isShifted) {
      return isShifted ? mShiftedCode : super.getCodeAtIndex(index, false);
    }

    @Override
    public boolean isShiftCodesAlways() {
      return mShiftAlways;
    }
  }

  private static class TestAnyKeyboard extends AnyKeyboard {
    private boolean mShiftSupported = true;
    private boolean mTestShifted = false;

    TestAnyKeyboard(@NonNull AddOn addOn, @NonNull Context context) {
      super(addOn, context, 0, KEYBOARD_ROW_MODE_NORMAL);
    }

    void setShiftSupported(boolean supported) {
      mShiftSupported = supported;
    }

    void setTestShifted(boolean shifted) {
      mTestShifted = shifted;
    }

    @Override
    public boolean keyboardSupportShift() {
      return mShiftSupported;
    }

    @Override
    public boolean isShifted() {
      return mTestShifted;
    }

    @Override
    public int getMinWidth() {
      return 1080;
    }

    @Override
    public int getHeight() {
      return 372;
    }

    @Override
    public int[] getNearestKeysIndices(int x, int y) {
      final int count = getKeys().size();
      final int[] indices = new int[count];
      for (int i = 0; i < count; i++) {
        indices[i] = i;
      }
      return indices;
    }

    @Override
    public boolean isAlphabetKeyboard() {
      return true;
    }

    @Override
    public String getDefaultDictionaryLocale() {
      return "en";
    }

    @Override
    public char[] getSentenceSeparators() {
      return new char[0];
    }

    @NonNull
    @Override
    public CharSequence getKeyboardName() {
      return "test";
    }

    @Override
    public int getKeyboardIconResId() {
      return 0;
    }

    @NonNull
    @Override
    public String getKeyboardId() {
      return "test";
    }

    @Override
    protected Key createKeyFromXml(
        @NonNull AddOn.AddOnResourceMapping resourceMapping,
        Context askContext,
        Context keyboardContext,
        Row parent,
        KeyboardDimens keyboardDimens,
        int x,
        int y,
        XmlResourceParser parser) {
      return new AnyKey(parent, keyboardDimens);
    }
  }
}
