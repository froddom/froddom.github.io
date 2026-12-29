package com.example.froddom.domain

/** Session 104: where the reader of a paged guide is: [page] of [pages], counted from 1. Pure; it never leaves its pages. */
data class GuidePager(val pages: Int, val page: Int = 1) {
  init { require(pages >= 1 && page in 1..pages) { "no page $page of $pages" } }

  val first: Boolean get() = page == 1
  val last: Boolean get() = page == pages
  val label: String get() = "Page $page of $pages"

  fun next(): GuidePager = if (last) this else copy(page = page + 1)
  fun back(): GuidePager = if (first) this else copy(page = page - 1)

  companion object {
    const val ENDGAME = 3
    const val CAMPAIGN = 4
  }
}
