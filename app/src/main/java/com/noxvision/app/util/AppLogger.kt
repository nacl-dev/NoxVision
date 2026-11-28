package com.noxvision.app.util

import android.util.Log
import com.noxvision.app.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * In-app log buffer shown in the log dialog.
 *
 * Thread-safe: [log] is called from IO and Default dispatchers (camera API, Wi-Fi, detector)
 * while the UI collects [logs]. The list is replaced atomically through [MutableStateFlow.update]
 * instead of mutating a snapshot list from background threads.
 */
object AppLogger {
    data class LogEntry(
        val timestamp: String,
        val message: String,
        val type: LogType
    )

    enum class LogType {
        INFO, SUCCESS, ERROR
    }

    internal const val MAX_ENTRIES = 100

    // SimpleDateFormat is not thread-safe; keep one instance per thread.
    private val timeFormat = ThreadLocal.withInitial {
        SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    }

    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())

    /** Newest entry first, at most [MAX_ENTRIES] entries. */
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    fun log(message: String, type: LogType = LogType.INFO) {
        val timestamp = timeFormat.get()!!.format(Date())
        val entry = LogEntry(timestamp, message, type)
        _logs.update { current ->
            buildList(minOf(current.size + 1, MAX_ENTRIES)) {
                add(entry)
                addAll(current.take(MAX_ENTRIES - 1))
            }
        }
        if (BuildConfig.DEBUG) {
            Log.d("AppLogger", "[$type] $message")
        }
    }

    fun clear() {
        _logs.value = emptyList()
    }
}
