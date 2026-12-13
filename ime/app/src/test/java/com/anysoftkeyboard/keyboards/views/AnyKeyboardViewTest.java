package com.anysoftkeyboard.keyboards.views;

import static android.os.SystemClock.sleep;
import static androidx.test.core.app.ApplicationProvider.getApplicationContext;
import static com.anysoftkeyboard.ViewTestUtils.getKeyCenterPoint;
import static com.anysoftkeyboard.keyboards.Keyboard.EDGE_LEFT;
import static com.anysoftkeyboard.keyboards.Keyboard.EDGE_RIGHT;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;

import android.app.Application;
import android.content.Context;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Point;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.widget.PopupWindow;
import androidx.annotation.NonNull;
import androidx.test.core.app.ApplicationProvider;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.ViewTestUtils;
import com.anysoftkeyboard.api.KeyCodes;
import com.anysoftkeyboard.keyboards.AnyKeyboard;
import com.anysoftkeyboard.keyboards.Keyboard;
import com.anysoftkeyboard.keyboards.views.extradraw.ExtraDraw;
import com.anysoftkeyboard.test.SharedPrefsHelper;
import com.anysoftkeyboard.theme.KeyboardThemeFactory;
import com.menny.android.anysoftkeyboard.AnyApplication;
import com.menny.android.anysoftkeyboard.R;
import java.util.Arrays;
import java.util.List;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mockito;
import org.robolectric.Robolectric;
import org.robolectric.Shadows;
import org.robolectric.annotation.LooperMode;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
@LooperMode(LooperMode.Mode.LEGACY)
public class AnyKeyboardViewTest extends AnyKeyboardViewWithMiniKeyboardTest {

  private AnyKeyboardView mViewUnderTest;
  private boolean mThemeWasSet;

  @Override
  protected AnyKeyboardViewBase createViewToTest(Context context) {
    return new AnyKeyboardView(context, null) {

      @Override
      protected boolean setValueFromTheme(
          TypedArray remoteTypedArray, int[] padding, int localAttrId, int remoteTypedArrayIndex) {
        mThemeWasSet = true;
        return super.setValueFromTheme(
            remoteTypedArray, padding, localAttrId, remoteTypedArrayIndex);
      }
    };
  }

  @Override
  protected void setCreatedKeyboardView(@NonNull AnyKeyboardViewBase view) {
    super.setCreatedKeyboardView(view);
    mViewUnderTest = (AnyKeyboardView) view;
  }

  @Test
  public void testKeyClickHappyPath() {
    AnyKeyboard.AnyKey key = findKey('a');
    int primaryCode = key.getCodeAtIndex(0, false);
    Mockito.verifyZeroInteractions(mMockKeyboardListener);

    MotionEvent motionEvent =
        MotionEvent.obtain(
            100,
            100,
            MotionEvent.ACTION_DOWN,
            Keyboard.Key.getCenterX(key),
            Keyboard.Key.getCenterY(key),
            0);
    mViewUnderTest.onTouchEvent(motionEvent);
    motionEvent.recycle();
    Mockito.verify(mMockKeyboardListener).onPress(primaryCode);
    Mockito.verify(mMockKeyboardListener).onFirstDownKey(primaryCode);
    Mockito.verify(mMockKeyboardListener)
        .onGestureTypingInputStart(
            eq(Keyboard.Key.getCenterX(key)),
            eq(Keyboard.Key.getCenterY(key)),
            same(key),
            anyLong());
    Mockito.verifyNoMoreInteractions(mMockKeyboardListener);

    Mockito.reset(mMockKeyboardListener);

    motionEvent =
        MotionEvent.obtain(
            100,
            110,
            MotionEvent.ACTION_UP,
            Keyboard.Key.getCenterX(key),
            Keyboard.Key.getCenterY(key),
            0);
    mViewUnderTest.onTouchEvent(motionEvent);
    motionEvent.recycle();
    InOrder inOrder = Mockito.inOrder(mMockKeyboardListener);
    inOrder
        .verify(mMockKeyboardListener)
        .onKey(eq(primaryCode), same(key), eq(0), any(int[].class), eq(true));
    inOrder.verify(mMockKeyboardListener).onRelease(primaryCode);
    inOrder.verifyNoMoreInteractions();
  }

  @Test
  public void testKeyRepeatClickHappyPath() {
    AnyKeyboard.AnyKey key = findKey(KeyCodes.DELETE);
    ViewTestUtils.navigateFromTo(mViewUnderTest, key, key, 2000, true, true);

    InOrder inOrder = Mockito.inOrder(mMockKeyboardListener);
    inOrder.verify(mMockKeyboardListener).onPress(KeyCodes.DELETE);
    inOrder
        .verify(
            mMockKeyboardListener, Mockito.times(35 /*this could change if timeouts are changed*/))
        .onKey(eq(KeyCodes.DELETE), same(key), eq(0), any(int[].class), eq(true));
    inOrder.verify(mMockKeyboardListener).onRelease(KeyCodes.DELETE);
    inOrder.verifyNoMoreInteractions();
  }

  @Test
  public void testDisregardIfSameTheme() {
    final KeyboardThemeFactory keyboardThemeFactory =
        AnyApplication.getKeyboardThemeFactory(getApplicationContext());
    Assert.assertTrue(mThemeWasSet);
    mThemeWasSet = false;
    mViewUnderTest.setKeyboardTheme(keyboardThemeFactory.getAllAddOns().get(2));
    Assert.assertTrue(mThemeWasSet);
    mThemeWasSet = false;
    mViewUnderTest.setKeyboardTheme(keyboardThemeFactory.getAllAddOns().get(2));
    Assert.assertFalse(mThemeWasSet);

    mViewUnderTest.setKeyboardTheme(keyboardThemeFactory.getAllAddOns().get(3));
    Assert.assertTrue(mThemeWasSet);
  }

