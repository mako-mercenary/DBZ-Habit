package com.saiyanhabits.domain.duel

import com.saiyanhabits.domain.MiniJson
import kotlin.random.Random

/**
 * Dragon Road duels: a lane-based card battle. Each side has 20 life, three
 * fighter lanes and two face-down counter slots. Ki grows by one each turn
 * (to 10) and pays for cards. A turn ends with either an attack (every ready
 * fighter strikes the lane opposite) or a charge (no attack, +2 ki next turn).
 */

enum class DuelKind { FIGHTER, TECHNIQUE, COUNTER, TRANSFORM }

enum class Keyword(val label: String, val help: String) {
    RUSH("Rush", "Can attack the turn it's played."),
    REGEN("Regen", "Heals 1 at the start of your turn."),
    RAGE("Rage", "Gains +1 power each time it survives damage."),
    FLY("Fly", "Attacks the opponent directly, over any defender."),
    PIERCE("Pierce", "Damage beyond what kills a defender hits the opponent."),
    BARRIER("Barrier", "Ignores the first damage it takes."),
}

data class DuelCard(
    val id: String,
    val name: String,
    val kind: DuelKind,
    val cost: Int,
    val power: Int = 0,
    val hp: Int = 0,
    val tags: List<String> = emptyList(),
    val keywords: Set<Keyword> = emptySet(),
    /** For techniques and counters: what it does. */
    val effect: String = "",
    val amount: Int = 0,
    /** The Triple Triad card whose picture it uses. */
    val art: String = "",
    val flavour: String = "",
)

/** A fighter on the field. */
data class Unit(
    val card: DuelCard,
    val power: Int,
    val hp: Int,
    val maxHp: Int,
    val keywords: Set<Keyword>,
    /** False on the turn it arrives (unless it has Rush). */
    val ready: Boolean,
    /** Skips its next attack. */
    val stunned: Boolean = false,
    /** Barrier not yet used. */
    val shield: Boolean = false,
)

data class Side(
    val life: Int,
    val ki: Int,
    val maxKi: Int,
    val banked: Int,
    val deck: List<DuelCard>,
    val hand: List<DuelCard>,
    val lanes: List<Unit?>,
    val counters: List<DuelCard?>,
    /** Damage taken next time the deck is empty. */
    val fatigue: Int = 0,
)

data class DuelState(
    val sides: List<Side>,
    /** 0 is you, 1 the opponent. */
    val turn: Int,
    val round: Int,
    val winner: Int? = null,
    val log: List<String> = emptyList(),
) {
    val me: Side get() = sides[turn]
    val foe: Side get() = sides[1 - turn]
    val over: Boolean get() = winner != null
}

/** Something a player can do. */
sealed interface DuelAction {
    data class PlayFighter(val hand: Int, val lane: Int) : DuelAction
    /** [lane] is the target lane: the enemy's for damage and stun, yours for heal; -1 when there's no target. */
    data class PlayTechnique(val hand: Int, val lane: Int) : DuelAction
    data class SetCounter(val hand: Int, val slot: Int) : DuelAction
    data class Transform(val hand: Int, val lane: Int) : DuelAction
    data object Attack : DuelAction
    data object Charge : DuelAction
}

object DuelRules {
    const val LIFE = 20
    const val LANES = 3
    const val COUNTER_SLOTS = 2
    const val MAX_KI = 10
    const val HAND_LIMIT = 7
    const val START_HAND = 4
    const val CHARGE_KI = 2
    const val MAX_BANKED = 4
    const val ROUND_LIMIT = 40

    fun start(
        deckA: List<DuelCard>,
        deckB: List<DuelCard>,
        first: Int,
        random: Random,
        lifeA: Int = LIFE,
        lifeB: Int = LIFE,
    ): DuelState {
        fun side(deck: List<DuelCard>, extra: Int, life: Int): Side {
            val shuffled = deck.shuffled(random)
            val n = START_HAND + extra
            return Side(life, 0, 0, 0, shuffled.drop(n), shuffled.take(n), List(LANES) { null }, List(COUNTER_SLOTS) { null })
        }
        // Whoever goes second starts with one card more.
        val sides = listOf(side(deckA, if (first == 0) 0 else 1, lifeA), side(deckB, if (first == 1) 0 else 1, lifeB))
        return beginTurn(DuelState(sides, first, 1), draw = false)
    }

