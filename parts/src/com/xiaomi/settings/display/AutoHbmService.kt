/*
 * Copyright (C) 2026 Paranoid Android
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.display

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log

class AutoHbmService : Service(), SensorEventListener {

    companion object {
        private const val TAG = "AutoHbmService"
        private const val DISABLE_DELAY_MS = 3000L
        private const val HYSTERESIS_RATIO = 0.75f
    }

    private lateinit var mSensorManager: SensorManager
    private var mLightSensor: Sensor? = null
    private val mHandler = Handler(Looper.getMainLooper())

    private var mSensorRegistered = false
    private var mAutoHbmActive = false
    private var mDisablePending = false

    private val mDisableHbmRunnable = Runnable {
        mDisablePending = false
        if (mAutoHbmActive) {
            mAutoHbmActive = false
            HbmUtils.setHbmEnabledAsync(false)
            Log.d(TAG, "Auto HBM disabled after hysteresis delay")
        }
    }

    private val mScreenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> registerLightSensor()
                Intent.ACTION_SCREEN_OFF -> {
                    unregisterLightSensor()
                    cancelDisableRunnable()
                    if (mAutoHbmActive || HbmUtils.isHbmEnabled()) {
                        mAutoHbmActive = false
                        HbmUtils.setHbmEnabledAsync(false)
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        mSensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        mLightSensor = mSensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        registerReceiver(mScreenStateReceiver, filter)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!HbmUtils.isHbmSupported() || !HbmUtils.isAutoHbmEnabled(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (pm?.isInteractive == true) {
            registerLightSensor()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        unregisterLightSensor()
        cancelDisableRunnable()
        try {
            unregisterReceiver(mScreenStateReceiver)
        } catch (_: IllegalArgumentException) {
        }
        if (mAutoHbmActive) {
            mAutoHbmActive = false
            HbmUtils.setHbmEnabledAsync(false)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_LIGHT) return
        val lux = event.values[0]
        val onThreshold = HbmUtils.getAutoHbmThreshold(this).toFloat()
        val offThreshold = onThreshold * HYSTERESIS_RATIO

        if (lux >= onThreshold) {
            cancelDisableRunnable()
            if (!mAutoHbmActive) {
                mAutoHbmActive = true
                HbmUtils.setHbmEnabledAsync(true)
                Log.d(TAG, "Auto HBM enabled at $lux lux (threshold=$onThreshold)")
            }
        } else if (lux < offThreshold && mAutoHbmActive && !mDisablePending) {
            mDisablePending = true
            mHandler.postDelayed(mDisableHbmRunnable, DISABLE_DELAY_MS)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op
    }

    private fun registerLightSensor() {
        val sensor = mLightSensor ?: return
        if (!mSensorRegistered) {
            mSensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)
            mSensorRegistered = true
        }
    }

    private fun unregisterLightSensor() {
        if (mSensorRegistered) {
            mSensorManager.unregisterListener(this)
            mSensorRegistered = false
        }
    }

    private fun cancelDisableRunnable() {
        if (mDisablePending) {
            mHandler.removeCallbacks(mDisableHbmRunnable)
            mDisablePending = false
        }
    }
}
