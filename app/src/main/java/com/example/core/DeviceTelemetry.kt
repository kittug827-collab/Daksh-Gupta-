package com.example.core

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.Settings
import android.util.Log
import com.example.data.DeviceAction

private const val TAG = "DeviceTelemetry"

data class TelemetrySnapshot(
    val batteryPercent: Int,
    val isCharging: Boolean,
    val networkLabel: String,
    val isOnline: Boolean,
    val hasTorch: Boolean,
    val isTorchOn: Boolean,
    val volumePercent: Int
)

class DeviceController(private val context: Context) {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val torchCameraId: String? by lazy { findTorchCameraId() }
    private var torchEnabled = false

    val hasTorch: Boolean
        get() = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH) &&
            torchCameraId != null

    private fun findTorchCameraId(): String? {
        return try {
            cameraManager?.cameraIdList?.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val flash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                flash && facing == CameraCharacteristics.LENS_FACING_BACK
            }
        } catch (e: Exception) {
            Log.w(TAG, "Torch lookup failed", e)
            null
        }
    }

    fun readSnapshot(): TelemetrySnapshot {
        val batteryIntent = context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val (online, netLabel) = readNetwork()
        val volumePct = readVolumePercent()

        return TelemetrySnapshot(
            batteryPercent = pct,
            isCharging = charging,
            networkLabel = netLabel,
            isOnline = online,
            hasTorch = hasTorch,
            isTorchOn = torchEnabled,
            volumePercent = volumePct
        )
    }

    private fun readNetwork(): Pair<Boolean, String> {
        return try {
            val net = connectivityManager?.activeNetwork ?: return false to "OFFLINE"
            val caps = connectivityManager.getNetworkCapabilities(net) ?: return false to "OFFLINE"
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> true to "WIFI"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> true to "CELL"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> true to "ETH"
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) -> true to "NET"
                else -> false to "OFFLINE"
            }
        } catch (_: Exception) {
            false to "UNKNOWN"
        }
    }

    fun readVolumePercent(): Int {
        val am = audioManager ?: return 50
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        return ((current * 100f) / max).toInt().coerceIn(0, 100)
    }

    fun setVolumePercent(percent: Int): Int {
        val am = audioManager ?: return percent
        val clamped = percent.coerceIn(0, 100)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = ((clamped / 100f) * max).toInt().coerceIn(0, max)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        return readVolumePercent()
    }

    fun setTorch(enable: Boolean): Result<Boolean> {
        val id = torchCameraId ?: return Result.failure(IllegalStateException("Flashlight hardware unavailable."))
        return try {
            cameraManager?.setTorchMode(id, enable)
            torchEnabled = enable
            Result.success(enable)
        } catch (e: Exception) {
            Log.e(TAG, "Torch toggle failed", e)
            Result.failure(e)
        }
    }

    fun executeAction(action: DeviceAction): String {
        return when (action) {
            is DeviceAction.ToggleTorch -> {
                val res = setTorch(action.enable)
                if (res.isSuccess) {
                    if (action.enable) "Flashlight engaged." else "Flashlight disengaged."
                } else {
                    "Flashlight is unavailable on this device."
                }
            }

            is DeviceAction.SetTimer -> {
                val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                    putExtra(AlarmClock.EXTRA_LENGTH, action.minutes.coerceIn(1, 720) * 60)
                    putExtra(AlarmClock.EXTRA_MESSAGE, action.label.ifBlank { "Jarvis Timer" })
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                launchSafely(intent, "Timer set for ${action.minutes} minutes.", "No clock app available to set timers.")
            }

            is DeviceAction.SetAlarm -> {
                val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                    putExtra(AlarmClock.EXTRA_HOUR, action.hour.coerceIn(0, 23))
                    putExtra(AlarmClock.EXTRA_MINUTES, action.minute.coerceIn(0, 59))
                    putExtra(AlarmClock.EXTRA_MESSAGE, action.label.ifBlank { "Jarvis Alarm" })
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val hh = action.hour.toString().padStart(2, '0')
                val mm = action.minute.toString().padStart(2, '0')
                launchSafely(intent, "Opening alarm setup for $hh:$mm.", "No clock app available to set alarms.")
            }

            is DeviceAction.WebSearch -> {
                val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                    putExtra(SearchManager.QUERY, action.query)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val fallback = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.google.com/search?q=${Uri.encode(action.query)}")
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                val ok = runCatching { context.startActivity(intent) }.isSuccess ||
                    runCatching { context.startActivity(fallback) }.isSuccess
                if (ok) "Launching search for \"${action.query}\"." else "No browser available to search."
            }

            is DeviceAction.OpenYouTube -> {
                val query = action.query.trim()
                val ytIntent = if (query.isNotBlank()) {
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(query)}")
                    )
                } else {
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com"))
                }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                launchSafely(
                    ytIntent,
                    if (query.isNotBlank()) "Opening YouTube search for \"$query\"." else "Opening YouTube.",
                    "No browser or YouTube app available."
                )
            }

            DeviceAction.OpenPhotos -> {
                val galleryIntent = Intent(Intent.ACTION_VIEW).apply {
                    type = "image/*"
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val fallbackIntent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_APP_GALLERY)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val ok = runCatching { context.startActivity(galleryIntent) }.isSuccess ||
                    runCatching { context.startActivity(fallbackIntent) }.isSuccess
                if (ok) "Opening Photos gallery." else "No gallery app available. Use the photo button to pick an image inside Jarvis."
            }

            is DeviceAction.OpenDialer -> {
                val sanitized = action.phoneNumber.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
                val uri = if (sanitized.isNotBlank()) Uri.parse("tel:$sanitized") else Uri.parse("tel:")
                val intent = Intent(Intent.ACTION_DIAL, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                launchSafely(intent, "Opening phone dialer.", "Phone dialer is unavailable on this device.")
            }

            is DeviceAction.SetVolumePercent -> {
                val applied = setVolumePercent(action.percent)
                "Media volume adjusted to $applied percent."
            }

            is DeviceAction.SaveNote -> {
                "Note saved to Chat History."
            }

            DeviceAction.OpenSettings -> {
                val intent = Intent(Settings.ACTION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                launchSafely(intent, "Opening system settings.", "Unable to open system settings.")
            }

            DeviceAction.BatteryReport -> {
                val snap = readSnapshot()
                val chargeText = if (snap.isCharging) "and currently charging" else "on battery reserve"
                "Power core is at ${snap.batteryPercent} percent $chargeText. Network link is ${snap.networkLabel}."
            }
        }
    }

    fun shareText(text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(intent, "Share from Jarvis AI").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    private fun launchSafely(intent: Intent, successMessage: String, failMessage: String): String {
        return try {
            context.startActivity(intent)
            successMessage
        } catch (e: Exception) {
            Log.w(TAG, "Intent failed: ${intent.action}", e)
            failMessage
        }
    }

    /** Fast local intent parser for zero-latency device actions. */
    fun parseLocalCommand(input: String): DeviceAction? {
        val lower = input.lowercase().trim()

        // YouTube quick commands
        val ytPlayMatch = Regex("^play (.+?) on youtube$").find(lower)
        if (ytPlayMatch != null) {
            return DeviceAction.OpenYouTube(ytPlayMatch.groupValues[1].trim())
        }
        val ytSearchMatch = Regex("^(?:search )?youtube (?:for )?(.+)$").find(lower)
        if (ytSearchMatch != null) {
            return DeviceAction.OpenYouTube(ytSearchMatch.groupValues[1].trim())
        }
        if (lower == "youtube" || lower == "open youtube" || lower == "launch youtube") {
            return DeviceAction.OpenYouTube("")
        }

        // Photos / Gallery quick commands
        if (lower in listOf("photos", "open photos", "gallery", "open gallery", "my photos", "show photos")) {
            return DeviceAction.OpenPhotos
        }

        if (Regex("\\b(flashlight|torch)\\b").containsMatchIn(lower)) {
            if (lower.contains("on") || lower.contains("enable") || lower.contains("turn on")) {
                return DeviceAction.ToggleTorch(true)
            }
            if (lower.contains("off") || lower.contains("disable") || lower.contains("turn off")) {
                return DeviceAction.ToggleTorch(false)
            }
            return DeviceAction.ToggleTorch(!torchEnabled)
        }

        if (Regex("\\b(battery|power level|charge status)\\b").containsMatchIn(lower)) {
            return DeviceAction.BatteryReport
        }

        if (Regex("\\b(open settings|device settings|system settings)\\b").containsMatchIn(lower)) {
            return DeviceAction.OpenSettings
        }

        val timerMatch = Regex("\\btimer\\b.*?(\\d+)\\s*(min|minute|minutes|hour|hours|hr|hrs)\\b").find(lower)
            ?: Regex("(\\d+)\\s*(min|minute|minutes|hour|hours|hr|hrs)\\s+timer\\b").find(lower)
        if (timerMatch != null) {
            val value = timerMatch.groupValues[1].toIntOrNull() ?: 5
            val unit = timerMatch.groupValues[2]
            val minutes = if (unit.startsWith("h")) value * 60 else value
            return DeviceAction.SetTimer(minutes = minutes, label = "Jarvis Timer")
        }

        val alarmMatch = Regex("\\balarm\\b.*?(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?\\b").find(lower)
        if (alarmMatch != null) {
            var hour = alarmMatch.groupValues[1].toIntOrNull() ?: 7
            val minute = alarmMatch.groupValues[2].toIntOrNull() ?: 0
            val meridiem = alarmMatch.groupValues[3]
            if (meridiem == "pm" && hour < 12) hour += 12
            if (meridiem == "am" && hour == 12) hour = 0
            return DeviceAction.SetAlarm(hour = hour.coerceIn(0, 23), minute = minute.coerceIn(0, 59), label = "Jarvis Alarm")
        }

        val volMatch = Regex("\\bvolume\\b.*?(\\d{1,3})\\s*%?\\b").find(lower)
        if (volMatch != null) {
            return DeviceAction.SetVolumePercent(volMatch.groupValues[1].toIntOrNull() ?: 50)
        }
        if (lower.contains("mute volume") || lower == "mute") {
            return DeviceAction.SetVolumePercent(0)
        }
        if (lower.contains("max volume") || lower.contains("full volume")) {
            return DeviceAction.SetVolumePercent(100)
        }

        val notePrefixes = listOf("take a note ", "take note ", "save note ", "note: ", "note ")
        for (prefix in notePrefixes) {
            if (lower.startsWith(prefix)) {
                val noteBody = input.trim().substring(prefix.length).trim()
                if (noteBody.isNotBlank()) return DeviceAction.SaveNote(noteBody)
            }
        }

        val searchPrefixes = listOf("search for ", "google ", "look up ", "search ")
        for (prefix in searchPrefixes) {
            if (lower.startsWith(prefix)) {
                val query = input.trim().substring(prefix.length).trim()
                if (query.isNotBlank()) return DeviceAction.WebSearch(query)
            }
        }

        if (lower.startsWith("dial ") || lower.startsWith("call ")) {
            val rest = input.trim().substringAfter(' ').trim()
            if (rest.any { it.isDigit() }) {
                return DeviceAction.OpenDialer(rest)
            }
        }

        return null
    }
}
