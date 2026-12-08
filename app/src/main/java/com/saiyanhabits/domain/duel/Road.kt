package com.saiyanhabits.domain.duel

import com.saiyanhabits.domain.dd.CardType
import com.saiyanhabits.domain.dd.DCard
import com.saiyanhabits.domain.dd.DdDecks
import com.saiyanhabits.domain.dd.SubKind
import kotlin.random.Random

/** What waits on a spot of the map. */
enum class NodeKind(val label: String, val help: String) {
    START("Start", "Where you set off."),
    FIGHT("Fight", "A duel. Win for Zeni and a new card."),
    ELITE("Elite", "A tough duel. Bigger rewards."),
    CAPSULE("Capsule", "Something inside: Zeni, a card, a heal... or a trap."),
    SHOP("Shop", "Bulma's travelling shop: buy cards, heal, or drop a card."),
    REST("Rest", "Recover LP, or train a monster (+300 ATK and DEF)."),
    EVENT("Event", "Someone on the road wants something."),
    DRAGON_BALL("Dragon Ball", "One of the seven."),
    BOSS("Boss", "The region's boss. Beat them to clear it."),
}

/** A spot on the map, placed on a 0-1 square (y = 0 at the top). */
data class RoadNode(val id: Int, val x: Float, val y: Float, val kind: NodeKind)

/** A rival wandering the map. */
data class Rival(val name: String, val art: String, val at: Int)

data class RoadMap(val nodes: List<RoadNode>, val edges: List<Pair<Int, Int>>, val start: Int, val boss: Int) {
    val neighbours: Map<Int, List<Int>> by lazy {
        val m = HashMap<Int, MutableList<Int>>()
        for ((a, b) in edges) {
            m.getOrPut(a) { mutableListOf() } += b
            m.getOrPut(b) { mutableListOf() } += a
        }
        m
    }

    /** Fewest steps from [from] to every spot. */
    fun distances(from: Int): Map<Int, Int> {
        val dist = HashMap<Int, Int>()
        val queue = ArrayDeque<Int>()
        dist[from] = 0
        queue += from
        while (queue.isNotEmpty()) {
            val n = queue.removeFirst()
            for (m in neighbours[n].orEmpty()) if (m !in dist) {
                dist[m] = dist.getValue(n) + 1
                queue += m
            }
        }
        return dist
    }
}

/** A run across one region: where you are, what you carry, what's done. */
data class RoadRun(
    val map: RoadMap,
    val at: Int,
    val life: Int,
    val maxLife: Int,
    val zeni: Int,
    val deck: List<DCard>,
    /** Movement cards in hand, 1 to 6. */
    val moves: List<Int>,
    val turnsLeft: Int,
    val cleared: Set<Int>,
    val dragonBalls: Int,
    val rivals: List<Rival>,
    val won: Boolean = false,
    val lost: Boolean = false,
)

/** An event on the road: a question and two answers. */
data class RoadEvent(val id: String, val who: String, val art: String, val text: String, val yes: String, val no: String)

/** What a capsule held. */
sealed interface CapsuleFind {
    data class Zeni(val amount: Int) : CapsuleFind
    data class Card(val card: DCard) : CapsuleFind
    data class Heal(val amount: Int) : CapsuleFind
    data class Trap(val damage: Int) : CapsuleFind
}

object RoadRules {
    const val ROWS = 9
    const val START_LIFE = 8000
    const val MAX_LIFE = 8000
    const val TURNS = 15
    const val HAND_MOVES = 3
    const val BOSS_LIFE = 8000
    const val ELITE_LIFE = 6000
    const val FIGHT_LIFE = 4000
    const val RIVAL_LIFE = 6000

