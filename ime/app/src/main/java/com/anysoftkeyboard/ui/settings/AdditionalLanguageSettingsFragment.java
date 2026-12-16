/*
 * Copyright (c) 2013 Menny Even-Danan
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.anysoftkeyboard.ui.settings;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.Navigation;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import com.anysoftkeyboard.rx.GenericOnError;
import com.anysoftkeyboard.rx.RxSchedulers;
import com.anysoftkeyboard.touchoffset.android.TouchOffsetPersistence;
import com.menny.android.anysoftkeyboard.AnyApplication;
import com.menny.android.anysoftkeyboard.R;
import io.reactivex.disposables.CompositeDisposable;
import net.evendanan.pixel.UiUtils;

public class AdditionalLanguageSettingsFragment extends PreferenceFragmentCompat
    implements Preference.OnPreferenceClickListener {

  @NonNull private final CompositeDisposable mDisposable = new CompositeDisposable();

  @Override
  public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
    addPreferencesFromResource(R.xml.prefs_addtional_language_prefs);
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    super.onViewCreated(view, savedInstanceState);
    findPreference(getString(R.string.tweaks_group_key)).setOnPreferenceClickListener(this);
    findPreference(getString(R.string.settings_key_reset_touch_offset_calibration))
        .setOnPreferenceClickListener(this);
  }

  @Override
  public void onStart() {
    super.onStart();
    UiUtils.setActivityTitle(this, R.string.language_tweaks_settings_tile);
  }

  @Override
  public boolean onPreferenceClick(Preference preference) {
    final String key = preference.getKey();
    if (key.equals(getString(R.string.tweaks_group_key))) {
      Navigation.findNavController(requireView())
          .navigate(
              AdditionalLanguageSettingsFragmentDirections
                  .actionAdditionalLanguageSettingsFragmentToLanguageTweaksFragment());
      return true;
    } else if (key.equals(getString(R.string.settings_key_reset_touch_offset_calibration))) {
      mDisposable.add(
          TouchOffsetPersistence.resetPersistedProfiles(
                  requireContext(), AnyApplication.prefs(requireContext()))
              .observeOn(RxSchedulers.mainThread())
              .subscribe(
                  () -> {
                    if (isAdded() && getContext() != null) {
                      Toast.makeText(
                              requireContext(),
                              R.string.touch_offset_calibration_reset_toast,
                              Toast.LENGTH_SHORT)
                          .show();
                    }
                  },
                  GenericOnError.onError("settings_key_reset_touch_offset_calibration")));
      return true;
    }
    return false;
  }

  @Override
  public void onDestroy() {
    mDisposable.dispose();
    super.onDestroy();
  }
}