    /** Everything the player whose turn it is can do now. */
    fun legal(state: DuelState): List<DuelAction> {
        if (state.over) return emptyList()
        val me = state.me
        val out = ArrayList<DuelAction>()
        me.hand.forEachIndexed { i, c ->
            if (c.cost > me.ki) return@forEachIndexed
            when (c.kind) {
                DuelKind.FIGHTER -> me.lanes.forEachIndexed { lane, u -> if (u == null) out += DuelAction.PlayFighter(i, lane) }
                DuelKind.COUNTER -> me.counters.forEachIndexed { slot, k -> if (k == null) out += DuelAction.SetCounter(i, slot) }
                DuelKind.TRANSFORM -> me.lanes.forEachIndexed { lane, u ->
                    if (u != null && c.tags.any { it in u.card.tags }) out += DuelAction.Transform(i, lane)
                }
                DuelKind.TECHNIQUE -> when (c.effect) {
                    "damage", "stun" -> state.foe.lanes.forEachIndexed { lane, u -> if (u != null) out += DuelAction.PlayTechnique(i, lane) }
                    "heal" -> me.lanes.forEachIndexed { lane, u -> if (u != null && u.hp < u.maxHp) out += DuelAction.PlayTechnique(i, lane) }
                    "blast" -> if (state.foe.lanes.any { it != null }) out += DuelAction.PlayTechnique(i, -1)
                    else -> out += DuelAction.PlayTechnique(i, -1)
                }
            }
        }
        out += DuelAction.Attack
        out += DuelAction.Charge
        return out
    }

    fun apply(state: DuelState, action: DuelAction, random: Random = Random.Default): DuelState {
        if (state.over || action !in legal(state)) return state
        return when (action) {
            is DuelAction.PlayFighter -> playFighter(state, action)
            is DuelAction.PlayTechnique -> playTechnique(state, action, random)
            is DuelAction.SetCounter -> setCounter(state, action)
            is DuelAction.Transform -> transform(state, action)
            DuelAction.Attack -> beginTurn(endTurn(attack(state)), draw = true)
            DuelAction.Charge -> beginTurn(endTurn(charge(state)), draw = true)
        }
    }

    // ---- helpers ----

    private fun DuelState.withMe(side: Side) = copy(sides = if (turn == 0) listOf(side, sides[1]) else listOf(sides[0], side))
    private fun DuelState.withFoe(side: Side) = copy(sides = if (turn == 0) listOf(sides[0], side) else listOf(side, sides[1]))
    private fun DuelState.say(line: String) = copy(log = (log + line).takeLast(30))
    private fun <T> List<T>.replace(i: Int, v: T): List<T> = toMutableList().also { it[i] = v }
    private fun <T> List<T>.without(i: Int): List<T> = toMutableList().also { it.removeAt(i) }
    private fun who(state: DuelState, side: Int) = if (side == 0) "You" else "Opponent"

    private fun checkWinner(state: DuelState): DuelState = when {
        state.over -> state
        state.sides[0].life <= 0 && state.sides[1].life <= 0 -> state.copy(winner = 1 - state.turn)
        state.sides[0].life <= 0 -> state.copy(winner = 1)
        state.sides[1].life <= 0 -> state.copy(winner = 0)
        else -> state
    }

    private fun spend(state: DuelState, hand: Int): Pair<DuelState, DuelCard> {
        val me = state.me
        val card = me.hand[hand]
        return state.withMe(me.copy(ki = me.ki - card.cost, hand = me.hand.without(hand))) to card
    }

    private fun unitOf(card: DuelCard): Unit =
        Unit(card, card.power, card.hp, card.hp, card.keywords, ready = Keyword.RUSH in card.keywords, shield = Keyword.BARRIER in card.keywords)

    private fun playFighter(state: DuelState, a: DuelAction.PlayFighter): DuelState {
        val (s, card) = spend(state, a.hand)
        return s.withMe(s.me.copy(lanes = s.me.lanes.replace(a.lane, unitOf(card)))).say("${who(s, s.turn)} played ${card.name}.")
    }

    private fun setCounter(state: DuelState, a: DuelAction.SetCounter): DuelState {
        val (s, card) = spend(state, a.hand)
        return s.withMe(s.me.copy(counters = s.me.counters.replace(a.slot, card))).say("${who(s, s.turn)} set a card face down.")
    }

    private fun transform(state: DuelState, a: DuelAction.Transform): DuelState {
        val (s, card) = spend(state, a.hand)
        val u = s.me.lanes[a.lane] ?: return s
        val up = u.copy(
            power = u.power + card.power,
            hp = u.hp + card.hp,
            maxHp = u.maxHp + card.hp,
            keywords = u.keywords + card.keywords,
            shield = u.shield || Keyword.BARRIER in card.keywords,
        )
        return s.withMe(s.me.copy(lanes = s.me.lanes.replace(a.lane, up))).say("${u.card.name} transforms: ${card.name}!")
    }

