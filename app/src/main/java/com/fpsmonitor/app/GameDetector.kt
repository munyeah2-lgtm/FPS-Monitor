
package com.fpsmonitor.app

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process

class GameDetector(context: Context) {

    private val appContext = context.applicationContext

    fun hasUsagePermission(): Boolean {
        val appOps = appContext.getSystemService(
            Context.APP_OPS_SERVICE
        ) as AppOpsManager

        val mode = appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            appContext.packageName
        )

        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun getForegroundPackage(): String? {
        if (!hasUsagePermission()) return null

        return try {
            val manager = appContext.getSystemService(
                Context.USAGE_STATS_SERVICE
            ) as UsageStatsManager

            val endTime = System.currentTimeMillis()
            val startTime = endTime - 60_000L

            val events = manager.queryEvents(startTime, endTime)
            val event = UsageEvents.Event()

            var foregroundPackage: String? = null
            var latestTime = 0L

            while (events.hasNextEvent()) {
                events.getNextEvent(event)

                val isForeground =
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                    (
                        android.os.Build.VERSION.SDK_INT >= 29 &&
                        event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
                    )

                if (isForeground && event.timeStamp >= latestTime) {
                    latestTime = event.timeStamp
                    foregroundPackage = event.packageName
                }
            }

            foregroundPackage
        } catch (_: Exception) {
            null
        }
    }
}