    /**
     * A region map: rows from the start (bottom) to the boss (top), three
     * spots a row in between, each joined to one or two spots in the row
     * above and sometimes to a neighbour in its own row.
     */
    fun generate(random: Random): RoadMap {
        val nodes = ArrayList<RoadNode>()
        val rows = ArrayList<List<Int>>()
        for (r in 0 until ROWS) {
            val y = 0.94f - r * (0.88f / (ROWS - 1))
            val count = if (r == 0 || r == ROWS - 1) 1 else 3
            val ids = (0 until count).map { i ->
                val x = if (count == 1) 0.5f else 0.18f + i * 0.32f + (random.nextFloat() - 0.5f) * 0.12f
                val jy = if (count == 1) 0f else (random.nextFloat() - 0.5f) * 0.04f
                nodes += RoadNode(nodes.size, x, y + jy, NodeKind.FIGHT)
                nodes.size - 1
            }
            rows += ids
        }
        val edges = LinkedHashSet<Pair<Int, Int>>()
        fun link(a: Int, b: Int) { edges += if (a < b) a to b else b to a }
        for (r in 0 until ROWS - 1) {
            val here = rows[r]
            val up = rows[r + 1]
            for (n in here) {
                // The nearest spot above, and sometimes a second.
                val sorted = up.sortedBy { kotlin.math.abs(nodes[it].x - nodes[n].x) }
                link(n, sorted[0])
                if (sorted.size > 1 && random.nextFloat() < 0.45f) link(n, sorted[1])
            }
            // Every spot above can be reached.
            for (u in up) if (edges.none { (a, b) -> (a == u && b in here) || (b == u && a in here) }) {
                link(u, here.minBy { kotlin.math.abs(nodes[it].x - nodes[u].x) })
            }
            // A sideways path now and then.
            if (here.size == 3 && random.nextFloat() < 0.35f) link(here[0], here[1])
            if (here.size == 3 && random.nextFloat() < 0.35f) link(here[1], here[2])
        }
        // What's where: a mix, with elites and Dragon Balls further up.
        val middle = rows.subList(1, ROWS - 1).flatten()
        val kinds = HashMap<Int, NodeKind>()
        val upper = rows.subList(4, ROWS - 1).flatten().shuffled(random)
        upper.take(2).forEach { kinds[it] = NodeKind.ELITE }
        val free = middle.filter { it !in kinds }.shuffled(random).toMutableList()
        fun place(kind: NodeKind, n: Int) = repeat(n) { if (free.isNotEmpty()) kinds[free.removeAt(0)] = kind }
        place(NodeKind.DRAGON_BALL, 2)
        place(NodeKind.SHOP, 2)
        place(NodeKind.REST, 2)
        place(NodeKind.EVENT, 4)
        place(NodeKind.CAPSULE, 4)
        val start = rows.first().single()
        val boss = rows.last().single()
        val typed = nodes.map { n ->
            n.copy(kind = when (n.id) {
                start -> NodeKind.START
                boss -> NodeKind.BOSS
                else -> kinds[n.id] ?: NodeKind.FIGHT
            })
        }
        return RoadMap(typed, edges.toList(), start, boss)
    }

    fun newRun(deck: List<DCard>, random: Random): RoadRun {
        val map = generate(random)
        val rivalSpots = map.nodes.filter { it.kind == NodeKind.FIGHT && it.y < 0.6f }.shuffled(random).take(2)
        val rivals = rivalSpots.mapIndexed { i, n -> RIVALS[i % RIVALS.size].copy(at = n.id) }
        return RoadRun(
            map = map, at = map.start, life = START_LIFE, maxLife = MAX_LIFE, zeni = 0, deck = deck,
            moves = List(HAND_MOVES) { drawMove(random) }, turnsLeft = TURNS, cleared = setOf(map.start),
            dragonBalls = 0, rivals = rivals,
        )
    }

    fun drawMove(random: Random): Int = random.nextInt(1, 7)

    /**
     * Where a movement card of [steps] can take you: spots exactly that many
     * steps away. If nothing is that far, the farthest spots instead.
     */
    fun destinations(run: RoadRun, steps: Int): List<Int> {
        val dist = run.map.distances(run.at)
        val exact = dist.filter { it.value == steps }.keys.toList()
        if (exact.isNotEmpty()) return exact
        val far = dist.values.maxOrNull() ?: 0
        return dist.filter { it.value == far && it.value > 0 }.keys.toList()
    }

    /** Moves you with the movement card at [card] to [to]: uses a turn and deals a new card. Rivals then move. */
    fun move(run: RoadRun, card: Int, to: Int, random: Random): RoadRun {
        val moves = run.moves.toMutableList().also { it[card] = drawMove(random) }
        val moved = run.copy(at = to, moves = moves, turnsLeft = run.turnsLeft - 1)
        return moveRivals(moved, random)
    }

    /** Each rival takes a step towards you, two times in three. */
    fun moveRivals(run: RoadRun, random: Random): RoadRun {
        val dist = run.map.distances(run.at)
        return run.copy(rivals = run.rivals.map { r ->
            if (r.at == run.at || random.nextInt(3) == 0) return@map r
            val next = run.map.neighbours[r.at].orEmpty().minByOrNull { dist[it] ?: 99 } ?: r.at
            r.copy(at = next)
        })
    }

