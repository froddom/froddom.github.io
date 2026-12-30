package com.example.froddom.web

import com.example.froddom.data.FlatJson
import com.example.froddom.data.SaveFile
import com.example.froddom.data.SaveStore
import com.example.froddom.domain.SaveCodec
import com.example.froddom.ui.SaveTransfer

/**
 * Session 24: the browser's [SaveStore]. `localStorage["froddom_hero"]` holds one JSON object with exactly the keys and
 * values of the Android Preferences DataStore `froddom_hero` (`hero_slot_1..6`, `shared_stash`, `slots_migrated`), each
 * value a [SaveCodec] string, so the two editions read each other's saves unchanged.
 */
class LocalStorageSaveStore(private val key: String = STORAGE_KEY) : SaveStore {

  override suspend fun readAll(): Map<String, String> = readNow()

  fun readNow(): Map<String, String> = storageGet(key)?.let { FlatJson.parse(it)?.strings } ?: emptyMap()

  override suspend fun update(transform: (Map<String, String>) -> Map<String, String?>) = updateNow(transform)

  fun updateNow(transform: (Map<String, String>) -> Map<String, String?>) {
    val current = readNow()
    val changes = transform(current)
    if (changes.isEmpty()) return
    val next = current.toMutableMap()
    changes.forEach { (k, v) -> if (v == null) next.remove(k) else next[k] = v }
    storageSet(key, FlatJson.encode(next))
  }

  companion object {
    const val STORAGE_KEY = "froddom_hero"
  }
}

/** Session 24: the title screen's Export / Import Saves. Session 62: the file itself is [SaveFile], shared with Android. */
class WebSaveTransfer(private val store: LocalStorageSaveStore) : SaveTransfer {

  override fun exportSaves(onResult: (ok: Boolean, message: String) -> Unit) {
    val now = isoNow()
    downloadText(SaveFile.name(now), SaveFile.export(store.readNow(), now))
    onResult(true, "Saves exported to a .json file.")
  }

  override fun importSaves(onResult: (ok: Boolean, message: String) -> Unit) = pickTextFile { text ->
    when (val file = SaveFile.read(text)) {
      is SaveFile.Read.Bad -> onResult(false, file.reason)
      is SaveFile.Read.Good -> if (confirmBox(file.question)) {
        store.updateNow { file.changes(it) }
        onResult(true, file.done)
      } else {
        onResult(false, SaveFile.CANCELLED)
      }
    }
  }
}

// ---------------------------------------------------------------- browser glue

private fun storageGet(key: String): String? = js("(() => { try { return window.localStorage.getItem(key); } catch (e) { return null; } })()")

private fun storageSet(key: String, value: String): Unit =
  js("{ try { window.localStorage.setItem(key, value); } catch (e) { console.warn('Froddom: could not save', e); } }")

private fun isoNow(): String = js("new Date().toISOString()")

private fun downloadText(name: String, text: String): Unit = js(
  """{
    const blob = new Blob([text], { type: 'application/json' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = name;
    document.body.appendChild(a);
    a.click();
    setTimeout(() => { URL.revokeObjectURL(a.href); a.remove(); }, 1500);
  }""",
)

private fun pickTextFile(onText: (String) -> Unit): Unit = js(
  """{
    const input = document.createElement('input');
    input.type = 'file';
    input.accept = '.json,application/json';
    input.style.display = 'none';
    input.onchange = () => {
      const f = input.files && input.files[0];
      input.remove();
      if (f) f.text().then((t) => onText(t));
    };
    document.body.appendChild(input);
    input.click();
  }""",
)

private fun confirmBox(message: String): Boolean = js("window.confirm(message)")
