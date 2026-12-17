package com.anysoftkeyboard.touchoffset.android;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.anysoftkeyboard.touchoffset.TouchOffsetFieldSampler;
import java.util.List;

/**
 * Draws the 6-node regional touch-offset drift field directly onto a {@link Canvas} in
 * keyboard-content coordinates {@code (0..widthPx, 0..heightPx)}.
 */
public final class TouchOffsetOverlayDrawer {

  public static final float DRIFT_MAGNIFICATION = 3f;

  public static final int COLOR_LOW_DRIFT = 0xFF00BFA5;
  public static final int COLOR_MODERATE_DRIFT = 0xFFFFB300;
  public static final int COLOR_HIGH_DRIFT = 0xFFFF5252;
  public static final int COLOR_NEUTRAL_DOT = 0xFFCFD8DC;
  private static final int COLOR_HALO = 0xB3101622;

  private static final float ZERO_DRIFT_EPSILON_DP = 0.35f;
  private static final float ANCHOR_RING_RADIUS_DP = 5f;
  private static final float STROKE_WIDTH_DP = 2f;
  private static final float HALO_EXTRA_WIDTH_DP = 2f;
  private static final float ARROW_HEAD_LENGTH_DP = 7f;
  private static final float EDGE_MARGIN_DP = 4f;
  private static final float ARROW_HEAD_COS = (float) Math.cos(Math.PI / 6d);
  private static final float ARROW_HEAD_SIN = (float) Math.sin(Math.PI / 6d);

  private final float mDensity;
  private final Paint mStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint mFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint mHaloStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint mHaloFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

  public TouchOffsetOverlayDrawer() {
    this(1f);
  }

  public TouchOffsetOverlayDrawer(float density) {
    mDensity = density > 0f && Float.isFinite(density) ? density : 1f;
    mStrokePaint.setStyle(Paint.Style.STROKE);
    mStrokePaint.setStrokeCap(Paint.Cap.ROUND);
    mStrokePaint.setStrokeJoin(Paint.Join.ROUND);

    mFillPaint.setStyle(Paint.Style.FILL);

    mHaloStrokePaint.setStyle(Paint.Style.STROKE);
    mHaloStrokePaint.setStrokeCap(Paint.Cap.ROUND);
    mHaloStrokePaint.setStrokeJoin(Paint.Join.ROUND);
    mHaloStrokePaint.setColor(COLOR_HALO);

    mHaloFillPaint.setStyle(Paint.Style.FILL);
    mHaloFillPaint.setColor(COLOR_HALO);
  }

  /**
   * Draws the 6 regional anchor rings and thumb-landing drift arrows onto {@code canvas} within
   * {@code (0..widthPx, 0..heightPx)}. Does nothing when dimensions or {@code state} are invalid.
   */
  public void draw(
      @NonNull Canvas canvas,
      float widthPx,
      float heightPx,
      @Nullable float[] state,
      float maxOffsetPx) {
    draw(canvas, widthPx, heightPx, state, maxOffsetPx, 1f);
  }