    /** Uses up the first face-down counter of [effect] on side [side], if there is one. */
    private fun useCounter(state: DuelState, side: Int, effect: String): DuelState? {
        val s = state.sides[side]
        val slot = s.counters.indexOfFirst { it?.effect == effect }
        if (slot < 0) return null
        val name = s.counters[slot]!!.name
        val updated = s.copy(counters = s.counters.replace(slot, null))
        val sides = if (side == 0) listOf(updated, state.sides[1]) else listOf(state.sides[0], updated)
        return state.copy(sides = sides).say("$name!")
    }

    private fun playTechnique(state: DuelState, a: DuelAction.PlayTechnique, random: Random): DuelState {
        val (spent, card) = spend(state, a.hand)
        var s = spent.say("${who(spent, spent.turn)} used ${card.name}.")
        // The opponent's Ki Barrier cancels it.
        useCounter(s, 1 - s.turn, "reflect")?.let { return it.say("${card.name} was cancelled.") }
        s = when (card.effect) {
            "damage" -> damageUnit(s, 1 - s.turn, a.lane, card.amount)
            "blast" -> (0 until LANES).fold(s) { acc, lane -> if (acc.foe.lanes[lane] != null) damageUnit(acc, 1 - acc.turn, lane, card.amount) else acc }
            "face" -> checkWinner(s.withFoe(s.foe.copy(life = s.foe.life - card.amount)))
            "heal" -> s.me.lanes[a.lane]?.let { u -> s.withMe(s.me.copy(lanes = s.me.lanes.replace(a.lane, u.copy(hp = minOf(u.maxHp, u.hp + card.amount))))) } ?: s
            "stun" -> s.foe.lanes[a.lane]?.let { u -> s.withFoe(s.foe.copy(lanes = s.foe.lanes.replace(a.lane, u.copy(stunned = true)))) } ?: s
            "draw" -> (0 until card.amount).fold(s) { acc, _ -> drawCard(acc, acc.turn) }
            "ki" -> s.withMe(s.me.copy(ki = s.me.ki + card.amount))
            else -> s
        }
        return s
    }

    /** Deals [amount] to the fighter in [lane] on side [side]; returns the state and any damage left over (for Pierce). */
    private fun hit(state: DuelState, side: Int, lane: Int, amount: Int): Pair<DuelState, Int> {
        val s = state.sides[side]
        val u = s.lanes[lane] ?: return state to amount
        if (u.shield) {
            val shielded = s.copy(lanes = s.lanes.replace(lane, u.copy(shield = false)))
            return state.copy(sides = if (side == 0) listOf(shielded, state.sides[1]) else listOf(state.sides[0], shielded))
                .say("${u.card.name}'s barrier holds.") to 0
        }
        val left = u.hp - amount
        var st = state
        val updated: Unit? = if (left > 0) {
            u.copy(hp = left, power = if (Keyword.RAGE in u.keywords) u.power + 1 else u.power)
        } else {
            // Last Stand keeps it alive with 1.
            val saved = useCounter(st, side, "endure")
            if (saved != null) {
                st = saved
                u.copy(hp = 1)
            } else {
                st = st.say("${u.card.name} is knocked out.")
                null
            }
        }
        val after = st.sides[side].copy(lanes = st.sides[side].lanes.replace(lane, updated))
        st = st.copy(sides = if (side == 0) listOf(after, st.sides[1]) else listOf(st.sides[0], after))
        return st to (amount - u.hp).coerceAtLeast(0)
    }

    private fun damageUnit(state: DuelState, side: Int, lane: Int, amount: Int): DuelState = hit(state, side, lane, amount).first

    private fun attack(state: DuelState): DuelState {
        var s = state.say("${who(state, state.turn)} attacked.")
        for (lane in 0 until LANES) {
            if (s.over) break
            val attacker = s.me.lanes[lane] ?: continue
            if (!attacker.ready || attacker.stunned) continue
            // Afterimage: the attack misses.
            val dodged = useCounter(s, 1 - s.turn, "dodge")
            if (dodged != null) {
                s = dodged.say("${attacker.card.name} missed.")
                continue
            }
            val defender = s.foe.lanes[lane]
            if (defender == null || Keyword.FLY in attacker.keywords) {
                s = checkWinner(s.withFoe(s.foe.copy(life = s.foe.life - attacker.power)))
                continue
            }
            val (afterHit, excess) = hit(s, 1 - s.turn, lane, attacker.power)
            s = afterHit
            if (Keyword.PIERCE in attacker.keywords && excess > 0) s = checkWinner(s.withFoe(s.foe.copy(life = s.foe.life - excess)))
            // The defender strikes back.
            if (s.me.lanes[lane] != null) s = hit(s, s.turn, lane, defender.power).first
        }
        return checkWinner(s)
    }

