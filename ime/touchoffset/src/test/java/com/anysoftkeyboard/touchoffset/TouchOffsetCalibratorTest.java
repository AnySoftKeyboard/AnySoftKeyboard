package com.anysoftkeyboard.touchoffset;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Random;
import java.util.Set;
import org.junit.Before;
import org.junit.Test;

public class TouchOffsetCalibratorTest {
  private static final float DELTA = 0.001f;
  private static final float WIDTH = 1000f;
  private static final float HEIGHT = 400f;
  private static final float MAX_OFFSET = 18f;
  private static final float MAX_OUTLIER = 75f;
  private static final float KEY_WIDTH = 100f;
  private static final String[] ROWS = {"qwertyuiop", "asdfghjkl", "zxcvbnm"};

  private record FakeKey(float getCenterX, float getCenterY, float getWidth, int getCodePoint)
      implements KeyInfo {}

  private static FakeKey key(int codePoint) {
    final int lower = Character.toLowerCase(codePoint);
    for (int row = 0; row < ROWS.length; row++) {
      final int column = ROWS[row].indexOf(lower);
      if (column >= 0) {
        return new FakeKey(50f + column * KEY_WIDTH, 50f + row * 100f, KEY_WIDTH, lower);
      }
    }
    return null;
  }

  private final KeyCenterLookup mLookup = TouchOffsetCalibratorTest::key;
  private final float[] mOut = new float[2];
  private TouchOffsetCalibrator mUnderTest;

  @Before
  public void setUp() {
    mUnderTest = new TouchOffsetCalibrator();
    configure("portrait");
  }

  private void configure(String profile) {
    mUnderTest.configureProfile(profile, WIDTH, HEIGHT, MAX_OFFSET, MAX_OUTLIER);
  }

  /** Records a tap for each character, at the given distance from its key center. */
  private void tap(String word, float driftX, float driftY) {
    word.codePoints()
        .forEach(
            codePoint -> {
              final FakeKey key = key(codePoint);
              mUnderTest.recordTap(key.getCenterX() + driftX, key.getCenterY() + driftY, key);
            });
  }

  private void type(String word, float driftX, float driftY) {
    tap(word, driftX, driftY);
    mUnderTest.commitWord(word, word, mLookup);
  }

  private void typeAll(int times, float driftX, float driftY) {
    for (int i = 0; i < times; i++) {
      for (String row : ROWS) type(row, driftX, driftY);
    }
  }

  private float[] offsetAt(float x, float y) {
    mUnderTest.getOffset(x, y, mOut);
    return mOut.clone();
  }

  private void assertNothingLearned() {
    assertArrayEquals(new float[12], mUnderTest.exportProfile("portrait"), 0f);
  }

  @Test
  public void testZeroOffsetWhenUnconfigured() {
    final var calibrator = new TouchOffsetCalibrator();
    mOut[0] = mOut[1] = 7f;
    calibrator.getOffset(10f, 10f, mOut);
    assertArrayEquals(new float[2], mOut, 0f);
    // and these are safe no-ops
    calibrator.recordTap(10f, 10f, key('q'));
    calibrator.commitWord("q", "q", mLookup);
    assertTrue(calibrator.getProfileKeys().isEmpty());
  }

  @Test
  public void testInvalidConfigurationDeactivates() {
    typeAll(10, 10f, 0f);
    mUnderTest.configureProfile("portrait", 0f, HEIGHT, MAX_OFFSET, MAX_OUTLIER);
    assertArrayEquals(new float[2], offsetAt(500f, 200f), 0f);
    mUnderTest.configureProfile("portrait", Float.NaN, HEIGHT, MAX_OFFSET, MAX_OUTLIER);
    assertArrayEquals(new float[2], offsetAt(500f, 200f), 0f);
    mUnderTest.configureProfile(
        "portrait", WIDTH, Float.POSITIVE_INFINITY, MAX_OFFSET, MAX_OUTLIER);
    assertArrayEquals(new float[2], offsetAt(500f, 200f), 0f);
    mUnderTest.configureProfile("portrait", WIDTH, HEIGHT, Float.POSITIVE_INFINITY, MAX_OUTLIER);
    assertArrayEquals(new float[2], offsetAt(500f, 200f), 0f);
    mUnderTest.configureProfile("portrait", WIDTH, HEIGHT, MAX_OFFSET, Float.NaN);
    assertArrayEquals(new float[2], offsetAt(500f, 200f), 0f);
    configure("portrait");
    assertTrue(offsetAt(500f, 200f)[0] < 0f);
  }

