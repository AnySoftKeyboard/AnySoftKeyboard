package com.anysoftkeyboard.keyboards.views;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Point;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import androidx.annotation.CallSuper;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.ViewTestUtils;
import com.anysoftkeyboard.addons.AddOn;
import com.anysoftkeyboard.addons.AddOnImpl;
import com.anysoftkeyboard.api.KeyCodes;
import com.anysoftkeyboard.keyboards.AnyKeyboard;
import com.anysoftkeyboard.keyboards.Keyboard;
import com.anysoftkeyboard.rx.TestRxSchedulers;
import com.anysoftkeyboard.test.SharedPrefsHelper;
import com.anysoftkeyboard.theme.KeyboardTheme;
import com.anysoftkeyboard.theme.KeyboardThemeFactory;
import com.menny.android.anysoftkeyboard.AnyApplication;
import com.menny.android.anysoftkeyboard.R;
import java.util.Arrays;
import java.util.List;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.robolectric.annotation.LooperMode;
import org.robolectric.shadows.ShadowToast;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class AnyKeyboardViewBaseTest {
  OnKeyboardActionListener mMockKeyboardListener;
  AnyKeyboard mEnglishKeyboard;
  private AnyKeyboardViewBase mUnderTest;
  private PointerTracker mMockPointerTrack;

  @Before
  public void setUp() throws Exception {
    mMockPointerTrack = Mockito.mock(PointerTracker.class);
    mMockKeyboardListener = Mockito.mock(OnKeyboardActionListener.class);
    AnyKeyboardViewBase view = createViewToTest(getApplicationContext());
    Assert.assertTrue(view.willNotDraw());
    view.setKeyboardTheme(
        AnyApplication.getKeyboardThemeFactory(getApplicationContext()).getEnabledAddOn());
    setCreatedKeyboardView(view);
    mUnderTest.setOnKeyboardActionListener(mMockKeyboardListener);
    Assert.assertTrue(view.willNotDraw());

    mEnglishKeyboard =
        AnyApplication.getKeyboardFactory(getApplicationContext())
            .getEnabledAddOn()
            .createKeyboard(Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    mEnglishKeyboard.loadKeyboard(mUnderTest.getThemedKeyboardDimens());

    mUnderTest.setKeyboard(mEnglishKeyboard, 0);
    Assert.assertFalse(view.willNotDraw());
  }

  @CallSuper
  protected void setCreatedKeyboardView(@NonNull AnyKeyboardViewBase view) {
    mUnderTest = view;
  }

  protected AnyKeyboardViewBase createViewToTest(Context context) {
    return new AnyKeyboardViewBase(context, null);
  }

  @Test
  public void testDoesNotCrashWhenSettingTheme() {
    final KeyboardThemeFactory keyboardThemeFactory =
        AnyApplication.getKeyboardThemeFactory(getApplicationContext());
    mUnderTest.setKeyboardTheme(keyboardThemeFactory.getAllAddOns().get(2));
    mUnderTest.setKeyboardTheme(keyboardThemeFactory.getAllAddOns().get(5));
    mUnderTest.setKeyboardTheme(keyboardThemeFactory.getAllAddOns().get(1));
  }

  @Test
  public void testKeyboardViewCreated() {
    Assert.assertNotNull(mUnderTest);
  }

  @Test
  public void testLongPressOutput() {
    AnyKeyboard.AnyKey key = (AnyKeyboard.AnyKey) mEnglishKeyboard.getKeys().get(5);
    key.longPressCode = 'z';
    mUnderTest.onLongPress(mEnglishKeyboard.getKeyboardAddOn(), key, false, mMockPointerTrack);

    Mockito.verify(mMockPointerTrack).onCancelEvent();
    Mockito.verify(mMockKeyboardListener)
        .onKey(eq((int) 'z'), Mockito.same(key), eq(0), Mockito.nullable(int[].class), eq(true));
    Mockito.verify(mMockKeyboardListener, Mockito.never())
        .onKey(
            eq(key.getPrimaryCode()),
            Mockito.any(Keyboard.Key.class),
            Mockito.anyInt(),
            Mockito.nullable(int[].class),
            Mockito.anyBoolean());
  }

  @Test
  public void testLongPressCallback() {
    AnyKeyboard.AnyKey key = (AnyKeyboard.AnyKey) mEnglishKeyboard.getKeys().get(15);
    key.longPressCode = 'z';

    ViewTestUtils.navigateFromTo(mUnderTest, key, key, 1000, true, false);
    TestRxSchedulers.foregroundAdvanceBy(1);
    Mockito.verify(mMockKeyboardListener).onLongPressDone(same(key));
  }

  @Test
  public void testNotLongPressCallback() {
    AnyKeyboard.AnyKey key = (AnyKeyboard.AnyKey) mEnglishKeyboard.getKeys().get(15);
    key.longPressCode = 'z';

    ViewTestUtils.navigateFromTo(mUnderTest, key, key, 100, true, true);

    Mockito.verify(mMockKeyboardListener, Mockito.never()).onLongPressDone(any());
  }

  @Test
  public void testNotLongPressKeyCallback() {
    AnyKeyboard.AnyKey key = (AnyKeyboard.AnyKey) mEnglishKeyboard.getKeys().get(15);
    key.longPressCode = 0;
    key.popupResId = 0;
    key.popupCharacters = "";

    ViewTestUtils.navigateFromTo(mUnderTest, key, key, 1000, true, true);

    Mockito.verify(mMockKeyboardListener, Mockito.never()).onLongPressDone(any());
  }

  @Test
  public void testLongPressOutputTagsToast() {
    AnyKeyboard.AnyKey key = Mockito.mock(AnyKeyboard.AnyKey.class);
    Mockito.doReturn(Arrays.asList("tag", "tag2")).when(key).getKeyTags();

    mUnderTest.onLongPress(mEnglishKeyboard.getKeyboardAddOn(), key, false, mMockPointerTrack);
    Mockito.verify(mMockPointerTrack, Mockito.never()).onCancelEvent();
    Mockito.verify(mMockKeyboardListener, Mockito.never())
        .onKey(
            Mockito.anyInt(),
            Mockito.any(Keyboard.Key.class),
            Mockito.anyInt(),
            Mockito.any(int[].class),
            Mockito.anyBoolean());
    Assert.assertEquals(":tag, :tag2", ShadowToast.getTextOfLatestToast());
    Assert.assertEquals(Gravity.CENTER, ShadowToast.getLatestToast().getGravity());
  }

  @Test
  public void testLongPressKeyPressState() {
    final Keyboard.Key key = findKey('f');
    KeyDrawableStateProvider provider =
        new KeyDrawableStateProvider(
            com.anysoftkeyboard.api.R.attr.key_type_function,
            com.anysoftkeyboard.api.R.attr.key_type_action,
            com.anysoftkeyboard.api.R.attr.action_done,
            com.anysoftkeyboard.api.R.attr.action_search,
            com.anysoftkeyboard.api.R.attr.action_go);
    Assert.assertArrayEquals(provider.KEY_STATE_NORMAL, key.getCurrentDrawableState(provider));

    Point keyPoint = ViewTestUtils.getKeyCenterPoint(key);

    ViewTestUtils.navigateFromTo(mUnderTest, keyPoint, keyPoint, 400, true, false);
    Assert.assertArrayEquals(provider.KEY_STATE_PRESSED, key.getCurrentDrawableState(provider));

    mUnderTest.onTouchEvent(
        MotionEvent.obtain(
            SystemClock.uptimeMillis(),
            SystemClock.uptimeMillis(),
            MotionEvent.ACTION_UP,
            keyPoint.x,
            keyPoint.y,
            0));

    Assert.assertArrayEquals(provider.KEY_STATE_NORMAL, key.getCurrentDrawableState(provider));
  }

  @Test
  public void testRegularPressKeyPressState() {
    final Keyboard.Key key = findKey('f');
    KeyDrawableStateProvider provider =
        new KeyDrawableStateProvider(
            com.anysoftkeyboard.api.R.attr.key_type_function,
            com.anysoftkeyboard.api.R.attr.key_type_action,
            com.anysoftkeyboard.api.R.attr.action_done,
            com.anysoftkeyboard.api.R.attr.action_search,
            com.anysoftkeyboard.api.R.attr.action_go);
    Assert.assertArrayEquals(provider.KEY_STATE_NORMAL, key.getCurrentDrawableState(provider));

    Point keyPoint = ViewTestUtils.getKeyCenterPoint(key);

    ViewTestUtils.navigateFromTo(mUnderTest, keyPoint, keyPoint, 60, true, false);
    Assert.assertArrayEquals(provider.KEY_STATE_PRESSED, key.getCurrentDrawableState(provider));

    mUnderTest.onTouchEvent(
        MotionEvent.obtain(
            SystemClock.uptimeMillis(),
            SystemClock.uptimeMillis(),
            MotionEvent.ACTION_UP,
            keyPoint.x,
            keyPoint.y,
            0));

    Assert.assertArrayEquals(provider.KEY_STATE_NORMAL, key.getCurrentDrawableState(provider));
  }

  @Test
  public void testWithLongPressOutputLongPressKeyPressState() {
    final AnyKeyboard.AnyKey key = findKey('f');
    key.longPressCode = 'z';
    KeyDrawableStateProvider provider =
        new KeyDrawableStateProvider(
            com.anysoftkeyboard.api.R.attr.key_type_function,
            com.anysoftkeyboard.api.R.attr.key_type_action,
            com.anysoftkeyboard.api.R.attr.action_done,
            com.anysoftkeyboard.api.R.attr.action_search,
            com.anysoftkeyboard.api.R.attr.action_go);
    Assert.assertArrayEquals(provider.KEY_STATE_NORMAL, key.getCurrentDrawableState(provider));

    Point keyPoint = ViewTestUtils.getKeyCenterPoint(key);

    ViewTestUtils.navigateFromTo(mUnderTest, keyPoint, keyPoint, 80, true, false);
    Assert.assertArrayEquals(provider.KEY_STATE_PRESSED, key.getCurrentDrawableState(provider));
    ViewTestUtils.navigateFromTo(mUnderTest, keyPoint, keyPoint, 300, false, false);
    TestRxSchedulers.foregroundAdvanceBy(1);
    Assert.assertArrayEquals(provider.KEY_STATE_NORMAL, key.getCurrentDrawableState(provider));

    mUnderTest.onTouchEvent(
        MotionEvent.obtain(
            SystemClock.uptimeMillis(),
            SystemClock.uptimeMillis(),
            MotionEvent.ACTION_UP,
            keyPoint.x,
            keyPoint.y,
            0));

    Assert.assertArrayEquals(provider.KEY_STATE_NORMAL, key.getCurrentDrawableState(provider));
  }

  @Test
  public void testWithLongPressOutputRegularPressKeyPressState() {
    final AnyKeyboard.AnyKey key = findKey('f');
    key.longPressCode = 'z';
    KeyDrawableStateProvider provider =
        new KeyDrawableStateProvider(
            com.anysoftkeyboard.api.R.attr.key_type_function,
            com.anysoftkeyboard.api.R.attr.key_type_action,
            com.anysoftkeyboard.api.R.attr.action_done,
            com.anysoftkeyboard.api.R.attr.action_search,
            com.anysoftkeyboard.api.R.attr.action_go);
    Assert.assertArrayEquals(provider.KEY_STATE_NORMAL, key.getCurrentDrawableState(provider));

    Point keyPoint = ViewTestUtils.getKeyCenterPoint(key);

    ViewTestUtils.navigateFromTo(mUnderTest, keyPoint, keyPoint, 60, true, false);
    Assert.assertArrayEquals(provider.KEY_STATE_PRESSED, key.getCurrentDrawableState(provider));

    mUnderTest.onTouchEvent(
        MotionEvent.obtain(
            SystemClock.uptimeMillis(),
            SystemClock.uptimeMillis(),
            MotionEvent.ACTION_UP,
            keyPoint.x,
            keyPoint.y,
            0));

    Assert.assertArrayEquals(provider.KEY_STATE_NORMAL, key.getCurrentDrawableState(provider));
  }

  @Test
  public void testDefaultAutoCase() {
    final AnyKeyboard.AnyKey fKey = findKey('f');
    mUnderTest.getKeyboard().setShifted(false);

    Assert.assertEquals("f", mUnderTest.adjustLabelToShiftState(fKey));

    mUnderTest.getKeyboard().setShifted(true);
    Assert.assertEquals("F", mUnderTest.adjustLabelToShiftState(fKey));
  }

  @Test
  public void testThemeUpperCase() {
    final AnyKeyboard.AnyKey fKey = findKey('f');
    mUnderTest.getKeyboard().setShifted(false);

    mUnderTest.setKeyboardTheme(
        AnyApplication.getKeyboardThemeFactory(getApplicationContext())
            .getAddOnById("8a56f044-22d3-480a-9221-f3b7a9c85905"));

    Assert.assertEquals("F", mUnderTest.adjustLabelToShiftState(fKey));

    mUnderTest.getKeyboard().setShifted(true);
    Assert.assertEquals("F", mUnderTest.adjustLabelToShiftState(fKey));
  }

  @Test
  public void testCaseOverrideToAlwaysUpper() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_theme_case_type_override, "upper");

    final AnyKeyboard.AnyKey fKey = findKey('f');
    mUnderTest.getKeyboard().setShifted(false);

    Assert.assertEquals("F", mUnderTest.adjustLabelToShiftState(fKey));

    mUnderTest.getKeyboard().setShifted(true);
    Assert.assertEquals("F", mUnderTest.adjustLabelToShiftState(fKey));
  }

  @Test
  public void testCaseOverrideToAlwaysLower() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_theme_case_type_override, "lower");

    final AnyKeyboard.AnyKey fKey = findKey('f');
    mUnderTest.getKeyboard().setShifted(false);

    Assert.assertEquals("f", mUnderTest.adjustLabelToShiftState(fKey));

    mUnderTest.getKeyboard().setShifted(true);
    Assert.assertEquals("f", mUnderTest.adjustLabelToShiftState(fKey));
  }

  @Test
  public void testCaseOverrideToAuto() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_theme_case_type_override, "auto");

    mUnderTest.setKeyboardTheme(
        AnyApplication.getKeyboardThemeFactory(getApplicationContext())
            .getAddOnById("8a56f044-22d3-480a-9221-f3b7a9c85905"));

    final AnyKeyboard.AnyKey fKey = findKey('f');
    mUnderTest.getKeyboard().setShifted(false);

    Assert.assertEquals("f", mUnderTest.adjustLabelToShiftState(fKey));

    mUnderTest.getKeyboard().setShifted(true);
    Assert.assertEquals("F", mUnderTest.adjustLabelToShiftState(fKey));
  }

  @Test
  public void testHintSizeOption() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_hint_size, "big");
    Assert.assertEquals(1.3, mUnderTest.mHintTextSizeMultiplier, 0.1);

    SharedPrefsHelper.setPrefsValue(R.string.settings_key_hint_size, "small");
    Assert.assertEquals(0.7, mUnderTest.mHintTextSizeMultiplier, 0.1);

    SharedPrefsHelper.setPrefsValue(R.string.settings_key_hint_size, "none");
    Assert.assertEquals(0, mUnderTest.mHintTextSizeMultiplier, 0);
  }

  @Test
  public void testSpaceBarSlideMovesCursorWhenEnabled() {
    enableSpaceBarSlide();
    final AnyKeyboard.AnyKey space = requireFindKey(' ');
    final Point center = ViewTestUtils.getKeyCenterPoint(space);
    final int step = mUnderTest.mSharedPointerTrackersData.spaceBarSlideStepPx;

    ViewTestUtils.navigateFromTo(
        mUnderTest, center.x, center.y, center.x + 4 * step + step / 2, center.y, 600, true, true);

    Mockito.verify(mMockKeyboardListener, Mockito.atLeast(3))
        .onKey(eq(KeyCodes.ARROW_RIGHT), any(), Mockito.anyInt(), any(), Mockito.anyBoolean());
    Mockito.verify(mMockKeyboardListener, Mockito.never())
        .onKey(eq((int) ' '), any(), Mockito.anyInt(), any(), Mockito.anyBoolean());
  }

  @Test
  public void testSpaceBarSlideDoesNotMoveCursorByDefault() {
    Assert.assertFalse(mUnderTest.mSharedPointerTrackersData.spaceBarSlideMovesCursor);
    final AnyKeyboard.AnyKey space = requireFindKey(' ');
    final Point center = ViewTestUtils.getKeyCenterPoint(space);

    ViewTestUtils.navigateFromTo(
        mUnderTest, center.x, center.y, center.x + 20, center.y, 300, true, true);

    Mockito.verify(mMockKeyboardListener, Mockito.never())
        .onKey(eq(KeyCodes.ARROW_RIGHT), any(), Mockito.anyInt(), any(), Mockito.anyBoolean());
  }

  @Test
  public void testSpaceBarSlideDoesNotStartOnPointerThatWasAlreadyReleased() {
    enableSpaceBarSlide();
    final AnyKeyboard.AnyKey space = requireFindKey(' ');
    final Point center = ViewTestUtils.getKeyCenterPoint(space);
    final int step = mUnderTest.mSharedPointerTrackersData.spaceBarSlideStepPx;
    final long time = SystemClock.uptimeMillis();

    final PointerTracker tracker = mUnderTest.getPointerTracker(0);
    tracker.onDownEvent(center.x, center.y, time);
    // this is what the pointers-queue does when another pointer forces a release:
    // the space is typed, while the finger is still down.
    tracker.onUpEvent(center.x, center.y, time + 10);
    tracker.setAlreadyProcessed();
    Mockito.verify(mMockKeyboardListener)
        .onKey(eq((int) ' '), any(), Mockito.anyInt(), any(), Mockito.anyBoolean());

    tracker.onMoveEvent(center.x + 5 * step, center.y, time + 100);
    tracker.onMoveEvent(center.x - 5 * step, center.y, time + 200);

    verifyNoArrowKeys();
  }

  @Test
  public void testSecondFingerEndsSpaceBarSlide() {
    enableSpaceBarSlide();
    final AnyKeyboard.AnyKey space = requireFindKey(' ');
    final Point center = ViewTestUtils.getKeyCenterPoint(space);
    final Point otherKey = ViewTestUtils.getKeyCenterPoint(requireFindKey('q'));
    final int step = mUnderTest.mSharedPointerTrackersData.spaceBarSlideStepPx;
    final Point slideMiddle = new Point(center.x + 3 * step + step / 2, center.y);
    final Point slideEnd = new Point(slideMiddle.x + 5 * step, center.y);

    ViewTestUtils.navigateFromTo(mUnderTest, center, slideMiddle, 400, true, false);
    Mockito.verify(mMockKeyboardListener, Mockito.atLeast(2))
        .onKey(eq(KeyCodes.ARROW_RIGHT), any(), Mockito.anyInt(), any(), Mockito.anyBoolean());
    Mockito.verify(mMockKeyboardListener, Mockito.never()).onRelease(KeyCodes.SPACE);
    Mockito.clearInvocations(mMockKeyboardListener);

    // a second finger goes down on another key, while the first keeps moving
    ViewTestUtils.navigateFromTo(
        mUnderTest,
        Arrays.asList(
            new ViewTestUtils.Finger(slideMiddle, slideEnd),
            new ViewTestUtils.Finger(otherKey, otherKey)),
        100, // shorter than a long-press
        Arrays.asList(false, true),
        Arrays.asList(true, true));

    verifyNoArrowKeys();
    // the slide ended once, and the first finger did not type a space or press other keys
    Mockito.verify(mMockKeyboardListener).onRelease(KeyCodes.SPACE);
    Mockito.verify(mMockKeyboardListener, Mockito.never())
        .onKey(eq((int) ' '), any(), Mockito.anyInt(), any(), Mockito.anyBoolean());
    Mockito.verify(mMockKeyboardListener).onPress('q');
    Mockito.verify(mMockKeyboardListener).onPress(Mockito.anyInt());
  }

  @Test
  public void testSpaceBarSlideDoesNotStartOnDiagonalMove() {
    enableSpaceBarSlide();
    final AnyKeyboard.AnyKey space = requireFindKey(' ');
    final Point center = ViewTestUtils.getKeyCenterPoint(space);
    final int step = mUnderTest.mSharedPointerTrackersData.spaceBarSlideStepPx;

    // going up twice as fast as sideways: this is a swipe up, not a slide.
    ViewTestUtils.navigateFromTo(
        mUnderTest, center.x, center.y, center.x + 4 * step, center.y - 8 * step, 400, true, true);

    verifyNoArrowKeys();
  }

  @Test
  public void testSpaceBarSlideDoesNotStartAfterLeavingSpaceBar() {
    enableSpaceBarSlide();
    final AnyKeyboard.AnyKey space = requireFindKey(' ');
    final Point center = ViewTestUtils.getKeyCenterPoint(space);
    final Point above = new Point(center.x, center.y - space.height - space.height / 2);
    // far enough sideways to be a mostly-horizontal move, measured from the down point.
    final Point aboveAndAside = new Point(above.x + 3 * space.height, above.y);

    ViewTestUtils.navigateFromTo(mUnderTest, center, above, 400, true, false);
    ViewTestUtils.navigateFromTo(mUnderTest, above, aboveAndAside, 400, false, true);

    verifyNoArrowKeys();
  }

  @Test
  public void testSetKeyboardThemeReappliesSameThemeWhenDensityChanges() {
    final KeyboardTheme theme =
        AnyApplication.getKeyboardThemeFactory(getApplicationContext()).getEnabledAddOn();
    final int initialNormalHeight = mUnderTest.getThemedKeyboardDimens().getNormalKeyHeight();
    final float initialKeyTextSize = mUnderTest.getKeyTextSize();
    final float initialLabelTextSize = mUnderTest.getLabelTextSize();
    Assert.assertTrue(initialNormalHeight > 0);
    Assert.assertTrue(initialKeyTextSize > 0f);

    final Resources res = mUnderTest.getResources();
    final Configuration highDensityConfig = new Configuration(res.getConfiguration());
    highDensityConfig.densityDpi = 480;
    highDensityConfig.screenWidthDp = 360;
    highDensityConfig.screenHeightDp = 780;
    highDensityConfig.smallestScreenWidthDp = 360;
    final DisplayMetrics highDensityMetrics = new DisplayMetrics();
    highDensityMetrics.setTo(res.getDisplayMetrics());
    highDensityMetrics.density = 3.0f;
    highDensityMetrics.scaledDensity = 3.0f;
    highDensityMetrics.densityDpi = 480;
    highDensityMetrics.widthPixels = 1080;
    highDensityMetrics.heightPixels = 2340;
    res.updateConfiguration(highDensityConfig, highDensityMetrics);

    // Re-applying the exact same KeyboardTheme singleton must recalculate dimensions at 3.0x
    // density
    mUnderTest.setKeyboardTheme(theme);

    Assert.assertTrue(
        "Expected normal key height to scale up from " + initialNormalHeight,
        mUnderTest.getThemedKeyboardDimens().getNormalKeyHeight() >= initialNormalHeight * 2);
    Assert.assertTrue(
        "Expected key text size to scale up from " + initialKeyTextSize,
        mUnderTest.getKeyTextSize() >= initialKeyTextSize * 2f);
    Assert.assertTrue(
        "Expected label text size to scale up from " + initialLabelTextSize,
        mUnderTest.getLabelTextSize() >= initialLabelTextSize * 2f);
  }

  @Test
  public void testSetKeyboardThemeUsesLiveViewContextWhenThemeSingletonHasStaleDensity() {
    final KeyboardThemeFactory factory =
        AnyApplication.getKeyboardThemeFactory(getApplicationContext());
    final KeyboardTheme theme = factory.getEnabledAddOn();
    final KeyboardTheme fallbackTheme = factory.getFallbackTheme();

    // Create a view whose own context is 480 dpi (3.0x)
    final Configuration highDensityConfig =
        new Configuration(getApplicationContext().getResources().getConfiguration());
    highDensityConfig.densityDpi = 480;
    highDensityConfig.screenWidthDp = 360;
    highDensityConfig.screenHeightDp = 780;
    highDensityConfig.smallestScreenWidthDp = 360;
    final Context highDensityContext =
        getApplicationContext().createConfigurationContext(highDensityConfig);
    final DisplayMetrics highDensityMetrics = new DisplayMetrics();
    highDensityMetrics.setTo(highDensityContext.getResources().getDisplayMetrics());
    highDensityMetrics.density = 3.0f;
    highDensityMetrics.scaledDensity = 3.0f;
    highDensityMetrics.densityDpi = 480;
    highDensityMetrics.widthPixels = 1080;
    highDensityMetrics.heightPixels = 2340;
    highDensityContext.getResources().updateConfiguration(highDensityConfig, highDensityMetrics);

    // Poison theme & fallback theme singletons with a valid 160 dpi secondary-display config
    final Configuration stale160DpiConfig = new Configuration(highDensityConfig);
    stale160DpiConfig.densityDpi = 160;
    stale160DpiConfig.screenWidthDp = 800;
    stale160DpiConfig.screenHeightDp = 480;
    stale160DpiConfig.smallestScreenWidthDp = 480;
    ((AddOnImpl) theme).setNewConfiguration(stale160DpiConfig);
    ((AddOnImpl) fallbackTheme).setNewConfiguration(stale160DpiConfig);

    final AnyKeyboardViewBase highDensityView = createViewToTest(highDensityContext);
    highDensityView.setKeyboardTheme(theme);

    final int baseline160DpiHeight = mUnderTest.getThemedKeyboardDimens().getNormalKeyHeight();
    Assert.assertTrue(
        "Expected live 480 dpi view context to produce ~3x height (got "
            + highDensityView.getThemedKeyboardDimens().getNormalKeyHeight()
            + " vs 160dpi baseline "
            + baseline160DpiHeight
            + ")",
        highDensityView.getThemedKeyboardDimens().getNormalKeyHeight() >= baseline160DpiHeight * 2);
  }

  @Test
  public void testAdjustLabelToShiftStateKeepsLabelForNegativeKeyCodes() {
    final AnyKeyboard.AnyKey arrowLeftKey =
        new AnyKeyboard.AnyKey(
            mEnglishKeyboard.getKeys().get(0).row, mUnderTest.getThemedKeyboardDimens()) {
          @Override
          public int getCodeAtIndex(int index, boolean isShifted) {
            return KeyCodes.ARROW_LEFT;
          }
        };
    arrowLeftKey.label = "◁";
    arrowLeftKey.shiftedKeyLabel = null;
    arrowLeftKey.shiftedText = null;

    mUnderTest.getKeyboard().setShifted(false);
    Assert.assertEquals("◁", mUnderTest.adjustLabelToShiftState(arrowLeftKey));

    mUnderTest.getKeyboard().setShifted(true);
    Assert.assertEquals("◁", mUnderTest.adjustLabelToShiftState(arrowLeftKey));
  }

  @Test
  public void testSetKeyboardThemeHandlesMissingRemoteStateAttributes() {
    final KeyboardTheme realTheme =
        AnyApplication.getKeyboardThemeFactory(getApplicationContext()).getEnabledAddOn();
    final KeyboardTheme themeWithStrippedStateAttrs = Mockito.spy(realTheme);
    final AddOn.AddOnResourceMapping mapping =
        new AddOn.AddOnResourceMapping() {
          @Override
          public int[] getRemoteStyleableArrayFromLocal(int[] localStyleableArray) {
            for (int attr : localStyleableArray) {
              if (attr == com.anysoftkeyboard.api.R.attr.key_type_function
                  || attr == com.anysoftkeyboard.api.R.attr.action_done) {
                return new int[0];
              }
            }
            return localStyleableArray;
          }

          @Override
          public int getApiVersion() {
            return realTheme.getApiVersion();
          }

          @Override
          public int getLocalAttrId(int remoteAttrId) {
            return remoteAttrId;
          }
        };
    Mockito.doReturn(mapping).when(themeWithStrippedStateAttrs).getResourceMapping();

    mUnderTest.setKeyboardTheme(themeWithStrippedStateAttrs);
    Assert.assertSame(themeWithStrippedStateAttrs, mUnderTest.getLastSetKeyboardTheme());
  }

  private void enableSpaceBarSlide() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_space_bar_slide_moves_cursor, true);
    TestRxSchedulers.drainAllTasks();
    Assert.assertTrue(mUnderTest.mSharedPointerTrackersData.spaceBarSlideMovesCursor);
  }

  private void verifyNoArrowKeys() {
    Mockito.verify(mMockKeyboardListener, Mockito.never())
        .onKey(eq(KeyCodes.ARROW_RIGHT), any(), Mockito.anyInt(), any(), Mockito.anyBoolean());
    Mockito.verify(mMockKeyboardListener, Mockito.never())
        .onKey(eq(KeyCodes.ARROW_LEFT), any(), Mockito.anyInt(), any(), Mockito.anyBoolean());
  }

  @NonNull
  protected AnyKeyboard.AnyKey requireFindKey(int codeToFind) {
    AnyKeyboard.AnyKey key = findKey(codeToFind);
    Assert.assertNotNull(key);
    return key;
  }

  @Nullable
  protected AnyKeyboard.AnyKey findKey(int codeToFind) {
    final int index = findKeyIndex(codeToFind);
    if (index == -1) {
      return null;
    } else {
      return (AnyKeyboard.AnyKey) mUnderTest.getKeyboard().getKeys().get(index);
    }
  }

  protected int findKeyIndex(int codeToFind) {
    Keyboard keyboard = mUnderTest.getKeyboard();
    if (keyboard == null) return -1;
    List<Keyboard.Key> keys = keyboard.getKeys();
    for (int i = 0; i < keys.size(); i++) {
      Keyboard.Key key = keys.get(i);
      if (key.getPrimaryCode() == codeToFind) return i;
    }

    return -1;
  }
}
