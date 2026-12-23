package com.gymlog.app.update

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.gymlog.app.ui.i18n.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object AppUpdater {
    const val REPO = "Endruch/BodyLog"

    data class Release(val version: String, val notes: String, val apkUrl: String)

    fun currentVersion(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0"

    fun isNewer(remote: String, local: String): Boolean {
        fun parts(v: String) = v.trimStart('v', 'V').split('.', '-').mapNotNull { it.toIntOrNull() }
        val a = parts(remote); val b = parts(local)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    suspend fun check(context: Context): Release? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.connectTimeout = 8000; conn.readTimeout = 8000
            if (conn.responseCode != 200) return@runCatching null
            val root = Json.parseToJsonElement(conn.inputStream.bufferedReader().readText()).jsonObject
            val tag = root["tag_name"]?.jsonPrimitive?.content ?: return@runCatching null
            val apk = root["assets"]?.jsonArray?.map { it.jsonObject }
                ?.firstOrNull { it["name"]?.jsonPrimitive?.content?.endsWith(".apk") == true }
                ?.get("browser_download_url")?.jsonPrimitive?.content ?: return@runCatching null
            val notes = root["body"]?.jsonPrimitive?.content.orEmpty()
            if (isNewer(tag, currentVersion(context))) Release(tag.trimStart('v'), notes, apk) else null
        }.getOrNull()
    }

    const val LIBRARY_ASSET = "bodylog-exercises.zip"

    suspend fun downloadLibrary(): ByteArray = withContext(Dispatchers.IO) {
        val conn = URL("https://api.github.com/repos/$REPO/releases?per_page=30").openConnection() as HttpURLConnection
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.connectTimeout = 10000; conn.readTimeout = 10000
        val releases = Json.parseToJsonElement(conn.inputStream.bufferedReader().readText()).jsonArray
        val url = releases.asSequence()
            .flatMap { it.jsonObject["assets"]?.jsonArray.orEmpty().asSequence() }
            .map { it.jsonObject }
            .firstOrNull { it["name"]?.jsonPrimitive?.content == LIBRARY_ASSET }
            ?.get("browser_download_url")?.jsonPrimitive?.content
            ?: throw java.io.IOException("no $LIBRARY_ASSET in releases")
        var c = URL(url).openConnection() as HttpURLConnection
        repeat(5) {
            c.instanceFollowRedirects = true
            if (c.responseCode in 300..399) c = URL(c.getHeaderField("Location")).openConnection() as HttpURLConnection
        }
        c.inputStream.use { it.readBytes() }
    }

    suspend fun download(context: Context, release: Release, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val file = File(dir, "bodylog-${release.version}.apk")
        var url = URL(release.apkUrl)
        var conn = url.openConnection() as HttpURLConnection

        repeat(5) {
            conn.instanceFollowRedirects = true
            if (conn.responseCode in 300..399) {
                url = URL(conn.getHeaderField("Location")); conn = url.openConnection() as HttpURLConnection
            }
        }
        val total = conn.contentLengthLong.takeIf { it > 0 }
        conn.inputStream.use { input ->
            file.outputStream().use { out ->
                val buf = ByteArray(64 * 1024); var done = 0L
                while (true) {
                    val n = input.read(buf); if (n < 0) break
                    out.write(buf, 0, n); done += n
                    total?.let { onProgress(done.toFloat() / it) }
                }
            }
        }
        file
    }

    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

@Composable
fun UpdatePrompt(checkOnStart: Boolean = true, manualRelease: AppUpdater.Release? = null, onDismiss: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var release by remember { mutableStateOf(manualRelease) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    if (checkOnStart) LaunchedEffect(Unit) { release = AppUpdater.check(context) }

    val r = release ?: return
    AlertDialog(
        onDismissRequest = { if (progress == null) { release = null; onDismiss() } },
        title = { Text("${tr("Update available")}: ${r.version}") },
        text = {
            Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                Text("${tr("Installed")}: ${AppUpdater.currentVersion(context)}", style = MaterialTheme.typography.bodySmall)
                if (r.notes.isNotBlank()) Text(r.notes, style = MaterialTheme.typography.bodyMedium)
                progress?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth()) }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = progress == null, onClick = {
                progress = 0f; error = null
                scope.launch {
                    runCatching { AppUpdater.download(context, r) { p -> progress = p } }
                        .onSuccess { AppUpdater.install(context, it); progress = null; release = null; onDismiss() }
                        .onFailure { progress = null; error = tr("Download failed. Check the internet and try again.") }
                }
            }) { Text(tr("Update")) }
        },
        dismissButton = {
            TextButton(enabled = progress == null, onClick = { release = null; onDismiss() }) { Text(tr("Later")) }
        },
    )
}
