package com.anysoftkeyboard.ui.settings;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;

import androidx.fragment.app.FragmentActivity;
import androidx.preference.CheckBoxPreference;
import androidx.preference.Preference;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.RobolectricFragmentTestCase;
import com.anysoftkeyboard.rx.TestRxSchedulers;
import com.anysoftkeyboard.test.SharedPrefsHelper;
import com.menny.android.anysoftkeyboard.R;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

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
  public void testCalibrationDetailsPreferenceIsEnabledWhenOffAndNavigatesToInspector() {
    AdditionalLanguageSettingsFragment fragment = startFragment();

    CheckBoxPreference calibrationPref =
        fragment.findPreference(fragment.getString(R.string.settings_key_touch_offset_calibration));
    Preference detailsPref =
        fragment.findPreference(
            fragment.getString(R.string.settings_key_touch_offset_calibration_details));
    Assert.assertNotNull(calibrationPref);
    Assert.assertNotNull(detailsPref);
    Assert.assertFalse(calibrationPref.isChecked());
    Assert.assertFalse(detailsPref.isPersistent());
    Assert.assertTrue(detailsPref.isEnabled());
    Assert.assertNull(fragment.findPreference("settings_key_reset_touch_offset_calibration"));

    final FragmentActivity activity = fragment.requireActivity();
    detailsPref.performClick();
    TestRxSchedulers.drainAllTasks();

    Assert.assertTrue(
        RobolectricFragmentTestCase.getCurrentFragmentFromActivity(activity)
            instanceof TouchOffsetInspectorFragment);
  }
}
