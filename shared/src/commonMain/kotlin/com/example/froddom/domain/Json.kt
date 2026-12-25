package com.example.froddom.domain

/** Session 77: a small JSON reader for the Vision blueprints. Objects come back as maps, arrays as lists, numbers as doubles; no Android, no libraries. */
internal object Json {
  /** The value [text] holds, or null when it is not one well-formed JSON value (`null` itself reads as null too). */
  fun parse(text: String): Any? = try {
    Reader(text).document()
  } catch (_: Malformed) {
    null
  }

  private class Malformed : Exception()

  private class Reader(private val s: String) {
    private var i = 0
    private var depth = 0

    fun document(): Any? = value().also { space(); if (i < s.length) throw Malformed() }

    private fun space() { while (i < s.length && s[i] in " \t\r\n\uFEFF") i++ }
    private fun peek(): Char { space(); return if (i < s.length) s[i] else throw Malformed() }
    private fun expect(c: Char) { if (peek() != c) throw Malformed(); i++ }
    private fun word(w: String, v: Any?): Any? = if (s.startsWith(w, i)) v.also { i += w.length } else throw Malformed()

    private fun value(): Any? = when (peek()) {
      '{' -> nested { obj() }
      '[' -> nested { arr() }
      '"' -> string()
      't' -> word("true", true)
      'f' -> word("false", false)
      'n' -> word("null", null)
      else -> number()
    }

    private fun <T> nested(read: () -> T): T {
      if (++depth > 64) throw Malformed()
      return read().also { depth-- }
    }

    private fun obj(): Map<String, Any?> {
      expect('{')
      val out = LinkedHashMap<String, Any?>()
      if (peek() == '}') { i++; return out }
      while (true) {
        if (peek() != '"') throw Malformed()
        val k = string()
        expect(':')
        out[k] = value()
        if (peek() == ',') i++ else { expect('}'); return out }
      }
    }

    private fun arr(): List<Any?> {
      expect('[')
      val out = ArrayList<Any?>()
      if (peek() == ']') { i++; return out }
      while (true) {
        out += value()
        if (peek() == ',') i++ else { expect(']'); return out }
      }
    }

    private fun string(): String {
      expect('"')
      val b = StringBuilder()
      while (true) {
        if (i >= s.length) throw Malformed()
        when (val c = s[i++]) {
          '"' -> return b.toString()
          '\\' -> {
            if (i >= s.length) throw Malformed()
            when (val e = s[i++]) {
              '"', '\\', '/' -> b.append(e)
              'n' -> b.append('\n')
              't' -> b.append('\t')
              'r' -> b.append('\r')
              'b' -> b.append('\b')
              'f' -> b.append('\u000C')
              'u' -> {
                if (i + 4 > s.length) throw Malformed()
                b.append((s.substring(i, i + 4).toIntOrNull(16) ?: throw Malformed()).toChar())
                i += 4
              }
              else -> throw Malformed()
            }
          }
          else -> if (c < ' ') throw Malformed() else b.append(c)
        }
      }
    }

    private fun number(): Double {
      val from = i
      while (i < s.length && (s[i].isDigit() || s[i] in "+-.eE")) i++
      return s.substring(from, i).toDoubleOrNull()?.takeIf { it.isFinite() } ?: throw Malformed()
    }
  }
}