  @Test
  public void testKeyClickDomain() {
    mEnglishKeyboard =
        AnyApplication.getKeyboardFactory(getApplicationContext())
            .getEnabledAddOn()
            .createKeyboard(Keyboard.KEYBOARD_ROW_MODE_URL);
    mEnglishKeyboard.loadKeyboard(mViewUnderTest.getThemedKeyboardDimens());

    mViewUnderTest.setKeyboard(mEnglishKeyboard, 0);

    AnyKeyboard.AnyKey key = findKey(KeyCodes.DOMAIN);
    Assert.assertNotNull(key);
    Mockito.reset(mMockKeyboardListener);

    ViewTestUtils.navigateFromTo(mViewUnderTest, key, key, 30, true, true);

    Mockito.verify(mMockKeyboardListener).onText(same(key), eq(".com"));
    Mockito.verify(mMockKeyboardListener, Mockito.never())
        .onKey(anyInt(), any(), anyInt(), any(), anyBoolean());
    Mockito.reset(mMockKeyboardListener);

    Assert.assertNull(
        Shadows.shadowOf((Application) ApplicationProvider.getApplicationContext())
            .getLatestPopupWindow());

    ViewTestUtils.navigateFromTo(mViewUnderTest, key, key, 1000, true, false);

    Mockito.verify(mMockKeyboardListener, Mockito.never()).onText(any(), any());
    Mockito.verify(mMockKeyboardListener, Mockito.never())
        .onKey(anyInt(), any(), anyInt(), any(), anyBoolean());
    Mockito.reset(mMockKeyboardListener);

    PopupWindow currentlyShownPopup =
        Shadows.shadowOf((Application) ApplicationProvider.getApplicationContext())
            .getLatestPopupWindow();
    Assert.assertNotNull(currentlyShownPopup);
    Assert.assertTrue(currentlyShownPopup.isShowing());
    AnyKeyboardViewBase miniKeyboard = mViewUnderTest.getMiniKeyboard();
    Assert.assertNotNull(miniKeyboard);
  }

  @Test
  public void testThemeIsNotSetInConstructor() {
    Assert.assertNull(
        new AnyKeyboardView(mViewUnderTest.getContext(), null).getLastSetKeyboardTheme());
  }

  @Test
  public void testMinimumPadding() {
    final Resources resources = mViewUnderTest.getContext().getResources();
    final int minimumBottomPadding =
        resources.getDimensionPixelOffset(R.dimen.watermark_margin)
            + resources.getDimensionPixelOffset(R.dimen.watermark_size);
    Assert.assertTrue(
        "Expected minimumBottomPadding to be larger than 1, but is " + minimumBottomPadding,
        1 < minimumBottomPadding);

    AnyApplication.getKeyboardThemeFactory(mViewUnderTest.getContext())
        .getEnabledAddOns()
        .forEach(
            keyboardTheme -> {
              mViewUnderTest.setKeyboardTheme(keyboardTheme);
              Assert.assertSame(keyboardTheme, mViewUnderTest.getLastSetKeyboardTheme());
              Assert.assertTrue(mViewUnderTest.getPaddingBottom() >= minimumBottomPadding);
            });
  }

  @Test
  public void testTouchIsDisabledOnGestureUntilAllPointersAreUp() {
    final int primaryKey1 = 'a';
    final int keyAIndex = findKeyIndex(primaryKey1);
    final int keyDIndex = findKeyIndex('d');
    final int keyJIndex = findKeyIndex('j');
    AnyKeyboard.AnyKey key1 = (AnyKeyboard.AnyKey) mEnglishKeyboard.getKeys().get(keyAIndex);
    AnyKeyboard.AnyKey key2 = (AnyKeyboard.AnyKey) mEnglishKeyboard.getKeys().get(keyJIndex);

    Assert.assertFalse(mViewUnderTest.areTouchesDisabled(null));
    // this is a swipe gesture
    ViewTestUtils.navigateFromTo(
        mViewUnderTest, key1, key2, 100, true, false /*don't send UP event*/);

    InOrder inOrder = Mockito.inOrder(mMockKeyboardListener);
    inOrder.verify(mMockKeyboardListener).onPress(primaryKey1);
    Mockito.verify(mMockKeyboardListener).onFirstDownKey(primaryKey1);
    // swipe gesture will be detected at key "f".
    for (int keyIndex = keyAIndex; keyIndex < keyDIndex; keyIndex++) {
      inOrder
          .verify(mMockKeyboardListener)
          .onRelease(mEnglishKeyboard.getKeys().get(keyIndex).getCodeAtIndex(0, false));
      inOrder
          .verify(mMockKeyboardListener)
          .onPress(mEnglishKeyboard.getKeys().get(keyIndex + 1).getCodeAtIndex(0, false));
    }
    inOrder.verify(mMockKeyboardListener).onSwipeRight(false);
    inOrder.verifyNoMoreInteractions();
    Assert.assertTrue(mViewUnderTest.areTouchesDisabled(null));

    ViewTestUtils.navigateFromTo(mViewUnderTest, key2, key2, 20, false, true);

    Assert.assertFalse(mViewUnderTest.areTouchesDisabled(null));
  }

  @Test
  public void testSlideToNextKeyHappyPath() {
    AnyKeyboard.AnyKey key1 = (AnyKeyboard.AnyKey) mEnglishKeyboard.getKeys().get(14);
    AnyKeyboard.AnyKey key2 = (AnyKeyboard.AnyKey) mEnglishKeyboard.getKeys().get(15);
    int primaryKey1 = key1.getCodeAtIndex(0, false);
    int primaryKey2 = key2.getCodeAtIndex(0, false);

    ViewTestUtils.navigateFromTo(mViewUnderTest, key1, key2, 100, true, true);

    InOrder inOrder = Mockito.inOrder(mMockKeyboardListener);
    inOrder.verify(mMockKeyboardListener).onPress(primaryKey1);
    Mockito.verify(mMockKeyboardListener).onFirstDownKey(primaryKey1);
    inOrder.verify(mMockKeyboardListener).onRelease(primaryKey1);
    inOrder.verify(mMockKeyboardListener).onPress(primaryKey2);
    inOrder
        .verify(mMockKeyboardListener)
        .onKey(eq(primaryKey2), same(key2), eq(0), any(int[].class), eq(true));
    inOrder.verify(mMockKeyboardListener).onRelease(primaryKey2);
    inOrder.verifyNoMoreInteractions();
  }

