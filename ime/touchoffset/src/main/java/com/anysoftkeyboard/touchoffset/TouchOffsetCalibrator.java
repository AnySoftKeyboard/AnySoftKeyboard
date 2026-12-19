package com.anysoftkeyboard.touchoffset;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Learns where a user taps relative to the key centers, and gives the offset which compensates.
 *
 * <p>All coordinates are <b>keyboard-content coordinates</b>: the caller removes view padding and
 * the static vertical correction before the call. Corrected position = raw position + offset.
 *
 * <p>Usage:
 *
 * <ol>
 *   <li>Call {@link #configureProfile} each time the keyboard or the orientation changes.
 *   <li>Call {@link #getOffset} on each touch.
 *   <li>Call {@link #recordTap} for each tap which adds a character to the current word. Do not
 *       record separators.
 *   <li>Call {@link #commitWord} when the word is confirmed, or {@link #invalidateWord} when the
 *       taps no longer describe the word.
 * </ol>
 *
 * <p>This class is not thread safe.
 */
public final class TouchOffsetCalibrator implements TouchOffsetProvider {

  public static final int DEFAULT_WORD_CAPACITY = 32;

  /** Letter keys wider than this part of the keyboard width teach only the vertical offset. */
  public static final float DEFAULT_WIDE_KEY_WIDTH_RATIO = 0.2f;

  private final Supplier<TouchOffsetModel> mModelFactory;
  private final float mWideKeyWidthRatio;
  private final Map<String, TouchOffsetModel> mProfiles = new HashMap<>();

  private final float[] mTapX;
  private final float[] mTapY;
  private final float[] mCenterX;
  private final float[] mCenterY;
  private final float[] mKeyWidth;
  private final int[] mCodePoints;
  private int mTapsCount;
  private boolean mWordOverflow;

  @Nullable private String mActiveProfileKey;
  @Nullable private TouchOffsetModel mActiveModel;
  private float mKeyboardWidth;
  private float mInvKeyboardWidth;
  private float mInvKeyboardHeight;
  private float mMaxOutlier;
  private boolean mEnabled = true;

  public TouchOffsetCalibrator() {
    this(BilinearOffsetModel::new, DEFAULT_WORD_CAPACITY, DEFAULT_WIDE_KEY_WIDTH_RATIO);
  }

  /**
   * @param modelFactory creates the model of each new profile.
   * @param wordCapacity the longest word (in taps) which can calibrate.
   * @param wideKeyWidthRatio see {@link #DEFAULT_WIDE_KEY_WIDTH_RATIO}.
   */
  public TouchOffsetCalibrator(
      @NonNull Supplier<TouchOffsetModel> modelFactory, int wordCapacity, float wideKeyWidthRatio) {
    if (wordCapacity < 1) {
      throw new IllegalArgumentException("wordCapacity must be positive.");
    }
    if (!Float.isFinite(wideKeyWidthRatio) || wideKeyWidthRatio < 0f) {
      throw new IllegalArgumentException("wideKeyWidthRatio must be finite and not negative.");
    }
    mModelFactory = modelFactory;
    mWideKeyWidthRatio = wideKeyWidthRatio;
    mTapX = new float[wordCapacity];
    mTapY = new float[wordCapacity];
    mCenterX = new float[wordCapacity];
    mCenterY = new float[wordCapacity];
    mKeyWidth = new float[wordCapacity];
    mCodePoints = new int[wordCapacity];
  }

  /** While disabled, offsets are zero and nothing is learned. Learned state stays. */
  public void setEnabled(boolean enabled) {
    mEnabled = enabled;
    if (!enabled) invalidateWord();
  }

  /**
   * Switches to the profile of the given key (creating it if needed), and discards the current
   * word.
   *
   * <p>If a size is not positive, or a limit is negative, no profile is active until the next valid
   * call.
   *
   * @param profileKey identifies the orientation and the keyboard mode.
   * @param maxOffsetPx maximum magnitude of a learned offset, on each axis.
   * @param maxOutlierPx a tap farther than this from the key center (per axis for matching taps, or
   *     Euclidean distance for substituted taps) is ignored.
   */
  public void configureProfile(
      @NonNull String profileKey,
      float keyboardWidthPx,
      float keyboardHeightPx,
      float maxOffsetPx,
      float maxOutlierPx) {
    invalidateWord();
    if (!Float.isFinite(keyboardWidthPx)
        || !Float.isFinite(keyboardHeightPx)
        || !Float.isFinite(maxOffsetPx)
        || !Float.isFinite(maxOutlierPx)
        || !(keyboardWidthPx > 0f
            && keyboardHeightPx > 0f
            && maxOffsetPx >= 0f
            && maxOutlierPx >= 0f)) {
      mActiveProfileKey = null;
      mActiveModel = null;
      return;
    }
    mKeyboardWidth = keyboardWidthPx;
    mInvKeyboardWidth = 1f / keyboardWidthPx;
    mInvKeyboardHeight = 1f / keyboardHeightPx;
    mMaxOutlier = maxOutlierPx;
    mActiveProfileKey = profileKey;
    mActiveModel = mProfiles.computeIfAbsent(profileKey, key -> mModelFactory.get());
    mActiveModel.setMaxOffset(maxOffsetPx);
  }

  /**
   * Writes the offset for the given raw position into {@code outOffset} as {@code {x, y}}. Writes
   * zeros if disabled or not configured. Does not allocate.
   */
  @Override
  public void getOffset(float rawX, float rawY, @NonNull float[] outOffset) {
    final TouchOffsetModel model = mActiveModel;
    if (!mEnabled || model == null) {
      outOffset[0] = 0f;
      outOffset[1] = 0f;
      return;
    }
    model.getOffset(rawX * mInvKeyboardWidth, rawY * mInvKeyboardHeight, outOffset);
  }

  /**
   * Buffers one tap of the current word. Does not allocate. If the word is longer than the buffer,
   * the whole word is discarded.
   */
  public void recordTap(float rawX, float rawY, @NonNull KeyInfo keyInfo) {
    if (!mEnabled || mActiveModel == null || mWordOverflow) return;
    if (mTapsCount == mCodePoints.length || !Float.isFinite(rawX) || !Float.isFinite(rawY)) {
      mWordOverflow = true;
      return;
    }
    mTapX[mTapsCount] = rawX;
    mTapY[mTapsCount] = rawY;
    mCenterX[mTapsCount] = keyInfo.getCenterX();
    mCenterY[mTapsCount] = keyInfo.getCenterY();
    mKeyWidth[mTapsCount] = keyInfo.getWidth();
    mCodePoints[mTapsCount] = keyInfo.getCodePoint();
    mTapsCount++;
  }

  /** Discards the current word, without learning from it. */
  public void invalidateWord() {
    mTapsCount = 0;
    mWordOverflow = false;
  }

  /**
   * Learns from the buffered taps of a confirmed word, then discards them.
   *
   * <p>Nothing is learned unless the buffer has exactly one tap for each character of {@code
   * typedWord}, on the key of that character, and {@code committedWord} is either:
   *
   * <ul>
   *   <li>the same word: each tap is compared to the center of the tapped key.
   *   <li>the same word with one substituted character (autocorrect): the substituted tap is
   *       compared to the center of the <b>intended</b> key, which must exist and be within the
   *       outlier limit. The other taps are compared to their tapped keys.
   * </ul>
   *
   * <p>Differences of letter case only are not substitutions.
   *
   * @return {@code true} if at least one tap updated the active model, {@code false} otherwise.
   */
  public boolean commitWord(
      @NonNull CharSequence typedWord,
      @NonNull CharSequence committedWord,
      @NonNull KeyCenterLookup keyCenterLookup) {
    final TouchOffsetModel model = mActiveModel;
    final boolean updated =
        mEnabled
            && model != null
            && !mWordOverflow
            && matchesTaps(typedWord)
            && learnWord(model, typedWord, committedWord, keyCenterLookup);
    invalidateWord();
    return updated;
  }

  /** Forgets what was learned for one profile. */
  public void resetProfile(@NonNull String profileKey) {
    final TouchOffsetModel model = mProfiles.get(profileKey);
    if (model != null) model.reset();
    if (profileKey.equals(mActiveProfileKey)) invalidateWord();
  }

  /** Forgets what was learned for all profiles. */
  public void resetAllProfiles() {
    for (TouchOffsetModel model : mProfiles.values()) {
      model.reset();
    }
    invalidateWord();
  }

  /** Returns a copy of the keys of all known profiles. */
  @NonNull
  public Set<String> getProfileKeys() {
    return new HashSet<>(mProfiles.keySet());
  }

  /** Returns a copy of the model state of a profile, or null if the profile is unknown. */
  @Nullable
  public float[] exportProfile(@NonNull String profileKey) {
    final TouchOffsetModel model = mProfiles.get(profileKey);
    return model == null ? null : model.exportState();
  }

  /**
   * Restores the model state of a profile (creating the profile if needed). The offset limit of the
   * profile applies from the next {@link #configureProfile} call, or immediately if already set.
   *
   * @return false if the state does not fit the model. In this case, nothing changes.
   */
  public boolean restoreProfile(@NonNull String profileKey, @NonNull float[] state) {
    final TouchOffsetModel existing = mProfiles.get(profileKey);
    final TouchOffsetModel model = existing != null ? existing : mModelFactory.get();
    if (!model.restoreState(state)) return false;
    mProfiles.put(profileKey, model);
    if (profileKey.equals(mActiveProfileKey)) {
      invalidateWord();
    }
    return true;
  }

  private boolean matchesTaps(CharSequence typedWord) {
    int charIndex = 0;
    int tapIndex = 0;
    while (charIndex < typedWord.length() && tapIndex < mTapsCount) {
      final int codePoint = Character.codePointAt(typedWord, charIndex);
      if (!sameLetter(codePoint, mCodePoints[tapIndex])) return false;
      charIndex += Character.charCount(codePoint);
      tapIndex++;
    }
    return charIndex == typedWord.length() && tapIndex == mTapsCount;
  }

  private boolean learnWord(
      TouchOffsetModel model,
      CharSequence typedWord,
      CharSequence committedWord,
      KeyCenterLookup keyCenterLookup) {
    // first pass: verify that the edit is safe, before any update
    int substitutedTap = -1;
    int intendedCodePoint = 0;
    int typedIndex = 0;
    int committedIndex = 0;
    for (int tap = 0; tap < mTapsCount; tap++) {
      if (committedIndex >= committedWord.length()) return false; // shorter
      final int typed = Character.codePointAt(typedWord, typedIndex);
      final int committed = Character.codePointAt(committedWord, committedIndex);
      typedIndex += Character.charCount(typed);
      committedIndex += Character.charCount(committed);
      if (!sameLetter(typed, committed)) {
        if (substitutedTap >= 0) return false; // more than one edit
        substitutedTap = tap;
        intendedCodePoint = committed;
      }
    }
    if (committedIndex != committedWord.length()) return false; // longer

    float intendedX = 0f;
    float intendedY = 0f;
    float intendedWidth = 0f;
    if (substitutedTap >= 0) {
      if (!Character.isLetter(intendedCodePoint)) return false;
      final KeyInfo intended = keyCenterLookup.findKey(intendedCodePoint);
      if (intended == null) return false;
      intendedX = intended.getCenterX();
      intendedY = intended.getCenterY();
      intendedWidth = intended.getWidth();
      // circular check, even for wide keys: a distant diagonal key is not a touch error
      final float dx = intendedX - mTapX[substitutedTap];
      final float dy = intendedY - mTapY[substitutedTap];
      if (!isWithinOutlierRadius(dx, dy)) {
        return false;
      }
    }

    boolean updated = false;
    for (int tap = 0; tap < mTapsCount; tap++) {
      if (tap == substitutedTap) {
        updated |= learnTap(model, tap, intendedX, intendedY, intendedWidth);
      } else if (Character.isLetter(mCodePoints[tap])) {
        updated |= learnTap(model, tap, mCenterX[tap], mCenterY[tap], mKeyWidth[tap]);
      }
    }
    return updated;
  }

  private boolean learnTap(
      TouchOffsetModel model, int tap, float centerX, float centerY, float keyWidth) {
    final boolean learnHorizontal = keyWidth <= mWideKeyWidthRatio * mKeyboardWidth;
    final float offsetX = centerX - mTapX[tap];
    final float offsetY = centerY - mTapY[tap];
    if ((learnHorizontal && !isInlier(offsetX)) || !isInlier(offsetY)) return false;

    model.learn(
        mTapX[tap] * mInvKeyboardWidth,
        mTapY[tap] * mInvKeyboardHeight,
        offsetX,
        offsetY,
        learnHorizontal);
    return true;
  }

  /** False also for NaN. */
  private boolean isInlier(float error) {
    return Math.abs(error) <= mMaxOutlier;
  }

  /** False also for NaN. */
  private boolean isWithinOutlierRadius(float dx, float dy) {
    return dx * dx + dy * dy <= mMaxOutlier * mMaxOutlier;
  }

  private static boolean sameLetter(int first, int second) {
    return first == second
        || Character.toLowerCase(Character.toUpperCase(first))
            == Character.toLowerCase(Character.toUpperCase(second));
  }
}
