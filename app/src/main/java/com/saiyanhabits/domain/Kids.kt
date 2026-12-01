package com.saiyanhabits.domain

import kotlin.random.Random

/** One of the owner's children, for age-matched ideas. */
data class Kid(val name: String, val birthYear: Int, val birthMonth: Int) {
    /** Age in whole months on the day [year]-[month]. */
    fun ageMonths(year: Int, month: Int): Int = ((year - birthYear) * 12 + (month - birthMonth)).coerceAtLeast(0)
}

/** A play idea from Bulma (assets/dialogue/bulma_kids.json). */
data class PlayIdea(
    val id: String,
    val title: String,
    val how: String,
    val minMonths: Int,
    val maxMonths: Int,
    val minutes: Int,
    /** 0 none, 1 some, 2 messy. */
    val mess: Int,
    /** indoor, outdoor or either. */
    val place: String,
    /** calm or active. */
    val energy: String,
    /** Needs small parts: never suggested under 3. */
    val smallParts: Boolean,
) {
    fun suits(ageMonths: Int): Boolean = ageMonths in minMonths..maxMonths && !(smallParts && ageMonths < 36)
    val indoors: Boolean get() = place != "outdoor"
    val messLabel: String get() = listOf("No mess", "A bit messy", "Messy").getOrElse(mess) { "" }
    val placeLabel: String get() = when (place) { "indoor" -> "Indoors"; "outdoor" -> "Outside"; else -> "In or out" }
}

data class ProjectIdea(val id: String, val title: String, val steps: List<String>)

data class DadWin(val name: String, val detail: String)

data class KidsBook(
    val ideas: List<PlayIdea>,
    val projects: List<ProjectIdea>,
    val momentPrompts: List<String>,
    val dadWins: List<DadWin>,
    val intro: List<String>,
)

/** How much time there is for a rainy-day idea. */
enum class TimeBudget(val label: String, val maxMinutes: Int) {
    QUICK("10 min", 10),
    SHORT("20 min", 20),
    LONG("45 min+", 999),
}

/** Bulma's kid rules. No app state, so they can be tested. */
object KidsRules {

    /** An age as people say it: "11 months", "1 year 2 months", "3 years". */
    fun ageLabel(months: Int): String {
        val y = months / 12
        val m = months % 12
        return when {
            y == 0 -> if (m == 1) "1 month" else "$m months"
            m == 0 -> if (y == 1) "1 year" else "$y years"
            else -> (if (y == 1) "1 year" else "$y years") + " " + (if (m == 1) "1 month" else "$m months")
        }
    }

    /** The day's idea for a child: the same all day, different for each child. */
    fun ideaOfDay(ideas: List<PlayIdea>, ageMonths: Int, epochDay: Long, kidIndex: Int, skip: Int = 0): PlayIdea? {
        val fits = ideas.filter { it.suits(ageMonths) }.sortedBy { it.id }
        if (fits.isEmpty()) return null
        return fits.shuffled(Random(epochDay * 131 + kidIndex * 17))[skip.mod(fits.size)]
    }

    /**
     * A rainy-day idea: indoors, for every child in [ages], calm or active as
     * asked, within the time there is. Null if nothing fits.
     */
    fun rainyDay(ideas: List<PlayIdea>, ages: List<Int>, active: Boolean, time: TimeBudget, random: Random, not: String? = null): PlayIdea? {
        val fits = ideas.filter { idea ->
            idea.indoors && ages.all { idea.suits(it) } && (idea.energy == "active") == active && idea.minutes <= time.maxMinutes
        }
        val pool = fits.filter { it.id != not }.ifEmpty { fits }
        return if (pool.isEmpty()) null else pool[random.nextInt(pool.size)]
    }

    /** Kids stored as text: "name|year|month;name|year|month". */
    fun encode(kids: List<Kid>): String = kids.joinToString(";") { "${it.name.replace("|", " ").replace(";", " ")}|${it.birthYear}|${it.birthMonth}" }

    fun decode(text: String): List<Kid> = text.split(";").mapNotNull { part ->
        val bits = part.split("|")
        if (bits.size != 3) return@mapNotNull null
        val y = bits[1].toIntOrNull() ?: return@mapNotNull null
        val m = bits[2].toIntOrNull()?.takeIf { it in 1..12 } ?: return@mapNotNull null
        Kid(bits[0], y, m)
    }
}

/** Reads bulma_kids.json. */
object KidsParser {
    fun parse(text: String): KidsBook {
        val root = MiniJson.parse(text) as Map<*, *>
        fun list(key: String): List<*> = root[key] as? List<*> ?: emptyList<Any>()
        fun num(o: Map<*, *>, k: String): Int = (o[k] as Number).toInt()
        val ideas = list("ideas").map { it as Map<*, *> }.map { o ->
            PlayIdea(
                id = o["id"] as String,
                title = o["title"] as String,
                how = o["how"] as String,
                minMonths = num(o, "minMonths"),
                maxMonths = num(o, "maxMonths"),
                minutes = num(o, "minutes"),
                mess = num(o, "mess"),
                place = o["place"] as String,
                energy = o["energy"] as String,
                smallParts = o["smallParts"] == true,
            )
        }
        val projects = list("projects").map { it as Map<*, *> }.map { o ->
            ProjectIdea(o["id"] as String, o["title"] as String, (o["steps"] as List<*>).map { it.toString() })
        }
        val dadWins = list("dadWins").map { it as Map<*, *> }.map { o -> DadWin(o["name"] as String, o["detail"] as String) }
        return KidsBook(ideas, projects, list("momentPrompts").map { it.toString() }, dadWins, list("intro").map { it.toString() })
    }
}
