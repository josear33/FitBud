package com.fitbud.core.ble

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Thread-safe real-time file logger dedicated exclusively to Bluetooth Low Energy communication
 * (GATT discovery, TX commands, RX packets, and resistance control responses).
 */
@Singleton
class BleCommunicationLogger
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val logDir = File(context.filesDir, LOG_DIR_NAME).apply { mkdirs() }
        private val logFile = File(logDir, LOG_FILE_NAME)
        private val lock = Any()
        private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

        fun log(
            tag: String,
            message: String,
        ) {
            val line =
                synchronized(lock) {
                    rotateIfNeeded()
                    val ts = dateFormat.format(Date())
                    "$ts [$tag] $message\n"
                }
            synchronized(lock) {
                runCatching { logFile.appendText(line, Charsets.UTF_8) }
            }
        }

        fun logHex(
            tag: String,
            prefix: String,
            bytes: ByteArray,
        ) {
            val hex = bytes.joinToString(" ") { "%02X".format(it) }
            log(tag, "$prefix (${bytes.size}B): $hex")
        }

        fun getLogFile(): File = logFile

        fun clear() {
            synchronized(lock) {
                runCatching {
                    if (logFile.exists()) {
                        logFile.writeText("", Charsets.UTF_8)
                    }
                }
            }
        }

        private fun rotateIfNeeded() {
            if (logFile.exists() && logFile.length() > MAX_LOG_BYTES) {
                val tail =
                    runCatching {
                        val all = logFile.readText(Charsets.UTF_8)
                        all.takeLast(KEEP_TAIL_BYTES)
                    }.getOrDefault("")
                runCatching { logFile.writeText("--- LOG ROTATED ---\n$tail", Charsets.UTF_8) }
            }
        }

        companion object {
            private const val LOG_DIR_NAME = "ble_logs"
            private const val LOG_FILE_NAME = "fitbud_ble_comm.log"
            private const val MAX_LOG_BYTES = 512 * 1024L
            private const val KEEP_TAIL_BYTES = 128 * 1024
        }
    }
