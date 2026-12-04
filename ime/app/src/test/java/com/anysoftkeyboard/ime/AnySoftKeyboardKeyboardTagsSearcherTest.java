package com.anysoftkeyboard.ime;

import android.os.Build;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import com.anysoftkeyboard.AnySoftKeyboardBaseTest;
import com.anysoftkeyboard.TestableAnySoftKeyboard;
import com.anysoftkeyboard.api.KeyCodes;
import com.anysoftkeyboard.quicktextkeys.QuickKeyHistoryRecords;
import com.anysoftkeyboard.quicktextkeys.QuickTextKeyFactory;
import com.anysoftkeyboard.quicktextkeys.TagsExtractorImpl;
import com.anysoftkeyboard.rx.TestRxSchedulers;
import com.anysoftkeyboard.test.SharedPrefsHelper;
import com.menny.android.anysoftkeyboard.R;
import java.util.Iterator;
import java.util.List;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mockito;
import org.robolectric.annotation.Config;

@Config(sdk = Build.VERSION_CODES.M /* testing with minimum Robolectric 4.16 supported API */)
public class AnySoftKeyboardKeyboardTagsSearcherTest extends AnySoftKeyboardBaseTest {

  @Before
  public void setUpTagsLoad() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_search_quick_text_tags, true);
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_show_suggestions, true);

    mAnySoftKeyboardUnderTest.simulateUpdateTagExtractor(true);
    com.anysoftkeyboard.rx.TestRxSchedulers.backgroundFlushAllJobs();
    TestRxSchedulers.foregroundFlushAllJobs();
  }

  @Test
  public void testOnSharedPreferenceChangedCauseLoading() throws Exception {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_search_quick_text_tags, false);
    Assert.assertSame(
        TagsExtractorImpl.NO_OP, mAnySoftKeyboardUnderTest.getQuickTextTagsSearcher());
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_search_quick_text_tags, true);
    Object searcher = mAnySoftKeyboardUnderTest.getQuickTextTagsSearcher();
    Assert.assertNotSame(TagsExtractorImpl.NO_OP, searcher);
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_search_quick_text_tags, true);
    Assert.assertSame(searcher, mAnySoftKeyboardUnderTest.getQuickTextTagsSearcher());
  }

  @Test
  public void testUnrelatedOnSharedPreferenceChangedDoesNotCreateSearcher() throws Exception {
    Object searcher = mAnySoftKeyboardUnderTest.getQuickTextTagsSearcher();
    Assert.assertNotNull(searcher);
    // unrelated pref change, should not create a new searcher
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_allow_suggestions_restart, false);
    Assert.assertSame(searcher, mAnySoftKeyboardUnderTest.getQuickTextTagsSearcher());

    SharedPrefsHelper.setPrefsValue(R.string.settings_key_search_quick_text_tags, false);
    Assert.assertSame(
        TagsExtractorImpl.NO_OP, mAnySoftKeyboardUnderTest.getQuickTextTagsSearcher());

    SharedPrefsHelper.setPrefsValue(R.string.settings_key_allow_suggestions_restart, true);
    Assert.assertSame(
        TagsExtractorImpl.NO_OP, mAnySoftKeyboardUnderTest.getQuickTextTagsSearcher());
  }

  @Test
  public void testEnabledTypingTagProvidesSuggestionsFromTagsOnly() throws Exception {
    mAnySoftKeyboardUnderTest.simulateKeyPress(':');
    verifySuggestions(
        true,
        AnySoftKeyboardKeyboardTagsSearcher.MAGNIFYING_GLASS_CHARACTER,
        QuickKeyHistoryRecords.DEFAULT_EMOJI);
    mAnySoftKeyboardUnderTest.simulateTextTyping("fa");
    List suggestions = verifyAndCaptureSuggestion(true);
    Assert.assertEquals(113, suggestions.size());
    Assert.assertEquals(
        AnySoftKeyboardKeyboardTagsSearcher.MAGNIFYING_GLASS_CHARACTER + "fa", suggestions.get(0));

    // now checking that suggestions will work without colon
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);

    Assert.assertEquals("", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());

    mAnySoftKeyboardUnderTest.simulateTextTyping("fa");
    verifySuggestions(true, "fa", "face");
  }

  @Test
  public void testDeleteLetters() throws Exception {
    mAnySoftKeyboardUnderTest.simulateKeyPress(':');
    verifySuggestions(
        true,
        AnySoftKeyboardKeyboardTagsSearcher.MAGNIFYING_GLASS_CHARACTER,
        QuickKeyHistoryRecords.DEFAULT_EMOJI);
    mAnySoftKeyboardUnderTest.simulateTextTyping("fa");
    List suggestions = verifyAndCaptureSuggestion(true);
    Assert.assertEquals(113, suggestions.size());
    Assert.assertEquals(
        AnySoftKeyboardKeyboardTagsSearcher.MAGNIFYING_GLASS_CHARACTER + "fa", suggestions.get(0));
    Assert.assertEquals("⏩", suggestions.get(1));

    mAnySoftKeyboardUnderTest.simulateKeyPress('c');
    suggestions = verifyAndCaptureSuggestion(true);
    Assert.assertEquals(110, suggestions.size());
    Assert.assertEquals(
        AnySoftKeyboardKeyboardTagsSearcher.MAGNIFYING_GLASS_CHARACTER + "fac", suggestions.get(0));
    Assert.assertEquals("☠", suggestions.get(1));

    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);

    suggestions = verifyAndCaptureSuggestion(true);
    Assert.assertEquals(113, suggestions.size());
    Assert.assertEquals(
        AnySoftKeyboardKeyboardTagsSearcher.MAGNIFYING_GLASS_CHARACTER + "fa", suggestions.get(0));
    Assert.assertEquals("⏩", suggestions.get(1));

    mAnySoftKeyboardUnderTest.simulateKeyPress('c');
    suggestions = verifyAndCaptureSuggestion(true);
    Assert.assertEquals(110, suggestions.size());
    Assert.assertEquals(
        AnySoftKeyboardKeyboardTagsSearcher.MAGNIFYING_GLASS_CHARACTER + "fac", suggestions.get(0));
    Assert.assertEquals("☠", suggestions.get(1));
  }

  @Test
  public void testOnlyTagsAreSuggestedWhenTypingColon() throws Exception {
    verifyNoSuggestionsInteractions();
    mAnySoftKeyboardUnderTest.simulateKeyPress(':');
    verifySuggestions(
        true,
        AnySoftKeyboardKeyboardTagsSearcher.MAGNIFYING_GLASS_CHARACTER,
        QuickKeyHistoryRecords.DEFAULT_EMOJI);
    mAnySoftKeyboardUnderTest.simulateTextTyping("face");
    List suggestions = verifyAndCaptureSuggestion(true);
    Assert.assertNotNull(suggestions);
    Assert.assertEquals(110, suggestions.size());
    Assert.assertEquals(
        AnySoftKeyboardKeyboardTagsSearcher.MAGNIFYING_GLASS_CHARACTER + "face",
        suggestions.get(0));
    Assert.assertEquals("☠", suggestions.get(1));
  }

  @Test
  public void testTagsSearchDoesNotAutoPick() throws Exception {
    verifyNoSuggestionsInteractions();
    mAnySoftKeyboardUnderTest.simulateTextTyping(":face");

    mAnySoftKeyboardUnderTest.simulateKeyPress(' ');

    Assert.assertEquals(":face ", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());
  }

  @Test
  public void testTagsSearchThrice() throws Exception {
    verifyNoSuggestionsInteractions();
    mAnySoftKeyboardUnderTest.simulateTextTyping(":face");
    List suggestions = verifyAndCaptureSuggestion(true);
    Assert.assertNotNull(suggestions);
    Assert.assertEquals(110, suggestions.size());

    mAnySoftKeyboardUnderTest.simulateKeyPress(' ');

    mAnySoftKeyboardUnderTest.simulateTextTyping(":face");
    suggestions = verifyAndCaptureSuggestion(true);
    Assert.assertNotNull(suggestions);
    Assert.assertEquals(110, suggestions.size());

    mAnySoftKeyboardUnderTest.pickSuggestionManually(1, "\uD83D\uDE00");

    mAnySoftKeyboardUnderTest.simulateTextTyping(":face");
    suggestions = verifyAndCaptureSuggestion(true);
    Assert.assertNotNull(suggestions);
    Assert.assertEquals(110, suggestions.size());
  }

  @Test
  public void testPickingEmojiOutputsToInput() throws Exception {
    verifyNoSuggestionsInteractions();
    mAnySoftKeyboardUnderTest.simulateTextTyping(":face");

    mAnySoftKeyboardUnderTest.pickSuggestionManually(1, "\uD83D\uDE00");

    verifySuggestions(true);
    Assert.assertEquals("\uD83D\uDE00", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());

    // deleting

    // correctly, this is a bug with TestInputConnection: it reports that there is
    // one character
    // in the input
    // but that's because it does not support deleting multi-character emojis.
    Assert.assertEquals(2, mAnySoftKeyboardUnderTest.getCurrentInputConnectionText().length());
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);
    // so, it was two characters, and now it's one
    Assert.assertEquals(1, mAnySoftKeyboardUnderTest.getCurrentInputConnectionText().length());
  }

  @Test
  public void testPickingEmojiStoresInHistory() throws Exception {
    mAnySoftKeyboardUnderTest.simulateTextTyping(":face");
    mAnySoftKeyboardUnderTest.pickSuggestionManually(1, "\uD83D\uDE00");

    List<QuickKeyHistoryRecords.HistoryKey> keys =
        mAnySoftKeyboardUnderTest.getQuickKeyHistoryRecords().getCurrentHistory();
    Assert.assertEquals(2, keys.size());
    // added last (this will be shown in reverse on the history tab)
    Assert.assertEquals("\uD83D\uDE00", keys.get(1).name);
    Assert.assertEquals("\uD83D\uDE00", keys.get(1).value);
  }

  @Test
  public void testPickingEmojiDoesNotTryToGetNextWords() throws Exception {
    verifyNoSuggestionsInteractions();
    mAnySoftKeyboardUnderTest.simulateTextTyping(":face");

    Mockito.reset(mAnySoftKeyboardUnderTest.getSuggest());
    mAnySoftKeyboardUnderTest.pickSuggestionManually(1, "\uD83D\uDE00");

    Mockito.verify(mAnySoftKeyboardUnderTest.getSuggest(), Mockito.never())
        .getNextSuggestions(Mockito.any(CharSequence.class), Mockito.anyBoolean());
  }

  @Test
  public void testPickingTypedTagDoesNotTryToAddToAutoDictionary() throws Exception {
    verifyNoSuggestionsInteractions();
    mAnySoftKeyboardUnderTest.simulateTextTyping(":face");

    Mockito.reset(mAnySoftKeyboardUnderTest.getSuggest());
    mAnySoftKeyboardUnderTest.pickSuggestionManually(0, ":face");

    Mockito.verify(mAnySoftKeyboardUnderTest.getSuggest(), Mockito.never())
        .isValidWord(Mockito.any(CharSequence.class));
  }

  @Test
  public void testPickingSearchCellInSuggestionsOutputTypedWord() throws Exception {
    mAnySoftKeyboardUnderTest.simulateTextTyping(":face");

    mAnySoftKeyboardUnderTest.pickSuggestionManually(
        0, AnySoftKeyboardKeyboardTagsSearcher.MAGNIFYING_GLASS_CHARACTER + "face");

    // outputs the typed word
    Assert.assertEquals(":face ", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());
    // clears suggestions
    verifySuggestions(true);
  }

  @Test
  public void testDisabledTypingTagDoesNotProvidesSuggestions() throws Exception {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_search_quick_text_tags, false);
    mAnySoftKeyboardUnderTest.simulateKeyPress(':');
    verifySuggestions(true);
    mAnySoftKeyboardUnderTest.simulateTextTyping("fa");
    verifySuggestions(true, "fa", "face");
  }

  @Test
  public void testQuickTextEnabledPluginsPrefsChangedCauseReload() throws Exception {
    Object searcher = mAnySoftKeyboardUnderTest.getQuickTextTagsSearcher();
    SharedPrefsHelper.setPrefsValue(QuickTextKeyFactory.PREF_ID_PREFIX + "jksdbc", "sdfsdfsd");
    Assert.assertNotSame(searcher, mAnySoftKeyboardUnderTest.getQuickTextTagsSearcher());
  }

  @Test
  public void testQuickTextEnabledPluginsPrefsChangedDoesNotCauseReloadIfTagsSearchIsDisabled()
      throws Exception {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_search_quick_text_tags, false);
    Assert.assertSame(
        TagsExtractorImpl.NO_OP, mAnySoftKeyboardUnderTest.getQuickTextTagsSearcher());
    SharedPrefsHelper.setPrefsValue(QuickTextKeyFactory.PREF_ID_PREFIX + "ddddd", "sdfsdfsd");

    Assert.assertSame(
        TagsExtractorImpl.NO_OP, mAnySoftKeyboardUnderTest.getQuickTextTagsSearcher());
  }

  @Test
  public void testEnsureSuggestionsAreIterable() throws Exception {
    mAnySoftKeyboardUnderTest.simulateTextTyping(":face");
    List suggestions = verifyAndCaptureSuggestion(true);
    int suggestionsCount = suggestions.size();
    for (Object suggestion : suggestions) {
      Assert.assertNotNull(suggestion);
      Assert.assertTrue(suggestion instanceof CharSequence);
      suggestionsCount--;
    }
    Assert.assertEquals(0, suggestionsCount);
  }

  @Test(expected = UnsupportedOperationException.class)
  public void testRemoveIteratorUnSupported() throws Exception {
    mAnySoftKeyboardUnderTest.simulateTextTyping(":face");
    List suggestions = verifyAndCaptureSuggestion(true);
    Iterator iterator = suggestions.iterator();
    iterator.next();
    iterator.remove();
  }

  @Test(expected = UnsupportedOperationException.class)
  public void testAddingAtIndexToSuggestionsUnSupported() throws Exception {
    mAnySoftKeyboardUnderTest.simulateTextTyping(":face");
    List suggestions = verifyAndCaptureSuggestion(true);
    suggestions.add(0, "demo");
  }

  @Test(expected = UnsupportedOperationException.class)
  public void testAddingToSuggestionsUnSupported() throws Exception {
    mAnySoftKeyboardUnderTest.simulateTextTyping(":face");
    List suggestions = verifyAndCaptureSuggestion(true);
    suggestions.add("demo");
  }

  @Test(expected = UnsupportedOperationException.class)
  public void testListIteratorUnSupported() throws Exception {
    mAnySoftKeyboardUnderTest.simulateTextTyping(":face");
    List suggestions = verifyAndCaptureSuggestion(true);
    suggestions.listIterator();
  }

  @Test(expected = UnsupportedOperationException.class)
  public void testRemoteAtIndexUnSupported() throws Exception {
    mAnySoftKeyboardUnderTest.simulateTextTyping(":face");
    List suggestions = verifyAndCaptureSuggestion(true);
    if (suggestions.isEmpty()) {
      // this means that the test setup failed to load the tags
      throw new IllegalStateException("Test setup failed to load tags suggestions");
    }
    // removing by index is unsupported
    suggestions.remove(0);
  }

  @Test(expected = UnsupportedOperationException.class)
  public void testRemoteObjectUnSupported() throws Exception {
    mAnySoftKeyboardUnderTest.simulateTextTyping(":face");
    List suggestions = verifyAndCaptureSuggestion(true);
    suggestions.remove("DEMO");
  }

  @Test
  public void testCurrencyTagsProvided() throws Exception {
    mAnySoftKeyboardUnderTest.simulateTextTyping(":dollar");
    List suggestions = verifyAndCaptureSuggestion(true);
    boolean foundDollar = false;
    for (Object s : suggestions) {
      if ("$".contentEquals((CharSequence) s)) {
        foundDollar = true;
        break;
      }
    }
    Assert.assertTrue(foundDollar);

    for (int i = 0; i < 7; i++) {
      mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);
    }

    mAnySoftKeyboardUnderTest.simulateTextTyping(":bitcoin");
    suggestions = verifyAndCaptureSuggestion(true);
    boolean foundBitcoin = false;
    for (Object s : suggestions) {
      if ("₿".contentEquals((CharSequence) s)) {
        foundBitcoin = true;
        break;
      }
    }
    Assert.assertTrue(foundBitcoin);
  }

  @Test
  public void testRepeatedUpdateTagExtractorEnabledDoesNotDisableForZita() throws Exception {
    Object zitaSearcher = mAnySoftKeyboardUnderTest.getQuickTextTagsSearcher();
    Assert.assertNotSame(TagsExtractorImpl.NO_OP, zitaSearcher);

    // Simulates Direct Boot unlock replaying the stored 'true' preference value
    mAnySoftKeyboardUnderTest.simulateUpdateTagExtractor(true);
    mAnySoftKeyboardUnderTest.simulateUpdateTagExtractor(true);

    Assert.assertSame(zitaSearcher, mAnySoftKeyboardUnderTest.getQuickTextTagsSearcher());
    mAnySoftKeyboardUnderTest.simulateTextTyping(":face");
    List suggestions = verifyAndCaptureSuggestion(true);
    Assert.assertEquals(
        AnySoftKeyboardKeyboardTagsSearcher.MAGNIFYING_GLASS_CHARACTER + "face",
        suggestions.get(0));
    Assert.assertTrue(suggestions.size() > 1);
  }

  @Test
  public void testTagsSearchBypassesNoSuggestionsFlagForPiper() throws Exception {
    simulateFinishInputFlow();
    final EditorInfo piperSearchField =
        TestableAnySoftKeyboard.createEditorInfo(
            EditorInfo.IME_ACTION_SEARCH,
            EditorInfo.TYPE_CLASS_TEXT | EditorInfo.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    simulateOnStartInputFlow(false, piperSearchField);

    Assert.assertFalse(mAnySoftKeyboardUnderTest.isPredictionOn());
    Assert.assertEquals(
        View.GONE,
        mAnySoftKeyboardUnderTest.getInputViewContainer().getCandidateView().getVisibility());

    // Normal words stay unpredicted in a NO_SUGGESTIONS field
    mAnySoftKeyboardUnderTest.simulateTextTyping("zita ");
    Assert.assertFalse(mAnySoftKeyboardUnderTest.isCurrentlyPredicting());
    Assert.assertEquals(
        View.GONE,
        mAnySoftKeyboardUnderTest.getInputViewContainer().getCandidateView().getVisibility());

    // Typing ':' triggers emoji tag search and reveals CandidateView
    mAnySoftKeyboardUnderTest.simulateTextTyping(":fa");
    List suggestions = verifyAndCaptureSuggestion(true);
    Assert.assertEquals(
        View.VISIBLE,
        mAnySoftKeyboardUnderTest.getInputViewContainer().getCandidateView().getVisibility());
    Assert.assertEquals(
        AnySoftKeyboardKeyboardTagsSearcher.MAGNIFYING_GLASS_CHARACTER + "fa", suggestions.get(0));
    Assert.assertTrue(suggestions.size() > 1);

    // Backspace edits the active tag query
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);
    suggestions = verifyAndCaptureSuggestion(true);
    Assert.assertEquals(
        AnySoftKeyboardKeyboardTagsSearcher.MAGNIFYING_GLASS_CHARACTER + "f", suggestions.get(0));

    // Picking an emoji commits it and restores CandidateView to GONE
    mAnySoftKeyboardUnderTest.pickSuggestionManually(1, "\uD83D\uDE00");
    Assert.assertEquals(
        "zita \uD83D\uDE00", mAnySoftKeyboardUnderTest.getCurrentInputConnectionText());
    Assert.assertEquals(
        View.GONE,
        mAnySoftKeyboardUnderTest.getInputViewContainer().getCandidateView().getVisibility());
  }

  @Test
  public void testTagsSearchBlockedInPasswordFieldForStrongStrong() throws Exception {
    simulateFinishInputFlow();
    final EditorInfo strongStrongVault =
        TestableAnySoftKeyboard.createEditorInfo(
            EditorInfo.IME_ACTION_DONE,
            EditorInfo.TYPE_CLASS_TEXT | EditorInfo.TYPE_TEXT_VARIATION_PASSWORD);
    simulateOnStartInputFlow(false, strongStrongVault);

    Assert.assertFalse(mAnySoftKeyboardUnderTest.isPredictionOn());
    mAnySoftKeyboardUnderTest.simulateTextTyping(":face");

    Assert.assertFalse(mAnySoftKeyboardUnderTest.isTagsSearchActive());
    Assert.assertTrue(mAnySoftKeyboardUnderTest.getCurrentComposedWord().isEmpty());
    Assert.assertEquals(
        View.GONE,
        mAnySoftKeyboardUnderTest.getInputViewContainer().getCandidateView().getVisibility());
  }

  @Test
  public void testTagsSearchPreservedWhenSwitchingFromSymbolsToAlphabetForJoseph()
      throws Exception {
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.MODE_SYMBOLS);
    mAnySoftKeyboardUnderTest.simulateKeyPress(':');
    verifySuggestions(
        true,
        AnySoftKeyboardKeyboardTagsSearcher.MAGNIFYING_GLASS_CHARACTER,
        QuickKeyHistoryRecords.DEFAULT_EMOJI);

    // Switching back to ABC must keep the ':' tag search strip alive
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.MODE_ALPHABET);
    TestRxSchedulers.drainAllTasks();
    verifySuggestions(
        true,
        AnySoftKeyboardKeyboardTagsSearcher.MAGNIFYING_GLASS_CHARACTER,
        QuickKeyHistoryRecords.DEFAULT_EMOJI);

    mAnySoftKeyboardUnderTest.simulateTextTyping("fa");
    List suggestions = verifyAndCaptureSuggestion(true);
    Assert.assertEquals(
        AnySoftKeyboardKeyboardTagsSearcher.MAGNIFYING_GLASS_CHARACTER + "fa", suggestions.get(0));
    Assert.assertTrue(suggestions.size() > 1);
  }
}