  @Test
  public void testConvergesAgainstHorizontalDrift() {
    typeAll(40, 12f, 0f);
    for (String row : ROWS) {
      for (int codePoint : row.codePoints().toArray()) {
        final FakeKey key = key(codePoint);
        final float[] offset = offsetAt(key.getCenterX() + 12f, key.getCenterY());
        assertEquals(row, -12f, offset[0], 1.5f);
        assertEquals(row, 0f, offset[1], 0.1f);
      }
    }
  }

  @Test
  public void testConvergesAgainstVerticalDrift() {
    typeAll(40, 0f, -10f);
    final float[] offset = offsetAt(450f, 140f);
    assertEquals(0f, offset[0], 0.1f);
    assertEquals(10f, offset[1], 1.5f);
  }

  @Test
  public void testLearnsRegionSpecificDrift() {
    // thumbs: the left hand drifts right, the right hand drifts left
    for (int i = 0; i < 60; i++) {
      type("qaz", 10f, 0f);
      type("pol", -10f, 0f);
    }
    assertTrue(offsetAt(60f, 150f)[0] < -6f);
    assertTrue(offsetAt(900f, 100f)[0] > 6f);
  }

  @Test
  public void testConvergesWithNoisyTaps() {
    final var random = new Random(5031);
    for (int i = 0; i < 2000; i++) {
      final String letter = String.valueOf((char) ('a' + random.nextInt(26)));
      type(letter, 10f + (float) random.nextGaussian() * 8f, (float) random.nextGaussian() * 8f);
    }
    assertEquals(-10f, offsetAt(500f, 200f)[0], 3f);
    assertEquals(0f, offsetAt(500f, 200f)[1], 3f);
  }

  @Test
  public void testOffsetsAreClamped() {
    typeAll(50, -60f, 60f);
    final float[] offset = offsetAt(450f, 210f);
    // decay removes a little between the taps which touch a control point
    assertEquals(MAX_OFFSET, offset[0], 0.5f);
    assertEquals(-MAX_OFFSET, offset[1], 0.5f);
    for (float value : mUnderTest.exportProfile("portrait")) {
      assertTrue(Math.abs(value) <= MAX_OFFSET);
    }
  }

  @Test
  public void testOutliersAreRejected() {
    type("a", MAX_OUTLIER + 1f, 0f);
    type("a", 0f, -MAX_OUTLIER - 1f);
    assertNothingLearned();
  }

  @Test
  public void testRelaxesAndReversesWhenDriftChanges() {
    typeAll(40, 12f, 0f);
    final float learned = offsetAt(500f, 200f)[0];
    typeAll(5, 0f, 0f);
    final float relaxed = offsetAt(500f, 200f)[0];
    assertTrue(Math.abs(relaxed) < Math.abs(learned) / 2f);
    typeAll(40, -12f, 0f);
    assertEquals(12f, offsetAt(500f, 200f)[0], 1.5f);
  }

  @Test
  public void testStaleRegionDecays() {
    for (int i = 0; i < 30; i++) type("q", 12f, 0f);
    final float learned = offsetAt(62f, 50f)[0];
    for (int i = 0; i < 500; i++) type("m", 0f, 0f);
    assertTrue(Math.abs(offsetAt(62f, 50f)[0]) < Math.abs(learned) / 2f);
  }

  @Test
  public void testNonLettersDoNotCalibrate() {
    final var digit = new FakeKey(50f, 50f, KEY_WIDTH, '1');
    mUnderTest.recordTap(70f, 70f, digit);
    mUnderTest.commitWord("1", "1", mLookup);
    assertNothingLearned();
  }

  @Test
  public void testApostropheKeepsWordAlignedButDoesNotCalibrate() {
    tap("don", 10f, 0f);
    mUnderTest.recordTap(960f, 190f, new FakeKey(950f, 150f, KEY_WIDTH, '\''));
    tap("t", 10f, 0f);
    mUnderTest.commitWord("don't", "don't", mLookup);
    final float[] withApostrophe = mUnderTest.exportProfile("portrait");

    mUnderTest.resetAllProfiles();
    type("dont", 10f, 0f);
    assertArrayEquals(mUnderTest.exportProfile("portrait"), withApostrophe, 0f);
  }

  @Test
  public void testWideKeyLearnsVerticalOnly() {
    final var wide = new FakeKey(500f, 250f, 300f, 'a');
    mUnderTest.recordTap(650f, 260f, wide); // horizontal distance is above the outlier limit
    mUnderTest.commitWord("a", "a", mLookup);
    final float[] offset = offsetAt(650f, 260f);
    assertEquals(0f, offset[0], 0f);
    assertTrue(offset[1] < 0f);
  }

