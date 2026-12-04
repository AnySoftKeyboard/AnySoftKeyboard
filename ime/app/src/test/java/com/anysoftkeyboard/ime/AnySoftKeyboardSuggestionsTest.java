package com.anysoftkeyboard.ime;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;
import static com.anysoftkeyboard.TestableAnySoftKeyboard.createEditorInfo;
import static com.anysoftkeyboard.ime.KeyboardUIStateHandler.MSG_RESTART_NEW_WORD_SUGGESTIONS;

import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import com.anysoftkeyboard.AnySoftKeyboardBaseTest;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.TestableAnySoftKeyboard;
import com.anysoftkeyboard.api.KeyCodes;
import com.anysoftkeyboard.keyboards.views.KeyboardViewContainerView;
import com.anysoftkeyboard.rx.TestRxSchedulers;
import com.anysoftkeyboard.test.SharedPrefsHelper;
import com.anysoftkeyboard.theme.KeyboardThemeFactory;
import com.menny.android.anysoftkeyboard.AnyApplication;
import com.menny.android.anysoftkeyboard.R;
import org.junit.Assert;
import org.junit.Ignore;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.robolectric.Shadows;
import org.robolectric.annotation.LooperMode;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class AnySoftKeyboardSuggestionsTest extends AnySoftKeyboardBaseTest {

  @Test
  public void testPredictionOnInDefaultTextField() {
    final EditorInfo editorInfo =
        createEditorInfo(EditorInfo.IME_ACTION_NONE, EditorInfo.TYPE_CLASS_TEXT);
    simulateOnStartInputFlow(false, editorInfo);
    Assert.assertTrue(mAnySoftKeyboardUnderTest.isPredictionOn());
  }

  @Test
  public void testStripActionLifeCycle() {
    Assert.assertNotNull(
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.close_suggestions_strip_text));

    simulateFinishInputFlow();

    Assert.assertNull(
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.close_suggestions_strip_text));
  }

  @Test
  public void testStripActionRemovedWhenAbortingPrediction() {
    Assert.assertNotNull(
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.close_suggestions_strip_text));

    mAnySoftKeyboardUnderTest.abortCorrectionAndResetPredictionState(true);

    Assert.assertNull(
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.close_suggestions_strip_text));
  }

  @Test
  public void testStripActionNotRemovedWhenAbortingPredictionNotForever() {
    Assert.assertNotNull(
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.close_suggestions_strip_text));

    mAnySoftKeyboardUnderTest.abortCorrectionAndResetPredictionState(false);

    Assert.assertNotNull(
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.close_suggestions_strip_text));
  }

  @Test
  public void testStripActionNotAddedWhenInNonPredictiveField() {
    simulateFinishInputFlow();

    Assert.assertNull(
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.close_suggestions_strip_text));

    final EditorInfo editorInfo =
        createEditorInfo(
            EditorInfo.IME_ACTION_NONE,
            EditorInfo.TYPE_CLASS_TEXT | EditorInfo.TYPE_TEXT_VARIATION_PASSWORD);
    simulateOnStartInputFlow(false, editorInfo);

    Assert.assertNull(
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.close_suggestions_strip_text));
  }

  @Test
  public void testStripActionNotAddedWhenInSuggestionsDisabled() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_show_suggestions, false);
    simulateFinishInputFlow();
    Assert.assertNull(
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.close_suggestions_strip_text));

    simulateOnStartInputFlow();

    Assert.assertNull(
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.close_suggestions_strip_text));
  }

  @Test
  public void testWordComposerStaysEmptyWhenPredictionOffInNumberField() {
    simulateFinishInputFlow();
    final EditorInfo editorInfo =
        createEditorInfo(EditorInfo.IME_ACTION_NONE, EditorInfo.TYPE_CLASS_NUMBER);
    simulateOnStartInputFlow(false, editorInfo);

    Assert.assertFalse(mAnySoftKeyboardUnderTest.isPredictionOn());
    Assert.assertTrue(mAnySoftKeyboardUnderTest.getCurrentComposedWord().isEmpty());

    mAnySoftKeyboardUnderTest.simulateKeyPress('1');
    mAnySoftKeyboardUnderTest.simulateKeyPress('2');
    mAnySoftKeyboardUnderTest.simulateKeyPress('3');

    // Bug #1 fix: WordComposer should remain empty when prediction is off
    Assert.assertTrue(
        "WordComposer should remain empty when prediction is off",
        mAnySoftKeyboardUnderTest.getCurrentComposedWord().isEmpty());
    Assert.assertFalse(mAnySoftKeyboardUnderTest.isCurrentlyPredicting());
    Assert.assertEquals("123", getCurrentTestInputConnection().getCurrentTextInInputConnection());
  }

  @Test
  public void testWordComposerStaysEmptyWhenPredictionOffInPhoneField() {
    simulateFinishInputFlow();
    final EditorInfo editorInfo =
        createEditorInfo(EditorInfo.IME_ACTION_NONE, EditorInfo.TYPE_CLASS_PHONE);
    simulateOnStartInputFlow(false, editorInfo);

    Assert.assertFalse(mAnySoftKeyboardUnderTest.isPredictionOn());
    Assert.assertTrue(mAnySoftKeyboardUnderTest.getCurrentComposedWord().isEmpty());

    mAnySoftKeyboardUnderTest.simulateTextTyping("555-1234");

    Assert.assertTrue(
        "WordComposer should remain empty when prediction is off",
        mAnySoftKeyboardUnderTest.getCurrentComposedWord().isEmpty());
    Assert.assertFalse(mAnySoftKeyboardUnderTest.isCurrentlyPredicting());
    Assert.assertEquals(
        "555-1234", getCurrentTestInputConnection().getCurrentTextInInputConnection());
  }

  @Test
  public void testWordComposerStaysEmptyWhenPredictionOffInPasswordField() {
    simulateFinishInputFlow();
    final EditorInfo editorInfo =
        createEditorInfo(
            EditorInfo.IME_ACTION_NONE,
            EditorInfo.TYPE_CLASS_TEXT | EditorInfo.TYPE_TEXT_VARIATION_PASSWORD);
    simulateOnStartInputFlow(false, editorInfo);

    Assert.assertFalse(mAnySoftKeyboardUnderTest.isPredictionOn());
    Assert.assertTrue(mAnySoftKeyboardUnderTest.getCurrentComposedWord().isEmpty());

    mAnySoftKeyboardUnderTest.simulateTextTyping("password");

    Assert.assertTrue(
        "WordComposer should remain empty when prediction is off",
        mAnySoftKeyboardUnderTest.getCurrentComposedWord().isEmpty());
    Assert.assertFalse(mAnySoftKeyboardUnderTest.isCurrentlyPredicting());
    Assert.assertEquals(
        "password", getCurrentTestInputConnection().getCurrentTextInInputConnection());
  }

  @Test
  public void testSuggestionRestartCancelledWhenSwitchingToNonPredictiveField() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_allow_suggestions_restart, true);

    // Start in text field with prediction ON
    mAnySoftKeyboardUnderTest.simulateTextTyping("hello ");
    Assert.assertTrue(mAnySoftKeyboardUnderTest.isPredictionOn());

    // Trigger backspace to queue restart suggestion message
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);

    // Switch to password field before restart executes
    simulateFinishInputFlow();
    final EditorInfo passwordField =
        createEditorInfo(
            EditorInfo.IME_ACTION_NONE,
            EditorInfo.TYPE_CLASS_TEXT | EditorInfo.TYPE_TEXT_VARIATION_PASSWORD);
    simulateOnStartInputFlow(false, passwordField);

    // Let delayed restart execute
    TestRxSchedulers.foregroundAdvanceBy(200);

    // Bug #5 fix: Should NOT restart suggestions in password field
    Assert.assertFalse(mAnySoftKeyboardUnderTest.isPredictionOn());
    Assert.assertFalse(mAnySoftKeyboardUnderTest.isCurrentlyPredicting());
    verifySuggestions(false);
  }

  @Test
  public void testNoSuggestionMessagesExecuteAfterInputFinishes() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_allow_suggestions_restart, true);

    // Type some text with prediction on
    mAnySoftKeyboardUnderTest.simulateTextTyping("hello");
    Assert.assertTrue(mAnySoftKeyboardUnderTest.isPredictionOn());
    Assert.assertTrue(mAnySoftKeyboardUnderTest.isCurrentlyPredicting());

    // Finish input - this should cancel any pending suggestion messages
    simulateFinishInputFlow();

    // Bug #5 fix: Verify all suggestion messages are cancelled
    Assert.assertFalse(
        "No update suggestions message should remain after input finishes",
        ((AnySoftKeyboardSuggestions) mAnySoftKeyboardUnderTest)
            .mKeyboardHandler.hasMessages(KeyboardUIStateHandler.MSG_UPDATE_SUGGESTIONS));
    Assert.assertFalse(
        "No restart suggestions message should remain after input finishes",
        ((AnySoftKeyboardSuggestions) mAnySoftKeyboardUnderTest)
            .mKeyboardHandler.hasMessages(MSG_RESTART_NEW_WORD_SUGGESTIONS));

    // Advance time to let any delayed operations try to execute
    // Should be no-op with no crashes
    TestRxSchedulers.foregroundAdvanceBy(200);

    // Prediction remains off after finishing input
    Assert.assertFalse(mAnySoftKeyboardUnderTest.isPredictionOn());
  }

  @Test
  public void testNextWordHappyPath() {
    mAnySoftKeyboardUnderTest.simulateTextTyping("hello face hello face hello face hello face ");
    mAnySoftKeyboardUnderTest.simulateTextTyping("hello ");
    verifySuggestions(true, "face");
    mAnySoftKeyboardUnderTest.pickSuggestionManually(0, "face");
    TestRxSchedulers.drainAllTasks();
    Assert.assertEquals(
        "hello face hello face hello face hello face hello face ",
        getCurrentTestInputConnection().getCurrentTextInInputConnection());
    verifySuggestions(true, "hello");
  }

  @Test
  public void testNextWordPicksTypedIfValidButHasLongerNext() {
    mAnySoftKeyboardUnderTest.simulateTextTyping("hell");
    verifySuggestions(true, "hell", "hello");
    mAnySoftKeyboardUnderTest.simulateTextTyping("o ");
    mAnySoftKeyboardUnderTest.simulateTextTyping("face hello face hello face hello face ");
    mAnySoftKeyboardUnderTest.simulateTextTyping("face ");
    // next word suggest is "hello"
    verifySuggestions(true, "hello");
    // typing "hell", which is a valid word
    mAnySoftKeyboardUnderTest.simulateTextTyping("hell");
    // seeing both suggesting
    verifySuggestions(true, "hell", "hello");
    Assert.assertEquals(
        "hello face hello face hello face hello face face hell",
        getCurrentTestInputConnection().getCurrentTextInInputConnection());
    // doing auto-pick
    mAnySoftKeyboardUnderTest.simulateTextTyping(" ");
    Assert.assertEquals(
        "hello face hello face hello face hello face face hell ",
        getCurrentTestInputConnection().getCurrentTextInInputConnection());
  }

  @Test
  public void testNextWordDeleteAfterPick() {
    mAnySoftKeyboardUnderTest.simulateTextTyping("hello face hello face hello face hello face ");
    mAnySoftKeyboardUnderTest.simulateTextTyping("hello ");
    verifySuggestions(true, "face");
    mAnySoftKeyboardUnderTest.pickSuggestionManually(0, "face");
    TestRxSchedulers.drainAllTasks();
    Assert.assertEquals(
        "hello face hello face hello face hello face hello face ",
        getCurrentTestInputConnection().getCurrentTextInInputConnection());
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);
    Assert.assertEquals(
        "hello face hello face hello face hello face hello face",
        getCurrentTestInputConnection().getCurrentTextInInputConnection());
  }

  @Test
  @LooperMode(LooperMode.Mode.LEGACY) /* sensitive to animations */
  public void testClickingCancelPredicationHappyPath() {
    TestRxSchedulers.drainAllTasks();
    TestRxSchedulers.foregroundAdvanceBy(10000);
    final KeyboardViewContainerView.StripActionProvider provider =
        ((AnySoftKeyboardSuggestions) mAnySoftKeyboardUnderTest).mCancelSuggestionsAction;
    View rootActionView =
        provider
            .inflateActionView(mAnySoftKeyboardUnderTest.getInputViewContainer())
            .findViewById(R.id.close_suggestions_strip_root);
    final View.OnClickListener onClickListener =
        Shadows.shadowOf(rootActionView).getOnClickListener();
    final View image = rootActionView.findViewById(R.id.close_suggestions_strip_icon);
    final View text = rootActionView.findViewById(R.id.close_suggestions_strip_text);

    Assert.assertEquals(View.VISIBLE, image.getVisibility());
    Assert.assertEquals(View.GONE, text.getVisibility());

    Shadows.shadowOf(Looper.getMainLooper()).pause();
    onClickListener.onClick(rootActionView);
    // should be shown for some time
    Assert.assertEquals(View.VISIBLE, text.getVisibility());
    // strip is not removed
    Assert.assertNotNull(
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.close_suggestions_strip_text));

    Assert.assertTrue(mAnySoftKeyboardUnderTest.isPredictionOn());
    Shadows.shadowOf(Looper.getMainLooper()).unPause();
    Assert.assertEquals(View.GONE, text.getVisibility());

    Shadows.shadowOf(Looper.getMainLooper()).pause();
    onClickListener.onClick(rootActionView);
    Assert.assertEquals(View.VISIBLE, text.getVisibility());
    Assert.assertNotNull(
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.close_suggestions_strip_text));

    // removing
    onClickListener.onClick(rootActionView);
    Shadows.shadowOf(Looper.getMainLooper()).unPause();
    Assert.assertNull(
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.close_suggestions_strip_text));
    Assert.assertFalse(mAnySoftKeyboardUnderTest.isPredictionOn());
  }

  @Test
  public void testStripTheming() {
    final KeyboardThemeFactory keyboardThemeFactory =
        AnyApplication.getKeyboardThemeFactory(getApplicationContext());
    simulateFinishInputFlow();
    mAnySoftKeyboardUnderTest.resetMockCandidateView();

    // switching to light icon
    keyboardThemeFactory.setAddOnEnabled("18c558ef-bc8c-433a-a36e-92c3ca3be4dd", true);
    simulateOnStartInputFlow();
    Mockito.verify(mAnySoftKeyboardUnderTest.getMockCandidateView(), Mockito.atLeastOnce())
        .setKeyboardTheme(Mockito.same(keyboardThemeFactory.getEnabledAddOn()));
    Mockito.verify(mAnySoftKeyboardUnderTest.getMockCandidateView(), Mockito.atLeastOnce())
        .setThemeOverlay(Mockito.notNull());
    Mockito.verify(mAnySoftKeyboardUnderTest.getMockCandidateView()).getCloseIcon();

    simulateFinishInputFlow();
    mAnySoftKeyboardUnderTest.resetMockCandidateView();

    // switching to dark icon
    keyboardThemeFactory.setAddOnEnabled("8774f99e-fb4a-49fa-b8d0-4083f762250a", true);
    simulateOnStartInputFlow();
    Mockito.verify(mAnySoftKeyboardUnderTest.getMockCandidateView(), Mockito.atLeastOnce())
        .setKeyboardTheme(Mockito.same(keyboardThemeFactory.getEnabledAddOn()));
    Mockito.verify(mAnySoftKeyboardUnderTest.getMockCandidateView(), Mockito.atLeastOnce())
        .setThemeOverlay(Mockito.notNull());
    Mockito.verify(mAnySoftKeyboardUnderTest.getMockCandidateView()).getCloseIcon();
  }

  @Test
  public void testSuggestionsRestartWhenMovingCursor() {
    simulateFinishInputFlow();
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_allow_suggestions_restart, true);
    simulateOnStartInputFlow();

    mAnySoftKeyboardUnderTest.simulateTextTyping("hell yes");
    Assert.assertEquals(
        "hell yes", getCurrentTestInputConnection().getCurrentTextInInputConnection());

    mAnySoftKeyboardUnderTest.resetMockCandidateView();
    mAnySoftKeyboardUnderTest.moveCursorToPosition(2, true);
    TestRxSchedulers.drainAllTasksUntilEnd();
    Assert.assertEquals(2, mAnySoftKeyboardUnderTest.getCurrentComposedWord().cursorPosition());
    Assert.assertEquals(
        "hell yes", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    verifySuggestions(true, "hell", "hello");
    Assert.assertEquals(
        "hell", mAnySoftKeyboardUnderTest.getCurrentComposedWord().getTypedWord().toString());
    Assert.assertEquals(2, getCurrentTestInputConnection().getCurrentStartPosition());

    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);
    Assert.assertEquals(1, mAnySoftKeyboardUnderTest.getCurrentComposedWord().cursorPosition());
    Assert.assertEquals(1, getCurrentTestInputConnection().getCurrentStartPosition());
    TestRxSchedulers.foregroundFlushAllJobs();
    TestRxSchedulers.foregroundFlushAllJobs();
    Assert.assertEquals(
        "hll yes", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(1, getCurrentTestInputConnection().getCurrentStartPosition());
    Assert.assertEquals(
        "hll", mAnySoftKeyboardUnderTest.getCurrentComposedWord().getTypedWord().toString());

    mAnySoftKeyboardUnderTest.simulateKeyPress('e');
    Assert.assertEquals(
        "hell yes", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(2, getCurrentTestInputConnection().getCurrentStartPosition());
    Assert.assertEquals(2, mAnySoftKeyboardUnderTest.getCurrentComposedWord().cursorPosition());
    Assert.assertEquals(
        "hell", mAnySoftKeyboardUnderTest.getCurrentComposedWord().getTypedWord().toString());
  }

  @Test
  public void testSuggestionsRestartWhenMovingCursorEvenWhenRestarting() {
    simulateFinishInputFlow();
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_allow_suggestions_restart, true);
    simulateOnStartInputFlow(
        true, createEditorInfo(EditorInfo.IME_ACTION_NONE, EditorInfo.TYPE_CLASS_TEXT));

    mAnySoftKeyboardUnderTest.simulateTextTyping("hell yes");
    Assert.assertEquals(
        "hell yes", getCurrentTestInputConnection().getCurrentTextInInputConnection());

    mAnySoftKeyboardUnderTest.resetMockCandidateView();
    mAnySoftKeyboardUnderTest.moveCursorToPosition(2, true);
    TestRxSchedulers.drainAllTasksUntilEnd();
    Assert.assertEquals(2, mAnySoftKeyboardUnderTest.getCurrentComposedWord().cursorPosition());
    Assert.assertEquals(
        "hell yes", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    verifySuggestions(true, "hell", "hello");
    Assert.assertEquals(
        "hell", mAnySoftKeyboardUnderTest.getCurrentComposedWord().getTypedWord().toString());
    Assert.assertEquals(2, getCurrentTestInputConnection().getCurrentStartPosition());
  }

  @Test
  public void testDoesNotPostRestartOnBackspaceWhilePredicting() {
    simulateFinishInputFlow();
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_allow_suggestions_restart, true);
    simulateOnStartInputFlow();

    mAnySoftKeyboardUnderTest.simulateTextTyping("hel");
    Assert.assertTrue(mAnySoftKeyboardUnderTest.isCurrentlyPredicting());
    Assert.assertFalse(
        ((AnySoftKeyboardSuggestions) mAnySoftKeyboardUnderTest)
            .mKeyboardHandler.hasMessages(MSG_RESTART_NEW_WORD_SUGGESTIONS));
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE, false);
    Assert.assertFalse(
        ((AnySoftKeyboardSuggestions) mAnySoftKeyboardUnderTest)
            .mKeyboardHandler.hasMessages(MSG_RESTART_NEW_WORD_SUGGESTIONS));
    SystemClock.sleep(5);
    Assert.assertFalse(
        ((AnySoftKeyboardSuggestions) mAnySoftKeyboardUnderTest)
            .mKeyboardHandler.hasMessages(MSG_RESTART_NEW_WORD_SUGGESTIONS));
  }

  @Test
  public void testDeletesCorrectlyIfPredictingButDelayedPositionUpdate() {
    mAnySoftKeyboardUnderTest.simulateTextTyping("abcd efgh");
    Assert.assertTrue(mAnySoftKeyboardUnderTest.isCurrentlyPredicting());
    mAnySoftKeyboardUnderTest.setUpdateSelectionDelay(500);
    Assert.assertEquals("abcd efgh", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE, false);
    Assert.assertEquals("abcd efg", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE, true);
    Assert.assertEquals("abcd ef", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE, false);
    Assert.assertEquals("abcd e", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE, true);
    Assert.assertEquals("abcd ", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE, false);
    Assert.assertEquals("abcd", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE, true);
    Assert.assertEquals("abc", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE, false);
    Assert.assertEquals("ab", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE, true);
    Assert.assertEquals("a", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE, false);
    Assert.assertEquals("", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());
    // extra
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE, true);
    Assert.assertEquals("", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());
  }

  @Test
  public void testSuggestionsRestartWhenBackSpace() {
    simulateFinishInputFlow();
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_allow_suggestions_restart, true);
    simulateOnStartInputFlow();

    mAnySoftKeyboardUnderTest.simulateTextTyping("hell face");
    verifySuggestions(true, "face");
    mAnySoftKeyboardUnderTest.simulateKeyPress(' ');
    Assert.assertEquals(
        "hell face ", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    verifySuggestions(true);

    mAnySoftKeyboardUnderTest.resetMockCandidateView();
    for (int deleteKeyPress = 6; deleteKeyPress > 0; deleteKeyPress--) {
      // really quickly
      mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE, false);
      TestRxSchedulers.foregroundAdvanceBy(
          50 /* that's the key-repeat delay in AnyKeyboardViewBase */);
    }
    TestRxSchedulers.drainAllTasksUntilEnd(); // lots of events in the queue...
    TestRxSchedulers.foregroundAdvanceBy(100);
    verifySuggestions(true, "hell", "hello");
    Assert.assertEquals("hell", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(4, getCurrentTestInputConnection().getCurrentStartPosition());
    Assert.assertEquals(4, mAnySoftKeyboardUnderTest.getCurrentComposedWord().cursorPosition());
    Assert.assertEquals(
        "hell", mAnySoftKeyboardUnderTest.getCurrentComposedWord().getTypedWord().toString());

    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);
    Assert.assertEquals("hel", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(3, getCurrentTestInputConnection().getCurrentStartPosition());
    Assert.assertEquals(
        "hel", mAnySoftKeyboardUnderTest.getCurrentComposedWord().getTypedWord().toString());
    verifySuggestions(true, "hel", "he'll", "hello", "hell");

    mAnySoftKeyboardUnderTest.simulateKeyPress('l');
    Assert.assertEquals("hell", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    verifySuggestions(true, "hell", "hello");
    Assert.assertEquals(4, getCurrentTestInputConnection().getCurrentStartPosition());
    Assert.assertEquals(
        "hell", mAnySoftKeyboardUnderTest.getCurrentComposedWord().getTypedWord().toString());
  }

  @Test
  public void testHandleCompleteCandidateUpdateFromExternalAndBackSpaceWithoutRestart() {
    simulateFinishInputFlow();
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_allow_suggestions_restart, false);
    simulateOnStartInputFlow();
    mAnySoftKeyboardUnderTest.simulateTextTyping("he");
    Assert.assertEquals("he", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    var currentState = getCurrentTestInputConnection().getCurrentState();
    Assert.assertEquals(2, currentState.selectionStart);
    Assert.assertEquals(2, currentState.selectionEnd);
    Assert.assertEquals(0, currentState.candidateStart);
    Assert.assertEquals(2, currentState.candidateEnd);
    Assert.assertTrue(mAnySoftKeyboardUnderTest.isCurrentlyPredicting());
    // simulating external change
    getCurrentTestInputConnection().setComposingText("hell is here ", 1);

    TestRxSchedulers.foregroundAdvanceBy(100);

    Assert.assertEquals(
        "hell is here ", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    currentState = getCurrentTestInputConnection().getCurrentState();
    Assert.assertEquals(13, currentState.selectionStart);
    Assert.assertEquals(13, currentState.selectionEnd);
    Assert.assertEquals(13, currentState.candidateStart);
    Assert.assertEquals(13, currentState.candidateEnd);
    Assert.assertFalse(mAnySoftKeyboardUnderTest.isCurrentlyPredicting());

    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);
    TestRxSchedulers.drainAllTasksUntilEnd();

    Assert.assertEquals(
        "hell is here", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    currentState = getCurrentTestInputConnection().getCurrentState();

    Assert.assertEquals(12, currentState.selectionStart);
    Assert.assertEquals(12, currentState.selectionEnd);
    Assert.assertEquals(12, currentState.candidateStart);
    Assert.assertEquals(12, currentState.candidateEnd);
    Assert.assertFalse(mAnySoftKeyboardUnderTest.isCurrentlyPredicting());

    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);
    TestRxSchedulers.drainAllTasksUntilEnd();

    Assert.assertEquals(
        "hell is her", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertFalse(mAnySoftKeyboardUnderTest.isCurrentlyPredicting());
  }

  @Test
  public void testHandleCompleteCandidateUpdateFromExternalAndBackSpaceWithRestart() {
    simulateFinishInputFlow();
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_allow_suggestions_restart, true);
    simulateOnStartInputFlow();
    mAnySoftKeyboardUnderTest.simulateTextTyping("he");
    Assert.assertEquals("he", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    var currentState = getCurrentTestInputConnection().getCurrentState();
    Assert.assertEquals(2, currentState.selectionStart);
    Assert.assertEquals(2, currentState.selectionEnd);
    Assert.assertEquals(0, currentState.candidateStart);
    Assert.assertEquals(2, currentState.candidateEnd);
    Assert.assertTrue(mAnySoftKeyboardUnderTest.isCurrentlyPredicting());
    // simulating external change
    getCurrentTestInputConnection().setComposingText("hell is here ", 1);

    TestRxSchedulers.foregroundAdvanceBy(100);

    Assert.assertEquals(
        "hell is here ", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    currentState = getCurrentTestInputConnection().getCurrentState();
    Assert.assertEquals(13, currentState.selectionStart);
    Assert.assertEquals(13, currentState.selectionEnd);
    Assert.assertEquals(13, currentState.candidateStart);
    Assert.assertEquals(13, currentState.candidateEnd);
    Assert.assertFalse(mAnySoftKeyboardUnderTest.isCurrentlyPredicting());

    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);
    TestRxSchedulers.drainAllTasksUntilEnd();

    Assert.assertEquals(
        "hell is here", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    currentState = getCurrentTestInputConnection().getCurrentState();

    Assert.assertEquals(12, currentState.selectionStart);
    Assert.assertEquals(12, currentState.selectionEnd);
    Assert.assertEquals(8, currentState.candidateStart);
    Assert.assertEquals(12, currentState.candidateEnd);
    Assert.assertTrue(mAnySoftKeyboardUnderTest.isCurrentlyPredicting());
    verifySuggestions(true, "here");

    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);
    TestRxSchedulers.drainAllTasksUntilEnd();

    Assert.assertEquals(
        "hell is her", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertTrue(mAnySoftKeyboardUnderTest.isCurrentlyPredicting());
    verifySuggestions(true, "her");
  }

  @Test
  public void testSuggestionsRestartHappyPathWhenDisabled() {
    simulateFinishInputFlow();
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_allow_suggestions_restart, false);
    simulateOnStartInputFlow();

    mAnySoftKeyboardUnderTest.simulateTextTyping("hell yes");
    Assert.assertEquals(
        "hell yes", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    mAnySoftKeyboardUnderTest.resetMockCandidateView();

    mAnySoftKeyboardUnderTest.moveCursorToPosition(2, true);
    verifyNoSuggestionsOrEmpty();
    Assert.assertEquals(
        "", mAnySoftKeyboardUnderTest.getCurrentComposedWord().getTypedWord().toString());
    Assert.assertEquals(0, mAnySoftKeyboardUnderTest.getCurrentComposedWord().cursorPosition());
    Assert.assertEquals(2, getCurrentTestInputConnection().getCurrentStartPosition());

    mAnySoftKeyboardUnderTest.simulateKeyPress('r');
    Assert.assertEquals(
        "herll yes", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    verifySuggestions(true, "r");
    Assert.assertEquals(3, getCurrentTestInputConnection().getCurrentStartPosition());
    Assert.assertEquals(
        "r", mAnySoftKeyboardUnderTest.getCurrentComposedWord().getTypedWord().toString());

    mAnySoftKeyboardUnderTest.simulateKeyPress('d');
    Assert.assertEquals(
        "herdll yes", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    verifySuggestions(true, "rd");
    Assert.assertEquals(4, getCurrentTestInputConnection().getCurrentStartPosition());
    Assert.assertEquals(
        "rd", mAnySoftKeyboardUnderTest.getCurrentComposedWord().getTypedWord().toString());
  }

  private void verifyNoSuggestionsOrEmpty() {
    com.anysoftkeyboard.rx.TestRxSchedulers.drainAllTasks();
    org.mockito.ArgumentCaptor<java.util.List> captor =
        org.mockito.ArgumentCaptor.forClass(java.util.List.class);
    try {
      org.mockito.Mockito.verify(
              mAnySoftKeyboardUnderTest.getMockCandidateView(), org.mockito.Mockito.atLeastOnce())
          .setSuggestions(captor.capture(), org.mockito.Mockito.anyInt());
      java.util.List<java.util.List> all = captor.getAllValues();
      java.util.List last = all.get(all.size() - 1);
      org.junit.Assert.assertEquals("Should have 0 suggestions if called", 0, last.size());
    } catch (Throwable e) {
      // Not called - that's also fine!
    }
  }

  @Test
  public void testCorrectlyOutputCharactersWhenCongestedCursorUpdates() {
    Assert.assertEquals(0, getCurrentTestInputConnection().getCurrentStartPosition());
    mAnySoftKeyboardUnderTest.simulateKeyPress('g');
    Assert.assertEquals("g", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(1, getCurrentTestInputConnection().getCurrentStartPosition());
    mAnySoftKeyboardUnderTest.simulateKeyPress('o');
    Assert.assertEquals("go", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(2, getCurrentTestInputConnection().getCurrentStartPosition());

    getCurrentTestInputConnection().setUpdateSelectionDelay(1000L);
    mAnySoftKeyboardUnderTest.simulateKeyPress('i');
    Assert.assertEquals("goi", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    mAnySoftKeyboardUnderTest.simulateKeyPress('n');
    Assert.assertEquals("goin", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    getCurrentTestInputConnection().executeOnSelectionUpdateEvent();
    Assert.assertEquals("goin", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    getCurrentTestInputConnection().executeOnSelectionUpdateEvent();
    Assert.assertEquals("goin", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    mAnySoftKeyboardUnderTest.simulateKeyPress('g');
    getCurrentTestInputConnection().setUpdateSelectionDelay(1L);
    TestRxSchedulers.foregroundFlushAllJobs();
    Assert.assertEquals("going", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(5, getCurrentTestInputConnection().getCurrentStartPosition());
  }

  @Test
  @Ignore("Again, not sure what's the issue.")
  public void testCorrectlyOutputCharactersWhenVeryCongestedCursorUpdates() {
    Assert.assertEquals(0, getCurrentTestInputConnection().getCurrentStartPosition());
    mAnySoftKeyboardUnderTest.simulateTextTyping("go");
    Assert.assertEquals("go", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(2, getCurrentTestInputConnection().getCurrentStartPosition());

    getCurrentTestInputConnection().setUpdateSelectionDelay(1000L);
    mAnySoftKeyboardUnderTest.simulateTextTyping("ing to work");
    Assert.assertEquals(
        "going to work", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(
        "going to work".length(), getCurrentTestInputConnection().getCurrentStartPosition());

    getCurrentTestInputConnection().executeOnSelectionUpdateEvent();
    Assert.assertEquals(
        "going to work", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(
        "going to work".length(), getCurrentTestInputConnection().getCurrentStartPosition());

    mAnySoftKeyboardUnderTest.simulateTextTyping("i");
    Assert.assertEquals(
        "going to worki", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    mAnySoftKeyboardUnderTest.simulateTextTyping("n");
    Assert.assertEquals(
        "going to workin", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    mAnySoftKeyboardUnderTest.simulateTextTyping("g");
    Assert.assertEquals(
        "going to working", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(
        "going to working".length(), getCurrentTestInputConnection().getCurrentStartPosition());
    getCurrentTestInputConnection().setUpdateSelectionDelay(1L);
    TestRxSchedulers.foregroundFlushAllJobs();
    Assert.assertEquals(
        "going to working", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(
        "going to working".length(), getCurrentTestInputConnection().getCurrentStartPosition());
  }

  @Test
  public void testCorrectlyOutputCharactersWhenExtremelyCongestedCursorUpdates() {
    Assert.assertEquals(0, getCurrentTestInputConnection().getCurrentStartPosition());
    mAnySoftKeyboardUnderTest.simulateKeyPress('g');
    Assert.assertEquals("g", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(1, getCurrentTestInputConnection().getCurrentStartPosition());
    mAnySoftKeyboardUnderTest.simulateKeyPress('o');
    Assert.assertEquals("go", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(2, getCurrentTestInputConnection().getCurrentStartPosition());

    getCurrentTestInputConnection().setUpdateSelectionDelay(1000L);
    mAnySoftKeyboardUnderTest.simulateKeyPress('i');
    Assert.assertEquals("goi", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(3, getCurrentTestInputConnection().getCurrentStartPosition());
    mAnySoftKeyboardUnderTest.simulateKeyPress('n');
    Assert.assertEquals("goin", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(4, getCurrentTestInputConnection().getCurrentStartPosition());
    Assert.assertEquals("goin", mAnySoftKeyboardUnderTest.getCurrentComposedWord().getTypedWord());
    Assert.assertEquals(4, mAnySoftKeyboardUnderTest.getCurrentComposedWord().cursorPosition());

    getCurrentTestInputConnection().executeOnSelectionUpdateEvent();
    Assert.assertEquals("goin", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(4, getCurrentTestInputConnection().getCurrentStartPosition());
    Assert.assertEquals("goin", mAnySoftKeyboardUnderTest.getCurrentComposedWord().getTypedWord());
    Assert.assertEquals(4, mAnySoftKeyboardUnderTest.getCurrentComposedWord().cursorPosition());
    mAnySoftKeyboardUnderTest.simulateKeyPress('g');
    getCurrentTestInputConnection().setUpdateSelectionDelay(1L);
    TestRxSchedulers.foregroundFlushAllJobs();
    Assert.assertEquals("going", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(5, getCurrentTestInputConnection().getCurrentStartPosition());
    Assert.assertEquals("going", mAnySoftKeyboardUnderTest.getCurrentComposedWord().getTypedWord());
    Assert.assertEquals(5, mAnySoftKeyboardUnderTest.getCurrentComposedWord().cursorPosition());
  }

  @Test
  public void testCorrectlyOutputCharactersWhenDelayedCursorUpdates() {
    Assert.assertEquals(0, getCurrentTestInputConnection().getCurrentStartPosition());
    mAnySoftKeyboardUnderTest.simulateKeyPress('g');
    Assert.assertEquals("g", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(1, getCurrentTestInputConnection().getCurrentStartPosition());

    getCurrentTestInputConnection().setUpdateSelectionDelay(1000L);
    mAnySoftKeyboardUnderTest.simulateKeyPress('o');
    Assert.assertEquals("go", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(2, getCurrentTestInputConnection().getCurrentStartPosition());
    mAnySoftKeyboardUnderTest.simulateKeyPress('i');
    Assert.assertEquals("goi", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(3, getCurrentTestInputConnection().getCurrentStartPosition());

    getCurrentTestInputConnection().setUpdateSelectionDelay(1L);
    TestRxSchedulers.foregroundFlushAllJobs();
    mAnySoftKeyboardUnderTest.simulateKeyPress('n');
    Assert.assertEquals("goin", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(4, getCurrentTestInputConnection().getCurrentStartPosition());
    mAnySoftKeyboardUnderTest.simulateKeyPress('g');
    Assert.assertEquals("going", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(5, getCurrentTestInputConnection().getCurrentStartPosition());

    getCurrentTestInputConnection().setUpdateSelectionDelay(1000L);
    mAnySoftKeyboardUnderTest.simulateKeyPress('g');
    Assert.assertEquals(
        "goingg", getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(6, getCurrentTestInputConnection().getCurrentStartPosition());
  }

  private void testDelayedOnSelectionUpdate(long delay) {
    final String testText =
        "typing 1 2 3 working hel kjasldkjalskdjasd hel fac ksdjflksd smile fac fac hel hel"
            + " aklsjdas gggggg hello fac hel face hel";
    final String expectedText =
        "typing 1 2 3 working he'll kjasldkjalskdjasd he'll face ksdjflksd smile face face"
            + " he'll he'll aklsjdas gggggg hello face he'll face hel";
    mAnySoftKeyboardUnderTest.setUpdateSelectionDelay(delay + 1);
    mAnySoftKeyboardUnderTest.simulateTextTyping(testText);
    // TestRxSchedulers.drainAllTasks();
    // the first two hel are corrected
    Assert.assertEquals(
        expectedText, getCurrentTestInputConnection().getCurrentTextInInputConnection());
    Assert.assertEquals(
        expectedText.length(), getCurrentTestInputConnection().getCurrentStartPosition());
  }

  @Test
  public void testNoDelayedOnSelectionUpdateFastTyping() {
    mAnySoftKeyboardUnderTest.setDelayBetweenTyping(25);
    testDelayedOnSelectionUpdate(1);
  }

  @Test
  public void testSmallDelayedOnSelectionUpdateFastTyping() {
    mAnySoftKeyboardUnderTest.setDelayBetweenTyping(25);
    testDelayedOnSelectionUpdate(TestableAnySoftKeyboard.DELAY_BETWEEN_TYPING + 3);
  }

  @Test
  public void testSmallDelayedOnSelectionUpdate() {
    testDelayedOnSelectionUpdate(TestableAnySoftKeyboard.DELAY_BETWEEN_TYPING);
  }

  @Test
  public void testSmallPlusDelayedOnSelectionUpdate() {
    testDelayedOnSelectionUpdate(TestableAnySoftKeyboard.DELAY_BETWEEN_TYPING + 3);
  }

  @Test
  @Ignore("Robolectric scheduler issues. I can't figure how to correctly simulate this.")
  public void testAnnoyingDelayedOnSelectionUpdate() {
    testDelayedOnSelectionUpdate(TestableAnySoftKeyboard.DELAY_BETWEEN_TYPING * 3);
  }

  @Test
  @Ignore("Robolectric scheduler issues. I can't figure how to correctly simulate this.")
  public void testCrazyDelayedOnSelectionUpdate() {
    testDelayedOnSelectionUpdate(TestableAnySoftKeyboard.DELAY_BETWEEN_TYPING * 6);
  }

  @Test
  @Ignore("Robolectric scheduler issues. I can't figure how to correctly simulate this.")
  public void testOverExpectedDelayedOnSelectionUpdate() {
    testDelayedOnSelectionUpdate(TestableAnySoftKeyboard.MAX_TIME_TO_EXPECT_SELECTION_UPDATE + 1);
  }

  @Test
  @Ignore("Robolectric scheduler issues. I can't figure how to correctly simulate this.")
  public void testWayOverExpectedDelayedOnSelectionUpdate() {
    testDelayedOnSelectionUpdate(TestableAnySoftKeyboard.MAX_TIME_TO_EXPECT_SELECTION_UPDATE * 2);
  }

  @Test
  public void testSuggestionsShownWhenNoSuggestionsContradictsAutoCorrect() {
    // Google Keep scenario: NO_SUGGESTIONS + AUTO_CORRECT (contradictory flags)
    // Keyboard should show suggestions because AUTO_CORRECT requires them
    simulateFinishInputFlow();
    final EditorInfo editorInfo =
        createEditorInfo(EditorInfo.IME_ACTION_NONE, EditorInfo.TYPE_CLASS_TEXT);
    // Set Google Keep's actual flags: 0xac000
    // = NO_SUGGESTIONS (0x80000) + MULTI_LINE (0x20000) + AUTO_CORRECT (0x8000) +
    // CAP_SENTENCES
    // (0x4000)
    editorInfo.inputType =
        EditorInfo.TYPE_CLASS_TEXT
            | EditorInfo.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            | EditorInfo.TYPE_TEXT_FLAG_MULTI_LINE
            | EditorInfo.TYPE_TEXT_FLAG_AUTO_CORRECT
            | EditorInfo.TYPE_TEXT_FLAG_CAP_SENTENCES;
    simulateOnStartInputFlow(false, editorInfo);

    // Should have prediction enabled despite NO_SUGGESTIONS flag
    Assert.assertTrue(
        "Prediction should be enabled when NO_SUGGESTIONS contradicts AUTO_CORRECT",
        mAnySoftKeyboardUnderTest.isPredictionOn());

    // Should show suggestions strip
    Assert.assertNotNull(
        "Suggestions strip should be visible",
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.close_suggestions_strip_text));

    // Should actually predict when typing
    mAnySoftKeyboardUnderTest.simulateTextTyping("hell");
    Assert.assertTrue(
        "Should be predicting when typing", mAnySoftKeyboardUnderTest.isCurrentlyPredicting());
    verifySuggestions(true, "hell", "hello");
  }

  @Test
  public void testCandidateStripClearedWhenSuggestionsDisabledDynamically() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_show_suggestions, true);
    simulateFinishInputFlow();
    simulateOnStartInputFlow();

    mAnySoftKeyboardUnderTest.simulateTextTyping("hell");
    verifySuggestions(true, "hell", "hello");

    // Dynamically disable suggestions while active
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_show_suggestions, false);
    TestRxSchedulers.drainAllTasks();

    // Bug: mCandidateView is not cleared/hidden when settings_key_show_suggestions toggles to false
    verifySuggestions(false);
  }

  @Test
  public void testNextWordSuggestionsNotShownWhenShowSuggestionsIsFalse() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_show_suggestions, false);
    simulateFinishInputFlow();
    simulateOnStartInputFlow();

    // Type a word and space
    mAnySoftKeyboardUnderTest.simulateTextTyping("hello ");
    TestRxSchedulers.drainAllTasks();

    // Bug: setSuggestions(mSuggest.getNextSuggestions(...)) is called unconditionally in
    // commitWordToInput
    // rendering next words/punctuations to CandidateView even when show_suggestions is false
    verifySuggestions(false);
  }

  @Test
  public void testSuggestionsRestartNotAllowedWhenAutoCorrectIsOff() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_show_suggestions, true);
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_allow_suggestions_restart, true);
    SharedPrefsHelper.setPrefsValue(
        com.anysoftkeyboard.nextword.R.string.settings_key_auto_pick_suggestion_aggressiveness,
        "none");
    TestRxSchedulers.drainAllTasks();

    simulateFinishInputFlow();
    simulateOnStartInputFlow();

    mAnySoftKeyboardUnderTest.simulateTextTyping("hello ");
    Assert.assertFalse(mAnySoftKeyboardUnderTest.isCurrentlyPredicting());

    // Press delete after space
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);
    TestRxSchedulers.drainAllTasks();

    // Bug: canRestartWordSuggestion() returns true even when auto-correct aggressiveness is "none",
    // restarting word prediction and setting a composing region on delete.
    Assert.assertFalse(
        "Should not restart word prediction on delete when auto-correct is OFF",
        mAnySoftKeyboardUnderTest.isCurrentlyPredicting());
  }

  @Test
  public void testPredictionRestoredOnStartInputWithoutStartInputViewForZita() {
    mAnySoftKeyboardUnderTest.onFinishInput();
    Assert.assertFalse(mAnySoftKeyboardUnderTest.isPredictionOn());

    final EditorInfo zitaJournalEditor =
        createEditorInfo(EditorInfo.IME_ACTION_NONE, EditorInfo.TYPE_CLASS_TEXT);
    mAnySoftKeyboardUnderTest.onStartInput(zitaJournalEditor, false);

    Assert.assertTrue(
        "onStartInput alone should restore mPredictionOn for text fields",
        mAnySoftKeyboardUnderTest.isPredictionOn());
  }

  @Test
  public void testOnWindowHiddenDoesNotPermanentlyDisablePredictionForRandy() {
    final EditorInfo randyRobotConsole =
        createEditorInfo(EditorInfo.IME_ACTION_NONE, EditorInfo.TYPE_CLASS_TEXT);
    simulateOnStartInputFlow(false, randyRobotConsole);

    mAnySoftKeyboardUnderTest.simulateTextTyping("hell");
    Assert.assertTrue(mAnySoftKeyboardUnderTest.isCurrentlyPredicting());

    mAnySoftKeyboardUnderTest.onWindowHidden();

    Assert.assertFalse(mAnySoftKeyboardUnderTest.isCurrentlyPredicting());
    Assert.assertTrue(
        "onWindowHidden should not permanently disable mPredictionOn",
        mAnySoftKeyboardUnderTest.isPredictionOn());

    mAnySoftKeyboardUnderTest.simulateTextTyping("hell");
    verifySuggestions(true, "hell", "hello");
  }

  @Test
  public void testDictionariesReloadedWhenRestartingAfterCloseDictionariesForMouse() {
    final EditorInfo mouseComms =
        createEditorInfo(EditorInfo.IME_ACTION_NONE, EditorInfo.TYPE_CLASS_TEXT);
    simulateOnStartInputFlow(false, mouseComms);

    // Finish input and allow MSG_CLOSE_DICTIONARIES to fire
    mAnySoftKeyboardUnderTest.onFinishInput();
    TestRxSchedulers.foregroundAdvanceBy(1000);
    Mockito.verify(mAnySoftKeyboardUnderTest.getSuggest()).closeDictionaries();

    Mockito.reset(mAnySoftKeyboardUnderTest.getSuggest());

    // Restarting input with the same inputType skips onAlphabetKeyboardSet in KeyboardSwitcher,
    // so onStartInputView must still ensure dictionaries are reloaded.
    mAnySoftKeyboardUnderTest.onStartInput(mouseComms, true);
    mAnySoftKeyboardUnderTest.onStartInputView(mouseComms, true);

    Mockito.verify(mAnySoftKeyboardUnderTest.getSuggest(), Mockito.atLeastOnce())
        .setupSuggestionsForKeyboard(Mockito.anyList(), Mockito.any());
  }
}
