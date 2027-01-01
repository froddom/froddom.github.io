package com.example.froddom.data

import com.example.froddom.domain.Deeds
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SaveSlots
import com.example.froddom.domain.TownHint

/**
 * Session 62: the portable save backup, one implementation for the browser, Android and (mirrored in Python) `tools/save_tool.py`:
 * `{"format":"froddom-saves","version":1,"exported":"<ISO time>","store":{"hero_slot_1":"<SaveCodec text>",...,"shared_stash":"..."}}`.
 * Session 107: `town_hints_seen` goes with them ([ACCOUNT_KEYS]). Session 115: and `account_deeds`.
 * Reading also takes a bare `store` object (a browser's `froddom_hero` entry). An import replaces the six slots and the stash as a whole.
 */
object SaveFile {
  const val FORMAT = "froddom-saves"
  const val VERSION = 1
  val SAVE_KEYS: List<String> = List(SaveSlots.COUNT) { SaveSlots.slotKey(it) } + SaveSlots.STASH_KEY
  /** What the account knows beside its saves: exported with them, never enough for a backup by itself, and only added to by an import. */
  val ACCOUNT_KEYS: List<String> = listOf(TownHint.KEY, Deeds.KEY)

  fun name(isoTime: String): String = "froddom-saves-${isoTime.take(10)}.json"

  fun export(store: Map<String, String>, isoTime: String): String {
    val entries = (SAVE_KEYS + ACCOUNT_KEYS).mapNotNull { k -> store[k]?.let { k to it } }.toMap()
    return """{"format":"$FORMAT","version":$VERSION,"exported":${FlatJson.quote(isoTime)},"store":${FlatJson.encode(entries)}}"""
  }

  sealed interface Read {
    data class Bad(val reason: String) : Read
    /** [entries] holds only save and account keys, and every hero in it decodes. */
    data class Good(val entries: Map<String, String>, val names: List<String>) : Read {
      private val stash get() = SaveSlots.STASH_KEY in entries

      val question: String
        get() = "Replace ALL saved heroes and the Shared Stash with this backup?\n\n" +
          (if (names.isEmpty()) "It holds only a Shared Stash." else "It holds: ${names.joinToString(", ")}.") +
          "\n\nYour current saves will be overwritten."
      val done: String get() = "Imported ${names.size} hero${if (names.size == 1) "" else "es"}${if (stash) " and the stash" else ""}."

      /** The changes to the store [now] that replace every slot and the stash (absent ones become empty). Settings are left alone, and a town hint seen, or a deed done, here or there stays so. */
      fun changes(now: Map<String, String> = emptyMap()): Map<String, String?> = SAVE_KEYS.associateWith { entries[it] } + (SaveSlots.MIGRATED_KEY to "1") +
        entries[TownHint.KEY]?.let { mapOf(TownHint.KEY to TownHint.encode(TownHint.decode(it) + TownHint.decode(now[TownHint.KEY]))) }.orEmpty() +
        entries[Deeds.KEY]?.let { mapOf(Deeds.KEY to (Deeds.decode(now[Deeds.KEY]) + Deeds.decode(it)).encode()) }.orEmpty()
    }
  }

  const val CANCELLED = "Import cancelled."

  fun read(text: String): Read {
    val root = FlatJson.parse(text) ?: return Read.Bad("That file is not a Froddom save backup.")
    val store = if (root.strings["format"] == FORMAT) root.objects["store"] else root.strings
    val entries = store?.filterKeys { it in SAVE_KEYS || it in ACCOUNT_KEYS } ?: return Read.Bad("That file is not a Froddom save backup.")
    if (entries.keys.none { it in SAVE_KEYS }) return Read.Bad("No heroes or stash found in that file.")
    val heroes = (0 until SaveSlots.COUNT).mapNotNull { slot -> entries[SaveSlots.slotKey(slot)]?.let { slot to SaveCodec.decode(it) } }
    val broken = heroes.filter { it.second == null }.map { it.first + 1 }
    if (broken.isNotEmpty()) return Read.Bad("Slot ${broken.joinToString(", ")} in that file is damaged: nothing imported.")
    return Read.Good(entries, heroes.mapNotNull { it.second?.profile?.name })
  }
}