  @Test
  public void testInvalidateWordLearnsNothing() {
    tap("hello", 10f, 10f);
    mUnderTest.invalidateWord();
    mUnderTest.commitWord("hello", "hello", mLookup);
    assertNothingLearned();
  }

  @Test
  public void testProfileSwitchDiscardsWord() {
    tap("hello", 10f, 10f);
    configure("portrait");
    mUnderTest.commitWord("hello", "hello", mLookup);
    assertNothingLearned();
  }

  @Test
  public void testBufferOverflowDiscardsWholeWordOnly() {
    final String tooLong = "a".repeat(TouchOffsetCalibrator.DEFAULT_WORD_CAPACITY + 1);
    type(tooLong, 10f, 10f);
    assertNothingLearned();
    // the next word is fine
    type("a".repeat(TouchOffsetCalibrator.DEFAULT_WORD_CAPACITY), 10f, 10f);
    assertTrue(offsetAt(60f, 160f)[0] < 0f);
  }

  @Test
  public void testNonFiniteTapDiscardsWord() {
    tap("a", 10f, 10f);
    mUnderTest.recordTap(Float.NaN, 50f, key('s'));
    mUnderTest.commitWord("as", "as", mLookup);
    assertNothingLearned();
  }

  @Test
  public void testSubstitutedTapLearnsTowardIntendedKey() {
    // intended "s", tapped "a" near the border between them
    final FakeKey tapped = key('a');
    mUnderTest.recordTap(95f, tapped.getCenterY(), tapped);
    mUnderTest.commitWord("a", "s", mLookup);
    // toward "s" (x=150), not toward "a" (x=50)
    assertTrue(offsetAt(95f, 150f)[0] > 0f);
  }

  @Test
  public void testAutocorrectAlsoLearnsFromMatchingTaps() {
    tap("ca", 0f, 10f);
    mUnderTest.recordTap(395f, 50f, key('r')); // intended "t" (x=450)
    mUnderTest.commitWord("car", "cat", mLookup);
    assertTrue(offsetAt(250f, 260f)[1] < 0f);
    assertTrue(offsetAt(395f, 50f)[0] > 0f);
  }

  @Test
  public void testCaseOnlyChangeIsNotASubstitution() {
    tap("paris", 10f, 0f);
    mUnderTest.commitWord("paris", "Paris", codePoint -> null);
    assertTrue(offsetAt(500f, 100f)[0] < 0f);
  }

  private void assertIgnored(String typed, String committed) {
    tap(typed, 10f, 10f);
    mUnderTest.commitWord(typed, committed, mLookup);
    assertNothingLearned();
  }

  @Test
  public void testUnsafeEditsAreIgnored() {
    assertIgnored("teh", "the"); // transposition
    assertIgnored("helo", "hello"); // insertion
    assertIgnored("helllo", "hello"); // deletion
    assertIgnored("cat", "dog"); // many substitutions
    assertIgnored("a", "p"); // far key
    assertIgnored("a", "é"); // no such key
    assertIgnored("cant", "can'"); // not a letter
    assertIgnored("a", "");
  }

  @Test
  public void testTapsWhichDoNotMatchTypedWordAreIgnored() {
    tap("hell", 10f, 10f);
    mUnderTest.commitWord("hello", "hello", mLookup); // fewer taps
    assertNothingLearned();
    tap("hello", 10f, 10f);
    mUnderTest.commitWord("hell", "hell", mLookup); // more taps
    assertNothingLearned();
    tap("jello", 10f, 10f);
    mUnderTest.commitWord("hello", "hello", mLookup); // other characters
    assertNothingLearned();
  }

  @Test
  public void testCommitAlwaysClearsBuffer() {
    tap("teh", 10f, 10f);
    mUnderTest.commitWord("teh", "the", mLookup);
    type("a", 10f, 10f);
    assertTrue(offsetAt(60f, 160f)[0] < 0f);
  }

  @Test
  public void testDisabled() {
    typeAll(10, 10f, 0f);
    final float[] learned = mUnderTest.exportProfile("portrait");
    tap("a", 10f, 0f);
    mUnderTest.setEnabled(false);
    assertArrayEquals(new float[2], offsetAt(500f, 200f), 0f);
    type("hello", -30f, 0f);
    mUnderTest.setEnabled(true);
    mUnderTest.commitWord("a", "a", mLookup);
    assertArrayEquals(learned, mUnderTest.exportProfile("portrait"), 0f);
  }

