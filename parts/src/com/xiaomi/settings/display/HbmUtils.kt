/*
 * Copyright (C) 2026 Paranoid Android
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.display

import android.content.Context
import android.content.Intent
import android.os.UserHandle
import android.util.Log
import androidx.preference.PreferenceManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets

object HbmUtils {
    private const val TAG = "XiaomiHbmUtils"

    const val PREF_HBM = "hbm_enable"
    const val PREF_AUTO_HBM = "auto_hbm_enable"
    const val PREF_AUTO_HBM_THRESHOLD = "auto_hbm_threshold"
    const val DEFAULT_LUX_THRESHOLD = 20000

    private const val DISP_PARAM_NODE =
        "/sys/devices/virtual/mi_display/disp_feature/disp-DSI-0/disp_param"
    private const val HBM_ON = "1 1"
    private const val HBM_OFF = "1 0"

    private val ioScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    fun isHbmSupported(): Boolean = File(DISP_PARAM_NODE).exists()

    fun isHbmEnabled(): Boolean {
        val file = File(DISP_PARAM_NODE)
        if (!file.exists()) return false
        return try {
            file.useLines { lines ->
                lines.firstOrNull { it.contains("hbm[01]:") }
                    ?.substringAfter(":")
                    ?.trim() == "1"
            }
        } catch (e: IOException) {
            Log.e(TAG, "Failed to read HBM state from $DISP_PARAM_NODE", e)
            false
        }
    }

    fun setHbmEnabled(enabled: Boolean): Boolean {
        val file = File(DISP_PARAM_NODE)
        if (!file.exists()) return false
        val value = if (enabled) HBM_ON else HBM_OFF
        return try {
            FileOutputStream(file).use { fos ->
                fos.write(value.toByteArray(StandardCharsets.UTF_8))
                fos.flush()
            }
            Log.d(TAG, "Wrote '$value' to $DISP_PARAM_NODE")
            true
        } catch (e: IOException) {
            Log.e(TAG, "Failed to write '$value' to $DISP_PARAM_NODE", e)
            false
        }
    }

    fun setHbmEnabledAsync(enabled: Boolean) {
        ioScope.launch {
            setHbmEnabled(enabled)
        }
    }

    fun isAutoHbmEnabled(context: Context): Boolean =
        PreferenceManager.getDefaultSharedPreferences(context)
            .getBoolean(PREF_AUTO_HBM, false)

    fun getAutoHbmThreshold(context: Context): Int =
        PreferenceManager.getDefaultSharedPreferences(context)
            .getInt(PREF_AUTO_HBM_THRESHOLD, DEFAULT_LUX_THRESHOLD)

    fun updateAutoHbmService(context: Context, enabled: Boolean = isAutoHbmEnabled(context)) {
        val intent = Intent(context, AutoHbmService::class.java)
        if (enabled && isHbmSupported()) {
            context.startServiceAsUser(intent, UserHandle.CURRENT)
        } else {
            context.stopServiceAsUser(intent, UserHandle.CURRENT)
        }
    }
}
