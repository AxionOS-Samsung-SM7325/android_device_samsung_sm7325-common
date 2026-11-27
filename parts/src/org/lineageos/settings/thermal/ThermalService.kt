/*
 * SPDX-FileCopyrightText: 2026 Project Kernel Panic
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.thermal

import android.app.ActivityTaskManager
import android.app.Service
import android.app.TaskStackListener
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.IBinder
import android.os.RemoteException
import android.util.Log

class ThermalService : Service() {
    private var previousApp = ""

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    if (!ThermalUtils.isManualProfileActive(this@ThermalService)) {
                        ThermalUtils.applyProfile(ThermalUtils.PROFILE_DEFAULT)
                        previousApp = ""
                    }
                }
                Intent.ACTION_SCREEN_ON -> {
                    if (ThermalUtils.isManualProfileActive(this@ThermalService)) {
                        ThermalUtils.applyProfile(ThermalUtils.getManualProfile(this@ThermalService))
                    } else {
                        updateForegroundApp()
                    }
                }
            }
        }
    }

    private val taskListener = object : TaskStackListener() {
        override fun onTaskStackChanged() {
            if (ThermalUtils.isManualProfileActive(this@ThermalService)) {
                return
            }
            updateForegroundApp()
        }
    }

    override fun onCreate() {
        super.onCreate()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        registerReceiver(screenReceiver, filter)
        try {
            ActivityTaskManager.getService().registerTaskStackListener(taskListener)
        } catch (e: RemoteException) {
            Log.e(TAG, "Failed to register TaskStackListener", e)
        }
        ThermalUtils.restoreOnBoot(this)
    }

    override fun onDestroy() {
        unregisterReceiver(screenReceiver)
        try {
            ActivityTaskManager.getService().unregisterTaskStackListener(taskListener)
        } catch (e: RemoteException) {
            Log.e(TAG, "Failed to unregister TaskStackListener", e)
        }
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    private fun updateForegroundApp() {
        try {
            val focused = ActivityTaskManager.getService().focusedRootTaskInfo ?: return
            val pkg = focused.topActivity?.packageName ?: return
            if (pkg == previousApp) return
            previousApp = pkg
            val profile = ThermalUtils.getAppProfile(this, pkg)
            ThermalUtils.applyProfile(profile)
        } catch (e: RemoteException) {
            Log.e(TAG, "Failed to query focused task", e)
        }
    }

    companion object {
        private const val TAG = "SamsungThermalService"
    }
}
