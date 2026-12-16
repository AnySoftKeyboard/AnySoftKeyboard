package com.anysoftkeyboard.ui.settings;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;

import androidx.preference.CheckBoxPreference;
import androidx.preference.Preference;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.RobolectricFragmentTestCase;
import com.anysoftkeyboard.keyboards.AnyKeyboard;
import com.anysoftkeyboard.keyboards.Keyboard;
import com.anysoftkeyboard.keyboards.views.AnyKeyboardView;
import com.anysoftkeyboard.rx.TestRxSchedulers;
import com.anysoftkeyboard.test.SharedPrefsHelper;
import com.anysoftkeyboard.touchoffset.TouchOffsetCalibrator;
import com.anysoftkeyboard.touchoffset.android.TouchOffsetStorage;
import com.menny.android.anysoftkeyboard.AnyApplication;
import com.menny.android.anysoftkeyboard.R;
import java.util.Collections;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.shadows.ShadowToast;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class AdditionalLanguageSettingsFragmentTest
    extends RobolectricFragmentTestCase<AdditionalLanguageSettingsFragment> {
  @Override
  protected int getStartFragmentNavigationId() {
    return R.id.additionalLanguageSettingsFragment;
  }

  @Test
  public void testContainsTouchTrajectoryAndTouchOffsetCalibrationToggles() {
    AdditionalLanguageSettingsFragment fragment = startFragment();

    CheckBoxPreference trajectoryPref =
        fragment.findPreference(
            fragment.getString(R.string.settings_key_touch_trajectory_correction));
    Assert.assertNotNull(trajectoryPref);
    Assert.assertTrue(trajectoryPref.isPersistent());
    Assert.assertTrue(trajectoryPref.isChecked());

    CheckBoxPreference calibrationPref =
        fragment.findPreference(fragment.getString(R.string.settings_key_touch_offset_calibration));
    Assert.assertNotNull(calibrationPref);
    Assert.assertTrue(calibrationPref.isPersistent());
    Assert.assertFalse(calibrationPref.isChecked());
  }

  @Test
  public void testTouchOffsetCalibrationIsIndependentOfTouchTrajectoryCorrection() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_touch_trajectory_correction, false);
    AdditionalLanguageSettingsFragment fragment = startFragment();

    CheckBoxPreference trajectoryPref =
        fragment.findPreference(
            fragment.getString(R.string.settings_key_touch_trajectory_correction));
    CheckBoxPreference calibrationPref =
        fragment.findPreference(fragment.getString(R.string.settings_key_touch_offset_calibration));
    Assert.assertNotNull(trajectoryPref);
    Assert.assertNotNull(calibrationPref);
    Assert.assertFalse(trajectoryPref.isChecked());
    Assert.assertTrue(calibrationPref.isEnabled());

    calibrationPref.performClick();
    Assert.assertTrue(
        SharedPrefsHelper.getPrefValue(R.string.settings_key_touch_offset_calibration, false));
    Assert.assertFalse(
        getApplicationContext()
            .getResources()
            .getBoolean(R.bool.settings_default_touch_offset_calibration));
  }

  @Test
  public void testResetPreferenceDependsOnCalibrationToggleAndClearsPersistedData() {
    AdditionalLanguageSettingsFragment fragment = startFragment();

    CheckBoxPreference calibrationPref =
        fragment.findPreference(fragment.getString(R.string.settings_key_touch_offset_calibration));
    Preference resetPref =
        fragment.findPreference(
            fragment.getString(R.string.settings_key_reset_touch_offset_calibration));
    Assert.assertNotNull(calibrationPref);
    Assert.assertNotNull(resetPref);
    Assert.assertFalse(calibrationPref.isChecked());
    Assert.assertFalse(resetPref.isEnabled());

    calibrationPref.performClick();
    Assert.assertTrue(calibrationPref.isChecked());
    Assert.assertTrue(resetPref.isEnabled());

    // Seed persisted profiles and attach a live AnyKeyboardView with active calibration.
    final TouchOffsetStorage storage = new TouchOffsetStorage(getApplicationContext());
    final float[] nonZeroState = new float[12];
    nonZeroState[0] = -4f;
    storage.save(
        Collections.singletonMap(
            "portrait:alphabet:mode_" + Keyboard.KEYBOARD_ROW_MODE_NORMAL + ":condense_None",
            nonZeroState));

    final AnyKeyboardView view = new AnyKeyboardView(getApplicationContext(), null);
    view.setKeyboardTheme(
        AnyApplication.getKeyboardThemeFactory(getApplicationContext()).getEnabledAddOn());
    final AnyKeyboard keyboard =
        AnyApplication.getKeyboardFactory(getApplicationContext())
            .getEnabledAddOn()
            .createKeyboard(Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    keyboard.loadKeyboard(view.getThemedKeyboardDimens());
    view.setKeyboard(keyboard, "en", "123");
    TestRxSchedulers.drainAllTasks();

    final TouchOffsetCalibrator calibrator = view.getTouchOffsetCalibrator();
    final float[] beforeReset = new float[2];
    calibrator.getOffset(10f, 10f, beforeReset);
    Assert.assertTrue(beforeReset[0] < -1f);

    ShadowToast.reset();
    resetPref.performClick();
    TestRxSchedulers.drainAllTasks();

    Assert.assertTrue(storage.load().isEmpty());
    final float[] afterReset = new float[2];
    calibrator.getOffset(10f, 10f, afterReset);
    Assert.assertEquals(0f, afterReset[0], 0f);
    Assert.assertEquals(1, ShadowToast.shownToastCount());
    Assert.assertEquals(
        getApplicationContext().getString(R.string.touch_offset_calibration_reset_toast),
        ShadowToast.getTextOfLatestToast());

    view.onViewNotRequired();
  }
}