  @Test
  public void testSlideToExtensionKeyboard() {
    final int threshold =
        ApplicationProvider.getApplicationContext()
            .getResources()
            .getDimensionPixelOffset(R.dimen.extension_keyboard_reveal_point);
    sleep(1225);
    Assert.assertNull(
        Shadows.shadowOf((Application) ApplicationProvider.getApplicationContext())
            .getLatestPopupWindow());
    ViewTestUtils.navigateFromTo(
        mViewUnderTest, new Point(10, 10), new Point(10, threshold - 1), 200, true, false);
    // we're not showing immediately.
    Assert.assertNull(
        Shadows.shadowOf((Application) ApplicationProvider.getApplicationContext())
            .getLatestPopupWindow());
    // if the finger stays there long enough, we'll show the popup
    ViewTestUtils.navigateFromTo(
        mViewUnderTest,
        new Point(10, threshold - 1),
        new Point(10, threshold - 1),
        50,
        true,
        false);

    PopupWindow currentlyShownPopup =
        Shadows.shadowOf((Application) ApplicationProvider.getApplicationContext())
            .getLatestPopupWindow();
    Assert.assertNotNull(currentlyShownPopup);
    Assert.assertTrue(currentlyShownPopup.isShowing());
    AnyKeyboardViewBase miniKeyboard = mViewUnderTest.getMiniKeyboard();
    Assert.assertNotNull(miniKeyboard);
    Assert.assertNotNull(miniKeyboard.getKeyboard());
    Assert.assertEquals(20, miniKeyboard.getKeyboard().getKeys().size());
    // now moving back to the main keyboard - not quite yet
    ViewTestUtils.navigateFromTo(
        mViewUnderTest, new Point(10, threshold - 1), new Point(10, 1), 100, false, false);
    Assert.assertTrue(currentlyShownPopup.isShowing());

    ViewTestUtils.navigateFromTo(
        mViewUnderTest,
        new Point(10, 1),
        new Point(10, mViewUnderTest.getThemedKeyboardDimens().getNormalKeyHeight() + 10),
        100,
        false,
        false);
    Assert.assertFalse(currentlyShownPopup.isShowing());
  }

  @Test
  public void testSlideToExtensionKeyboardWhenDisabled() {
    final int threshold =
        ApplicationProvider.getApplicationContext()
            .getResources()
            .getDimensionPixelOffset(R.dimen.extension_keyboard_reveal_point);
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_extension_keyboard_enabled, false);
    sleep(1225);
    Assert.assertNull(
        Shadows.shadowOf((Application) ApplicationProvider.getApplicationContext())
            .getLatestPopupWindow());
    ViewTestUtils.navigateFromTo(
        mViewUnderTest, new Point(10, 10), new Point(10, threshold - 1), 200, true, false);
    Assert.assertNull(
        Shadows.shadowOf((Application) ApplicationProvider.getApplicationContext())
            .getLatestPopupWindow());

    ViewTestUtils.navigateFromTo(
        mViewUnderTest,
        new Point(10, threshold - 1),
        new Point(10, threshold - 1),
        50,
        true,
        false);

