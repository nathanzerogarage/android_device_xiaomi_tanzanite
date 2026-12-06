/*
 * Copyright (C) 2026 Paranoid Android
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.display

import android.os.Bundle
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat
import com.android.settingslib.widget.MainSwitchPreference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import com.android.settingslib.widget.SliderPreference
import com.xiaomi.settings.R
import kotlin.math.roundToInt

class HbmFragment : SettingsBasePreferenceFragment(),
    Preference.OnPreferenceChangeListener {

    private var mMainSwitch: MainSwitchPreference? = null
    private var mAutoHbmSwitch: SwitchPreferenceCompat? = null
    private var mThresholdPref: SliderPreference? = null

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.hbm_settings, rootKey)

        val supported = HbmUtils.isHbmSupported()

        mMainSwitch = findPreference<MainSwitchPreference>(HbmUtils.PREF_HBM)?.apply {
            isEnabled = supported
            isChecked = supported && HbmUtils.isHbmEnabled()
            onPreferenceChangeListener = this@HbmFragment
        }

        mAutoHbmSwitch = findPreference<SwitchPreferenceCompat>(HbmUtils.PREF_AUTO_HBM)?.apply {
            isEnabled = supported
            onPreferenceChangeListener = this@HbmFragment
        }

        mThresholdPref = findPreference<SliderPreference>(HbmUtils.PREF_AUTO_HBM_THRESHOLD)?.apply {
            isEnabled = supported
            onPreferenceChangeListener = this@HbmFragment
        }
        mThresholdPref?.let { updateThresholdSummary(it.value) }
    }

    override fun onResume() {
        super.onResume()
        if (HbmUtils.isHbmSupported()) {
            mMainSwitch?.isChecked = HbmUtils.isHbmEnabled()
        }
    }

    override fun onPreferenceChange(preference: Preference, newValue: Any): Boolean {
        when (preference) {
            mMainSwitch -> {
                HbmUtils.setHbmEnabledAsync(newValue as Boolean)
            }
            mAutoHbmSwitch -> {
                HbmUtils.updateAutoHbmService(requireContext(), newValue as Boolean)
            }
            mThresholdPref -> {
                updateThresholdSummary(newValue as Int)
            }
        }
        return true
    }

    private fun updateThresholdSummary(lux: Int) {
        val offLux = (lux * 0.75f).roundToInt()
        mThresholdPref?.title = getString(R.string.hbm_threshold_title, lux)
        mThresholdPref?.summary = getString(R.string.hbm_threshold_summary, lux, offLux)
    }

    override fun onDestroyView() {
        mMainSwitch?.onPreferenceChangeListener = null
        mAutoHbmSwitch?.onPreferenceChangeListener = null
        mThresholdPref?.onPreferenceChangeListener = null
        mMainSwitch = null
        mAutoHbmSwitch = null
        mThresholdPref = null
        super.onDestroyView()
    }
}
