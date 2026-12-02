package com.saiyanhabits.domain

import kotlin.random.Random

/** One block on a book page: a paragraph, chapter heading, list item, footnote, crossed-out text or illustration. */
data class BookBlock(val kind: String, val text: String, val image: String? = null)

/** Piccolo's take on a book: what he says at the start, midway and at the end, and his grade. */
data class PiccoloTake(
    val start: String,
    val mid: String,
    val end: String,
    val grade: String,
    /** What he says when your grade is higher, lower or the same as his. */
    val higher: String,
    val lower: String,
    val same: String,
)

/** A book written by someone in the game (assets/books/books.json). */
data class Book(
    val id: String,
    val title: String,
    val subtitle: String,
    val series: String,
    val volume: Int,
    val of: Int,
    val author: String,
    val genre: String,
    val blurb: String,
    val words: Int,
    val piccolo: PiccoloTake,
    val pages: List<List<BookBlock>>,
) {
    /** "Volume 2 of 4", or blank. */
    val volumeLabel: String get() = if (volume > 0 && of > 0) "Volume $volume of $of" else ""
    val minutes: Int get() = (words / 200).coerceAtLeast(1)
}

/** Where you are in a book, for Piccolo's calls. */
enum class ReadingStage { START, MID, END }

/** How your grade compares with Piccolo's. */
enum class GradeComparison { HIGHER, LOWER, SAME }

/** Book rules. No app state, so they can be tested. */
object BookRules {

    val GRADES = listOf("S", "A", "B", "C", "D")

    /**
     * The day's three books on sale: picked from those you didn't own at the
     * start of the day, the same all day.
     */
    fun offers(allIds: List<String>, ownedBeforeToday: Set<String>, epochDay: Long, count: Int): List<String> =
        allIds.filter { it !in ownedBeforeToday }.sorted().shuffled(Random(epochDay * 977 + 3)).take(count)

    /** The page where "midway" starts. */
    fun midPage(pageCount: Int): Int = (pageCount / 2).coerceAtLeast(1)

    /** True once the last page has been reached. */
    fun isFinished(furthestPage: Int, pageCount: Int): Boolean = pageCount > 0 && furthestPage >= pageCount - 1

    /** Which of Piccolo's takes you've reached: the end once finished, midway from the middle page, else the start. */
    fun stage(furthestPage: Int, pageCount: Int, finished: Boolean): ReadingStage = when {
        finished || isFinished(furthestPage, pageCount) -> ReadingStage.END
        furthestPage >= midPage(pageCount) -> ReadingStage.MID
        else -> ReadingStage.START
    }

    /** Your grade against Piccolo's: S is the highest, D the lowest. */
    fun compare(yours: String, his: String): GradeComparison {
        val a = GRADES.indexOf(yours)
        val b = GRADES.indexOf(his)
        return when {
            a == b -> GradeComparison.SAME
            a < b -> GradeComparison.HIGHER
            else -> GradeComparison.LOWER
        }
    }
}

/** Reads books.json. */
object BookParser {
    fun parse(text: String): List<Book> = (MiniJson.parse(text) as List<*>).map { it as Map<*, *> }.map { o ->
        val p = o["piccolo"] as Map<*, *>
        fun s(m: Map<*, *>, k: String) = m[k] as? String ?: ""
        Book(
            id = s(o, "id"),
            title = s(o, "title"),
            subtitle = s(o, "subtitle"),
            series = s(o, "series"),
            volume = (o["volume"] as? Number)?.toInt() ?: 0,
            of = (o["of"] as? Number)?.toInt() ?: 0,
            author = s(o, "author"),
            genre = s(o, "genre"),
            blurb = s(o, "blurb"),
            words = (o["words"] as? Number)?.toInt() ?: 0,
            piccolo = PiccoloTake(s(p, "start"), s(p, "mid"), s(p, "end"), s(p, "grade"), s(p, "higher"), s(p, "lower"), s(p, "same")),
            pages = (o["pages"] as List<*>).map { page ->
                (page as List<*>).map { it as Map<*, *> }.map { b -> BookBlock(s(b, "k"), s(b, "t"), b["n"] as? String) }
            },
        )
    }
}
