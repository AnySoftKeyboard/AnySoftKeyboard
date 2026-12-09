package com.anysoftkeyboard.keyboards.views.extradraw;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Point;
import androidx.annotation.NonNull;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.keyboards.views.AnyKeyboardViewWithExtraDraw;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.robolectric.shadows.ShadowSystemClock;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class TypingExtraDrawTest {

  private FakeCanvas mCanvas;
  private Paint mOriginalPaint;
  private Paint mModifiedPaint;
  private AnyKeyboardViewWithExtraDraw mKeyboardView;
  private FakePaintModifier mPaintModifier;

  @Before
  public void setUp() {
    mCanvas = new FakeCanvas();
    mOriginalPaint = new Paint();
    mModifiedPaint = new Paint();
    mKeyboardView = Mockito.mock(AnyKeyboardViewWithExtraDraw.class);
    mPaintModifier = new FakePaintModifier(mModifiedPaint);
  }

  @Test
  public void testHappyPathTypesLettersOverDurationAndStops() {
    TypingExtraDraw underTest = new TypingExtraDraw("abc", new Point(10, 20), 100L, mPaintModifier);

    // t = 0ms: draws initial first character
    Assert.assertTrue(underTest.onDraw(mCanvas, mOriginalPaint, mKeyboardView));
    Assert.assertSame(mOriginalPaint, mPaintModifier.lastOriginalPaint);
    Assert.assertSame(mKeyboardView, mPaintModifier.lastKeyboardView);
    Assert.assertEquals(List.of(0.0f), mPaintModifier.recordedFractions);
    Assert.assertEquals(
        List.of("translate(10.0, 20.0)", "drawText(a, 0, 1, 0.0, 0.0)", "translate(-10.0, -20.0)"),
        mCanvas.operations);
    Assert.assertSame(mModifiedPaint, mCanvas.lastPaint);

    // t = 50ms: before next letter time, still draws "a"
    ShadowSystemClock.advanceBy(Duration.ofMillis(50));
    Assert.assertTrue(underTest.onDraw(mCanvas, mOriginalPaint, mKeyboardView));
    Assert.assertEquals(50f / 300f, mPaintModifier.lastFraction(), 0.0001f);
    Assert.assertEquals(List.of("a", "a"), mCanvas.drawnTexts);

    // t = 100ms: advances to "ab"
    ShadowSystemClock.advanceBy(Duration.ofMillis(50));
    Assert.assertTrue(underTest.onDraw(mCanvas, mOriginalPaint, mKeyboardView));
    Assert.assertEquals(100f / 300f, mPaintModifier.lastFraction(), 0.0001f);
    Assert.assertEquals(List.of("a", "a", "ab"), mCanvas.drawnTexts);

    // t = 200ms: advances to "abc"
    ShadowSystemClock.advanceBy(Duration.ofMillis(100));
    Assert.assertTrue(underTest.onDraw(mCanvas, mOriginalPaint, mKeyboardView));
    Assert.assertEquals(200f / 300f, mPaintModifier.lastFraction(), 0.0001f);
    Assert.assertEquals(List.of("a", "a", "ab", "abc"), mCanvas.drawnTexts);

    // t = 299ms: still before total duration, draws full text "abc"
    ShadowSystemClock.advanceBy(Duration.ofMillis(99));
    Assert.assertTrue(underTest.onDraw(mCanvas, mOriginalPaint, mKeyboardView));
    Assert.assertEquals(299f / 300f, mPaintModifier.lastFraction(), 0.0001f);
    Assert.assertEquals(List.of("a", "a", "ab", "abc", "abc"), mCanvas.drawnTexts);

    // t = 300ms (exact total duration): finishes without drawing
    mCanvas.reset();
    mPaintModifier.reset();
    ShadowSystemClock.advanceBy(Duration.ofMillis(1));
    Assert.assertFalse(underTest.onDraw(mCanvas, mOriginalPaint, mKeyboardView));
    Assert.assertTrue(mCanvas.operations.isEmpty());
    Assert.assertTrue(mPaintModifier.recordedFractions.isEmpty());

    // t = 400ms (past total duration): finishes without drawing
    ShadowSystemClock.advanceBy(Duration.ofMillis(100));
    Assert.assertFalse(underTest.onDraw(mCanvas, mOriginalPaint, mKeyboardView));
    Assert.assertTrue(mCanvas.operations.isEmpty());
    Assert.assertTrue(mPaintModifier.recordedFractions.isEmpty());
  }

  @Test
  public void testDoesNotCrashWhenDrawnAtExactTotalDurationWithLongText() {
    final String text =
        "For here am I sitting in a tin can\n"
            + "Far above the world\n"
            + "Planet Earth is blue\n"
            + "And there's nothing I can do.";
    Assert.assertEquals(105, text.length());
    final long durationPerLetter = 120L;
    TypingExtraDraw underTest =
        new TypingExtraDraw(text, new Point(0, 0), durationPerLetter, mPaintModifier);

    // Advance one letter per frame until all 105 characters are revealed at t = 104 * 120ms
    for (int i = 1; i < text.length(); i++) {
      ShadowSystemClock.advanceBy(Duration.ofMillis(durationPerLetter));
      Assert.assertTrue(underTest.onDraw(mCanvas, mOriginalPaint, mKeyboardView));
    }
    Assert.assertEquals(text, mCanvas.drawnTexts.get(mCanvas.drawnTexts.size() - 1));
    Assert.assertSame(mModifiedPaint, mCanvas.lastPaint);

    // Drawing at exact mTotalDuration (105 * 120ms = 12600ms) must not throw
    mCanvas.reset();
    mPaintModifier.reset();
    ShadowSystemClock.advanceBy(Duration.ofMillis(durationPerLetter));
    Assert.assertFalse(underTest.onDraw(mCanvas, mOriginalPaint, mKeyboardView));
    Assert.assertTrue(mCanvas.operations.isEmpty());
    Assert.assertTrue(mPaintModifier.recordedFractions.isEmpty());
  }

  @Test
  public void testSingleCharacterText() {
    TypingExtraDraw underTest = new TypingExtraDraw("x", new Point(5, 15), 100L, mPaintModifier);

    Assert.assertTrue(underTest.onDraw(mCanvas, mOriginalPaint, mKeyboardView));
    Assert.assertEquals(List.of("x"), mCanvas.drawnTexts);

    ShadowSystemClock.advanceBy(Duration.ofMillis(99));
    Assert.assertTrue(underTest.onDraw(mCanvas, mOriginalPaint, mKeyboardView));
    Assert.assertEquals(List.of("x", "x"), mCanvas.drawnTexts);

    mCanvas.reset();
    mPaintModifier.reset();
    ShadowSystemClock.advanceBy(Duration.ofMillis(1));
    Assert.assertFalse(underTest.onDraw(mCanvas, mOriginalPaint, mKeyboardView));
    Assert.assertTrue(mCanvas.operations.isEmpty());
    Assert.assertTrue(mPaintModifier.recordedFractions.isEmpty());
  }

  @Test
  public void testFrameDropsAdvanceOneLetterPerDrawAndEndAtTotalDuration() {
    TypingExtraDraw underTest = new TypingExtraDraw("abcd", new Point(0, 0), 100L, mPaintModifier);

    // Skip multiple intervals before the first onDraw
    ShadowSystemClock.advanceBy(Duration.ofMillis(250));
    Assert.assertTrue(underTest.onDraw(mCanvas, mOriginalPaint, mKeyboardView));
    Assert.assertEquals(List.of("ab"), mCanvas.drawnTexts);

    ShadowSystemClock.advanceBy(Duration.ofMillis(100));
    Assert.assertTrue(underTest.onDraw(mCanvas, mOriginalPaint, mKeyboardView));
    Assert.assertEquals(List.of("ab", "abc"), mCanvas.drawnTexts);

    mCanvas.reset();
    mPaintModifier.reset();
    ShadowSystemClock.advanceBy(Duration.ofMillis(50));
    Assert.assertFalse(underTest.onDraw(mCanvas, mOriginalPaint, mKeyboardView));
    Assert.assertTrue(mCanvas.operations.isEmpty());
    Assert.assertTrue(mPaintModifier.recordedFractions.isEmpty());
  }

  @Test
  public void testZeroDurationPerLetterEndsImmediately() {
    TypingExtraDraw underTest = new TypingExtraDraw("abc", new Point(0, 0), 0L, mPaintModifier);

    Assert.assertFalse(underTest.onDraw(mCanvas, mOriginalPaint, mKeyboardView));
    Assert.assertTrue(mCanvas.operations.isEmpty());
    Assert.assertTrue(mPaintModifier.recordedFractions.isEmpty());
  }

  private static class FakePaintModifier implements PaintModifier<Float> {
    private final Paint mReturnPaint;
    final List<Float> recordedFractions = new ArrayList<>();
    Paint lastOriginalPaint;
    AnyKeyboardViewWithExtraDraw lastKeyboardView;

    FakePaintModifier(Paint returnPaint) {
      mReturnPaint = returnPaint;
    }

    @Override
    public Paint modify(Paint original, AnyKeyboardViewWithExtraDraw ime, Float extraData) {
      lastOriginalPaint = original;
      lastKeyboardView = ime;
      recordedFractions.add(extraData);
      return mReturnPaint;
    }

    float lastFraction() {
      return recordedFractions.get(recordedFractions.size() - 1);
    }

    void reset() {
      recordedFractions.clear();
      lastOriginalPaint = null;
      lastKeyboardView = null;
    }
  }

  private static class FakeCanvas extends Canvas {
    final List<String> operations = new ArrayList<>();
    final List<String> drawnTexts = new ArrayList<>();
    Paint lastPaint;

    @Override
    public void translate(float dx, float dy) {
      operations.add(String.format(Locale.US, "translate(%.1f, %.1f)", dx, dy));
    }

    @Override
    public void drawText(
        @NonNull String text, int start, int end, float x, float y, @NonNull Paint paint) {
      String drawn = text.substring(start, end);
      operations.add(
          String.format(Locale.US, "drawText(%s, %d, %d, %.1f, %.1f)", drawn, start, end, x, y));
      drawnTexts.add(drawn);
      lastPaint = paint;
    }

    void reset() {
      operations.clear();
      drawnTexts.clear();
      lastPaint = null;
    }
  }
}
