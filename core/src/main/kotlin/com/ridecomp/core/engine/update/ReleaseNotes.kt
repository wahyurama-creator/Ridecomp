package com.ridecomp.core.engine.update

import com.ridecomp.core.model.AppLanguage

/** One change of a release: a short [title] and what it means ([detail], may be empty). Plain text. */
public data class ReleaseChange(val title: String, val detail: String)

/** The start of a sentence about a release: its first [titles] and how many [others] it does not name. */
public data class ReleaseHeadline(val titles: List<String>, val others: Int)

/**
 * What a release changes (T33.2), read from the text of its GitHub page. The format is fixed by
 * `docs/templates/RELEASE_NOTES.md`; anything else gives empty lists and the app shows only the version.
 * The text is untrusted input: marks and links are removed, lengths and counts are limited (SEC-IN).
 */
public data class ReleaseNotes(val news: List<ReleaseChange>, val fixes: List<ReleaseChange>) {
    val all: List<ReleaseChange> get() = news + fixes

    /** Titles after the first one start small, except abbreviations ("GPS"). */
    public fun headline(maxTitles: Int): ReleaseHeadline {
        val titles = all.take(maxTitles).mapIndexed { index, change ->
            // shortcut: a name ("Strava …") also starts small, so the template keeps names out of the first word.
            val isWord = change.title.getOrNull(1)?.isUpperCase() == false
            if (index > 0 && isWord) change.title.replaceFirstChar(Char::lowercase) else change.title
        }
        return ReleaseHeadline(titles, all.size - titles.size)
    }

    public companion object {
        public const val MAX_CHANGES: Int = 20
        public const val MAX_TITLE_CHARS: Int = 80
        public const val MAX_DETAIL_CHARS: Int = 300

        /** Sections of the template; `scripts/check-release-notes.py` checks the same ones. */
        private const val NEWS_ID = "Yang baru"
        private const val FIXES_ID = "Perbaikan"
        private const val NEWS_EN = "What's new"
        private const val FIXES_EN = "Fixes"
        private const val HEADING = "## "
        private const val BULLET = "- "
        private const val ELLIPSIS = "…"

        private val BOLD_TITLE = Regex("""^\*\*(.+?)\*\*(.*)$""")
        private val LINK = Regex("""!?\[([^\]]*)]\([^)]*\)""")

        /** Marks and invisible characters, except the joiner inside an emoji. */
        private val MARKS = Regex("""[*`\p{C}&&[^\u200D]]""")

        public fun parse(text: String, language: String): ReleaseNotes = if (AppLanguage.isIndonesian(language)) {
            ReleaseNotes(changes(text, NEWS_ID), changes(text, FIXES_ID))
        } else {
            ReleaseNotes(changes(text, NEWS_EN), changes(text, FIXES_EN))
        }

        private fun changes(text: String, heading: String): List<ReleaseChange> = text.lineSequence()
            .map(String::trim)
            .dropWhile { it != HEADING + heading }
            .drop(1)
            .takeWhile { !it.startsWith(HEADING) }
            .filter { it.startsWith(BULLET) }
            .take(MAX_CHANGES)
            .map { change(it.removePrefix(BULLET)) }
            .filter { it.title.isNotEmpty() }
            .toList()

        private fun change(line: String): ReleaseChange {
            val (title, detail) = BOLD_TITLE.matchEntire(line)?.destructured ?: return ReleaseChange(title(line), "")
            return ReleaseChange(title(title), plain(detail).trimStart(',', ':', '.', ' ').limit(MAX_DETAIL_CHARS))
        }

        private fun title(text: String) = plain(text).removeSuffix(".").limit(MAX_TITLE_CHARS)

        private fun plain(text: String) = text.replace(LINK, "$1").replace(MARKS, "").trim()

        private fun String.limit(max: Int) = if (length <= max) this else take(max - 1) + ELLIPSIS
    }
}
