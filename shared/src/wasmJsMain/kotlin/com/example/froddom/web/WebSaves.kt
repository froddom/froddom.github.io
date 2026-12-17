package com.example.froddom.web

import com.example.froddom.data.SaveStore
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SaveSlots
import com.example.froddom.ui.SaveTransfer

/**
 * Session 24: the browser's [SaveStore]. `localStorage["froddom_hero"]` holds one JSON object with exactly the keys and
 * values of the Android Preferences DataStore `froddom_hero` (`hero_slot_1..6`, `shared_stash`, `slots_migrated`), each
 * value a [SaveCodec] string, so the two editions read each other's saves unchanged.
 */
class LocalStorageSaveStore(private val key: String = STORAGE_KEY) : SaveStore {

  override suspend fun readAll(): Map<String, String> = readNow()

  fun readNow(): Map<String, String> = storageGet(key)?.let(::parseStringMap) ?: emptyMap()

  override suspend fun update(transform: (Map<String, String>) -> Map<String, String?>) = updateNow(transform)

  fun updateNow(transform: (Map<String, String>) -> Map<String, String?>) {
    val current = readNow()
    val changes = transform(current)
    if (changes.isEmpty()) return
    val next = current.toMutableMap()
    changes.forEach { (k, v) -> if (v == null) next.remove(k) else next[k] = v }
    storageSet(key, encodeStringMap(next))
  }

  companion object {
    const val STORAGE_KEY = "froddom_hero"
  }
}

/**
 * Session 24: the title screen's Export / Import Saves. The file is
 * `{"format":"froddom-saves","version":1,"exported":"<ISO time>","store":{<the froddom_hero entries>}}`.
 * An import must hold at least one hero or a stash, every hero must decode, and the player confirms before the six
 * slots and the stash are replaced (absent slots become empty).
 */
class WebSaveTransfer(private val store: LocalStorageSaveStore) : SaveTransfer {

  override fun exportSaves() {
    val entries = store.readNow().filterKeys { it in SAVE_KEYS }
    val json = """{"format":"$FORMAT","version":1,"exported":${quote(isoNow())},"store":${encodeStringMap(entries)}}"""
    downloadText("froddom-saves-${isoNow().take(10)}.json", json)
  }

  override fun importSaves(onResult: (ok: Boolean, message: String) -> Unit) {
    pickTextFile { text -> onResult.invokeImport(text) }
  }

  private fun ((Boolean, String) -> Unit).invokeImport(text: String) {
    val entries = parseSaveFile(text) ?: return this(false, "That file is not a Froddom save backup.")
    val imported = entries.filterKeys { it in SAVE_KEYS }
    val heroes = (0 until SaveSlots.COUNT).mapNotNull { slot -> imported[SaveSlots.slotKey(slot)]?.let { slot to it } }
    if (heroes.isEmpty() && SaveSlots.STASH_KEY !in imported) return this(false, "No heroes or stash found in that file.")
    val broken = heroes.filter { (_, v) -> SaveCodec.decode(v) == null }.map { it.first + 1 }
    if (broken.isNotEmpty()) return this(false, "Slot ${broken.joinToString(", ")} in that file is damaged: nothing imported.")
    val names = heroes.mapNotNull { SaveCodec.decode(it.second)?.profile?.name }
    if (!confirmBox(
        "Replace ALL saved heroes and the Shared Stash with this backup?\n\n" +
          (if (names.isEmpty()) "It holds only a Shared Stash." else "It holds: ${names.joinToString(", ")}.") +
          "\n\nYour current saves will be overwritten.",
      )
    ) return this(false, "Import cancelled.")
    store.updateNow { _ ->
      buildMap {
        SAVE_KEYS.forEach { put(it, imported[it]) }
        put(SaveSlots.MIGRATED_KEY, "1")
      }
    }
    this(true, "Imported ${names.size} hero${if (names.size == 1) "" else "es"}${if (SaveSlots.STASH_KEY in imported) " and the stash" else ""}.")
  }

  companion object {
    const val FORMAT = "froddom-saves"
    val SAVE_KEYS: List<String> = List(SaveSlots.COUNT) { SaveSlots.slotKey(it) } + SaveSlots.STASH_KEY
  }
}

// ---------------------------------------------------------------- JSON (flat string maps only)

internal fun quote(s: String): String = buildString {
  append('"')
  for (c in s) when {
    c == '"' -> append("\\\"")
    c == '\\' -> append("\\\\")
    c == '\n' -> append("\\n")
    c == '\r' -> append("\\r")
    c == '\t' -> append("\\t")
    c < ' ' || c == '\u2028' || c == '\u2029' -> append("\\u").append(c.code.toString(16).padStart(4, '0'))
    else -> append(c)
  }
  append('"')
}

internal fun encodeStringMap(map: Map<String, String>): String =
  map.entries.joinToString(",", "{", "}") { (k, v) -> "${quote(k)}:${quote(v)}" }

/** Parses a flat `{"key":"value",...}` object (non-string values are skipped); null if it is not one. */
internal fun parseStringMap(text: String): Map<String, String>? = jsonFlatten(text, unwrap = false)?.let(::unflatten)

/** An export file's `store`, or (leniently) a bare `froddom_hero` object; null if it is neither. */
internal fun parseSaveFile(text: String): Map<String, String>? = jsonFlatten(text, unwrap = true)?.let(::unflatten)

private const val SEP = '\u0000'

private fun unflatten(flat: String): Map<String, String> {
  if (flat.isEmpty()) return emptyMap()
  val parts = flat.split(SEP)
  return buildMap { for (i in 0 until parts.size - 1 step 2) put(parts[i], parts[i + 1]) }
}

// ---------------------------------------------------------------- browser glue

/** JSON.parse, then the object's string entries as key\u0000value\u0000... (null for anything else or a parse error). */
private fun jsonFlatten(text: String, unwrap: Boolean): String? = js(
  """(() => {
    try {
      let o = JSON.parse(text);
      if (unwrap && o && typeof o === 'object' && o.format === 'froddom-saves') o = o.store;
      if (!o || typeof o !== 'object' || Array.isArray(o)) return null;
      const out = [];
      for (const k of Object.keys(o)) if (typeof o[k] === 'string') out.push(k, o[k]);
      return out.join('\u0000');
    } catch (e) { return null; }
  })()""",
)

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
