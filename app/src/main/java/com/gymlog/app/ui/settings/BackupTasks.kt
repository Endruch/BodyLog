package com.gymlog.app.ui.settings

import com.gymlog.app.data.backup.BackupException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.InputStream
import java.io.OutputStream

const val MAX_BACKUP_BYTES = 32L * 1024 * 1024

fun readBackupText(input: InputStream, limit: Long = MAX_BACKUP_BYTES): String {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    var total = 0L
    while (true) {
        val n = input.read(buffer)
        if (n < 0) break
        total += n
        if (total > limit) throw BackupException.NotABackup()
        out.write(buffer, 0, n)
    }
    return out.toByteArray().decodeToString()
}

fun readBackupBytes(input: InputStream, limit: Long = 512L * 1024 * 1024): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    var total = 0L
    while (true) {
        val n = input.read(buffer)
        if (n < 0) break
        total += n
        if (total > limit) throw BackupException.NotABackup()
        out.write(buffer, 0, n)
    }
    return out.toByteArray()
}

suspend fun <T> runToCompletion(block: suspend () -> T): T =
    withContext(NonCancellable + Dispatchers.IO) { block() }

fun openForOverwrite(open: (mode: String) -> OutputStream?): OutputStream? =
    try {
        open("wt")
    } catch (_: FileNotFoundException) {
        open("w")
    } catch (_: IllegalArgumentException) {
        open("w")
    } catch (_: UnsupportedOperationException) {
        open("w")
    }