/** The little JSON the saves need: an object's string entries, and those of the objects directly inside it. Anything else valid is skipped. */
object FlatJson {
  class Root(val strings: Map<String, String>, val objects: Map<String, Map<String, String>>)

  fun quote(s: String): String = buildString {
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

  fun encode(map: Map<String, String>): String = map.entries.joinToString(",", "{", "}") { (k, v) -> "${quote(k)}:${quote(v)}" }

  /** Null unless [text] is one well-formed JSON object. */
  fun parse(text: String): Root? = try {
    val p = Parser(text.removePrefix("\uFEFF"))
    val o = p.value(0) as? Map<*, *>
    p.end()
    o?.let { Root(strings(it), it.entries.mapNotNull { (k, v) -> (v as? Map<*, *>)?.let { m -> k as String to strings(m) } }.toMap()) }
  } catch (_: Malformed) {
    null
  }

  private fun strings(m: Map<*, *>): Map<String, String> =
    m.entries.mapNotNull { (k, v) -> (v as? String)?.let { k as String to it } }.toMap()

  private class Malformed : Exception()

  private class Parser(private val s: String) {
    private var i = 0

    private fun bad(): Nothing = throw Malformed()
    private fun space() { while (i < s.length && s[i] in " \t\r\n") i++ }
    private fun next(): Char = if (i < s.length) s[i++] else bad()
    private fun take(c: Char) { if (next() != c) bad() }
    fun end() { space(); if (i != s.length) bad() }

    /** Strings and objects as themselves; every other value reads as null. */
    fun value(depth: Int): Any? {
      if (depth > MAX_DEPTH) bad()
      space()
      return when (if (i < s.length) s[i] else bad()) {
        '{' -> members('}') { m -> space(); val k = string(); space(); take(':'); m[k] = value(depth + 1) }
        '[' -> { members(']') { value(depth + 1) }; null }
        '"' -> string()
        else -> {
          val from = i
          while (i < s.length && (s[i].isLetterOrDigit() || s[i] in "+-.")) i++
          val word = s.substring(from, i)
          if (word != "true" && word != "false" && word != "null" && !NUMBER.matches(word)) bad()
          null
        }
      }
    }

    private fun members(close: Char, one: (MutableMap<String, Any?>) -> Unit): Map<String, Any?> {
      i++
      val out = mutableMapOf<String, Any?>()
      space()
      if (i < s.length && s[i] == close) { i++; return out }
      while (true) {
        one(out)
        space()
        val c = next()
        if (c == close) return out
        if (c != ',') bad()
      }
    }

    private fun string(): String {
      take('"')
      val out = StringBuilder()
      while (true) {
        when (val c = next()) {
          '"' -> return out.toString()
          '\\' -> when (val e = next()) {
            '"', '\\', '/' -> out.append(e)
            'n' -> out.append('\n')
            'r' -> out.append('\r')
            't' -> out.append('\t')
            'b' -> out.append('\b')
            'f' -> out.append('\u000C')
            'u' -> {
              if (i + 4 > s.length) bad()
              val hex = s.substring(i, i + 4)
              if (hex.any { it !in '0'..'9' && it.lowercaseChar() !in 'a'..'f' }) bad()
              out.append(hex.toInt(16).toChar())
              i += 4
            }
            else -> bad()
          }
          else -> if (c < ' ') bad() else out.append(c)
        }
      }
    }
  }

  private const val MAX_DEPTH = 32
  private val NUMBER = Regex("-?[0-9]+(\\.[0-9]+)?([eE][+-]?[0-9]+)?")
}
