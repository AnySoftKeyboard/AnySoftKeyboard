package com.anysoftkeyboard.ime;

import static com.anysoftkeyboard.TestableAnySoftKeyboard.createEditorInfo;

import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.inputmethod.EditorInfo;
import androidx.test.core.app.ApplicationProvider;
import com.anysoftkeyboard.AnySoftKeyboardBaseTest;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.TestableAnySoftKeyboard;
import com.anysoftkeyboard.api.KeyCodes;
import com.anysoftkeyboard.keyboards.AnyKeyboard;
import com.anysoftkeyboard.keyboards.Keyboard;
import com.anysoftkeyboard.keyboards.views.AnyKeyboardView;
import com.anysoftkeyboard.rx.TestRxSchedulers;
import com.anysoftkeyboard.test.SharedPrefsHelper;
import com.anysoftkeyboard.touchoffset.TouchOffsetCalibrator;
import com.anysoftkeyboard.touchoffset.android.TouchOffsetPersistence;
import com.anysoftkeyboard.touchoffset.android.TouchOffsetStorage;
import com.menny.android.anysoftkeyboard.AnyApplication;
import com.menny.android.anysoftkeyboard.R;
import java.util.Map;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class AnySoftKeyboardTouchOffsetTest extends AnySoftKeyboardBaseTest {

  private long mNextEventTime = 1000L;

  @Before
  @Override
  public void setUpForAnySoftKeyboardBase() throws Exception {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_offset_calibration, true);
    super.setUpForAnySoftKeyboardBase();
    TestRxSchedulers.drainAllTasks();
  }

  @Test
  public void testCleanWordCommitWithSpaceAndPunctuationUpdatesOffsets() {
    final AnyKeyboardView view = mAnySoftKeyboardUnderTest.getSpiedKeyboardView();
    final TouchOffsetCalibrator calibrator = view.getTouchOffsetCalibrator();
    final Keyboard.Key eKey = findKey('e');

    for (int i = 0; i < 10; i++) {
      tapWord("he", 5, 3);
      tapKey(KeyCodes.SPACE, 0, 0);
    }

    final float[] offsetAfterSpace = new float[2];
    calibrator.getOffset(
        Keyboard.Key.getCenterX(eKey), Keyboard.Key.getCenterY(eKey), offsetAfterSpace);
    Assert.assertTrue(
        "Expected negative X offset after Space commits", offsetAfterSpace[0] < -0.5f);
    Assert.assertTrue(
        "Expected negative Y offset after Space commits", offsetAfterSpace[1] < -0.5f);

    calibrator.resetAllProfiles();
    for (int i = 0; i < 10; i++) {
      tapWord("he", 5, 3);
      mAnySoftKeyboardUnderTest.simulateKeyPress('.');
    }

    final float[] offsetAfterPunctuation = new float[2];
    calibrator.getOffset(
        Keyboard.Key.getCenterX(eKey), Keyboard.Key.getCenterY(eKey), offsetAfterPunctuation);
    Assert.assertTrue(
        "Expected negative X offset after punctuation commit", offsetAfterPunctuation[0] < -0.5f);
    Assert.assertTrue(
        "Expected negative Y offset after punctuation commit", offsetAfterPunctuation[1] < -0.5f);
  }

  @Test
  public void testAdjacentKeyAutocorrectPickLearnsTowardIntendedKey() {
    final AnyKeyboardView view = mAnySoftKeyboardUnderTest.getSpiedKeyboardView();
    final TouchOffsetCalibrator calibrator = view.getTouchOffsetCalibrator();
    final Keyboard.Key oKey = findKey('o');
    final Keyboard.Key pKey = findKey('p');

    // Tap just across the midpoint between 'o' and 'p' toward 'p' so ProximityKeyDetector
    // resolves 'p' while staying within the outlier radius of 'o'.
    final int midpointX = (Keyboard.Key.getCenterX(oKey) + Keyboard.Key.getCenterX(pKey)) / 2;
    final int tapPAtX = midpointX + 1;
    final int pLeftEdgeOffsetX = tapPAtX - Keyboard.Key.getCenterX(pKey);
    final int tapPAtY = Keyboard.Key.getCenterY(pKey);

    // Ensure test fixture geometry puts the border tap within outlier limit of 'o'.
    final float maxOutlierPx = 25f * Math.max(0f, view.getResources().getDisplayMetrics().density);
    Assert.assertTrue(
        "Border tap on 'p' must be within outlier limit of 'o'",
        Math.abs(Keyboard.Key.getCenterX(oKey) - tapPAtX) <= maxOutlierPx);

    tapWord("hell", 0, 0);
    tapKey('p', pLeftEdgeOffsetX, 0);
    Assert.assertEquals("hellp", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());

    // Manually pick the intended correction "hello". Calibration must learn toward 'o' (negative X
    // from the tap on 'p's left edge, NOT positive X back toward 'p' center).
    mAnySoftKeyboardUnderTest.pickSuggestionManually(1, "hello");
    Assert.assertEquals("hello ", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());

    final float[] offsetAtTap = new float[2];
    calibrator.getOffset(tapPAtX, tapPAtY, offsetAtTap);
    Assert.assertTrue(
        "Expected negative X offset pulling tap on 'p' left edge toward 'o'", offsetAtTap[0] < 0f);
  }

  @Test
  public void testPasswordAndNonPredictionFieldsDoNotLearnOrLeakBufferedTaps() {
    final AnyKeyboardView view = mAnySoftKeyboardUnderTest.getSpiedKeyboardView();
    final TouchOffsetCalibrator calibrator = view.getTouchOffsetCalibrator();
    final Keyboard.Key aKey = findKey('a');

    // Switch to a password field (prediction off).
    simulateFinishInputFlow();
    simulateOnStartInputFlow(
        false,
        createEditorInfo(
            EditorInfo.IME_ACTION_NONE,
            EditorInfo.TYPE_CLASS_TEXT | EditorInfo.TYPE_TEXT_VARIATION_PASSWORD));
    Assert.assertFalse(mAnySoftKeyboardUnderTest.isPredictionOn());

    // Type words with separators in the password field: must never learn.
    for (int i = 0; i < 10; i++) {
      tapWord("he", 5, 3);
      tapKey(KeyCodes.SPACE, 0, 0);
    }
    final float[] passwordOffset = new float[2];
    calibrator.getOffset(
        Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), passwordOffset);
    Assert.assertEquals(0f, passwordOffset[0], 0f);
    Assert.assertEquals(0f, passwordOffset[1], 0f);

    // Leave uncommitted taps in the password field, then switch to a normal prediction-enabled
    // field. If the buffered 'x' tap had leaked, committing "a" would fail length matching.
    tapKey('x', 5, 0);
    simulateFinishInputFlow();
    simulateOnStartInputFlow(
        false, createEditorInfo(EditorInfo.IME_ACTION_NONE, EditorInfo.TYPE_CLASS_TEXT));
    Assert.assertTrue(mAnySoftKeyboardUnderTest.isPredictionOn());

    tapKey('a', 6, 0);
    tapKey(KeyCodes.SPACE, 0, 0);
    final float[] normalOffset = new float[2];
    calibrator.getOffset(
        Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), normalOffset);
    Assert.assertTrue(
        "Expected learning for 'a' without buffered password tap leak", normalOffset[0] < 0f);

    // Non-prediction field via TYPE_TEXT_FLAG_NO_SUGGESTIONS also must not learn.
    calibrator.resetAllProfiles();
    simulateFinishInputFlow();
    simulateOnStartInputFlow(
        false,
        createEditorInfo(
            EditorInfo.IME_ACTION_NONE,
            EditorInfo.TYPE_CLASS_TEXT | EditorInfo.TYPE_TEXT_FLAG_NO_SUGGESTIONS));
    Assert.assertFalse(mAnySoftKeyboardUnderTest.isPredictionOn());

    tapWord("he", 5, 3);
    tapKey(KeyCodes.SPACE, 0, 0);
    calibrator.getOffset(
        Keyboard.Key.getCenterX(aKey), Keyboard.Key.getCenterY(aKey), passwordOffset);
    Assert.assertEquals(0f, passwordOffset[0], 0f);
    Assert.assertEquals(0f, passwordOffset[1], 0f);
  }

  @Test
  public void testBackspaceCursorJumpAndFinishInputViewInvalidateBuffer() {
    final AnyKeyboardView view = mAnySoftKeyboardUnderTest.getSpiedKeyboardView();
    final TouchOffsetCalibrator calibrator = view.getTouchOffsetCalibrator();
    final Keyboard.Key aKey = findKey('a');

    // 1. Backspace invalidates buffered taps.
    tapWord("he", 5, 3);
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);
    tapKey('e', 5, 3);
    tapKey(KeyCodes.SPACE, 0, 0);
    assertZeroOffsetAt(calibrator, aKey);

    // 2. Unexpected cursor jump (onUpdateSelection) invalidates buffered taps.
    tapWord("he", 5, 3);
    mAnySoftKeyboardUnderTest.moveCursorToPosition(1, true);
    tapKey('l', 5, 3);
    tapKey(KeyCodes.SPACE, 0, 0);
    assertZeroOffsetAt(calibrator, aKey);

    // 3. onFinishInputView invalidates buffered taps so later manual commit learns nothing.
    tapWord("he", 5, 3);
    simulateFinishInputFlow();
    simulateOnStartInputFlow();
    view.commitTouchOffsetWord("he", "he");
    assertZeroOffsetAt(calibrator, aKey);
  }

  @Test
  public void testTappedWordLearnsOffsetsWhenGestureTypingIsEnabled() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_gesture_typing, true);
    simulateFinishInputFlow();
    simulateOnStartInputFlow();
    TestRxSchedulers.drainAllTasks();

    final AnyKeyboardView view = mAnySoftKeyboardUnderTest.getSpiedKeyboardView();
    final TouchOffsetCalibrator calibrator = view.getTouchOffsetCalibrator();
    final Keyboard.Key eKey = findKey('e');

    tapWord("hello", 5, 3);
    tapKey(KeyCodes.SPACE, 0, 0);
    TestRxSchedulers.drainAllTasks();

    Assert.assertEquals("hello ", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());
    final float[] offset = new float[2];
    calibrator.getOffset(Keyboard.Key.getCenterX(eKey), Keyboard.Key.getCenterY(eKey), offset);
    Assert.assertTrue(
        "Expected negative X offset when tapping a word with gesture typing enabled",
        offset[0] < 0f);
    Assert.assertTrue(
        "Expected negative Y offset when tapping a word with gesture typing enabled",
        offset[1] < 0f);
  }

  @Test
  public void testGestureTypedWordsInvalidateBufferAndDoNotLearn() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_gesture_typing, true);
    simulateFinishInputFlow();
    simulateOnStartInputFlow();
    TestRxSchedulers.drainAllTasks();

    final AnyKeyboardView view = mAnySoftKeyboardUnderTest.getSpiedKeyboardView();
    final TouchOffsetCalibrator calibrator = view.getTouchOffsetCalibrator();
    final Keyboard.Key hKey = findKey('h');

    // Buffer an uncommitted tap before starting a gesture.
    tapKey('a', 6, 0);
    Assert.assertTrue(simulateGestureWord("hello"));
    Assert.assertEquals("a hello", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());

    // Confirming the gesture via Space or pickSuggestionManually must not learn offsets.
    tapKey(KeyCodes.SPACE, 0, 0);
    assertZeroOffsetAt(calibrator, hKey);

    Assert.assertTrue(simulateGestureWord("welcome"));
    mAnySoftKeyboardUnderTest.pickSuggestionManually(0, "welcome", true);
    assertZeroOffsetAt(calibrator, hKey);
  }

  @Test
  public void testFinishInputViewFlushesLearnedProfilesToStorage() {
    for (int i = 0; i < 10; i++) {
      tapWord("he", 5, 3);
      tapKey(KeyCodes.SPACE, 0, 0);
    }

    final TouchOffsetStorage storage =
        new TouchOffsetStorage(androidx.test.core.app.ApplicationProvider.getApplicationContext());
    Assert.assertTrue(storage.load().isEmpty());

    simulateFinishInputFlow();
    TestRxSchedulers.drainAllTasks();

    final Map<String, float[]> persisted = storage.load();
    Assert.assertFalse(persisted.isEmpty());
  }

  @Test
  public void testOverlappingComposingSelectionUpdatesDoNotInvalidateWord() {
    final AnyKeyboardView view = mAnySoftKeyboardUnderTest.getSpiedKeyboardView();
    final TouchOffsetCalibrator calibrator = view.getTouchOffsetCalibrator();
    final Keyboard.Key eKey = findKey('e');

    mAnySoftKeyboardUnderTest.setUpdateSelectionDelay(
        TestableAnySoftKeyboard.DELAY_BETWEEN_TYPING * 2);
    tapWord("hello", 5, 3);
    // Also deliver overlapping composing-end selection updates directly before committing.
    mAnySoftKeyboardUnderTest.onUpdateSelection(0, 0, 1, 1, 0, 1);
    mAnySoftKeyboardUnderTest.onUpdateSelection(1, 1, 2, 2, 0, 2);
    mAnySoftKeyboardUnderTest.onUpdateSelection(2, 2, 3, 3, 0, 3);
    mAnySoftKeyboardUnderTest.onUpdateSelection(3, 3, 4, 4, 0, 4);
    mAnySoftKeyboardUnderTest.onUpdateSelection(4, 4, 5, 5, 0, 5);
    tapKey(KeyCodes.SPACE, 0, 0);
    TestRxSchedulers.drainAllTasks();

    Assert.assertEquals("hello ", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());
    final float[] offset = new float[2];
    calibrator.getOffset(Keyboard.Key.getCenterX(eKey), Keyboard.Key.getCenterY(eKey), offset);
    Assert.assertTrue("Expected negative X offset after async selection updates", offset[0] < 0f);
    Assert.assertTrue("Expected negative Y offset after async selection updates", offset[1] < 0f);
  }

  @Test
  public void testClosedLoopKeyHitShiftAndStability() {
    final AnyKeyboardView view = mAnySoftKeyboardUnderTest.getSpiedKeyboardView();
    final TouchOffsetCalibrator calibrator = view.getTouchOffsetCalibrator();
    final Keyboard.Key oKey = findKey('o');
    final Keyboard.Key pKey = findKey('p');

    final int midpointX = (Keyboard.Key.getCenterX(oKey) + Keyboard.Key.getCenterX(pKey)) / 2;
    final int borderX = midpointX + 1;
    final int borderY = Keyboard.Key.getCenterY(pKey);

    // Baseline (untrained): borderline tap resolves to neighbor 'p'.
    tapAtContentCoordinates(borderX, borderY);
    Assert.assertEquals("p", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());

    // Cleanly reset input and calibrator before training.
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);
    calibrator.resetAllProfiles();
    TestRxSchedulers.drainAllTasks();
    Assert.assertEquals("", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());

    // Train through the real IME loop with a right-shifted drift (+4px) inside key bounds.
    final int driftX = 4;
    final float maxOffsetPx = 6f * Math.max(0f, view.getResources().getDisplayMetrics().density);
    Assert.assertTrue("Drift must stay inside key half-width", driftX < oKey.width / 2f);
    Assert.assertTrue("Drift must stay below maxOffsetPx clamp", driftX < maxOffsetPx);

    final StringBuilder expectedText = new StringBuilder();
    for (int i = 0; i < 15; i++) {
      tapWord("poo", driftX, 0);
      tapKey(KeyCodes.SPACE, 0, 0);
      expectedText.append("poo ");
    }
    Assert.assertEquals(
        expectedText.toString(), mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());

    final float[] offsetAfterTraining = new float[2];
    calibrator.getOffset(borderX, borderY, offsetAfterTraining);
    Assert.assertTrue(
        "Expected negative X offset at border after right-shifted training",
        offsetAfterTraining[0] < -2f);

    // Verify closed-loop shift: the exact same borderline coordinate now resolves to 'o'.
    tapAtContentCoordinates(borderX, borderY);
    Assert.assertEquals(
        expectedText + "o", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);
    Assert.assertEquals(
        expectedText.toString(), mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());

    // Verify stability: continuing with the same raw drift converges near -driftX without
    // positive-feedback runaway to -maxOffsetPx.
    for (int i = 0; i < 30; i++) {
      tapWord("poo", driftX, 0);
      tapKey(KeyCodes.SPACE, 0, 0);
      expectedText.append("poo ");
    }
    Assert.assertEquals(
        expectedText.toString(), mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());

    final float[] offsetAfterExtendedTraining = new float[2];
    calibrator.getOffset(borderX, borderY, offsetAfterExtendedTraining);
    Assert.assertEquals(-driftX, offsetAfterExtendedTraining[0], 0.5f);
    Assert.assertTrue(
        "Learned offset must stabilize below maxOffsetPx clamp",
        Math.abs(offsetAfterExtendedTraining[0]) < maxOffsetPx - 0.5f);
    Assert.assertEquals(offsetAfterTraining[0], offsetAfterExtendedTraining[0], 0.35f);
  }

  @Test
  public void testClosedLoopPersistenceReloadAndReset() {
    final AnyKeyboardView initialView = mAnySoftKeyboardUnderTest.getSpiedKeyboardView();
    final Keyboard.Key oKey = findKey('o');
    final Keyboard.Key pKey = findKey('p');
    final int borderX = (Keyboard.Key.getCenterX(oKey) + Keyboard.Key.getCenterX(pKey)) / 2 + 1;
    final int borderY = Keyboard.Key.getCenterY(pKey);

    for (int i = 0; i < 15; i++) {
      tapWord("poo", 4, 0);
      tapKey(KeyCodes.SPACE, 0, 0);
    }

    simulateFinishInputFlow();
    TestRxSchedulers.drainAllTasks();

    final TouchOffsetStorage storage =
        new TouchOffsetStorage(ApplicationProvider.getApplicationContext());
    Assert.assertFalse(storage.load().isEmpty());

    getCurrentTestInputConnection().deleteSurroundingText(Integer.MAX_VALUE, 0);
    TestRxSchedulers.drainAllTasks();
    Assert.assertEquals("", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());

    // Recreate input view to verify persisted profile reload restores the closed-loop key shift.
    mAnySoftKeyboardUnderTest.setInputView(mAnySoftKeyboardUnderTest.onCreateInputView());
    simulateOnStartInputFlow();
    TestRxSchedulers.drainAllTasks();
    Assert.assertNotSame(initialView, mAnySoftKeyboardUnderTest.getSpiedKeyboardView());

    tapAtContentCoordinates(borderX, borderY);
    Assert.assertEquals("o", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());

    // Reset persisted profiles and verify the same coordinate reverts to unshifted neighbor 'p'.
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);
    TouchOffsetPersistence.resetPersistedProfiles(
            ApplicationProvider.getApplicationContext(),
            AnyApplication.prefs(ApplicationProvider.getApplicationContext()))
        .subscribe();
    TestRxSchedulers.drainAllTasks();

    tapAtContentCoordinates(borderX, borderY);
    Assert.assertEquals("p", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());
  }

  private void assertZeroOffsetAt(TouchOffsetCalibrator calibrator, Keyboard.Key key) {
    final float[] offset = new float[2];
    calibrator.getOffset(Keyboard.Key.getCenterX(key), Keyboard.Key.getCenterY(key), offset);
    Assert.assertEquals(0f, offset[0], 0f);
    Assert.assertEquals(0f, offset[1], 0f);
  }

  private void tapWord(String word, int offsetX, int offsetY) {
    for (int i = 0; i < word.length(); i++) {
      tapKey(word.charAt(i), offsetX, offsetY);
    }
  }

  private void tapKey(int codePoint, int offsetX, int offsetY) {
    final Keyboard.Key key = findKey(codePoint);
    tapAtContentCoordinates(
        Keyboard.Key.getCenterX(key) + offsetX, Keyboard.Key.getCenterY(key) + offsetY);
  }

  private void tapAtContentCoordinates(float contentX, float contentY) {
    final AnyKeyboardView view = mAnySoftKeyboardUnderTest.getSpiedKeyboardView();
    final float x = contentX - view.getKeyDetector().toKeyboardContentX(0);
    final float y = contentY - view.getKeyDetector().toKeyboardContentY(0);
    final long downTime = mNextEventTime;
    mNextEventTime += 200L;

    final MotionEvent down =
        MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0);
    view.onTouchEvent(down);
    down.recycle();

    final MotionEvent up =
        MotionEvent.obtain(downTime, downTime + 40L, MotionEvent.ACTION_UP, x, y, 0);
    view.onTouchEvent(up);
    up.recycle();

    TestRxSchedulers.foregroundAdvanceBy(TestableAnySoftKeyboard.DELAY_BETWEEN_TYPING);
    TestRxSchedulers.backgroundRunOneJob();
  }

  private Keyboard.Key findKey(int codePoint) {
    final Keyboard.Key key = mAnySoftKeyboardUnderTest.findKeyWithPrimaryKeyCode(codePoint);
    Assert.assertNotNull("Missing key for code " + codePoint, key);
    return key;
  }

  private boolean simulateGestureWord(String pathKeys) {
    long time = SystemClock.uptimeMillis();
    Keyboard.Key startKey = findKey(pathKeys.charAt(0));
    mAnySoftKeyboardUnderTest.onPress(startKey.getPrimaryCode());
    TestRxSchedulers.drainAllTasks();
    mAnySoftKeyboardUnderTest.onGestureTypingInputStart(
        Keyboard.Key.getCenterX(startKey),
        Keyboard.Key.getCenterY(startKey),
        (AnyKeyboard.AnyKey) startKey,
        time);
    TestRxSchedulers.drainAllTasks();
    for (int keyIndex = 1; keyIndex < pathKeys.length(); keyIndex++) {
      final Keyboard.Key followingKey = findKey(pathKeys.charAt(keyIndex));
      final float xStep = startKey.width / 3.0f;
      final float yStep = startKey.height / 3.0f;
      final float xDistance =
          Keyboard.Key.getCenterX(followingKey) - Keyboard.Key.getCenterX(startKey);
      final float yDistance =
          Keyboard.Key.getCenterY(followingKey) - Keyboard.Key.getCenterY(startKey);
      int callsToMake =
          (int) Math.ceil(Math.abs((xDistance + yDistance) / 2f) / ((xStep + yStep) / 2f));

      float currentX = Keyboard.Key.getCenterX(startKey);
      float currentY = Keyboard.Key.getCenterY(startKey);

      TestRxSchedulers.foregroundAdvanceBy(16);
      time = SystemClock.uptimeMillis();
      mAnySoftKeyboardUnderTest.onGestureTypingInput(
          Keyboard.Key.getCenterX(startKey), Keyboard.Key.getCenterY(startKey), time);

      while (callsToMake > 0) {
        callsToMake--;
        currentX += xStep;
        currentY += yStep;
        TestRxSchedulers.foregroundAdvanceBy(16);
        time = SystemClock.uptimeMillis();
        mAnySoftKeyboardUnderTest.onGestureTypingInput((int) currentX, (int) currentY, time);
      }

      TestRxSchedulers.foregroundAdvanceBy(16);
      time = SystemClock.uptimeMillis();
      mAnySoftKeyboardUnderTest.onGestureTypingInput(
          Keyboard.Key.getCenterX(followingKey), Keyboard.Key.getCenterY(followingKey), time);

      startKey = followingKey;
    }
    final boolean handled = mAnySoftKeyboardUnderTest.onGestureTypingInputDone();
    TestRxSchedulers.drainAllTasks();
    return handled;
  }
}
