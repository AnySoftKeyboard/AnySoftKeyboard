package com.anysoftkeyboard.touchoffset.android;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.touchoffset.TouchOffsetFieldSampler;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class TouchOffsetOverlayDrawerTest {

  @Test
  public void testInvalidStateOrNonPositiveDimensionsDrawsNothing() {
    final TouchOffsetOverlayDrawer drawer = new TouchOffsetOverlayDrawer(1f);
    final Canvas spyCanvas =
        Mockito.spy(new Canvas(Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888)));

    drawer.draw(spyCanvas, 200f, 100f, null, 18f);
    drawer.draw(spyCanvas, 200f, 100f, new float[3], 18f);
    final float[] nanState = new float[TouchOffsetFieldSampler.EXPECTED_STATE_LENGTH];
    nanState[0] = Float.NaN;
    drawer.draw(spyCanvas, 200f, 100f, nanState, 18f);
    drawer.draw(spyCanvas, 0f, 100f, new float[12], 18f);
    drawer.draw(spyCanvas, 200f, -10f, new float[12], 18f);

    Mockito.verifyNoMoreInteractions(spyCanvas);
  }

  @Test
  public void testZeroStateDrawsSixRingsAndNeutralDotsWithoutArrows() {
    final TouchOffsetOverlayDrawer drawer = new TouchOffsetOverlayDrawer(1f);
    final Canvas spyCanvas =
        Mockito.spy(new Canvas(Bitmap.createBitmap(300, 160, Bitmap.Config.ARGB_8888)));

    drawer.draw(
        spyCanvas, 300f, 160f, new float[TouchOffsetFieldSampler.EXPECTED_STATE_LENGTH], 18f);

    // 6 nodes x (halo ring + ring + halo dot + dot) = 24 circles, 0 lines.
    Mockito.verify(spyCanvas, Mockito.times(24))
        .drawCircle(
            Mockito.anyFloat(), Mockito.anyFloat(), Mockito.anyFloat(), Mockito.any(Paint.class));
    Mockito.verify(spyCanvas, Mockito.never())
        .drawLine(
            Mockito.anyFloat(),
            Mockito.anyFloat(),
            Mockito.anyFloat(),
            Mockito.anyFloat(),
            Mockito.any(Paint.class));
  }

  @Test
  public void testNonZeroStateDrawsColorCodedArrowsForEachNode() {
    final TouchOffsetOverlayDrawer drawer = new TouchOffsetOverlayDrawer(1f);
    final Canvas spyCanvas =
        Mockito.spy(new Canvas(Bitmap.createBitmap(300, 160, Bitmap.Config.ARGB_8888)));

    final float[] state = new float[TouchOffsetFieldSampler.EXPECTED_STATE_LENGTH];
    Arrays.fill(state, 0, 6, 4f);
    Arrays.fill(state, 6, 12, -3f);

    drawer.draw(spyCanvas, 300f, 160f, state, 18f);

    // 6 nodes x (halo ring + ring) = 12 circles, 6 nodes x 6 lines = 36 lines.
    Mockito.verify(spyCanvas, Mockito.times(12))
        .drawCircle(
            Mockito.anyFloat(), Mockito.anyFloat(), Mockito.anyFloat(), Mockito.any(Paint.class));
    Mockito.verify(spyCanvas, Mockito.times(36))
        .drawLine(
            Mockito.anyFloat(),
            Mockito.anyFloat(),
            Mockito.anyFloat(),
            Mockito.anyFloat(),
            Mockito.any(Paint.class));

    // Verify color scale transitions smoothly from teal -> amber -> coral/red.
    Assert.assertEquals(
        TouchOffsetOverlayDrawer.COLOR_LOW_DRIFT, TouchOffsetOverlayDrawer.colorForRatio(0f));
    Assert.assertEquals(
        TouchOffsetOverlayDrawer.COLOR_MODERATE_DRIFT,
        TouchOffsetOverlayDrawer.colorForRatio(0.5f));
    Assert.assertEquals(
        TouchOffsetOverlayDrawer.COLOR_HIGH_DRIFT, TouchOffsetOverlayDrawer.colorForRatio(1f));
  }

  @Test
  public void testLargeDriftIsClampedWithinKeyboardContentBounds() {
    final TouchOffsetOverlayDrawer drawer = new TouchOffsetOverlayDrawer(2f);
    final float kbdWidth = 300f;
    final float kbdHeight = 160f;
    final Canvas spyCanvas =
        Mockito.spy(new Canvas(Bitmap.createBitmap(300, 160, Bitmap.Config.ARGB_8888)));

    // Huge drift values that would far exceed keyboard bounds at 3x magnification if unclamped.
    final float[] extremeState = new float[TouchOffsetFieldSampler.EXPECTED_STATE_LENGTH];
    Arrays.fill(extremeState, 0, 6, 500f);
    Arrays.fill(extremeState, 6, 12, -500f);
    drawer.draw(spyCanvas, kbdWidth, kbdHeight, extremeState, 18f);

    final ArgumentCaptor<Float> startXCaptor = ArgumentCaptor.forClass(Float.class);
    final ArgumentCaptor<Float> startYCaptor = ArgumentCaptor.forClass(Float.class);
    final ArgumentCaptor<Float> stopXCaptor = ArgumentCaptor.forClass(Float.class);
    final ArgumentCaptor<Float> stopYCaptor = ArgumentCaptor.forClass(Float.class);
    Mockito.verify(spyCanvas, Mockito.times(36))
        .drawLine(
            startXCaptor.capture(),
            startYCaptor.capture(),
            stopXCaptor.capture(),
            stopYCaptor.capture(),
            Mockito.any(Paint.class));

    final List<Float> allX = startXCaptor.getAllValues();
    allX.addAll(stopXCaptor.getAllValues());
    for (float x : allX) {
      Assert.assertTrue("X out of bounds: " + x, x >= 0f && x <= kbdWidth);
    }

    final List<Float> allY = startYCaptor.getAllValues();
    allY.addAll(stopYCaptor.getAllValues());
    for (float y : allY) {
      Assert.assertTrue("Y out of bounds: " + y, y >= 0f && y <= kbdHeight);
    }
  }

  @Test
  public void testProgressZeroDrawsNeutralDotsAndProgressHalfInterpolatesLengthAndColor() {
    final TouchOffsetOverlayDrawer drawer = new TouchOffsetOverlayDrawer(1f);
    final float[] state = new float[TouchOffsetFieldSampler.EXPECTED_STATE_LENGTH];
    Arrays.fill(state, 0, 6, 6f); // driftX = -6f, mag = 6f

    // Progress = 0f -> 6 neutral anchor dots (24 circles, 0 lines), neutral color.
    final Canvas zeroCanvas =
        Mockito.spy(new Canvas(Bitmap.createBitmap(300, 160, Bitmap.Config.ARGB_8888)));
    final List<Integer> zeroCircleColors = new ArrayList<>();
    Mockito.doAnswer(
            inv -> {
              final Paint p = inv.getArgument(3);
              zeroCircleColors.add(p.getColor());
              return null;
            })
        .when(zeroCanvas)
        .drawCircle(
            Mockito.anyFloat(), Mockito.anyFloat(), Mockito.anyFloat(), Mockito.any(Paint.class));

    drawer.draw(zeroCanvas, 300f, 160f, state, 6f, 0f);
    Mockito.verify(zeroCanvas, Mockito.times(24))
        .drawCircle(
            Mockito.anyFloat(), Mockito.anyFloat(), Mockito.anyFloat(), Mockito.any(Paint.class));
    Mockito.verify(zeroCanvas, Mockito.never())
        .drawLine(
            Mockito.anyFloat(),
            Mockito.anyFloat(),
            Mockito.anyFloat(),
            Mockito.anyFloat(),
            Mockito.any(Paint.class));
    Assert.assertTrue(zeroCircleColors.contains(TouchOffsetOverlayDrawer.COLOR_NEUTRAL_DOT));
    Assert.assertFalse(zeroCircleColors.contains(TouchOffsetOverlayDrawer.COLOR_HIGH_DRIFT));

    // Progress = 0.5f -> half-length shafts and interpolated color between NEUTRAL and HIGH.
    final Canvas halfCanvas =
        Mockito.spy(new Canvas(Bitmap.createBitmap(300, 160, Bitmap.Config.ARGB_8888)));
    final List<Float> halfShaftLengths = new ArrayList<>();
    final List<Integer> halfLineColors = new ArrayList<>();
    Mockito.doAnswer(
            inv -> {
              final float x1 = inv.getArgument(0);
              final float y1 = inv.getArgument(1);
              final float x2 = inv.getArgument(2);
              final float y2 = inv.getArgument(3);
              final Paint p = inv.getArgument(4);
              if (p.getStrokeWidth() <= 2.1f) {
                halfLineColors.add(p.getColor());
                halfShaftLengths.add((float) Math.hypot(x2 - x1, y2 - y1));
              }
              return null;
            })
        .when(halfCanvas)
        .drawLine(
            Mockito.anyFloat(),
            Mockito.anyFloat(),
            Mockito.anyFloat(),
            Mockito.anyFloat(),
            Mockito.any(Paint.class));

    drawer.draw(halfCanvas, 300f, 160f, state, 6f, 0.5f);
    Mockito.verify(halfCanvas, Mockito.times(36))
        .drawLine(
            Mockito.anyFloat(),
            Mockito.anyFloat(),
            Mockito.anyFloat(),
            Mockito.anyFloat(),
            Mockito.any(Paint.class));
    // Every 3rd line in foreground is the shaft (length = 0.5 * 3 * 6 = 9f).
    Assert.assertEquals(18, halfShaftLengths.size());
    Assert.assertEquals(9f, halfShaftLengths.get(0), 0.1f);
    final int halfColor = halfLineColors.get(0);
    Assert.assertNotEquals(TouchOffsetOverlayDrawer.COLOR_NEUTRAL_DOT, halfColor);
    Assert.assertNotEquals(TouchOffsetOverlayDrawer.COLOR_HIGH_DRIFT, halfColor);
  }
}
