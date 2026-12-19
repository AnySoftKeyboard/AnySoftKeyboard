package com.anysoftkeyboard.keyboards.views;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;

import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Point;
import android.os.Build;
import android.os.UserManager;
import android.view.MotionEvent;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.fragment.app.FragmentActivity;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.ViewTestUtils;
import com.anysoftkeyboard.addons.DefaultAddOn;
import com.anysoftkeyboard.keyboards.AnyKeyboard;
import com.anysoftkeyboard.keyboards.CondenseType;
import com.anysoftkeyboard.keyboards.GenericKeyboard;
import com.anysoftkeyboard.keyboards.Keyboard;
import com.anysoftkeyboard.rx.TestRxSchedulers;
import com.anysoftkeyboard.test.SharedPrefsHelper;
import com.anysoftkeyboard.touchoffset.KeyInfo;
import com.anysoftkeyboard.touchoffset.TouchOffsetCalibrator;
import com.anysoftkeyboard.touchoffset.TouchOffsetProvider;
import com.anysoftkeyboard.touchoffset.android.TouchOffsetPersistence;
import com.anysoftkeyboard.touchoffset.android.TouchOffsetStorage;
import com.menny.android.anysoftkeyboard.AnyApplication;
import com.menny.android.anysoftkeyboard.AnyRoboApplication;
import com.menny.android.anysoftkeyboard.R;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.robolectric.Robolectric;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;
import org.robolectric.shadows.ShadowUserManager;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
@LooperMode(LooperMode.Mode.LEGACY)
public class AnyKeyboardViewTouchOffsetTest {

  private AnyKeyboardView mViewUnderTest;
  private AnyKeyboard mEnglishKeyboard;
  private OnKeyboardActionListener mMockKeyboardListener;

  @Before
  public void setUp() {
    mMockKeyboardListener = Mockito.mock(OnKeyboardActionListener.class);
    mViewUnderTest = new AnyKeyboardView(getApplicationContext(), null);
    mViewUnderTest.setKeyboardTheme(
        AnyApplication.getKeyboardThemeFactory(getApplicationContext()).getEnabledAddOn());
    mViewUnderTest.setOnKeyboardActionListener(mMockKeyboardListener);

    mEnglishKeyboard =
        AnyApplication.getKeyboardFactory(getApplicationContext())
            .getEnabledAddOn()
            .createKeyboard(Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    mEnglishKeyboard.loadKeyboard(mViewUnderTest.getThemedKeyboardDimens());
    mViewUnderTest.setKeyboard(mEnglishKeyboard, 0);
  }

  @Test
  public void testDefaultOffDoesNotRecordOrAttachProviderAndPreservesCustomProvider() {
    Assert.assertFalse(mViewUnderTest.isTouchOffsetCalibrationEnabled());
    Assert.assertNull(mViewUnderTest.getKeyDetector().getTouchOffsetProvider());
    Assert.assertNull(mViewUnderTest.mSharedPointerTrackersData.tapListener);

    tapKey('a', 0, 0, 100L, 40L);
    mViewUnderTest
        .getTouchOffsetCalibrator()
        .commitWord("a", "a", codePoint -> toKeyInfo(findKey(codePoint)));

    final float[] offset = new float[2];
    mViewUnderTest.getTouchOffsetCalibrator().getOffset(100f, 100f, offset);
    Assert.assertEquals(0f, offset[0], 0f);
    Assert.assertEquals(0f, offset[1], 0f);

    final TouchOffsetProvider customProvider =
        (rawX, rawY, outOffset) -> {
          outOffset[0] = 5f;
          outOffset[1] = -3f;
        };
    mViewUnderTest.setTouchOffsetProvider(customProvider);
    Assert.assertSame(customProvider, mViewUnderTest.getKeyDetector().getTouchOffsetProvider());
  }

  @Test
  public void testEnableDisableToggleControlsCaptureAndOffsetApplication() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_offset_calibration, true);
    Assert.assertTrue(mViewUnderTest.isTouchOffsetCalibrationEnabled());
    final TouchOffsetCalibrator calibrator = mViewUnderTest.getTouchOffsetCalibrator();
    Assert.assertSame(calibrator, mViewUnderTest.getKeyDetector().getTouchOffsetProvider());
    Assert.assertNotNull(mViewUnderTest.mSharedPointerTrackersData.tapListener);

    final AnyKeyboard.AnyKey aKey = findKey('a');
    for (int i = 0; i < 20; i++) {
      tapKey('a', 5, 3, 100L + i * 200L, 40L);
      calibrator.commitWord("a", "a", codePoint -> toKeyInfo(findKey(codePoint)));
    }