  @Test
  public void testProfilesAreIsolatedAndResettable() {
    typeAll(10, 10f, 0f);
    configure("landscape");
    assertArrayEquals(new float[2], offsetAt(500f, 200f), 0f);
    typeAll(10, -10f, 0f);
    assertTrue(offsetAt(500f, 200f)[0] > 0f);
    configure("portrait");
    assertTrue(offsetAt(500f, 200f)[0] < 0f);
    assertEquals(Set.of("portrait", "landscape"), mUnderTest.getProfileKeys());

    mUnderTest.resetProfile("portrait");
    mUnderTest.resetProfile("unknown");
    assertArrayEquals(new float[2], offsetAt(500f, 200f), 0f);
    configure("landscape");
    assertTrue(offsetAt(500f, 200f)[0] > 0f);

    mUnderTest.resetAllProfiles();
    assertArrayEquals(new float[2], offsetAt(500f, 200f), 0f);
  }

  @Test
  public void testExportAndRestore() {
    typeAll(10, 10f, -5f);
    final float[] state = mUnderTest.exportProfile("portrait");
    final float[] expected = offsetAt(321f, 123f);

    mUnderTest = new TouchOffsetCalibrator();
    assertNull(mUnderTest.exportProfile("portrait"));
    assertTrue(mUnderTest.restoreProfile("portrait", state));
    configure("portrait");
    assertArrayEquals(expected, offsetAt(321f, 123f), DELTA);

    assertFalse(mUnderTest.restoreProfile("other", new float[1]));
    assertNull(mUnderTest.exportProfile("other"));
  }

  @Test
  public void testRestoreActiveProfileInvalidatesInProgressWord() {
    final float[] restoredState = new float[12];
    restoredState[0] = 3f;

    // Buffer an uncommitted tap on the active profile, then restore it.
    tap("a", 12f, 0f);
    assertTrue(mUnderTest.restoreProfile("portrait", restoredState));
    // Committing after restore must not mix the pre-restore tap into the restored state.
    mUnderTest.commitWord("a", "a", mLookup);
    assertArrayEquals(restoredState, mUnderTest.exportProfile("portrait"), DELTA);

    // Restoring an inactive profile must not discard the active profile's buffered word.
    mUnderTest.resetProfile("portrait");
    tap("a", 12f, 0f);
    assertTrue(mUnderTest.restoreProfile("landscape", restoredState));
    mUnderTest.commitWord("a", "a", mLookup);
    assertTrue(offsetAt(50f, 150f)[0] < 0f);
  }

  @Test
  public void testRestoredStateIsClampedOnConfigure() {
    final float[] state = new float[12];
    state[0] = 500f;
    assertTrue(mUnderTest.restoreProfile("restored", state));
    configure("restored");
    assertEquals(MAX_OFFSET, offsetAt(0f, 0f)[0], DELTA);
  }

  @Test
  public void testRejectsBadConstructorArguments() {
    assertThrows(
        IllegalArgumentException.class,
        () -> new TouchOffsetCalibrator(BilinearOffsetModel::new, 0, 0.2f));
    assertThrows(
        IllegalArgumentException.class,
        () -> new TouchOffsetCalibrator(BilinearOffsetModel::new, 4, -0.1f));
    assertThrows(
        IllegalArgumentException.class,
        () -> new TouchOffsetCalibrator(BilinearOffsetModel::new, 4, Float.NaN));
    assertThrows(
        IllegalArgumentException.class,
        () -> new TouchOffsetCalibrator(BilinearOffsetModel::new, 4, Float.POSITIVE_INFINITY));
    assertThrows(
        IllegalArgumentException.class,
        () -> new TouchOffsetCalibrator(BilinearOffsetModel::new, 4, Float.NEGATIVE_INFINITY));
  }

  @Test
  public void testCommitWordReturnsTrueOnlyWhenModelIsUpdated() {
    final var unconfigured = new TouchOffsetCalibrator();
    assertFalse(unconfigured.commitWord("a", "a", mLookup));

    assertFalse(mUnderTest.commitWord("a", "a", mLookup)); // empty buffer

    tap("a", 10f, 0f);
    assertTrue(mUnderTest.commitWord("a", "a", mLookup));
    assertFalse(mUnderTest.commitWord("a", "a", mLookup)); // buffer cleared

    tap("a", MAX_OUTLIER + 1f, 0f);
    assertFalse(mUnderTest.commitWord("a", "a", mLookup)); // outlier rejected

    mUnderTest.recordTap(50f, 50f, new FakeKey(50f, 50f, KEY_WIDTH, '1'));
    assertFalse(mUnderTest.commitWord("1", "1", mLookup)); // non-letter only

    tap("teh", 10f, 0f);
    assertFalse(mUnderTest.commitWord("teh", "the", mLookup)); // unsafe transposition

    tap("a", 10f, 0f);
    mUnderTest.setEnabled(false);
    assertFalse(mUnderTest.commitWord("a", "a", mLookup)); // disabled
    mUnderTest.setEnabled(true);

    // Valid autocorrect substitution within circular radius returns true.
    final FakeKey tapped = key('a');
    mUnderTest.recordTap(95f, tapped.getCenterY(), tapped);
    assertTrue(mUnderTest.commitWord("a", "s", mLookup));
  }