    private fun charge(state: DuelState): DuelState =
        state.withMe(state.me.copy(banked = minOf(MAX_BANKED, state.me.banked + CHARGE_KI))).say("${who(state, state.turn)} charged ki.")

    /** Hands over to the other side; stunned fighters have now skipped their attack. */
    private fun endTurn(state: DuelState): DuelState {
        if (state.over) return state
        val me = state.me.copy(lanes = state.me.lanes.map { u -> u?.copy(stunned = false, ready = true) })
        val s = state.withMe(me)
        val next = 1 - s.turn
        val round = if (next == 0) s.round + 1 else s.round
        return s.copy(turn = next, round = round)
    }

    private fun drawCard(state: DuelState, side: Int): DuelState {
        val s = state.sides[side]
        val updated = when {
            s.deck.isEmpty() -> s.copy(life = s.life - (s.fatigue + 1), fatigue = s.fatigue + 1)
            s.hand.size >= HAND_LIMIT -> s.copy(deck = s.deck.drop(1))
            else -> s.copy(deck = s.deck.drop(1), hand = s.hand + s.deck.first())
        }
        return checkWinner(state.copy(sides = if (side == 0) listOf(updated, state.sides[1]) else listOf(state.sides[0], updated)))
    }

    private fun beginTurn(state: DuelState, draw: Boolean): DuelState {
        if (state.over) return state
        if (state.round > ROUND_LIMIT) {
            // A very long duel goes to whoever has more life.
            val w = when {
                state.sides[0].life > state.sides[1].life -> 0
                state.sides[1].life > state.sides[0].life -> 1
                else -> 1
            }
            return state.copy(winner = w).say("Time! The duel goes to the higher life.")
        }
        val me = state.me
        val maxKi = minOf(MAX_KI, me.maxKi + 1)
        val healed = me.lanes.map { u -> u?.let { if (Keyword.REGEN in it.keywords) it.copy(hp = minOf(it.maxHp, it.hp + 1)) else it } }
        var s = state.withMe(me.copy(maxKi = maxKi, ki = maxKi + me.banked, banked = 0, lanes = healed))
        if (draw) s = drawCard(s, s.turn)
        return s
    }
}

/** Builds decks and reads the card list. */
object DuelDecks {
    const val DECK_SIZE = 20

    /**
     * A random 20-card deck: 12 fighters weighted towards cheap ones, 5
     * techniques, 2 counters and a transformation.
     */
    fun random(pool: List<DuelCard>, random: Random): List<DuelCard> {
        fun take(kind: DuelKind, n: Int, weight: (DuelCard) -> Int = { 1 }): List<DuelCard> {
            val options = pool.filter { it.kind == kind }.toMutableList()
            val out = ArrayList<DuelCard>()
            repeat(n) {
                if (options.isEmpty()) return@repeat
                val total = options.sumOf(weight)
                var r = random.nextInt(total)
                val pick = options.first { r -= weight(it); r < 0 }
                out += pick
                options.remove(pick)
            }
            return out
        }
        val fighters = take(DuelKind.FIGHTER, 12) { (10 - it.cost).coerceAtLeast(1) }
        return fighters + take(DuelKind.TECHNIQUE, 5) + take(DuelKind.COUNTER, 2) + take(DuelKind.TRANSFORM, 1)
    }

    fun parse(text: String): List<DuelCard> = (MiniJson.parse(text) as List<*>).map { it as Map<*, *> }.map { o ->
        fun s(k: String) = o[k] as? String ?: ""
        fun n(k: String) = (o[k] as? Number)?.toInt() ?: 0
        DuelCard(
            id = s("id"),
            name = s("name"),
            kind = DuelKind.valueOf(s("kind").uppercase()),
            cost = n("cost"),
            power = n("power"),
            hp = n("hp"),
            tags = (o["tags"] as? List<*>)?.map { it.toString() }.orEmpty(),
            keywords = (o["keywords"] as? List<*>)?.map { Keyword.valueOf(it.toString()) }?.toSet().orEmpty(),
            effect = s("effect"),
            amount = n("amount"),
            art = s("art"),
            flavour = s("flavour"),
        )
    }
}