    Assert.assertNull(
        Shadows.shadowOf((Application) ApplicationProvider.getApplicationContext())
            .getLatestPopupWindow());
  }

  @Test
  public void testSlideToExtensionKeyboardWhenNotExceedingThreshold() {
    final int threshold =
        ApplicationProvider.getApplicationContext()
            .getResources()
            .getDimensionPixelOffset(R.dimen.extension_keyboard_reveal_point);
    sleep(1225);
    Assert.assertNull(
        Shadows.shadowOf((Application) ApplicationProvider.getApplicationContext())
            .getLatestPopupWindow());
    ViewTestUtils.navigateFromTo(
        mViewUnderTest, new Point(10, 10), new Point(10, threshold + 1), 200, true, false);
    Assert.assertNull(
        Shadows.shadowOf((Application) ApplicationProvider.getApplicationContext())
            .getLatestPopupWindow());

    ViewTestUtils.navigateFromTo(
        mViewUnderTest,
        new Point(10, threshold + 1),
        new Point(10, threshold + 1),
        50,
        true,
        false);

    Assert.assertNull(
        Shadows.shadowOf((Application) ApplicationProvider.getApplicationContext())
            .getLatestPopupWindow());
  }

  @Test
  public void testSwipeSpaceUpToUtilitiesKeyboardWithGestureTyping() {
    sleep(1225);
    Mockito.doReturn(true)
        .when(mMockKeyboardListener)
        .onGestureTypingInputStart(anyInt(), anyInt(), any(), anyLong());

    final AnyKeyboard.AnyKey key = findKey('a');
    ViewTestUtils.navigateFromTo(mViewUnderTest, key, key, 30, true, true);

    assertSwipeUpToUtilitiesKeyboard();
  }

  @Test
  public void testDoesNotReportGestureDoneWhenTwoFingersAreUsed() {
    sleep(1225);
    Mockito.doReturn(true)
        .when(mMockKeyboardListener)
        .onGestureTypingInputStart(anyInt(), anyInt(), any(), anyLong());

    final Point hPoint = getKeyCenterPoint(findKey('h'));
    final Point kPoint = getKeyCenterPoint(findKey('k'));
    final Point ePoint = getKeyCenterPoint(findKey('e'));

    ViewTestUtils.navigateFromTo(
        mViewUnderTest,
        Arrays.asList(
            new ViewTestUtils.Finger(hPoint, ePoint), new ViewTestUtils.Finger(kPoint, ePoint)),
        100,
        Arrays.asList(true, true),
        Arrays.asList(true, true));

    Mockito.verify(mMockKeyboardListener)
        .onGestureTypingInputStart(anyInt(), anyInt(), any(), anyLong());
    Mockito.verify(mMockKeyboardListener, Mockito.never())
        .onGestureTypingInput(anyInt(), anyInt(), anyLong());
    Mockito.verify(mMockKeyboardListener, Mockito.never()).onGestureTypingInputDone();
  }

  @Test
  public void testReportGestureDoneHappyPath() {
    sleep(1225);
    Mockito.doReturn(true)
        .when(mMockKeyboardListener)
        .onGestureTypingInputStart(anyInt(), anyInt(), any(), anyLong());

    ViewTestUtils.navigateFromTo(mViewUnderTest, findKey('h'), findKey('e'), 100, true, true);

    final InOrder inOrder = Mockito.inOrder(mMockKeyboardListener);
    inOrder
        .verify(mMockKeyboardListener)
        .onGestureTypingInputStart(anyInt(), anyInt(), any(), anyLong());
    inOrder
        .verify(mMockKeyboardListener, Mockito.atLeastOnce())
        .onGestureTypingInput(anyInt(), anyInt(), anyLong());
    inOrder.verify(mMockKeyboardListener).onGestureTypingInputDone();
  }

  @Test
  public void testSwipeUpToUtilitiesKeyboard() {
    sleep(1225);
    Mockito.doReturn(false)
        .when(mMockKeyboardListener)
        .onGestureTypingInputStart(anyInt(), anyInt(), any(), anyLong());

    final AnyKeyboard.AnyKey key = findKey('a');
    ViewTestUtils.navigateFromTo(mViewUnderTest, key, key, 30, true, true);

    assertSwipeUpToUtilitiesKeyboard();
  }

  private void assertSwipeUpToUtilitiesKeyboard() {
    // flinging up
    final Keyboard.Key spaceKey = findKey(' ');
    final Point upPoint = getKeyCenterPoint(spaceKey);
    upPoint.offset(0, -(mViewUnderTest.mSwipeYDistanceThreshold + 1));
    Assert.assertFalse(mViewUnderTest.areTouchesDisabled(null));
    ViewTestUtils.navigateFromTo(
        mViewUnderTest, getKeyCenterPoint(spaceKey), upPoint, 30, true, true);

    Mockito.verify(mMockKeyboardListener).onFirstDownKey(' ');
    Mockito.verify(mMockKeyboardListener).onSwipeUp();

    mViewUnderTest.openUtilityKeyboard();

    PopupWindow currentlyShownPopup =
        Shadows.shadowOf((Application) ApplicationProvider.getApplicationContext())
            .getLatestPopupWindow();
    Assert.assertNotNull(currentlyShownPopup);
    Assert.assertTrue(currentlyShownPopup.isShowing());
    AnyKeyboardViewBase miniKeyboard = mViewUnderTest.getMiniKeyboard();
    Assert.assertNotNull(miniKeyboard);
    Assert.assertNotNull(miniKeyboard.getKeyboard());
    Assert.assertEquals(21, miniKeyboard.getKeyboard().getKeys().size());

    // hiding
    mViewUnderTest.resetInputView();
    Assert.assertFalse(currentlyShownPopup.isShowing());

    Mockito.reset(mMockKeyboardListener);

    // doing it again
    ViewTestUtils.navigateFromTo(
        mViewUnderTest, getKeyCenterPoint(spaceKey), upPoint, 30, true, true);

    Mockito.verify(mMockKeyboardListener).onFirstDownKey(' ');
    Mockito.verify(mMockKeyboardListener).onSwipeUp();
  }

  @Test
  public void testQuickTextPopupHappyPath() {
    AnyKeyboard.AnyKey quickTextPopupKey = findKey(KeyCodes.QUICK_TEXT);
    Assert.assertNotNull(quickTextPopupKey);
    KeyDrawableStateProvider provider =
        new KeyDrawableStateProvider(
            com.anysoftkeyboard.api.R.attr.key_type_function,
            com.anysoftkeyboard.api.R.attr.key_type_action,
            com.anysoftkeyboard.api.R.attr.action_done,
            com.anysoftkeyboard.api.R.attr.action_search,
            com.anysoftkeyboard.api.R.attr.action_go);
    Assert.assertArrayEquals(
        provider.KEY_STATE_FUNCTIONAL_NORMAL, quickTextPopupKey.getCurrentDrawableState(provider));

    ViewTestUtils.navigateFromTo(
        mViewUnderTest, quickTextPopupKey, quickTextPopupKey, 400, true, false);
    Mockito.verify(mMockKeyboardListener)
        .onKey(
            eq(KeyCodes.QUICK_TEXT_POPUP),
            same(quickTextPopupKey),
            eq(0),
            Mockito.nullable(int[].class),
            eq(true));
  }

  @Test
  public void testLongPressEnter() throws Exception {
    AnyKeyboard.AnyKey enterKey = findKey(KeyCodes.ENTER);
    Assert.assertNotNull(enterKey);
    Assert.assertEquals(KeyCodes.ENTER, enterKey.getPrimaryCode());
    Assert.assertEquals(KeyCodes.SETTINGS, enterKey.longPressCode);

    ViewTestUtils.navigateFromTo(mViewUnderTest, enterKey, enterKey, 400, true, true);
    Mockito.verify(mMockKeyboardListener, Mockito.never())
        .onKey(
            eq(KeyCodes.ENTER),
            any(Keyboard.Key.class),
            Mockito.anyInt(),
            any(int[].class),
            Mockito.anyBoolean());
    InOrder inOrder = Mockito.inOrder(mMockKeyboardListener);
    inOrder.verify(mMockKeyboardListener).onPress(KeyCodes.ENTER);
    inOrder
        .verify(mMockKeyboardListener)
        .onKey(
            eq(KeyCodes.SETTINGS),
            same(enterKey),
            Mockito.anyInt(),
            Mockito.nullable(int[].class),
            Mockito.anyBoolean());
    inOrder.verify(mMockKeyboardListener).onLongPressDone(same(enterKey));
    inOrder.verifyNoMoreInteractions();
  }

  @Test
  public void testEdgeTouchLeftKeyA() {
    AnyKeyboard.AnyKey edgeKey = findKey('a');
    Assert.assertNotNull(edgeKey);
    Assert.assertEquals(EDGE_LEFT, edgeKey.edgeFlags);

    final Point edgeTouchPoint = new Point(0, edgeKey.y + 5);
    Assert.assertTrue(edgeKey.isInside(edgeTouchPoint.x, edgeTouchPoint.y));
    Assert.assertTrue(edgeTouchPoint.x < edgeKey.x);

    ViewTestUtils.navigateFromTo(mViewUnderTest, edgeTouchPoint, edgeTouchPoint, 40, true, true);
    Mockito.verify(mMockKeyboardListener)
        .onKey(eq((int) 'a'), same(edgeKey), eq(0), any(int[].class), eq(true));
  }

  @Test
  public void testEdgeTouchRightKeyL() {
    AnyKeyboard.AnyKey edgeKey = findKey('l');
    Assert.assertNotNull(edgeKey);
    Assert.assertEquals(EDGE_RIGHT, edgeKey.edgeFlags);

    final Point edgeTouchPoint =
        new Point(
            mViewUnderTest.getThemedKeyboardDimens().getKeyboardMaxWidth() - 1, edgeKey.y + 5);
    Assert.assertTrue(edgeKey.isInside(edgeTouchPoint.x, edgeTouchPoint.y));
    Assert.assertTrue(edgeTouchPoint.x > Keyboard.Key.getEndX(edgeKey) + edgeKey.gap);

    ViewTestUtils.navigateFromTo(mViewUnderTest, edgeTouchPoint, edgeTouchPoint, 40, true, true);
  }

  @Test
  public void testDoesNotAddExtraDrawIfAnimationsAreOff() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_tweak_animations_level, "none");
    ExtraDraw mockDraw1 = Mockito.mock(ExtraDraw.class);
    Mockito.doReturn(true).when(mockDraw1).onDraw(any(), any(), same(mViewUnderTest));

    Robolectric.getForegroundThreadScheduler().pause();
    Assert.assertFalse(Robolectric.getForegroundThreadScheduler().areAnyRunnable());
    mViewUnderTest.addExtraDraw(mockDraw1);

    Mockito.verify(mockDraw1, Mockito.never()).onDraw(any(), any(), any());

    Assert.assertEquals(0, Robolectric.getForegroundThreadScheduler().size());
  }

  @Test
  public void testDoesNotAddExtraDrawIfRtlWorkaround() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_workaround_disable_rtl_fix, false);
    ExtraDraw mockDraw1 = Mockito.mock(ExtraDraw.class);
    Mockito.doReturn(true).when(mockDraw1).onDraw(any(), any(), same(mViewUnderTest));

    Robolectric.getForegroundThreadScheduler().pause();
    Assert.assertFalse(Robolectric.getForegroundThreadScheduler().areAnyRunnable());
    mViewUnderTest.addExtraDraw(mockDraw1);

    Mockito.verify(mockDraw1, Mockito.never()).onDraw(any(), any(), any());

    Assert.assertEquals(0, Robolectric.getForegroundThreadScheduler().size());
  }

  @Test
  public void testExtraDrawMultiple() {
    ExtraDraw mockDraw1 = Mockito.mock(ExtraDraw.class);
    ExtraDraw mockDraw2 = Mockito.mock(ExtraDraw.class);
    Mockito.doReturn(true).when(mockDraw1).onDraw(any(), any(), same(mViewUnderTest));
    Mockito.doReturn(true).when(mockDraw2).onDraw(any(), any(), same(mViewUnderTest));

    Robolectric.getForegroundThreadScheduler().pause();
    Assert.assertFalse(Robolectric.getForegroundThreadScheduler().areAnyRunnable());
    mViewUnderTest.addExtraDraw(mockDraw1);
    mViewUnderTest.addExtraDraw(mockDraw2);

    Mockito.verify(mockDraw1, Mockito.never()).onDraw(any(), any(), same(mViewUnderTest));
    Mockito.verify(mockDraw2, Mockito.never()).onDraw(any(), any(), same(mViewUnderTest));

    Assert.assertTrue(Robolectric.getForegroundThreadScheduler().size() > 0);
    Robolectric.getForegroundThreadScheduler().advanceToLastPostedRunnable();
    mViewUnderTest.onDraw(Mockito.mock(Canvas.class));

    Mockito.verify(mockDraw1, Mockito.times(1)).onDraw(any(), any(), same(mViewUnderTest));
    Mockito.verify(mockDraw2, Mockito.times(1)).onDraw(any(), any(), same(mViewUnderTest));

    Assert.assertTrue(Robolectric.getForegroundThreadScheduler().size() > 0);
    Robolectric.getForegroundThreadScheduler().advanceToLastPostedRunnable();
    mViewUnderTest.onDraw(Mockito.mock(Canvas.class));

    Mockito.verify(mockDraw1, Mockito.times(2)).onDraw(any(), any(), same(mViewUnderTest));
    Mockito.verify(mockDraw2, Mockito.times(2)).onDraw(any(), any(), same(mViewUnderTest));

    Assert.assertTrue(Robolectric.getForegroundThreadScheduler().size() > 0);

    Mockito.doReturn(false).when(mockDraw1).onDraw(any(), any(), same(mViewUnderTest));

    Robolectric.getForegroundThreadScheduler().advanceToLastPostedRunnable();
    mViewUnderTest.onDraw(Mockito.mock(Canvas.class));

    Mockito.verify(mockDraw1, Mockito.times(3)).onDraw(any(), any(), same(mViewUnderTest));
    Mockito.verify(mockDraw2, Mockito.times(3)).onDraw(any(), any(), same(mViewUnderTest));

    Assert.assertTrue(Robolectric.getForegroundThreadScheduler().size() > 0);

    Robolectric.getForegroundThreadScheduler().advanceToLastPostedRunnable();
    mViewUnderTest.onDraw(Mockito.mock(Canvas.class));

    Mockito.verify(mockDraw1, Mockito.times(3)).onDraw(any(), any(), same(mViewUnderTest));
    Mockito.verify(mockDraw2, Mockito.times(4)).onDraw(any(), any(), same(mViewUnderTest));

    Assert.assertTrue(Robolectric.getForegroundThreadScheduler().size() > 0);

    Robolectric.getForegroundThreadScheduler().advanceToLastPostedRunnable();
    mViewUnderTest.onDraw(Mockito.mock(Canvas.class));

    Mockito.verify(mockDraw1, Mockito.times(3)).onDraw(any(), any(), same(mViewUnderTest));
    Mockito.verify(mockDraw2, Mockito.times(5)).onDraw(any(), any(), same(mViewUnderTest));

    Assert.assertTrue(Robolectric.getForegroundThreadScheduler().size() > 0);

    Mockito.doReturn(false).when(mockDraw2).onDraw(any(), any(), same(mViewUnderTest));

    Robolectric.getForegroundThreadScheduler().advanceToLastPostedRunnable();
    mViewUnderTest.onDraw(Mockito.mock(Canvas.class));

    Mockito.verify(mockDraw1, Mockito.times(3)).onDraw(any(), any(), same(mViewUnderTest));
    Mockito.verify(mockDraw2, Mockito.times(6)).onDraw(any(), any(), same(mViewUnderTest));

    Assert.assertFalse(Robolectric.getForegroundThreadScheduler().size() > 0);

    // adding another one
    ExtraDraw mockDraw3 = Mockito.mock(ExtraDraw.class);
    mViewUnderTest.addExtraDraw(mockDraw3);
    Assert.assertTrue(Robolectric.getForegroundThreadScheduler().size() > 0);
    Robolectric.getForegroundThreadScheduler().advanceToLastPostedRunnable();
    mViewUnderTest.onDraw(Mockito.mock(Canvas.class));

    Mockito.verify(mockDraw1, Mockito.times(3)).onDraw(any(), any(), same(mViewUnderTest));
    Mockito.verify(mockDraw2, Mockito.times(6)).onDraw(any(), any(), same(mViewUnderTest));
    Mockito.verify(mockDraw3, Mockito.times(1)).onDraw(any(), any(), same(mViewUnderTest));

    Assert.assertFalse(Robolectric.getForegroundThreadScheduler().size() > 0);
  }

  @Test
  public void testWithLongPressDeleteKeyOutput() {
    final AnyKeyboard.AnyKey key = findKey(KeyCodes.DELETE);
    key.longPressCode = KeyCodes.DELETE_WORD;

    ViewTestUtils.navigateFromTo(mViewUnderTest, key, key, 10, true, true);

    ArgumentCaptor<Integer> captor = ArgumentCaptor.forClass(Integer.class);
    Mockito.verify(mMockKeyboardListener)
        .onKey(
            captor.capture(), same(key), Mockito.anyInt(), any(int[].class), Mockito.anyBoolean());

    Assert.assertEquals(KeyCodes.DELETE, captor.getValue().intValue());

    Mockito.reset(mMockKeyboardListener);

    ViewTestUtils.navigateFromTo(mViewUnderTest, key, key, 1000, true, true);

    captor = ArgumentCaptor.forClass(Integer.class);
    Mockito.verify(mMockKeyboardListener, Mockito.times(16))
        .onKey(
            captor.capture(),
            same(key),
            Mockito.anyInt(),
            Mockito.nullable(int[].class),
            Mockito.anyBoolean());

    for (int valueIndex = 0; valueIndex < captor.getAllValues().size(); valueIndex++) {
      final int keyCode = captor.getAllValues().get(valueIndex);
      // the first onKey will be the regular keycode
      // then, the long-press timer will kick off and will
      // repeat the long-press keycode.
      if (valueIndex == 0) {
        Assert.assertEquals(KeyCodes.DELETE, keyCode);
      } else {
        Assert.assertEquals(KeyCodes.DELETE_WORD, keyCode);
      }
    }
  }

  @Test
  public void testWatermarkSetsBounds() {
    final int dimen =
        getApplicationContext().getResources().getDimensionPixelOffset(R.dimen.watermark_size);

    List<Drawable> watermarks =
        Arrays.asList(Mockito.mock(Drawable.class), Mockito.mock(Drawable.class));
    mViewUnderTest.setWatermark(watermarks);
    for (Drawable watermark : watermarks) {
      Mockito.verify(watermark).setBounds(0, 0, dimen, dimen);
    }
  }

  @Test
  public void testWatermarkDrawn() {
    List<Drawable> watermarks =
        Arrays.asList(Mockito.mock(Drawable.class), Mockito.mock(Drawable.class));
    mViewUnderTest.setWatermark(watermarks);

    final Canvas canvas = Mockito.mock(Canvas.class);
    mViewUnderTest.onDraw(canvas);

    for (Drawable watermark : watermarks) {
      Mockito.verify(watermark).draw(canvas);
    }

    final int dimen =
        getApplicationContext().getResources().getDimensionPixelOffset(R.dimen.watermark_size);
    final int margin =
        getApplicationContext().getResources().getDimensionPixelOffset(R.dimen.watermark_margin);
    final int y = mViewUnderTest.getHeight() - dimen - margin;
    final int x = 477; // location of the edge of the last key
    final InOrder inOrder = Mockito.inOrder(canvas);

    inOrder.verify(canvas).translate(x - dimen - margin, y);
    inOrder.verify(canvas).translate(-x + dimen + margin, -y);
    inOrder.verify(canvas).translate(x - dimen - dimen - margin - margin, y);
    inOrder.verify(canvas).translate(-x + dimen + dimen + margin + margin, -y);
  }

  @Test
  public void testSwipeDownWhenGestureTypingIsDisabled() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_gesture_typing, false);
    sleep(1225);
    Mockito.doReturn(false)
        .when(mMockKeyboardListener)
        .onGestureTypingInputStart(anyInt(), anyInt(), any(), anyLong());

    final AnyKeyboard.AnyKey topKey = requireFindKey('t');
    final AnyKeyboard.AnyKey bottomKey = requireFindKey('c');
    ViewTestUtils.navigateFromTo(mViewUnderTest, topKey, bottomKey, 100, true, true);

    Mockito.verify(mMockKeyboardListener).onSwipeDown();
  }

  @Test
  public void testSmallSwipeDownWhenGestureTypingIsEnabled() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_gesture_typing, true);
    sleep(1225);
    Mockito.doReturn(true)
        .when(mMockKeyboardListener)
        .onGestureTypingInputStart(anyInt(), anyInt(), any(), anyLong());

    final AnyKeyboard.AnyKey topKey = requireFindKey('t');
    final AnyKeyboard.AnyKey bottomKey = requireFindKey('c');
    ViewTestUtils.navigateFromTo(mViewUnderTest, topKey, bottomKey, 100, true, true);

    Mockito.verify(mMockKeyboardListener, Mockito.never()).onSwipeDown();
  }

  @Test
  public void testLargeSwipeDownWhenGestureTypingIsEnabled() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_gesture_typing, true);
    sleep(1225);
    Mockito.doReturn(true)
        .when(mMockKeyboardListener)
        .onGestureTypingInputStart(anyInt(), anyInt(), any(), anyLong());

    final AnyKeyboard.AnyKey topKey = requireFindKey('t');
    final var bottomPoint = getKeyCenterPoint(requireFindKey(' '));
    bottomPoint.offset(0, topKey.height);
    ViewTestUtils.navigateFromTo(
        mViewUnderTest, getKeyCenterPoint(topKey), bottomPoint, 100, true, true);

    Mockito.verify(mMockKeyboardListener).onSwipeDown();
  }

  @Test
  public void testTapInBottomPaddingDoesNotSwipeDown() {
    // simulates the colorized nav-bar bottom padding: touches entirely below the
    // keyboard must not be treated as swipe-down-to-hide.
    mViewUnderTest.setBottomOffset(300);
    final int keyboardHeight = mEnglishKeyboard.getHeight();
    final int x = mViewUnderTest.getThemedKeyboardDimens().getKeyboardMaxWidth() / 2;
    final int y = mViewUnderTest.getPaddingTop() + keyboardHeight + 100;

    final long downTime = 1000;
    MotionEvent down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0);
    mViewUnderTest.onTouchEvent(down);
    down.recycle();
    for (int i = 1; i <= 4; i++) {
      MotionEvent move =
          MotionEvent.obtain(downTime, downTime + i * 150, MotionEvent.ACTION_MOVE, x, y, 0);
      mViewUnderTest.onTouchEvent(move);
      move.recycle();
    }
    MotionEvent up = MotionEvent.obtain(downTime, downTime + 800, MotionEvent.ACTION_UP, x, y, 0);
    mViewUnderTest.onTouchEvent(up);
    up.recycle();

    Mockito.verify(mMockKeyboardListener, Mockito.never()).onSwipeDown();
  }

  @Test
  public void testSwipeDownFromKeyFiresOnlyOnce() {
    // a real swipe starting on a key and sliding into the bottom padding must
    // trigger swipe-down exactly once, no matter how many MOVE events follow.
    mViewUnderTest.setBottomOffset(300);
    final Point start = getKeyCenterPoint(requireFindKey('a'));
    final int endY = mViewUnderTest.getPaddingTop() + mEnglishKeyboard.getHeight() + 100;

    final long downTime = 2000;
    MotionEvent down =
        MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, start.x, start.y, 0);
    mViewUnderTest.onTouchEvent(down);
    down.recycle();
    // first move leaves the key quickly (cancels long-press), the rest linger
    // in the padding with no movement so no fling is detected.
    final long[] moveTimes = {downTime + 50, downTime + 200, downTime + 350, downTime + 500};
    for (long eventTime : moveTimes) {
      MotionEvent move =
          MotionEvent.obtain(downTime, eventTime, MotionEvent.ACTION_MOVE, start.x, endY, 0);
      mViewUnderTest.onTouchEvent(move);
      move.recycle();
    }
    MotionEvent up =
        MotionEvent.obtain(downTime, downTime + 800, MotionEvent.ACTION_UP, start.x, endY, 0);
    mViewUnderTest.onTouchEvent(up);
    up.recycle();

    Mockito.verify(mMockKeyboardListener, Mockito.times(1)).onSwipeDown();
  }

  @Test
  public void testStaticBoundaryCheckSlowTouch() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_trajectory_correction, true);
    AnyKeyboard.AnyKey gKey = findKey('g');
    AnyKeyboard.AnyKey hKey = findKey('h');
    int hCode = hKey.getCodeAtIndex(0, false);

    int startX = gKey.x + (gKey.width / 2);
    int startY = Keyboard.Key.getCenterY(gKey);

    // 11px past gKey boundary into hKey (beyond baseline 10px hysteresis)
    int endX = gKey.x + gKey.width + 11;
    int endY = Keyboard.Key.getCenterY(gKey);

    // Slow touch: 250ms duration (> 80ms threshold)
    MotionEvent down = MotionEvent.obtain(100, 100, MotionEvent.ACTION_DOWN, startX, startY, 0);
    mViewUnderTest.onTouchEvent(down);
    down.recycle();

    MotionEvent up = MotionEvent.obtain(100, 350, MotionEvent.ACTION_UP, endX, endY, 0);
    mViewUnderTest.onTouchEvent(up);
    up.recycle();

    // Slow touch beyond 10px hysteresis should transition to hKey
    Mockito.verify(mMockKeyboardListener).onKey(eq(hCode), same(hKey), anyInt(), any(), eq(true));
  }

  @Test
  public void testVelocityExpansionFastTap() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_trajectory_correction, true);
    AnyKeyboard.AnyKey gKey = findKey('g');
    int gCode = gKey.getCodeAtIndex(0, false);

    int startX = gKey.x + (gKey.width / 2);
    int startY = Keyboard.Key.getCenterY(gKey);

    // 12px past gKey boundary (beyond 10px baseline, but within 1.5x = 15px fast-tap threshold)
    int endX = gKey.x + gKey.width + 12;
    int endY = Keyboard.Key.getCenterY(gKey);

    // Fast tap: 40ms duration (<= 80ms threshold)
    MotionEvent down = MotionEvent.obtain(100, 100, MotionEvent.ACTION_DOWN, startX, startY, 0);
    mViewUnderTest.onTouchEvent(down);
    down.recycle();

    MotionEvent up = MotionEvent.obtain(100, 140, MotionEvent.ACTION_UP, endX, endY, 0);
    mViewUnderTest.onTouchEvent(up);
    up.recycle();

    // Expanded 15px velocity threshold snaps back to gKey
    Mockito.verify(mMockKeyboardListener).onKey(eq(gCode), same(gKey), anyInt(), any(), eq(true));
  }

  @Test
  public void testDownwardBiasFastTap() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_trajectory_correction, true);
    AnyKeyboard.AnyKey tKey = findKey('t');
    int tCode = tKey.getCodeAtIndex(0, false);

    int startX = Keyboard.Key.getCenterX(tKey);
    int startY = tKey.y + (tKey.height / 2);

    // 14px downward drift past tKey bottom boundary (within 1.5x * 1.2x = 18px downward threshold)
    int endX = startX;
    int endY = tKey.y + tKey.height + 14;

    // Fast tap with downward drift
    MotionEvent down = MotionEvent.obtain(100, 100, MotionEvent.ACTION_DOWN, startX, startY, 0);
    mViewUnderTest.onTouchEvent(down);
    down.recycle();

    MotionEvent up = MotionEvent.obtain(100, 140, MotionEvent.ACTION_UP, endX, endY, 0);
    mViewUnderTest.onTouchEvent(up);
    up.recycle();

    // Downward bias snaps back to tKey
    Mockito.verify(mMockKeyboardListener).onKey(eq(tCode), same(tKey), anyInt(), any(), eq(true));
  }

  @Test
  public void testFastTapSoftCoordinateBlending() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_trajectory_correction, true);
    AnyKeyboard.AnyKey gKey = findKey('g');
    AnyKeyboard.AnyKey hKey = findKey('h');
    int hCode = hKey.getCodeAtIndex(0, false);

    // Touch down near right border of gKey
    int startX = gKey.x + gKey.width - 2;
    int startY = Keyboard.Key.getCenterY(gKey);

    // Lift off 20px past gKey boundary into hKey (beyond 15px velocity threshold, so
    // isMinorMoveBounce is false)
    int endX = gKey.x + gKey.width + 20;
    int endY = Keyboard.Key.getCenterY(gKey);

    // Fast tap (40ms duration <= 80ms)
    MotionEvent down = MotionEvent.obtain(100, 100, MotionEvent.ACTION_DOWN, startX, startY, 0);
    mViewUnderTest.onTouchEvent(down);
    down.recycle();

    MotionEvent up = MotionEvent.obtain(100, 140, MotionEvent.ACTION_UP, endX, endY, 0);
    mViewUnderTest.onTouchEvent(up);
    up.recycle();

    // Soft blending (0.6 * startX + 0.4 * endX) resolves coordinate 7px into hKey, issuing hKey
    Mockito.verify(mMockKeyboardListener).onKey(eq(hCode), same(hKey), anyInt(), any(), eq(true));
  }

  @Test
  public void testTouchOffsetProviderShiftsMainViewOnlyAndDoesNotDoubleShiftForcedRelease() {
    final AnyKeyboard.AnyKey aKey = findKey('a');
    final AnyKeyboard.AnyKey sKey = findKey('s');
    final AnyKeyboard.AnyKey wKey = findKey('w');
    final int aCenterX = Keyboard.Key.getCenterX(aKey);
    final int aCenterY = Keyboard.Key.getCenterY(aKey);
    final int shiftX = Keyboard.Key.getCenterX(sKey) - aCenterX;

    mViewUnderTest.setTouchOffsetProvider(
        (rawX, rawY, outOffset) -> {
          outOffset[0] = shiftX;
          outOffset[1] = 0f;
        });

    // Pointer 0 presses at 'a' (shifted once to 's'); pointer 1 presses 'w' to force-release 0.
    MotionEvent down0 =
        MotionEvent.obtain(100, 100, MotionEvent.ACTION_DOWN, aCenterX, aCenterY, 0);
    mViewUnderTest.onTouchEvent(down0);
    down0.recycle();

    final int wCenterX = Keyboard.Key.getCenterX(wKey);
    final int wCenterY = Keyboard.Key.getCenterY(wKey);
    MotionEvent down1 =
        MotionEvent.obtain(
            100,
            120,
            MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
            2,
            new MotionEvent.PointerProperties[] {pointerProps(0), pointerProps(1)},
            new MotionEvent.PointerCoords[] {
              pointerCoords(aCenterX, aCenterY), pointerCoords(wCenterX, wCenterY)
            },
            0,
            0,
            1f,
            1f,
            0,
            0,
            0,
            0);
    mViewUnderTest.onTouchEvent(down1);
    down1.recycle();

    MotionEvent up1 =
        MotionEvent.obtain(
            100,
            140,
            MotionEvent.ACTION_POINTER_UP | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
            2,
            new MotionEvent.PointerProperties[] {pointerProps(0), pointerProps(1)},
            new MotionEvent.PointerCoords[] {
              pointerCoords(aCenterX, aCenterY), pointerCoords(wCenterX, wCenterY)
            },
            0,
            0,
            1f,
            1f,
            0,
            0,
            0,
            0);
    mViewUnderTest.onTouchEvent(up1);
    up1.recycle();

    // Pointer 0 must be force-released on 's' (not double-shifted onto 'd').
    Mockito.verify(mMockKeyboardListener)
        .onKey(eq((int) 's'), same(sKey), anyInt(), any(), eq(true));

    // Mini-keyboard detector must remain unaffected (no TouchOffsetProvider attached).
    mViewUnderTest.ensureMiniKeyboardInitialized();
    Assert.assertNull(mViewUnderTest.getMiniKeyboard().getKeyDetector().getTouchOffsetProvider());
  }

  private static MotionEvent.PointerProperties pointerProps(int id) {
    final MotionEvent.PointerProperties props = new MotionEvent.PointerProperties();
    props.id = id;
    return props;
  }

  private static MotionEvent.PointerCoords pointerCoords(float x, float y) {
    final MotionEvent.PointerCoords coords = new MotionEvent.PointerCoords();
    coords.x = x;
    coords.y = y;
    return coords;
  }
}