    final float[] learnedOffset = new float[2];
    calibrator.getOffset(
        Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), learnedOffset);
    Assert.assertTrue(learnedOffset[0] < -0.5f);
    Assert.assertTrue(learnedOffset[1] < -0.5f);

    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_offset_calibration, false);
    Assert.assertFalse(mViewUnderTest.isTouchOffsetCalibrationEnabled());
    Assert.assertNull(mViewUnderTest.getKeyDetector().getTouchOffsetProvider());
    Assert.assertNull(mViewUnderTest.mSharedPointerTrackersData.tapListener);
    calibrator.getOffset(
        Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), learnedOffset);
    Assert.assertEquals(0f, learnedOffset[0], 0f);
    Assert.assertEquals(0f, learnedOffset[1], 0f);
  }

  @Test
  public void testRawTapCaptureIsUnshiftedWhenActiveOffsetProviderShiftsKeyDetection() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_offset_calibration, true);
    final AnyKeyboard.AnyKey aKey = findKey('a');
    final AnyKeyboard.AnyKey sKey = findKey('s');
    final int aX = Keyboard.Key.getCenterX(aKey);
    final int aY = Keyboard.Key.getCenterY(aKey);
    final int sX = Keyboard.Key.getCenterX(sKey);
    final int sY = Keyboard.Key.getCenterY(sKey);
    final int shiftX = sX - aX;
    final int shiftY = sY - aY;

    // Force KeyDetector to shift taps at 'a' onto 's'.
    final TouchOffsetProvider forcedOffset =
        (rawX, rawY, outOffset) -> {
          outOffset[0] = shiftX;
          outOffset[1] = shiftY;
        };
    mViewUnderTest.setTouchOffsetProvider(forcedOffset);

    // Tap at 'a' center (which selects 's'). If recorded coordinate were shifted, it would equal
    // sX (zero error from 's' center). Because raw content coordinate is recorded (aX), error
    // relative to 's' center is positive (sX - aX > 0), producing a positive learned X offset.
    // Re-configure with wider outlier/offset limits so a full-key-width shift learns in-bounds.
    final TouchOffsetCalibrator calibrator = mViewUnderTest.getTouchOffsetCalibrator();
    calibrator.configureProfile(
        AnyKeyboardView.buildTouchOffsetProfileKey(mViewUnderTest.getResources(), mEnglishKeyboard),
        mEnglishKeyboard.getMinWidth(),
        mEnglishKeyboard.getHeight(),
        shiftX + 20f,
        shiftX + 50f);

    for (int i = 0; i < 15; i++) {
      tapKey('a', 0, 0, 100L + i * 200L, 40L);
      calibrator.commitWord("s", "s", codePoint -> toKeyInfo(findKey(codePoint)));
    }

    final float[] offset = new float[2];
    calibrator.getOffset(aX, aY, offset);
    Assert.assertTrue("Expected positive X offset from unshifted tap at aX", offset[0] > 5f);
  }

  @Test
  public void testWorksIndependentlyWithTrajectoryCorrectionOnAndOff() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_offset_calibration, true);
    final TouchOffsetCalibrator calibrator = mViewUnderTest.getTouchOffsetCalibrator();
    final AnyKeyboard.AnyKey aKey = findKey('a');

    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_trajectory_correction, true);
    for (int i = 0; i < 10; i++) {
      tapKey('a', 4, 0, 100L + i * 200L, 40L);
      calibrator.commitWord("a", "a", codePoint -> toKeyInfo(findKey(codePoint)));
    }
    final float[] withTrajectory = new float[2];
    calibrator.getOffset(
        Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), withTrajectory);
    Assert.assertTrue(withTrajectory[0] < -0.5f);

    calibrator.resetAllProfiles();
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_trajectory_correction, false);
    for (int i = 0; i < 10; i++) {
      tapKey('a', 4, 0, 3000L + i * 200L, 40L);
      calibrator.commitWord("a", "a", codePoint -> toKeyInfo(findKey(codePoint)));
    }
    final float[] withoutTrajectory = new float[2];
    calibrator.getOffset(
        Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), withoutTrajectory);
    Assert.assertTrue(withoutTrajectory[0] < -0.5f);
  }

  @Test
  public void testPopupMiniKeyboardTapsAreNotRecorded() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_offset_calibration, true);
    final AnyKeyboard.AnyKey wKey = findKey('w');
    final Point wPoint = ViewTestUtils.getKeyCenterPoint(wKey);

    ViewTestUtils.navigateFromTo(mViewUnderTest, wPoint, wPoint, 400, true, false);
    TestRxSchedulers.foregroundAdvanceBy(1);
    Assert.assertTrue(mViewUnderTest.mMiniKeyboardPopup.isShowing());
    final AnyKeyboardViewBase miniKeyboard = mViewUnderTest.getMiniKeyboard();
    Assert.assertNotNull(miniKeyboard);
    Assert.assertNull(miniKeyboard.getKeyDetector().getTouchOffsetProvider());
    Assert.assertNull(miniKeyboard.mSharedPointerTrackersData.tapListener);

    final MotionEvent up =
        MotionEvent.obtain(1000L, 1000L, MotionEvent.ACTION_UP, wPoint.x, wPoint.y, 0);
    mViewUnderTest.onTouchEvent(up);
    up.recycle();
    Assert.assertFalse(mViewUnderTest.mMiniKeyboardPopup.isShowing());

    // Neither main-view long-pressed key nor popup selection should be buffered.
    final TouchOffsetCalibrator calibrator = mViewUnderTest.getTouchOffsetCalibrator();
    calibrator.commitWord("w", "w", codePoint -> toKeyInfo(findKey(codePoint)));
    final float[] offset = new float[2];
    calibrator.getOffset(wPoint.x, wPoint.y, offset);
    Assert.assertEquals(0f, offset[0], 0f);
    Assert.assertEquals(0f, offset[1], 0f);
  }

  @Test
  public void testProfileSwitchesAndInvalidatesWordOnLayoutModeOrientationAndSizeChanges() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_offset_calibration, true);
    final TouchOffsetCalibrator calibrator = mViewUnderTest.getTouchOffsetCalibrator();
    final AnyKeyboard.AnyKey aKey = findKey('a');

    // Train portrait normal alphabet profile.
    for (int i = 0; i < 15; i++) {
      tapKey('a', 5, 0, 100L + i * 200L, 40L);
      calibrator.commitWord("a", "a", codePoint -> toKeyInfo(findKey(codePoint)));
    }
    final float[] portraitOffset = new float[2];
    calibrator.getOffset(
        Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), portraitOffset);
    Assert.assertTrue(portraitOffset[0] < -0.5f);

    // Buffer an uncommitted tap, then switch to a non-alphabet/symbols keyboard.
    tapKey('a', 5, 0, 5000L, 40L);
    final Context context = getApplicationContext();
    final GenericKeyboard symbolsKeyboard =
        new GenericKeyboard(
            new DefaultAddOn(context, context),
            context,
            R.xml.symbols,
            R.xml.symbols,
            "symbols",
            "symbols_id",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    symbolsKeyboard.loadKeyboard(mViewUnderTest.getThemedKeyboardDimens());
    mViewUnderTest.setKeyboard(symbolsKeyboard, 0);

    // Symbols keyboard shares the same (orientation, CondenseType) profile key and learned offsets.
    final String expectedProfileKey =
        AnyKeyboardView.buildTouchOffsetProfileKey(mViewUnderTest.getResources(), mEnglishKeyboard);
    final float[] trainedState = calibrator.exportProfile(expectedProfileKey);
    Assert.assertEquals(
        expectedProfileKey,
        AnyKeyboardView.buildTouchOffsetProfileKey(mViewUnderTest.getResources(), symbolsKeyboard));
    Assert.assertArrayEquals(trainedState, calibrator.exportProfile(expectedProfileKey), 0f);
    final float[] symbolsOffset = new float[2];
    calibrator.getOffset(
        Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), symbolsOffset);
    Assert.assertTrue(symbolsOffset[0] < -0.5f);

    // Switching back to English must not keep the stale pre-switch 'a' tap in the buffer.
    mViewUnderTest.setKeyboard(mEnglishKeyboard, 0);
    final float[] beforeStaleCommit = calibrator.exportProfile(expectedProfileKey);
    calibrator.commitWord("a", "a", codePoint -> toKeyInfo(findKey(codePoint)));
    final float[] afterStaleCommit = calibrator.exportProfile(expectedProfileKey);
    Assert.assertArrayEquals(beforeStaleCommit, afterStaleCommit, 0f);

    // Switch keyboard mode (IM and URL modes) -> shares profile key and learned offsets while
    // invalidating buffered taps on switch.
    tapKey('a', 5, 0, 5500L, 40L);
    final AnyKeyboard imKeyboard =
        AnyApplication.getKeyboardFactory(context)
            .getEnabledAddOn()
            .createKeyboard(Keyboard.KEYBOARD_ROW_MODE_IM);
    imKeyboard.loadKeyboard(mViewUnderTest.getThemedKeyboardDimens());
    mViewUnderTest.setKeyboard(imKeyboard, 0);
    Assert.assertEquals(
        expectedProfileKey,
        AnyKeyboardView.buildTouchOffsetProfileKey(mViewUnderTest.getResources(), imKeyboard));
    final float[] imOffset = new float[2];
    calibrator.getOffset(Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), imOffset);
    Assert.assertTrue(imOffset[0] < -0.5f);
    final float[] beforeImCommit = calibrator.exportProfile(expectedProfileKey);
    calibrator.commitWord("a", "a", codePoint -> toKeyInfo(findKey(codePoint)));
    final float[] afterImCommit = calibrator.exportProfile(expectedProfileKey);
    Assert.assertArrayEquals(beforeImCommit, afterImCommit, 0f);

    final AnyKeyboard urlKeyboard =
        AnyApplication.getKeyboardFactory(context)
            .getEnabledAddOn()
            .createKeyboard(Keyboard.KEYBOARD_ROW_MODE_URL);
    urlKeyboard.loadKeyboard(mViewUnderTest.getThemedKeyboardDimens());
    mViewUnderTest.setKeyboard(urlKeyboard, 0);
    Assert.assertEquals(
        expectedProfileKey,
        AnyKeyboardView.buildTouchOffsetProfileKey(mViewUnderTest.getResources(), urlKeyboard));
    final float[] urlOffset = new float[2];
    calibrator.getOffset(Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), urlOffset);
    Assert.assertTrue(urlOffset[0] < -0.5f);

    // Switch orientation to landscape -> isolated landscape profile starts at zero offset.
    final Configuration landscapeConfig =
        new Configuration(mViewUnderTest.getResources().getConfiguration());
    landscapeConfig.orientation = Configuration.ORIENTATION_LANDSCAPE;
    mViewUnderTest
        .getResources()
        .updateConfiguration(landscapeConfig, mViewUnderTest.getResources().getDisplayMetrics());
    mViewUnderTest.setKeyboard(mEnglishKeyboard, 0);
    final float[] landscapeOffset = new float[2];
    calibrator.getOffset(
        Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), landscapeOffset);
    Assert.assertEquals(0f, landscapeOffset[0], 0f);
    Assert.assertEquals(0f, landscapeOffset[1], 0f);

    // Verify zero-dimension keyboard is inactive before layout and activates on onSizeChanged.
    final AtomicBoolean hasDimensions = new AtomicBoolean(false);
    final AnyKeyboard zeroDimKeyboard = Mockito.spy(mEnglishKeyboard);
    Mockito.doAnswer(inv -> hasDimensions.get() ? mEnglishKeyboard.getMinWidth() : 0)
        .when(zeroDimKeyboard)
        .getMinWidth();
    Mockito.doAnswer(inv -> hasDimensions.get() ? mEnglishKeyboard.getHeight() : 0)
        .when(zeroDimKeyboard)
        .getHeight();
    Mockito.doAnswer(
            inv -> {
              hasDimensions.set(true);
              return null;
            })
        .when(zeroDimKeyboard)
        .onKeyboardViewWidthChanged(Mockito.anyInt(), Mockito.anyInt());

    mViewUnderTest.setKeyboard(zeroDimKeyboard, 0);
    // Before layout, profile is inactive so taps are ignored.
    tapKey('a', 5, 0, 8500L, 40L);
    calibrator.commitWord("a", "a", codePoint -> toKeyInfo(findKey(codePoint)));
    calibrator.getOffset(
        Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), landscapeOffset);
    Assert.assertEquals(0f, landscapeOffset[0], 0f);

    mViewUnderTest.layout(0, 0, 1080, 400);
    tapKey('a', 5, 0, 9000L, 40L);
    calibrator.commitWord("a", "a", codePoint -> toKeyInfo(findKey(codePoint)));
    calibrator.getOffset(
        Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), landscapeOffset);
    Assert.assertTrue(landscapeOffset[0] < 0f);
  }

  @Test
  public void testOnConfigurationChangedUsesNewConfigOrientationAndInvalidatesWord() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_offset_calibration, true);
    final TouchOffsetCalibrator calibrator = mViewUnderTest.getTouchOffsetCalibrator();
    final AnyKeyboard.AnyKey aKey = findKey('a');

    // Train the portrait profile.
    for (int i = 0; i < 15; i++) {
      tapKey('a', 5, 0, 100L + i * 200L, 40L);
      mViewUnderTest.commitTouchOffsetWord("a", "a");
    }
    final float[] portraitOffset = new float[2];
    calibrator.getOffset(
        Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), portraitOffset);
    Assert.assertTrue(portraitOffset[0] < -0.5f);

    // Buffer an uncommitted tap, then dispatch onConfigurationChanged with landscape orientation
    // without modifying getResources().getConfiguration() first.
    tapKey('a', 5, 0, 5000L, 40L);
    final Configuration landscapeConfig =
        new Configuration(mViewUnderTest.getResources().getConfiguration());
    landscapeConfig.orientation = Configuration.ORIENTATION_LANDSCAPE;
    mViewUnderTest.onConfigurationChanged(landscapeConfig);

    // Active profile switched to landscape (untrained -> zero offset).
    final float[] landscapeOffset = new float[2];
    calibrator.getOffset(
        Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), landscapeOffset);
    Assert.assertEquals(0f, landscapeOffset[0], 0f);
    Assert.assertEquals(0f, landscapeOffset[1], 0f);

    // Pre-rotation buffered tap was invalidated so committing in landscape learns nothing.
    mViewUnderTest.commitTouchOffsetWord("a", "a");
    calibrator.getOffset(
        Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), landscapeOffset);
    Assert.assertEquals(0f, landscapeOffset[0], 0f);

    // Switching back to portrait via newConfig restores the portrait profile.
    final Configuration portraitConfig = new Configuration(landscapeConfig);
    portraitConfig.orientation = Configuration.ORIENTATION_PORTRAIT;
    mViewUnderTest.onConfigurationChanged(portraitConfig);
    calibrator.getOffset(
        Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), portraitOffset);
    Assert.assertTrue(portraitOffset[0] < -0.5f);
  }

  @Test
  public void testCommitAndInvalidateTouchOffsetWordAndCaseInsensitiveKeyCenterLookup() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_offset_calibration, true);
    final TouchOffsetCalibrator calibrator = mViewUnderTest.getTouchOffsetCalibrator();
    final AnyKeyboard.AnyKey aKey = findKey('a');
    final AnyKeyboard.AnyKey sKey = findKey('s');
    final int aCenterX = Keyboard.Key.getCenterX(aKey);
    final int aCenterY = Keyboard.Key.getCenterY(aKey);
    final int sCenterX = Keyboard.Key.getCenterX(sKey);
    final int sCenterY = Keyboard.Key.getCenterY(sKey);

    // Invalidate discards buffered taps before commit.
    tapKey('a', 5, 0, 100L, 40L);
    mViewUnderTest.invalidateTouchOffsetWord();
    mViewUnderTest.commitTouchOffsetWord("a", "a");
    final float[] offset = new float[2];
    calibrator.getOffset(aCenterX, aCenterY, offset);
    Assert.assertEquals(0f, offset[0], 0f);
    Assert.assertEquals(0f, offset[1], 0f);

    // Configure outlier limit wide enough to accept a border tap from 'a' corrected to 's'/'S'.
    calibrator.configureProfile(
        AnyKeyboardView.buildTouchOffsetProfileKey(mViewUnderTest.getResources(), mEnglishKeyboard),
        mEnglishKeyboard.getMinWidth(),
        mEnglishKeyboard.getHeight(),
        25f,
        Math.abs(sCenterX - aCenterX) + 25f);

    // Tap 'a' right edge, commit with uppercase 'S' -> KeyCenterLookup matches 's'
    // case-insensitively and learns toward 's' center (positive X offset).
    tapKey('a', 8, 0, 500L, 40L);
    mViewUnderTest.commitTouchOffsetWord("a", "S");
    calibrator.getOffset(aCenterX + 8, aCenterY, offset);
    Assert.assertTrue("Expected positive X offset toward 's'", offset[0] > 0f);

    // When calibration is disabled, commitTouchOffsetWord is a safe no-op and discards taps.
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_offset_calibration, false);
    mViewUnderTest.commitTouchOffsetWord("a", "a");
    calibrator.getOffset(aCenterX, aCenterY, offset);
    Assert.assertEquals(0f, offset[0], 0f);
  }

  @Test
  public void testCommitTouchOffsetWordOnlyPersistsWhenStateChanges() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_offset_calibration, true);
    TestRxSchedulers.drainAllTasks();
    final TouchOffsetStorage storage = new TouchOffsetStorage(getApplicationContext());

    // Committing without buffered taps returns false and does not mark storage dirty.
    mViewUnderTest.commitTouchOffsetWord("a", "a");
    mViewUnderTest.flushTouchOffsetProfiles();
    TestRxSchedulers.drainAllTasks();
    Assert.assertTrue(storage.load().isEmpty());

    // Committing a valid tap returns true, marks dirty, and persists on flush.
    tapKey('a', 5, 0, 100L, 40L);
    mViewUnderTest.commitTouchOffsetWord("a", "a");
    mViewUnderTest.flushTouchOffsetProfiles();
    TestRxSchedulers.drainAllTasks();
    final String profileKey =
        AnyKeyboardView.buildTouchOffsetProfileKey(mViewUnderTest.getResources(), mEnglishKeyboard);
    Assert.assertTrue(storage.load().containsKey(profileKey));
  }

  @Test
  public void testFindKeyInfoPreservesFirstMatchForDuplicatePrimaryCodes() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_offset_calibration, true);
    final AnyKeyboard.AnyKey firstAKey = findKey('a');
    final AnyKeyboard.AnyKey sKey = findKey('s');
    final int sCenterX = Keyboard.Key.getCenterX(sKey);
    final int firstACenterX = Keyboard.Key.getCenterX(firstAKey);

    // Append a duplicate uppercase 'A' key far to the right of 's'. First match ('a') must win.
    final AnyKeyboard.AnyKey duplicateAKey =
        Mockito.spy(
            new AnyKeyboard.AnyKey(
                new Keyboard.Row(mEnglishKeyboard), mViewUnderTest.getThemedKeyboardDimens()));
    Mockito.doReturn((int) 'A').when(duplicateAKey).getPrimaryCode();
    duplicateAKey.x = sCenterX + 40;
    duplicateAKey.y = firstAKey.y;
    duplicateAKey.width = firstAKey.width;
    duplicateAKey.height = firstAKey.height;
    final java.util.List<Keyboard.Key> keysWithDuplicate =
        new java.util.ArrayList<>(mEnglishKeyboard.getKeys());
    keysWithDuplicate.add(duplicateAKey);

    final AnyKeyboard spyKeyboard = Mockito.spy(mEnglishKeyboard);
    Mockito.doReturn(keysWithDuplicate).when(spyKeyboard).getKeys();
    mViewUnderTest.setKeyboard(spyKeyboard, 0);

    final TouchOffsetCalibrator calibrator = mViewUnderTest.getTouchOffsetCalibrator();
    calibrator.configureProfile(
        AnyKeyboardView.buildTouchOffsetProfileKey(mViewUnderTest.getResources(), spyKeyboard),
        spyKeyboard.getMinWidth(),
        spyKeyboard.getHeight(),
        25f,
        Math.abs(sCenterX - firstACenterX) + 50f);

    // Tap 's' corrected to 'A': first key ('a', left of 's') yields negative X offset.
    tapKey('s', 0, 0, 100L, 40L);
    mViewUnderTest.commitTouchOffsetWord("s", "A");
    final float[] offset = new float[2];
    calibrator.getOffset(sCenterX, Keyboard.Key.getCenterY(sKey), offset);
    Assert.assertTrue("Expected negative X offset toward first matching 'a' key", offset[0] < 0f);
  }

  @Test
  public void testCondenseTypesYieldDistinctProfileKeysAndIsolateOffsets() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_offset_calibration, true);
    final TouchOffsetCalibrator calibrator = mViewUnderTest.getTouchOffsetCalibrator();

    final Set<String> keys = new HashSet<>();
    for (CondenseType type : CondenseType.values()) {
      mEnglishKeyboard.setCondensedKeys(type);
      final String portraitKey =
          AnyKeyboardView.buildTouchOffsetProfileKey(
              Configuration.ORIENTATION_PORTRAIT, mEnglishKeyboard);
      Assert.assertEquals("portrait:" + type.name(), portraitKey);
      Assert.assertEquals(
          portraitKey,
          AnyKeyboardView.buildTouchOffsetProfileKey(
              mViewUnderTest.getResources(), mEnglishKeyboard));
      Assert.assertTrue(
          "Duplicate profile key for portrait " + type + ": " + portraitKey, keys.add(portraitKey));

      final String landscapeKey =
          AnyKeyboardView.buildTouchOffsetProfileKey(
              Configuration.ORIENTATION_LANDSCAPE, mEnglishKeyboard);
      Assert.assertEquals("landscape:" + type.name(), landscapeKey);
      Assert.assertTrue(
          "Duplicate profile key for landscape " + type + ": " + landscapeKey,
          keys.add(landscapeKey));
    }

    // Train full-width (None) profile.
    mEnglishKeyboard.setCondensedKeys(CondenseType.None);
    mViewUnderTest.setKeyboard(mEnglishKeyboard, 0);
    final AnyKeyboard.AnyKey aKeyNone = findKey('a');
    for (int i = 0; i < 15; i++) {
      tapKey('a', 5, 0, 100L + i * 200L, 40L);
      mViewUnderTest.commitTouchOffsetWord("a", "a");
    }
    final float[] noneOffset = new float[2];
    calibrator.getOffset(
        Keyboard.Key.getCenterX(aKeyNone), Keyboard.Key.getCenterY(aKeyNone), noneOffset);
    Assert.assertTrue(noneOffset[0] < -0.5f);

    // Switch to Split, CompactToLeft, CompactToRight -> each starts isolated at zero.
    for (CondenseType condensedType :
        new CondenseType[] {
          CondenseType.Split, CondenseType.CompactToLeft, CondenseType.CompactToRight
        }) {
      mEnglishKeyboard.setCondensedKeys(condensedType);
      mViewUnderTest.setKeyboard(mEnglishKeyboard, 0);
      final AnyKeyboard.AnyKey aKeyCondensed = findKey('a');
      final float[] condensedOffset = new float[2];
      calibrator.getOffset(
          Keyboard.Key.getCenterX(aKeyCondensed),
          Keyboard.Key.getCenterY(aKeyCondensed),
          condensedOffset);
      Assert.assertEquals(
          "Expected isolated zero X offset for " + condensedType, 0f, condensedOffset[0], 0f);
      Assert.assertEquals(
          "Expected isolated zero Y offset for " + condensedType, 0f, condensedOffset[1], 0f);
    }

    // Switching back to None restores the trained None offset.
    mEnglishKeyboard.setCondensedKeys(CondenseType.None);
    mViewUnderTest.setKeyboard(mEnglishKeyboard, 0);
    calibrator.getOffset(
        Keyboard.Key.getCenterX(aKeyNone), Keyboard.Key.getCenterY(aKeyNone), noneOffset);
    Assert.assertTrue(noneOffset[0] < -0.5f);
  }

  @Test
  public void testPersistsAndRestoresAcrossViewRecreation() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_offset_calibration, true);
    TestRxSchedulers.drainAllTasks();

    final AnyKeyboard.AnyKey aKey = findKey('a');
    for (int i = 0; i < 15; i++) {
      tapKey('a', 5, 0, 100L + i * 200L, 40L);
      mViewUnderTest.commitTouchOffsetWord("a", "a");
    }
    final float[] trainedOffset = new float[2];
    mViewUnderTest
        .getTouchOffsetCalibrator()
        .getOffset(Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), trainedOffset);
    Assert.assertTrue(trainedOffset[0] < -0.5f);

    // Flush and destroy the view.
    mViewUnderTest.onViewNotRequired();
    TestRxSchedulers.drainAllTasks();

    // Recreate a new view and verify persisted offsets are restored asynchronously.
    final AnyKeyboardView recreatedView = new AnyKeyboardView(getApplicationContext(), null);
    recreatedView.setKeyboardTheme(
        AnyApplication.getKeyboardThemeFactory(getApplicationContext()).getEnabledAddOn());
    recreatedView.setKeyboard(mEnglishKeyboard, 0);
    TestRxSchedulers.drainAllTasks();

    final float[] restoredOffset = new float[2];
    recreatedView
        .getTouchOffsetCalibrator()
        .getOffset(Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), restoredOffset);
    Assert.assertEquals(trainedOffset[0], restoredOffset[0], 0.001f);
    Assert.assertEquals(trainedOffset[1], restoredOffset[1], 0.001f);
    recreatedView.onViewNotRequired();
  }

  @Test
  @Config(sdk = Build.VERSION_CODES.N)
  public void testDirectBootLockedDelaysActivationAndLoadsOnUnlock() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_offset_calibration, true);
    TestRxSchedulers.drainAllTasks();

    final AnyKeyboard.AnyKey aKey = findKey('a');
    for (int i = 0; i < 15; i++) {
      tapKey('a', 5, 0, 100L + i * 200L, 40L);
      mViewUnderTest.commitTouchOffsetWord("a", "a");
    }
    mViewUnderTest.flushTouchOffsetProfiles();
    TestRxSchedulers.drainAllTasks();

    // Simulate booting into Direct Boot locked state.
    final AnyRoboApplication app = (AnyRoboApplication) getApplicationContext();
    final ShadowUserManager shadowUserManager =
        Shadows.shadowOf(app.getSystemService(UserManager.class));
    shadowUserManager.setUserUnlocked(false);
    app.resetRxSharedPrefsForTest();

    final AnyKeyboardView lockedView = new AnyKeyboardView(app, null);
    lockedView.setKeyboardTheme(AnyApplication.getKeyboardThemeFactory(app).getEnabledAddOn());
    lockedView.setKeyboard(mEnglishKeyboard, 0);
    TestRxSchedulers.drainAllTasks();

    Assert.assertFalse(lockedView.isTouchOffsetCalibrationEnabled());
    Assert.assertNull(lockedView.getKeyDetector().getTouchOffsetProvider());
    final float[] lockedOffset = new float[2];
    lockedView
        .getTouchOffsetCalibrator()
        .getOffset(Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), lockedOffset);
    Assert.assertEquals(0f, lockedOffset[0], 0f);

    // Unlock user and verify calibration activates and loads persisted offsets.
    shadowUserManager.setUserUnlocked(true);
    Shadows.shadowOf(app).getRegisteredReceivers().stream()
        .filter(w -> w.intentFilter.hasAction(Intent.ACTION_USER_UNLOCKED))
        .forEach(w -> w.broadcastReceiver.onReceive(app, new Intent(Intent.ACTION_USER_UNLOCKED)));
    TestRxSchedulers.drainAllTasks();

    Assert.assertTrue(lockedView.isTouchOffsetCalibrationEnabled());
    Assert.assertSame(
        lockedView.getTouchOffsetCalibrator(),
        lockedView.getKeyDetector().getTouchOffsetProvider());
    final float[] unlockedOffset = new float[2];
    lockedView
        .getTouchOffsetCalibrator()
        .getOffset(Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), unlockedOffset);
    Assert.assertTrue(unlockedOffset[0] < -0.5f);
    lockedView.onViewNotRequired();
  }

  @Test
  public void testResetSignalClearsActiveCalibrator() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_offset_calibration, true);
    TestRxSchedulers.drainAllTasks();

    final AnyKeyboard.AnyKey aKey = findKey('a');
    for (int i = 0; i < 15; i++) {
      tapKey('a', 5, 0, 100L + i * 200L, 40L);
      mViewUnderTest.commitTouchOffsetWord("a", "a");
    }
    mViewUnderTest.flushTouchOffsetProfiles();
    TestRxSchedulers.drainAllTasks();

    final float[] beforeReset = new float[2];
    mViewUnderTest
        .getTouchOffsetCalibrator()
        .getOffset(Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), beforeReset);
    Assert.assertTrue(beforeReset[0] < -0.5f);

    TouchOffsetPersistence.resetPersistedProfiles(
            getApplicationContext(), AnyApplication.prefs(getApplicationContext()))
        .subscribe();
    TestRxSchedulers.drainAllTasks();

    final float[] afterReset = new float[2];
    mViewUnderTest
        .getTouchOffsetCalibrator()
        .getOffset(Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), afterReset);
    Assert.assertEquals(0f, afterReset[0], 0f);
    Assert.assertEquals(0f, afterReset[1], 0f);
  }

  @Test
  public void testDemoViewIsIsolatedFromLiveTouchOffsetPersistence() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_offset_calibration, true);
    final TouchOffsetStorage storage = new TouchOffsetStorage(getApplicationContext());
    final float[] persistedState = new float[12];
    persistedState[0] = -5f;
    storage.save(Collections.singletonMap("portrait:None", persistedState));

    final DemoAnyKeyboardView demoView = new DemoAnyKeyboardView(getApplicationContext(), null);
    final AnyKeyboard demoKeyboard =
        AnyApplication.getKeyboardFactory(getApplicationContext())
            .getEnabledAddOn()
            .createKeyboard(Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    demoKeyboard.loadKeyboard(demoView.getThemedKeyboardDimens());
    demoView.setKeyboard(demoKeyboard, 0);
    TestRxSchedulers.drainAllTasks();

    Assert.assertFalse(demoView.isTouchOffsetCalibrationSupported());
    Assert.assertFalse(demoView.isTouchOffsetCalibrationEnabled());
    Assert.assertNull(demoView.getKeyDetector().getTouchOffsetProvider());
    Assert.assertNull(demoView.mSharedPointerTrackersData.tapListener);
    Assert.assertTrue(demoView.getTouchOffsetCalibrator().getProfileKeys().isEmpty());

    demoView.commitTouchOffsetWord("a", "a");
    demoView.flushTouchOffsetProfiles();
    demoView.onViewNotRequired();
    TestRxSchedulers.drainAllTasks();

    Assert.assertArrayEquals(persistedState, storage.load().get("portrait:None"), 0f);
  }

  @Test
  public void testDemoViewDrawsOverlayStateSafely() {
    final DemoAnyKeyboardView demoView = new DemoAnyKeyboardView(getApplicationContext(), null);
    final AnyKeyboard demoKeyboard =
        AnyApplication.getKeyboardFactory(getApplicationContext())
            .getEnabledAddOn()
            .createKeyboard(Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    demoKeyboard.loadKeyboard(demoView.getThemedKeyboardDimens());
    demoView.setKeyboard(demoKeyboard, 0);
    demoView.measure(
        View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
    demoView.layout(0, 0, demoView.getMeasuredWidth(), demoView.getMeasuredHeight());

    final Canvas emptyCanvas =
        Mockito.spy(
            new Canvas(
                Bitmap.createBitmap(
                    Math.max(1, demoView.getWidth()),
                    Math.max(1, demoView.getHeight()),
                    Bitmap.Config.ARGB_8888)));
    demoView.onDraw(emptyCanvas);
    Mockito.verify(emptyCanvas, Mockito.never())
        .drawCircle(
            Mockito.anyFloat(), Mockito.anyFloat(), Mockito.anyFloat(), Mockito.any(Paint.class));

    final float[] state = new float[12];
    Arrays.fill(state, 0, 6, 4f);
    Arrays.fill(state, 6, 12, -2f);
    demoView.setTouchOffsetOverlayState(state, 18f);

    final Canvas overlayCanvas =
        Mockito.spy(
            new Canvas(
                Bitmap.createBitmap(
                    Math.max(1, demoView.getWidth()),
                    Math.max(1, demoView.getHeight()),
                    Bitmap.Config.ARGB_8888)));
    demoView.onDraw(overlayCanvas);
    Mockito.verify(overlayCanvas, Mockito.times(12))
        .drawCircle(
            Mockito.anyFloat(), Mockito.anyFloat(), Mockito.anyFloat(), Mockito.any(Paint.class));
    Mockito.verify(overlayCanvas, Mockito.times(36))
        .drawLine(
            Mockito.anyFloat(),
            Mockito.anyFloat(),
            Mockito.anyFloat(),
            Mockito.anyFloat(),
            Mockito.any(Paint.class));

    demoView.setTouchOffsetOverlayState(null, 18f);
    demoView.onViewNotRequired();
  }

  @Test
  public void testDemoViewLayoutDoesNotMutateKeyboardDimensOrKeyWidths() {
    final DemoAnyKeyboardView demoView = new DemoAnyKeyboardView(getApplicationContext(), null);
    final int initialMaxWidth = demoView.getThemedKeyboardDimens().getKeyboardMaxWidth();
    final AnyKeyboard demoKeyboard =
        AnyApplication.getKeyboardFactory(getApplicationContext())
            .getEnabledAddOn()
            .createKeyboard(Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    demoKeyboard.loadKeyboard(demoView.getThemedKeyboardDimens());
    final int firstKeyWidthBefore = demoKeyboard.getKeys().get(0).width;
    demoView.setKeyboard(demoKeyboard, 0);

    demoView.measure(
        View.MeasureSpec.makeMeasureSpec(250, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
    demoView.layout(0, 0, demoView.getMeasuredWidth(), demoView.getMeasuredHeight());

    Assert.assertEquals(250, demoView.getMeasuredWidth());
    Assert.assertEquals(initialMaxWidth, demoView.getThemedKeyboardDimens().getKeyboardMaxWidth());
    Assert.assertEquals(firstKeyWidthBefore, demoKeyboard.getKeys().get(0).width);
    demoView.onViewNotRequired();
  }

  @Test
  public void testDemoViewAnimatesOverlayOnAttachAndRespectsAnimationsNone() {
    final FragmentActivity activity =
        Robolectric.buildActivity(FragmentActivity.class).setup().get();
    final DemoAnyKeyboardView demoView = new DemoAnyKeyboardView(activity, null);
    final AnyKeyboard demoKeyboard =
        AnyApplication.getKeyboardFactory(activity)
            .getEnabledAddOn()
            .createKeyboard(Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    demoKeyboard.loadKeyboard(demoView.getThemedKeyboardDimens());
    demoView.setKeyboard(demoKeyboard, 0);

    final float[] state = new float[12];
    Arrays.fill(state, 0, 6, 4f);
    demoView.setTouchOffsetOverlayState(state, 18f);
    // Detached view stays at final state (1f) for offscreen/static rendering.
    Assert.assertEquals(1f, demoView.getTouchOffsetOverlayProgress(), 0f);

    // Attach to window -> starts at 0f neutral dots.
    activity.setContentView(demoView);
    Assert.assertEquals(0f, demoView.getTouchOffsetOverlayProgress(), 0f);

    // Setting AnimationsLevel to None stops looping and displays final state (1f).
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_tweak_animations_level, "none");
    Assert.assertEquals(1f, demoView.getTouchOffsetOverlayProgress(), 0f);

    // Re-enabling animations restarts from 0f; detaching/onViewNotRequired stops cleanly.
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_tweak_animations_level, "full");
    Assert.assertEquals(0f, demoView.getTouchOffsetOverlayProgress(), 0f);
    demoView.onViewNotRequired();
    Assert.assertEquals(1f, demoView.getTouchOffsetOverlayProgress(), 0f);
  }

  private void tapKey(int codePoint, int offsetX, int offsetY, long downTime, long duration) {
    final AnyKeyboard.AnyKey key = findKey(codePoint);
    final int x = Keyboard.Key.getCenterX(key) + offsetX + mViewUnderTest.getPaddingLeft();
    final int y = Keyboard.Key.getCenterY(key) + offsetY + mViewUnderTest.getPaddingTop();
    final MotionEvent down =
        MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0);
    mViewUnderTest.onTouchEvent(down);
    down.recycle();
    final MotionEvent up =
        MotionEvent.obtain(downTime, downTime + duration, MotionEvent.ACTION_UP, x, y, 0);
    mViewUnderTest.onTouchEvent(up);
    up.recycle();
  }

  @NonNull
  private AnyKeyboard.AnyKey findKey(int code) {
    for (Keyboard.Key key : mViewUnderTest.getKeyboard().getKeys()) {
      if (key.getPrimaryCode() == code) return (AnyKeyboard.AnyKey) key;
    }
    throw new AssertionError("Missing key for code " + code);
  }

  private static KeyInfo toKeyInfo(Keyboard.Key key) {
    return new KeyInfo() {
      @Override
      public float getCenterX() {
        return key.x + (key.width / 2f);
      }

      @Override
      public float getCenterY() {
        return key.y + (key.height / 2f);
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
