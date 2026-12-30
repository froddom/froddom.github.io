package com.example.froddom.data

import android.app.AlertDialog
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.example.froddom.ui.SaveTransfer
import java.io.IOException
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Session 62: Android's Export / Import Saves: the browser edition's file ([SaveFile]), written and read through the system file picker (no storage
 * permission needed). Make it in `onCreate`: the pickers must be registered before the Activity starts.
 *
 * [onRestored] is told of an import whose title screen is gone: the system may kill the game behind its file picker and start it afresh.
 */
class AndroidSaveTransfer(private val activity: ComponentActivity, private val store: SaveStore, private val onRestored: () -> Unit) : SaveTransfer {
  private var exported: ((Boolean, String) -> Unit)? = null
  private var imported: ((Boolean, String) -> Unit)? = null

  private val create = activity.registerForActivityResult(ActivityResultContracts.CreateDocument(MIME)) { uri ->
    val tell = exported.also { exported = null }
    if (uri == null) tell?.invoke(false, "Export cancelled.") else activity.lifecycleScope.launch { write(uri, tell) }
  }

  private val open = activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    val tell = imported.also { imported = null }
    if (uri == null) tell?.invoke(false, SaveFile.CANCELLED) else activity.lifecycleScope.launch { read(uri, tell) }
  }

  override fun exportSaves(onResult: (ok: Boolean, message: String) -> Unit) {
    exported = onResult
    runCatching { create.launch(SaveFile.name(LocalDate.now().toString())) }.onFailure { exported = null; onResult(false, NO_PICKER) }
  }

  override fun importSaves(onResult: (ok: Boolean, message: String) -> Unit) {
    imported = onResult
    // Downloads and cloud drives often label a .json as text or plain bytes; SaveFile.read judges the content anyway.
    runCatching { open.launch(arrayOf(MIME, "text/*", "application/octet-stream")) }.onFailure { imported = null; onResult(false, NO_PICKER) }
  }

  private suspend fun write(uri: Uri, tell: ((Boolean, String) -> Unit)?) {
    val json = SaveFile.export(store.readAll(), java.time.Instant.now().truncatedTo(ChronoUnit.MILLIS).toString())
    val ok = withContext(Dispatchers.IO) {
      runCatching {
        // "wt": an older, longer backup overwritten in place must not leave its tail behind.
        (activity.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("no stream")).use { it.write(json.encodeToByteArray()) }
      }.isSuccess
    }
    tell?.invoke(ok, if (ok) "Saves exported to a .json file." else "That file could not be written.")
  }

  private suspend fun read(uri: Uri, tell: ((Boolean, String) -> Unit)?) {
    val text = withContext(Dispatchers.IO) {
      runCatching { activity.contentResolver.openInputStream(uri)?.use { it.readNBytesCapped(MAX_BYTES) }?.decodeToString() }.getOrNull()
    }
    when (val file = if (text == null) SaveFile.Read.Bad("That file could not be read.") else SaveFile.read(text)) {
      is SaveFile.Read.Bad -> tell?.invoke(false, file.reason)
      is SaveFile.Read.Good -> AlertDialog.Builder(activity).setMessage(file.question)
        .setPositiveButton("Replace") { _, _ ->
          activity.lifecycleScope.launch {
            store.update { file.changes(it) }
            tell?.invoke(true, file.done) ?: onRestored()
          }
        }
        .setNegativeButton("Cancel") { _, _ -> tell?.invoke(false, SaveFile.CANCELLED) }
        .setOnCancelListener { tell?.invoke(false, SaveFile.CANCELLED) }
        .show()
    }
  }

  /** The whole stream, or null when it is far too big to be a save (`readNBytes` needs API 33). */
  private fun java.io.InputStream.readNBytesCapped(max: Int): ByteArray? {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(16 * 1024)
    while (true) {
      val n = read(buf)
      if (n < 0) return out.toByteArray()
      out.write(buf, 0, n)
      if (out.size() > max) return null
    }
  }

  private companion object {
    const val MIME = "application/json"
    const val MAX_BYTES = 8 * 1024 * 1024
    const val NO_PICKER = "This device has no file picker."
  }
}