    /** The rival on your spot, if one caught you (or you landed on one). */
    fun rivalHere(run: RoadRun): Rival? = run.rivals.firstOrNull { it.at == run.at }

    /** A fight's reward in Zeni. */
    fun zeniFor(kind: NodeKind, random: Random): Int = when (kind) {
        NodeKind.ELITE -> random.nextInt(35, 56)
        NodeKind.BOSS -> 100
        else -> random.nextInt(15, 26)
    }

    /** Three cards to choose one from after a win: pricier picks after elites and rivals. */
    fun rewardChoices(pool: List<DCard>, rare: Boolean, random: Random): List<DCard> =
        pool.filter { it.sub != SubKind.FUSION && (!rare || it.type != CardType.MONSTER || it.level >= 5) }.shuffled(random).take(3)

    /** An enemy deck: a random deck, leaning on villains for elites and bosses. */
    fun enemyDeck(pool: List<DCard>, kind: NodeKind, random: Random): List<DCard> = when (kind) {
        NodeKind.BOSS, NodeKind.ELITE -> DdDecks.random(pool, random, prefer = setOf("Alien", "Saiyan", "Android", "Majin", "Demon"))
        else -> DdDecks.random(pool, random)
    }

    fun enemyLife(kind: NodeKind): Int = when (kind) {
        NodeKind.BOSS -> BOSS_LIFE
        NodeKind.ELITE -> ELITE_LIFE
        else -> FIGHT_LIFE
    }

    fun openCapsule(pool: List<DCard>, random: Random): CapsuleFind = when (random.nextInt(100)) {
        in 0 until 40 -> CapsuleFind.Zeni(random.nextInt(15, 31))
        in 40 until 65 -> CapsuleFind.Card(pool.filter { it.sub != SubKind.FUSION }.random(random))
        in 65 until 85 -> CapsuleFind.Heal(1500)
        else -> CapsuleFind.Trap(1000)
    }

    /** A monster trained at a rest stop: +300 ATK and DEF, marked with a +. */
    fun train(card: DCard): DCard = card.copy(id = card.id.removeSuffix("+") + "+", name = card.name.removeSuffix("+") + "+", atk = card.atk + 300, def = card.def + 300)

    fun heal(run: RoadRun, amount: Int): RoadRun = run.copy(life = minOf(run.maxLife, run.life + amount))

    fun cardPrice(card: DCard): Int = if (card.type == CardType.MONSTER) 10 + card.level * 5 else 30
    const val HEAL_PRICE = 15
    const val HEAL_AMOUNT = 2000
    const val REMOVE_PRICE = 25
    const val REST_HEAL = 3000

    val RIVALS = listOf(
        Rival("Raditz", "raditz", 0),
        Rival("Nappa", "nappa", 0),
    )

    /** The region's boss. */
    val BOSS = Rival("Vegeta", "vegeta_saiyan_saga", 0)

    val EVENTS = listOf(
        RoadEvent("oolong", "Oolong", "oolong", "Oolong waves a capsule at you. \"Mystery capsule, twenty Zeni. Could be anything! Probably something good!\"", "Buy it (20 Zeni)", "No thanks"),
        RoadEvent("korin", "Korin", "korin", "Korin's tower rises into the clouds. \"Climb it if you want a bean. It's a long way up.\"", "Climb (lose 1000 LP, gain a Senzu Bean card)", "Leave it"),
        RoadEvent("roshi", "Master Roshi", "master_roshi_max_power", "Master Roshi looks up from his magazine. \"Training, or a nap? Both build character.\"", "Train (lose 500 LP, train a random monster)", "Nap (gain 1500 LP)"),
        RoadEvent("baba", "Fortuneteller Baba", "fortuneteller_baba", "Baba's crystal ball glows. \"For fifteen Zeni, I'll find you a shortcut through time.\"", "Pay 15 Zeni (+2 turns)", "No thanks"),
        RoadEvent("yamcha", "Yamcha", "yamcha_wolf_fang_fist", "A desert bandit blocks the road. \"Toll's ten Zeni. Or we fight for it.\"", "Fight him (win 40 Zeni)", "Pay 10 Zeni"),
        RoadEvent("bulma", "Bulma", "bulma_capsule_corp", "Bulma's car has broken down. \"Help me fix it? I'll make it worth your while.\"", "Help (lose a turn, get 30 Zeni)", "Walk on"),
    )
}