  /**
   * Draws the 6 regional anchor rings and thumb-landing drift arrows onto {@code canvas} within
   * {@code (0..widthPx, 0..heightPx)}, interpolated at {@code progress} in {@code [0, 1]} from
   * neutral anchor dots ({@code 0}) to full drift arrows and target colors ({@code 1}).
   */
  public void draw(
      @NonNull Canvas canvas,
      float widthPx,
      float heightPx,
      @Nullable float[] state,
      float maxOffsetPx,
      float progress) {
    if (!Float.isFinite(widthPx)
        || !Float.isFinite(heightPx)
        || widthPx <= 0f
        || heightPx <= 0f
        || state == null) {
      return;
    }
    final List<TouchOffsetFieldSampler.SampleNode> nodes = TouchOffsetFieldSampler.sample(state);
    if (nodes.isEmpty()) {
      return;
    }

    final float t = Float.isFinite(progress) ? clamp(progress, 0f, 1f) : 1f;
    final float minDim = Math.min(widthPx, heightPx);
    final float margin = Math.min(EDGE_MARGIN_DP * mDensity, minDim * 0.1f);
    final float minX = margin;
    final float maxX = widthPx - margin;
    final float minY = margin;
    final float maxY = heightPx - margin;

    final float ringRadius = Math.min(ANCHOR_RING_RADIUS_DP * mDensity, minDim * 0.08f);
    final float dotRadius = Math.max(1.5f, ringRadius * 0.45f);
    final float strokeWidth = Math.max(1.5f, STROKE_WIDTH_DP * mDensity);
    final float haloWidth = strokeWidth + Math.max(1.5f, HALO_EXTRA_WIDTH_DP * mDensity);
    final float zeroDriftThreshold = ZERO_DRIFT_EPSILON_DP * mDensity;
    final float maxArrowHeadLength = ARROW_HEAD_LENGTH_DP * mDensity;

    mStrokePaint.setStrokeWidth(strokeWidth);
    mHaloStrokePaint.setStrokeWidth(haloWidth);

    for (int i = 0, count = nodes.size(); i < count; i++) {
      final TouchOffsetFieldSampler.SampleNode node = nodes.get(i);
      final float anchorX = node.getU() * widthPx;
      final float anchorY = node.getV() * heightPx;
      final float driftX = node.getDriftX();
      final float driftY = node.getDriftY();
      final float driftMagnitude = (float) Math.hypot(driftX, driftY);

      if (driftMagnitude < zeroDriftThreshold) {
        drawAnchorRingAndDot(canvas, anchorX, anchorY, ringRadius, dotRadius, COLOR_NEUTRAL_DOT);
        continue;
      }

      final float ratio =
          (Float.isFinite(maxOffsetPx) && maxOffsetPx > 0f)
              ? Math.min(1f, driftMagnitude / maxOffsetPx)
              : 0f;
      final int targetColor = colorForRatio(ratio);
      final int currentColor = lerpColor(COLOR_NEUTRAL_DOT, targetColor, t);

      final float dx = driftX * DRIFT_MAGNIFICATION;
      final float dy = driftY * DRIFT_MAGNIFICATION;
      final float rayScale =
          computeBoundsRayScale(anchorX, anchorY, dx, dy, minX, maxX, minY, maxY);
      final float targetEndX = clamp(anchorX + dx * rayScale, minX, maxX);
      final float targetEndY = clamp(anchorY + dy * rayScale, minY, maxY);
      final float endX = anchorX + (targetEndX - anchorX) * t;
      final float endY = anchorY + (targetEndY - anchorY) * t;
      final float arrowLen = (float) Math.hypot(endX - anchorX, endY - anchorY);

      if (arrowLen <= 0.5f) {
        drawAnchorRingAndDot(canvas, anchorX, anchorY, ringRadius, dotRadius, currentColor);
        continue;
      }

      canvas.drawCircle(anchorX, anchorY, ringRadius, mHaloStrokePaint);
      mStrokePaint.setColor(currentColor);
      canvas.drawCircle(anchorX, anchorY, ringRadius, mStrokePaint);

      final float ux = (endX - anchorX) / arrowLen;
      final float uy = (endY - anchorY) / arrowLen;
      final float headLen = Math.min(maxArrowHeadLength, arrowLen * 0.55f);

      final float backX = -ux * headLen;
      final float backY = -uy * headLen;
      final float wing1X =
          clamp(endX + backX * ARROW_HEAD_COS - backY * ARROW_HEAD_SIN, minX, maxX);
      final float wing1Y =
          clamp(endY + backX * ARROW_HEAD_SIN + backY * ARROW_HEAD_COS, minY, maxY);
      final float wing2X =
          clamp(endX + backX * ARROW_HEAD_COS + backY * ARROW_HEAD_SIN, minX, maxX);
      final float wing2Y =
          clamp(endY - backX * ARROW_HEAD_SIN + backY * ARROW_HEAD_COS, minY, maxY);

      canvas.drawLine(anchorX, anchorY, endX, endY, mHaloStrokePaint);
      canvas.drawLine(endX, endY, wing1X, wing1Y, mHaloStrokePaint);
      canvas.drawLine(endX, endY, wing2X, wing2Y, mHaloStrokePaint);

      mStrokePaint.setColor(currentColor);
      canvas.drawLine(anchorX, anchorY, endX, endY, mStrokePaint);
      canvas.drawLine(endX, endY, wing1X, wing1Y, mStrokePaint);
      canvas.drawLine(endX, endY, wing2X, wing2Y, mStrokePaint);
    }
  }

  private void drawAnchorRingAndDot(
      @NonNull Canvas canvas,
      float anchorX,
      float anchorY,
      float ringRadius,
      float dotRadius,
      @ColorInt int color) {
    canvas.drawCircle(anchorX, anchorY, ringRadius, mHaloStrokePaint);
    mStrokePaint.setColor(color);
    canvas.drawCircle(anchorX, anchorY, ringRadius, mStrokePaint);

    canvas.drawCircle(anchorX, anchorY, dotRadius + 1f, mHaloFillPaint);
    mFillPaint.setColor(color);
    canvas.drawCircle(anchorX, anchorY, dotRadius, mFillPaint);
  }

  private static float computeBoundsRayScale(
      float startX,
      float startY,
      float dx,
      float dy,
      float minX,
      float maxX,
      float minY,
      float maxY) {
    float scale = 1f;
    if (dx > 0f && startX + dx > maxX) {
      scale = Math.min(scale, Math.max(0f, (maxX - startX) / dx));
    } else if (dx < 0f && startX + dx < minX) {
      scale = Math.min(scale, Math.max(0f, (minX - startX) / dx));
    }
    if (dy > 0f && startY + dy > maxY) {
      scale = Math.min(scale, Math.max(0f, (maxY - startY) / dy));
    } else if (dy < 0f && startY + dy < minY) {
      scale = Math.min(scale, Math.max(0f, (minY - startY) / dy));
    }
    return scale;
  }

  private static float clamp(float value, float min, float max) {
    return Math.max(min, Math.min(max, value));
  }

  @ColorInt
  static int colorForRatio(float ratio) {
    final float clamped = clamp(ratio, 0f, 1f);
    if (clamped <= 0.5f) {
      return lerpColor(COLOR_LOW_DRIFT, COLOR_MODERATE_DRIFT, clamped * 2f);
    }
    return lerpColor(COLOR_MODERATE_DRIFT, COLOR_HIGH_DRIFT, (clamped - 0.5f) * 2f);
  }

  @ColorInt
  private static int lerpColor(@ColorInt int startColor, @ColorInt int endColor, float t) {
    final int a =
        Math.round(Color.alpha(startColor) + (Color.alpha(endColor) - Color.alpha(startColor)) * t);
    final int r =
        Math.round(Color.red(startColor) + (Color.red(endColor) - Color.red(startColor)) * t);
    final int g =
        Math.round(Color.green(startColor) + (Color.green(endColor) - Color.green(startColor)) * t);
    final int b =
        Math.round(Color.blue(startColor) + (Color.blue(endColor) - Color.blue(startColor)) * t);
    return Color.argb(a, r, g, b);
  }
}