  @Test
  public void testSubstitutedTapUsesCircularOutlierCheck() {
    // Each axis (60) is within MAX_OUTLIER (75), but Euclidean distance (~84.85) exceeds 75.
    final FakeKey tapped = key('a');
    final FakeKey diagonalOutside = new FakeKey(110f, 110f, KEY_WIDTH, 'x');
    mUnderTest.recordTap(50f, 50f, tapped);
    assertFalse(mUnderTest.commitWord("a", "x", codePoint -> diagonalOutside));
    assertNothingLearned();

    // Euclidean distance sqrt(45^2 + 60^2) == 75 == MAX_OUTLIER is accepted.
    final FakeKey diagonalBoundary = new FakeKey(95f, 110f, KEY_WIDTH, 'x');
    mUnderTest.recordTap(50f, 50f, tapped);
    assertTrue(mUnderTest.commitWord("a", "x", codePoint -> diagonalBoundary));
    assertTrue(offsetAt(50f, 50f)[0] > 0f);
    assertTrue(offsetAt(50f, 50f)[1] > 0f);
  }

  @Test
  public void testSingleNoisyTapNearMaxOutlierBoundsFieldSwing() {
    final float maxOffset = 6f;
    final float maxOutlier = 25f;
    mUnderTest.configureProfile("capped", WIDTH, HEIGHT, maxOffset, maxOutlier);
    final FakeKey keyG = key('g');
    mUnderTest.recordTap(keyG.getCenterX() + maxOutlier, keyG.getCenterY(), keyG);
    assertTrue(mUnderTest.commitWord("g", "g", mLookup));
    final float[] offset = offsetAt(keyG.getCenterX() + maxOutlier, keyG.getCenterY());
    assertTrue(Math.abs(offset[0]) <= maxOffset * 0.5f);
    for (float value : mUnderTest.exportProfile("capped")) {
      assertTrue(Math.abs(value) <= maxOffset * 0.5f);
    }
  }

  @Test
  public void testCommitWordDoesNotAllocate() {
    final FakeKey key = key('g');
    final Runnable commits =
        () -> {
          for (int i = 0; i < 100_000; i++) {
            mUnderTest.recordTap(450f, 150f, key);
            mUnderTest.commitWord("g", "g", mLookup);
          }
        };
    commits.run(); // warm-up
    assertTrue(AllocationMeter.allocatedBytes(commits) < 50_000);
  }

  @Test
  public void testTouchPathDoesNotAllocate() {
    final FakeKey key = key('g');
    final Runnable touches =
        () -> {
          for (int i = 0; i < 100_000; i++) {
            mUnderTest.getOffset(i % 1000, i % 400, mOut);
            mUnderTest.recordTap(450f, 150f, key);
            if (i % 8 == 0) mUnderTest.invalidateWord();
          }
        };
    touches.run(); // warm-up
    assertTrue(AllocationMeter.allocatedBytes(touches) < 50_000);
  }

  @Test
  public void testTouchOffsetProviderContractAndZeroAllocation() {
    final TouchOffsetProvider provider = mUnderTest;
    provider.getOffset(500f, 200f, mOut);
    assertArrayEquals(new float[2], mOut, 0f);

    typeAll(20, 10f, -6f);
    provider.getOffset(500f, 200f, mOut);
    assertTrue(mOut[0] < -4f);
    assertTrue(mOut[1] > 2f);

    mUnderTest.setEnabled(false);
    provider.getOffset(500f, 200f, mOut);
    assertArrayEquals(new float[2], mOut, 0f);
    mUnderTest.setEnabled(true);

    final Runnable lookups =
        () -> {
          for (int i = 0; i < 100_000; i++) {
            provider.getOffset(i % 1000, i % 400, mOut);
          }
        };
    lookups.run(); // warm-up
    assertTrue(AllocationMeter.allocatedBytes(lookups) < 50_000);
  }
}
