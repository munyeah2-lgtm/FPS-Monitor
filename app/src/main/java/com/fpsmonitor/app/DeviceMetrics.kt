
package com.fpsmonitor.app

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import java.io.BufferedReader
import java.io.FileReader

data class DeviceMetrics(
    val cpuPercent: Int?,
    val ramPercent: Int?,
    val ramUsedMb: Long?,
    val ramTotalMb: Long?,
    val temperatureCelsius: Float?
)

class DeviceMetricsReader(context: Context) {

    private val appContext = context.applicationContext

    private var previousTotal = 0L
    private var previousIdle = 0L

    fun read(): DeviceMetrics {

        val cpu = readCpuUsage()
        val ram = readRamUsage()
        val temperature = readBatteryTemperature()

        return DeviceMetrics(
            cpuPercent = cpu,
            ramPercent = ram?.first,
            ramUsedMb = ram?.second,
            ramTotalMb = ram?.third,
            temperatureCelsius = temperature
        )
    }

    private fun readCpuUsage(): Int? {
        return try {
            BufferedReader(FileReader("/proc/stat")).use { reader ->

                val line = reader.readLine() ?: return null
                val values = line.trim().split(Regex("\\s+"))

                if (values.size < 5 || values[0] != "cpu") {
                    return null
                }

                val numbers = values.drop(1).map { it.toLong() }

                val idle = numbers[3] +
                    (numbers.getOrNull(4) ?: 0L)

                val total = numbers.sum()

                if (previousTotal == 0L) {
                    previousTotal = total
                    previousIdle = idle
                    return null
                }

                val totalDiff = total - previousTotal
                val idleDiff = idle - previousIdle

                previousTotal = total
                previousIdle = idle

                if (totalDiff <= 0L) return null

                ((totalDiff - idleDiff).toDouble() /
                    totalDiff.toDouble() * 100.0)
                    .toInt()
                    .coerceIn(0, 100)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun readRamUsage(): Triple<Int, Long, Long>? {
        return try {
            val manager = appContext.getSystemService(
                Context.ACTIVITY_SERVICE
            ) as ActivityManager

            val memory = ActivityManager.MemoryInfo()
            manager.getMemoryInfo(memory)

            val total = memory.totalMem
            val available = memory.availMem

            if (total <= 0L) return null

            val used = (total - available).coerceAtLeast(0L)

            val percent = (
                used.toDouble() / total.toDouble() * 100.0
            ).toInt().coerceIn(0, 100)

            Triple(
                percent,
                used / (1024L * 1024L),
                total / (1024L * 1024L)
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun readBatteryTemperature(): Float? {
        return try {
            val intent = appContext.registerReceiver(
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            )

            val rawTemperature = intent?.getIntExtra(
                BatteryManager.EXTRA_TEMPERATURE,
                -1
            ) ?: -1

            if (rawTemperature <= 0) {
                null
            } else {
                rawTemperature / 10f
            }
        } catch (_: Exception) {
            null
        }
    }
}
