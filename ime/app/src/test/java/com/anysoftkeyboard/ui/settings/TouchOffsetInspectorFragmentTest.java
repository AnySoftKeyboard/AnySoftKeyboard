package com.anysoftkeyboard.ui.settings;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;

import android.text.Spanned;
import android.text.style.ImageSpan;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.RobolectricFragmentTestCase;
import com.anysoftkeyboard.keyboards.CondenseType;
import com.anysoftkeyboard.keyboards.Keyboard;
import com.anysoftkeyboard.keyboards.views.DemoAnyKeyboardView;
import com.anysoftkeyboard.rx.TestRxSchedulers;
import com.anysoftkeyboard.test.SharedPrefsHelper;
import com.anysoftkeyboard.touchoffset.android.TouchOffsetStorage;
import com.menny.android.anysoftkeyboard.R;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.shadows.ShadowToast;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class TouchOffsetInspectorFragmentTest
    extends RobolectricFragmentTestCase<TouchOffsetInspectorFragment> {

  @Override
  protected int getStartFragmentNavigationId() {
    return R.id.touchOffsetInspectorFragment;
  }

  private static float[] nonZeroState(float value) {
    final float[] state = new float[12];
    state[0] = value;
    state[6] = -value / 2f;
    return state;
  }

  @Test
  public void testEmptyStateWhenCalibrationDisabledAndEnabled() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_offset_calibration, false);
    TouchOffsetInspectorFragment disabledFragment = startFragment();
    View disabledView = disabledFragment.requireView();

    Assert.assertEquals(
        View.GONE, disabledView.findViewById(R.id.touch_offset_inspector_content).getVisibility());
    Assert.assertEquals(
        View.VISIBLE, disabledView.findViewById(R.id.touch_offset_inspector_empty).getVisibility());
    Assert.assertEquals(
        getApplicationContext().getString(R.string.touch_offset_inspector_empty_disabled),
        ((TextView) disabledView.findViewById(R.id.touch_offset_inspector_empty_message))
            .getText()
            .toString());

    // Seed only zeroed and malformed profiles; fragment still shows empty state with enabled hint.
    final TouchOffsetStorage storage = new TouchOffsetStorage(getApplicationContext());
    final Map<String, float[]> ignoredProfiles = new LinkedHashMap<>();
    ignoredProfiles.put("portrait:None", new float[12]);
    ignoredProfiles.put("bad_key", nonZeroState(4f));
    ignoredProfiles.put("portrait:UnknownType", nonZeroState(4f));
    storage.save(ignoredProfiles);

    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_offset_calibration, true);
    TouchOffsetInspectorFragment enabledFragment = startFragment();
    View enabledView = enabledFragment.requireView();

    Assert.assertEquals(
        View.GONE, enabledView.findViewById(R.id.touch_offset_inspector_content).getVisibility());
    Assert.assertEquals(
        View.VISIBLE, enabledView.findViewById(R.id.touch_offset_inspector_empty).getVisibility());
    Assert.assertEquals(
        getApplicationContext().getString(R.string.touch_offset_inspector_empty_enabled),
        ((TextView) enabledView.findViewById(R.id.touch_offset_inspector_empty_message))
            .getText()
            .toString());
    Assert.assertEquals(
        View.VISIBLE,
        enabledView.findViewById(R.id.touch_offset_inspector_explanation).getVisibility());
  }

  @Test
  public void testProfilePillsSortingSelectionAndPreviewSwitching() {
    final TouchOffsetStorage storage = new TouchOffsetStorage(getApplicationContext());
    final Map<String, float[]> profiles = new LinkedHashMap<>();
    profiles.put("landscape:CompactToRight", nonZeroState(5f));
    profiles.put("portrait:CompactToLeft", nonZeroState(4f));
    profiles.put("landscape:None", nonZeroState(3f));
    profiles.put("portrait:Split", nonZeroState(2f));
    profiles.put("portrait:None", nonZeroState(1f));
    profiles.put("portrait:CompactToRight", nonZeroState(6f));
    profiles.put("landscape:Split", new float[12]); // zeroed -> filtered out
    profiles.put("malformed", nonZeroState(7f)); // invalid -> ignored
    storage.save(profiles);

    final TouchOffsetInspectorFragment fragment = startFragment();
    final View root = fragment.requireView();
    Assert.assertEquals(
        View.VISIBLE, root.findViewById(R.id.touch_offset_inspector_content).getVisibility());
    Assert.assertEquals(
        View.GONE, root.findViewById(R.id.touch_offset_inspector_empty).getVisibility());
    Assert.assertEquals(
        View.VISIBLE, root.findViewById(R.id.touch_offset_inspector_explanation).getVisibility());

    final TextView legend = root.findViewById(R.id.touch_offset_inspector_legend);
    final CharSequence legendText = legend.getText();
    Assert.assertTrue(legendText.toString().contains("Where taps land (3× scale):"));
    Assert.assertTrue(legendText.toString().contains("Centered"));
    Assert.assertTrue(legendText.toString().contains("Small"));
    Assert.assertTrue(legendText.toString().contains("Medium"));
    Assert.assertTrue(legendText.toString().contains("High"));
    Assert.assertTrue(legendText instanceof Spanned);
    final ImageSpan[] dots =
        ((Spanned) legendText).getSpans(0, legendText.length(), ImageSpan.class);
    Assert.assertEquals(4, dots.length);

    final LinearLayout pills = root.findViewById(R.id.touch_offset_profile_pills);
    Assert.assertEquals(6, pills.getChildCount());
    final String[] expectedLabels = {
      "Portrait • Full",
      "Portrait • Split",
      "Portrait • Left",
      "Portrait • Right",
      "Landscape • Full",
      "Landscape • Right"
    };
    for (int i = 0; i < expectedLabels.length; i++) {
      final Button pill = (Button) pills.getChildAt(i);
      Assert.assertEquals(expectedLabels[i], pill.getText().toString());
      Assert.assertEquals(i == 0, pill.isSelected());
    }

    final DemoAnyKeyboardView demoView = root.findViewById(R.id.demo_keyboard_view);
    Assert.assertNotNull(demoView.getKeyboard());
    Assert.assertEquals(CondenseType.None, demoView.getKeyboard().getCondenseType());
    final int portraitWidth = demoView.getKeyboard().getMinWidth();

    // Switch to Portrait • Split.
    pills.getChildAt(1).performClick();
    Assert.assertFalse(pills.getChildAt(0).isSelected());
    Assert.assertTrue(pills.getChildAt(1).isSelected());
    Assert.assertEquals(CondenseType.Split, demoView.getKeyboard().getCondenseType());

    // Switch to Portrait • Left.
    pills.getChildAt(2).performClick();
    Assert.assertEquals(CondenseType.CompactToLeft, demoView.getKeyboard().getCondenseType());

    // Switch to Landscape • Full -> wider landscape KeyboardDimens applied on portrait screen.
    pills.getChildAt(4).performClick();
    Assert.assertEquals(CondenseType.None, demoView.getKeyboard().getCondenseType());
    Assert.assertTrue(demoView.getKeyboard().getMinWidth() > portraitWidth);
  }

  @Test
  public void testResetSingleProfileUpdatesPillsAndTransitionsToEmpty() {
    final TouchOffsetStorage storage = new TouchOffsetStorage(getApplicationContext());
    final Map<String, float[]> profiles = new LinkedHashMap<>();
    profiles.put("portrait:None", nonZeroState(2f));
    profiles.put("portrait:Split", nonZeroState(4f));
    storage.save(profiles);

    final TouchOffsetInspectorFragment fragment = startFragment();
    final View root = fragment.requireView();
    final LinearLayout pills = root.findViewById(R.id.touch_offset_profile_pills);
    Assert.assertEquals(2, pills.getChildCount());

    // Select Portrait • Split and reset just that profile.
    pills.getChildAt(1).performClick();
    ShadowToast.reset();
    root.findViewById(R.id.touch_offset_reset_profile_button).performClick();
    TestRxSchedulers.drainAllTasks();

    Assert.assertEquals(1, ShadowToast.shownToastCount());
    Assert.assertEquals(
        getApplicationContext().getString(R.string.touch_offset_calibration_reset_profile_toast),
        ShadowToast.getTextOfLatestToast());
    Assert.assertEquals(java.util.Collections.singleton("portrait:None"), storage.load().keySet());
    Assert.assertEquals(1, pills.getChildCount());
    Assert.assertEquals("Portrait • Full", ((Button) pills.getChildAt(0)).getText().toString());
    Assert.assertTrue(pills.getChildAt(0).isSelected());

    // Reset the last remaining profile -> transitions to empty state.
    root.findViewById(R.id.touch_offset_reset_profile_button).performClick();
    TestRxSchedulers.drainAllTasks();

    Assert.assertTrue(storage.load().isEmpty());
    Assert.assertEquals(
        View.GONE, root.findViewById(R.id.touch_offset_inspector_content).getVisibility());
    Assert.assertEquals(
        View.VISIBLE, root.findViewById(R.id.touch_offset_inspector_empty).getVisibility());
  }

  @Test
  public void testResetAllClearsAllProfilesAndShowsEmptyState() {
    final TouchOffsetStorage storage = new TouchOffsetStorage(getApplicationContext());
    final Map<String, float[]> profiles = new LinkedHashMap<>();
    profiles.put("portrait:None", nonZeroState(2f));
    profiles.put("landscape:Split", nonZeroState(4f));
    storage.save(profiles);

    final TouchOffsetInspectorFragment fragment = startFragment();
    final View root = fragment.requireView();
    Assert.assertEquals(
        View.VISIBLE, root.findViewById(R.id.touch_offset_inspector_content).getVisibility());

    ShadowToast.reset();
    root.findViewById(R.id.touch_offset_reset_all_button).performClick();
    TestRxSchedulers.drainAllTasks();

    Assert.assertTrue(storage.load().isEmpty());
    Assert.assertEquals(1, ShadowToast.shownToastCount());
    Assert.assertEquals(
        getApplicationContext().getString(R.string.touch_offset_calibration_reset_toast),
        ShadowToast.getTextOfLatestToast());
    Assert.assertEquals(
        View.GONE, root.findViewById(R.id.touch_offset_inspector_content).getVisibility());
    Assert.assertEquals(
        View.VISIBLE, root.findViewById(R.id.touch_offset_inspector_empty).getVisibility());
  }

  @Test
  public void testReloadsProfilesWhenResumedAfterEmptyState() {
    final TouchOffsetInspectorFragment fragment = startFragment();
    final View root = fragment.requireView();
    Assert.assertEquals(
        View.GONE, root.findViewById(R.id.touch_offset_inspector_content).getVisibility());
    Assert.assertEquals(
        View.VISIBLE, root.findViewById(R.id.touch_offset_inspector_empty).getVisibility());

    // Simulate switching to another app, learning/saving a profile, and returning to the fragment.
    getActivityController().pause().stop();
    ensureAllScheduledJobsAreDone();

    final TouchOffsetStorage storage = new TouchOffsetStorage(getApplicationContext());
    final Map<String, float[]> profiles = new LinkedHashMap<>();
    profiles.put("portrait:None", nonZeroState(3f));
    storage.save(profiles);

    getActivityController().start().resume();
    ensureAllScheduledJobsAreDone();

    Assert.assertEquals(
        View.VISIBLE, root.findViewById(R.id.touch_offset_inspector_content).getVisibility());
    Assert.assertEquals(
        View.GONE, root.findViewById(R.id.touch_offset_inspector_empty).getVisibility());
    final LinearLayout pills = root.findViewById(R.id.touch_offset_profile_pills);
    Assert.assertEquals(1, pills.getChildCount());
    Assert.assertEquals("Portrait • Full", ((Button) pills.getChildAt(0)).getText().toString());
  }

  @Test
  public void testDemoPreviewAnimatesFromZeroToOneHoldsAndLoops() {
    final TouchOffsetStorage storage = new TouchOffsetStorage(getApplicationContext());
    storage.save(java.util.Collections.singletonMap("portrait:None", nonZeroState(3f)));

    final TouchOffsetInspectorFragment fragment = startFragment();
    final DemoAnyKeyboardView demoView =
        fragment.requireView().findViewById(R.id.demo_keyboard_view);

    // Reset cycle cleanly by selecting the pill and inspecting exact PAUSED looper progression.
    fragment
        .requireView()
        .findViewById(R.id.touch_offset_profile_pills)
        .getTouchables()
        .get(0)
        .performClick();
    Assert.assertEquals(0f, demoView.getTouchOffsetOverlayProgress(), 0f);

    // Still at 0f during the 300ms pause.
    TestRxSchedulers.foregroundAdvanceBy(250);
    Assert.assertEquals(0f, demoView.getTouchOffsetOverlayProgress(), 0f);

    // Cross 300ms pause and advance 1000ms into 2000ms ease-out growth -> > 0.5 and < 1.0.
    TestRxSchedulers.foregroundAdvanceBy(1050);
    final float midProgress = demoView.getTouchOffsetOverlayProgress();
    Assert.assertTrue(
        "Expected mid-animation ease-out > 0.5, was " + midProgress, midProgress > 0.5f);
    Assert.assertTrue("Expected mid-animation < 1.0, was " + midProgress, midProgress < 1f);

    // Finish remaining 1000ms of growth -> reaches 1f and holds for 5000ms.
    TestRxSchedulers.foregroundAdvanceBy(1000);
    Assert.assertEquals(1f, demoView.getTouchOffsetOverlayProgress(), 0f);

    TestRxSchedulers.foregroundAdvanceBy(4900);
    Assert.assertEquals(1f, demoView.getTouchOffsetOverlayProgress(), 0f);

    // At 5000ms hold completion, resets back to 0f and starts next cycle.
    TestRxSchedulers.foregroundAdvanceBy(150);
    Assert.assertEquals(0f, demoView.getTouchOffsetOverlayProgress(), 0f);
  }

  @Test
  public void testProfileSwitchingPreservesScaleAndDoesNotClipLandscapeKeyboard() {
    final TouchOffsetStorage storage = new TouchOffsetStorage(getApplicationContext());
    final Map<String, float[]> profiles = new LinkedHashMap<>();
    profiles.put("portrait:None", nonZeroState(2f));
    profiles.put("landscape:None", nonZeroState(4f));
    storage.save(profiles);

    final TouchOffsetInspectorFragment fragment = startFragment();
    final View root = fragment.requireView();
    final LinearLayout pills = root.findViewById(R.id.touch_offset_profile_pills);
    final DemoAnyKeyboardView demoView = root.findViewById(R.id.demo_keyboard_view);

    final int containerWidth = 300;
    layoutInspectorRoot(root, containerWidth);

    final int initialThemedMaxWidth = demoView.getThemedKeyboardDimens().getKeyboardMaxWidth();
    final int portraitMinWidth = demoView.getKeyboard().getMinWidth();
    final int portraitMeasuredWidth = demoView.getMeasuredWidth();
    final int portraitMeasuredHeight = demoView.getMeasuredHeight();
    final float portraitScale = demoView.getKeyboardScale();
    assertKeysFitInsideView(demoView);

    // Switch to Landscape • Full: keyboard must fit within the container without right clipping.
    pills.getChildAt(1).performClick();
    layoutInspectorRoot(root, containerWidth);

    Assert.assertEquals(
        initialThemedMaxWidth, demoView.getThemedKeyboardDimens().getKeyboardMaxWidth());
    final int landscapeMinWidth = demoView.getKeyboard().getMinWidth();
    Assert.assertTrue(landscapeMinWidth > portraitMinWidth);
    final int landscapeMeasuredWidth = demoView.getMeasuredWidth();
    final int landscapeMeasuredHeight = demoView.getMeasuredHeight();
    final float landscapeScale = demoView.getKeyboardScale();
    Assert.assertTrue(landscapeMeasuredWidth <= containerWidth);
    assertKeysFitInsideView(demoView);

    // Repeatedly switch Portrait <-> Landscape and confirm dimensions and scale never shrink.
    for (int cycle = 0; cycle < 3; cycle++) {
      pills.getChildAt(0).performClick();
      layoutInspectorRoot(root, containerWidth);
      Assert.assertEquals(
          initialThemedMaxWidth, demoView.getThemedKeyboardDimens().getKeyboardMaxWidth());
      Assert.assertEquals(portraitMinWidth, demoView.getKeyboard().getMinWidth());
      Assert.assertEquals(portraitMeasuredWidth, demoView.getMeasuredWidth());
      Assert.assertEquals(portraitMeasuredHeight, demoView.getMeasuredHeight());
      Assert.assertEquals(portraitScale, demoView.getKeyboardScale(), 0.0001f);
      assertKeysFitInsideView(demoView);

      pills.getChildAt(1).performClick();
      layoutInspectorRoot(root, containerWidth);
      Assert.assertEquals(
          initialThemedMaxWidth, demoView.getThemedKeyboardDimens().getKeyboardMaxWidth());
      Assert.assertEquals(landscapeMinWidth, demoView.getKeyboard().getMinWidth());
      Assert.assertEquals(landscapeMeasuredWidth, demoView.getMeasuredWidth());
      Assert.assertEquals(landscapeMeasuredHeight, demoView.getMeasuredHeight());
      Assert.assertEquals(landscapeScale, demoView.getKeyboardScale(), 0.0001f);
      assertKeysFitInsideView(demoView);
    }
  }

  private static void layoutInspectorRoot(View root, int containerWidth) {
    root.measure(
        View.MeasureSpec.makeMeasureSpec(containerWidth, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
    root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
  }

  private static void assertKeysFitInsideView(DemoAnyKeyboardView demoView) {
    Assert.assertTrue(demoView.getWidth() > 0);
    Assert.assertTrue(demoView.getHeight() > 0);
    final float scale = demoView.getKeyboardScale();
    final int paddingLeft = demoView.getPaddingLeft();
    for (Keyboard.Key key : demoView.getKeyboard().getKeys()) {
      final float drawnEndX = (Keyboard.Key.getEndX(key) + paddingLeft) * scale;
      Assert.assertTrue(
          "Key clipped on right: drawnEndX=" + drawnEndX + " viewWidth=" + demoView.getWidth(),
          drawnEndX <= demoView.getWidth() + 0.5f);
    }
  }
}
