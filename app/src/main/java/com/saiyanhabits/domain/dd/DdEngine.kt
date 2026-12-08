package com.saiyanhabits.domain.dd

import kotlin.random.Random

/** A monster on the field. */
data class Mon(
    val uid: Int,
    val card: DCard,
    val faceUp: Boolean,
    val attackPos: Boolean,
    val summonedTurn: Int,
    val posChangedTurn: Int = -1,
    val attacks: Int = 0,
    val atkPerm: Int = 0,
    val atkTurn: Int = 0,
    val immuneUsedTurn: Int = -1,
    val ignitionTurn: Int = -1,
)

/** A spell or trap on the field. */
data class St(val uid: Int, val card: DCard, val faceUp: Boolean, val setTurn: Int, val equippedTo: Int? = null)

data class Duelist(
    val lp: Int,
    val deck: List<DCard>,
    val hand: List<DCard>,
    val extra: List<DCard>,
    val gy: List<DCard>,
    val mons: List<Mon?>,
    val sts: List<St?>,
    val field: St?,
    val normalSummoned: Boolean = false,
) {
    fun monsters(): List<Mon> = mons.filterNotNull()
    fun spellTraps(): List<St> = sts.filterNotNull() + listOfNotNull(field)
}

enum class Phase { MAIN1, BATTLE, MAIN2 }

/** What the player who must decide is being asked. */
enum class Ask { TARGET, CARD, RESPOND, DISCARD }

data class Opt(val label: String, val uid: Int = -1, val index: Int = -1)

/** A question the engine is waiting on. Answer with Move.Choose(index), or Move.Choose(-1) to pass when allowed. */
data class Pending(val player: Int, val ask: Ask, val prompt: String, val options: List<Opt>, val canPass: Boolean, val then: Task)

/** What's happening right now, for traps and effects that care. */
data class Ctx(val attacker: Int? = null, val target: Int? = null, val summoned: Int? = null, val negated: Boolean = false, val spellNegated: Boolean = false)

/** Work the engine still has to do, in order. */
sealed interface Task {
    /** Resolve [eff] for [owner]. [choice] carries the answer to a question it asked. */
    data class Resolve(val owner: Int, val source: String, val srcUid: Int, val eff: Effect, val target: Int? = null, val choice: Int? = null, val asked: Boolean = false) : Task
    data class Window(val kind: Trigger, val responder: Int) : Task
    data class Respond(val responder: Int, val kind: Trigger, val pick: Int) : Task
    data class Battle(val attacker: Int, val target: Int?) : Task
    data class SpellDone(val owner: Int, val stUid: Int, val eff: Effect?, val target: Int?) : Task
    data class SummonDone(val owner: Int, val uid: Int, val how: String) : Task
    data class Discard(val player: Int, val pick: Int? = null) : Task
    /** Sends a once-off spell or trap to the Graveyard after it resolves. */
    data class Cleanup(val owner: Int, val stUid: Int) : Task
    data object NewTurn : Task
    data object ClearCtx : Task
}

data class Game(
    val p: List<Duelist>,
    val turn: Int,
    val turnNo: Int,
    val phase: Phase,
    val pending: Pending? = null,
    val queue: List<Task> = emptyList(),
    val ctx: Ctx = Ctx(),
    val log: List<String> = emptyList(),
    val winner: Int? = null,
    val nextUid: Int = 1,
) {
    val over: Boolean get() = winner != null
    /** Whose input the game is waiting for. */
    val decider: Int get() = pending?.player ?: turn
}

/** Something a player does. */
sealed interface Move {
    data class Summon(val hand: Int, val set: Boolean, val tributes: List<Int>) : Move
    data class FlipSummon(val uid: Int) : Move
    data class ChangePos(val uid: Int) : Move
    data class SetCard(val hand: Int) : Move
    /** Activate a spell from the hand ([hand]), a set spell/trap ([stUid]), or a monster's ignition effect ([monUid]). */
    data class Activate(val hand: Int = -1, val stUid: Int = -1, val monUid: Int = -1, val target: Int? = null) : Move
    data object ToBattle : Move
    data class Attack(val attacker: Int, val target: Int?) : Move
    data object ToMain2 : Move
    data object EndTurn : Move
    data class Choose(val index: Int) : Move
}

object DdEngine {
    const val LP = 8000
    const val ZONES = 5
    const val HAND_LIMIT = 6
    const val START_HAND = 5
    const val DECK_SIZE = 40

    // ---------- small helpers ----------

    private fun <T> List<T>.set(i: Int, v: T): List<T> = toMutableList().also { it[i] = v }
    private fun <T> List<T>.without(i: Int): List<T> = toMutableList().also { it.removeAt(i) }
    private fun Game.with(i: Int, d: Duelist) = copy(p = if (i == 0) listOf(d, p[1]) else listOf(p[0], d))
    private fun Game.say(s: String) = copy(log = (log + s).takeLast(40))
    private fun Game.push(vararg t: Task) = copy(queue = t.toList() + queue)
    private fun who(i: Int) = if (i == 0) "You" else "Opponent"

    fun findMon(g: Game, uid: Int): Pair<Int, Mon>? {
        for (i in 0..1) g.p[i].mons.firstOrNull { it?.uid == uid }?.let { return i to it }
        return null
    }

    fun findSt(g: Game, uid: Int): Pair<Int, St>? {
        for (i in 0..1) g.p[i].spellTraps().firstOrNull { it.uid == uid }?.let { return i to it }
        return null
    }

    private fun statics(g: Game): List<Triple<Int, DCard, St?>> {
        // Face-up continuous/field spells and continuous traps, with their owner.
        val out = ArrayList<Triple<Int, DCard, St?>>()
        for (i in 0..1) for (st in g.p[i].spellTraps()) if (st.faceUp && st.card.sub in setOf(SubKind.CONTINUOUS, SubKind.FIELD, SubKind.EQUIP)) out += Triple(i, st.card, st)
        return out
    }

    /** A monster's ATK right now, with every boost and penalty. */
    fun atk(g: Game, owner: Int, m: Mon): Int {
        var a = m.card.atk + m.atkPerm + m.atkTurn
        for ((i, card, st) in statics(g)) {
            val e = card.effect(Trigger.STATIC) ?: continue
            if (e.act != Act.BOOST_STATIC) continue
            when (card.sub) {
                SubKind.EQUIP -> if (st?.equippedTo == m.uid) a += e.amount
                SubKind.FIELD -> if (e.filter.matches(m.card)) a += e.amount
                else -> if (i == owner && e.filter.matches(m.card)) a += e.amount
            }
        }
        // Face-up opposing monsters that weaken yours.
        for (om in g.p[1 - owner].monsters()) if (om.faceUp) om.card.effects.filter { it.trigger == Trigger.STATIC && it.act == Act.OPP_ATK_DOWN }.forEach { a -= it.amount }
        return a.coerceAtLeast(0)
    }

    fun def(m: Mon): Int = m.card.def

    private fun attackLimit(m: Mon): Int = if (m.card.has(Act.DOUBLE_ATTACK)) 2 else 1

    private fun lockedOut(g: Game, owner: Int, m: Mon): Boolean = statics(g).any { (i, card, _) ->
        i != owner && card.effect(Trigger.STATIC)?.act == Act.ATTACK_LOCK && atk(g, owner, m) >= (card.effect(Trigger.STATIC)?.amount ?: Int.MAX_VALUE)
    }

    // ---------- setting up ----------

    fun start(deckA: List<DCard>, deckB: List<DCard>, first: Int, random: Random, lpA: Int = LP, lpB: Int = LP): Game {
        fun duelist(deck: List<DCard>, lp: Int): Duelist {
            val main = deck.filter { it.sub != SubKind.FUSION }.shuffled(random)
            val extra = deck.filter { it.sub == SubKind.FUSION }
            return Duelist(lp, main.drop(START_HAND), main.take(START_HAND), extra, emptyList(), List(ZONES) { null }, List(ZONES) { null }, null)
        }
        return Game(listOf(duelist(deckA, lpA), duelist(deckB, lpB)), first, 1, Phase.MAIN1).say("${who(first)} go${if (first == 0) "" else "es"} first.")
    }

    // ---------- legal moves ----------

    /** Everything the deciding player can do now. */
    fun moves(g: Game): List<Move> {
        if (g.over) return emptyList()
        g.pending?.let { pd ->
            return pd.options.indices.map { Move.Choose(it) } + if (pd.canPass) listOf(Move.Choose(-1)) else emptyList()
        }
        val me = g.p[g.turn]
        val out = ArrayList<Move>()
        if (g.phase == Phase.BATTLE) {
            val opp = g.p[1 - g.turn]
            for (m in me.monsters()) {
                if (!m.faceUp || !m.attackPos || m.attacks >= attackLimit(m) || lockedOut(g, g.turn, m)) continue
                if (opp.monsters().isEmpty()) out += Move.Attack(m.uid, null)
                for (t in opp.monsters()) out += Move.Attack(m.uid, t.uid)
            }
            out += Move.ToMain2
            out += Move.EndTurn
            return out
        }
        val freeMon = me.mons.count { it == null }
        val freeSt = me.sts.count { it == null }
        me.hand.forEachIndexed { i, c ->
            when (c.type) {
                CardType.MONSTER -> if (!me.normalSummoned && c.sub != SubKind.FUSION) {
                    val n = c.tributes
                    val own = me.monsters()
                    if (n == 0) {
                        if (freeMon > 0) {
                            out += Move.Summon(i, false, emptyList())
                            out += Move.Summon(i, true, emptyList())
                        }
                    } else if (own.size >= n) {
                        for (combo in combos(own.map { it.uid }, n)) {
                            out += Move.Summon(i, false, combo)
                            out += Move.Summon(i, true, combo)
                        }
                    }
                }
                CardType.SPELL -> {
                    if (c.sub == SubKind.FIELD || freeSt > 0) out += activations(g, g.turn, c, hand = i)
                    if (freeSt > 0 && c.sub != SubKind.FIELD) out += Move.SetCard(i)
                }
                CardType.TRAP -> if (freeSt > 0) out += Move.SetCard(i)
            }
        }
        for (m in me.monsters()) {
            if (!m.faceUp && m.summonedTurn < g.turnNo) out += Move.FlipSummon(m.uid)
            if (m.faceUp && m.summonedTurn < g.turnNo && m.posChangedTurn < g.turnNo && m.attacks == 0) out += Move.ChangePos(m.uid)
            val ign = m.card.effect(Trigger.IGNITION)
            if (m.faceUp && ign != null && m.ignitionTurn < g.turnNo && me.lp > ign.cost.lp) out += ignitions(g, g.turn, m, ign)
        }
        for (st in me.sts.filterNotNull()) {
            if (st.faceUp) continue
            val ready = st.setTurn < g.turnNo || st.card.type == CardType.SPELL && st.card.sub != SubKind.QUICK
            if (!ready) continue
            val usable = st.card.type == CardType.SPELL || st.card.effect(Trigger.ACTIVATE) != null || st.card.sub == SubKind.CONTINUOUS
            if (usable) out += activations(g, g.turn, st.card, stUid = st.uid)
        }
        if (g.phase == Phase.MAIN1 && g.turnNo > 1) out += Move.ToBattle
        out += Move.EndTurn
        return out
    }

    private fun combos(items: List<Int>, n: Int): List<List<Int>> {
        if (n == 0) return listOf(emptyList())
        if (items.size < n) return emptyList()
        val out = ArrayList<List<Int>>()
        fun rec(start: Int, acc: List<Int>) {
            if (acc.size == n) { out += acc; return }
            for (i in start until items.size) rec(i + 1, acc + items[i])
        }
        rec(0, emptyList())
        return out
    }

    /** The ways a spell/trap card can be activated now (one per target, if it needs one). */
    private fun activations(g: Game, owner: Int, c: DCard, hand: Int = -1, stUid: Int = -1): List<Move> {
        val e = c.effect(Trigger.ACTIVATE)
        // Continuous and field cards with only lasting effects: activating places them face-up.
        if (e == null) {
            val placed = c.sub in setOf(SubKind.CONTINUOUS, SubKind.FIELD) && (c.type == CardType.SPELL || stUid >= 0)
            return if (placed) listOf(Move.Activate(hand, stUid)) else emptyList()
        }
        if (g.p[owner].lp <= e.cost.lp) return emptyList()
        if (!canResolve(g, owner, e)) return emptyList()
        val targets = targets(g, owner, e)
        return if (needsTarget(e)) targets.map { Move.Activate(hand, stUid, target = it) } else listOf(Move.Activate(hand, stUid))
    }

    private fun ignitions(g: Game, owner: Int, m: Mon, e: Effect): List<Move> {
        if (!canResolve(g, owner, e)) return emptyList()
        return if (needsTarget(e)) targets(g, owner, e).map { Move.Activate(monUid = m.uid, target = it) } else listOf(Move.Activate(monUid = m.uid))
    }

    fun needsTarget(e: Effect): Boolean = e.act in setOf(Act.DESTROY, Act.BOUNCE, Act.BOOST_TURN) ||
        (e.act == Act.BOOST_STATIC && e.trigger == Trigger.ACTIVATE)

    /** Field cards an effect could target (by uid). */
    fun targets(g: Game, owner: Int, e: Effect): List<Int> {
        val me = g.p[owner]
        val opp = g.p[1 - owner]
        fun okMon(i: Int, m: Mon) = e.filter.matches(m.card, atk(g, i, m)) && !(i != owner && m.card.has(Act.EFFECT_IMMUNE))
        return when (e.scope) {
            Scope.OPP_MONSTER -> opp.monsters().filter { okMon(1 - owner, it) }.map { it.uid }
            Scope.OPP_FACEUP_MONSTER -> opp.monsters().filter { it.faceUp && okMon(1 - owner, it) }.map { it.uid }
            Scope.OPP_SPELLTRAP -> opp.spellTraps().map { it.uid }
            Scope.OPP_CARD -> opp.monsters().filter { okMon(1 - owner, it) }.map { it.uid } + opp.spellTraps().map { it.uid }
            Scope.ANY_MONSTER -> me.monsters().filter { okMon(owner, it) }.map { it.uid } + opp.monsters().filter { okMon(1 - owner, it) }.map { it.uid }
            Scope.OWN_MONSTER -> me.monsters().filter { okMon(owner, it) }.map { it.uid }
            Scope.OWN_FACEUP_MONSTER -> me.monsters().filter { it.faceUp && okMon(owner, it) }.map { it.uid }
            else -> emptyList()
        }
    }

    /** False when an effect would do nothing at all (no targets, no cards to fetch, no room). */
    private fun canResolve(g: Game, owner: Int, e: Effect): Boolean {
        val me = g.p[owner]
        val room = me.mons.any { it == null }
        return when (e.act) {
            Act.DESTROY, Act.BOUNCE, Act.BOOST_TURN -> targets(g, owner, e).isNotEmpty()
            Act.BOOST_STATIC -> e.trigger != Trigger.ACTIVATE || targets(g, owner, e).isNotEmpty()
            Act.SPECIAL_DECK -> room && me.deck.any { it.type == CardType.MONSTER && e.filter.matches(it) }
            Act.SPECIAL_HAND -> room && me.hand.any { it.type == CardType.MONSTER && it.sub != SubKind.FUSION && e.filter.matches(it) }
            Act.SPECIAL_GY -> room && me.gy.any { it.type == CardType.MONSTER && e.filter.matches(it) }
            Act.SEARCH -> me.deck.any { e.filter.matches(it) }
            Act.FUSION -> room && fusionOptions(g, owner, e).isNotEmpty()
            Act.DESTROY_ALL -> when (e.scope) {
                Scope.OPP_SPELLTRAPS -> g.p[1 - owner].spellTraps().isNotEmpty()
                Scope.ALL_MONSTERS -> g.p.any { it.monsters().isNotEmpty() }
                else -> g.p[1 - owner].monsters().isNotEmpty()
            }
            Act.DEFENSE_ALL -> g.p[1 - owner].monsters().any { it.faceUp && it.attackPos }
            Act.DISCARD_DRAW -> me.hand.size >= 2
            else -> true
        }
    }

    /** Fusion monsters in the Extra Deck that [e] could summon, with their materials available in hand or on the field. */
    fun fusionOptions(g: Game, owner: Int, e: Effect): List<Int> {
        val me = g.p[owner]
        return me.extra.indices.filter { i ->
            val f = me.extra[i]
            (e.filter.name == null || f.fusionBy.contains(e.filter.name)) && materialsFor(me, f) != null
        }
    }

    /** The cards that would be used for [fusion]: hand indexes and field uids, one per material. */
    private fun materialsFor(me: Duelist, fusion: DCard): Pair<List<Int>, List<Int>>? {
        val usedHand = ArrayList<Int>()
        val usedField = ArrayList<Int>()
        for (name in fusion.materials) {
            val h = me.hand.indices.firstOrNull { it !in usedHand && me.hand[it].type == CardType.MONSTER && me.hand[it].name.contains(name) }
            if (h != null) { usedHand += h; continue }
            val f = me.monsters().firstOrNull { it.uid !in usedField && it.card.name.contains(name) }
            if (f != null) { usedField += f.uid; continue }
            return null
        }
        return usedHand to usedField
    }

    // ---------- applying moves ----------

    fun apply(g0: Game, move: Move, random: Random = Random.Default): Game {
        if (g0.over || move !in moves(g0)) return g0
        var g = g0
        g.pending?.let { pd ->
            val idx = (move as Move.Choose).index
            g = g.copy(pending = null)
            val then = when (val t = pd.then) {
                is Task.Resolve -> t.copy(choice = idx, asked = true)
                is Task.Respond -> t.copy(pick = idx)
                is Task.Discard -> t.copy(pick = idx)
                else -> t
            }
            return run(g.push(then), random)
        }
        val me = g.p[g.turn]
        g = when (move) {
            is Move.Summon -> summon(g, move)
            is Move.FlipSummon -> {
                val m = me.mons.first { it?.uid == move.uid }!!
                val i = me.mons.indexOf(m)
                val flipped = m.copy(faceUp = true, attackPos = true, posChangedTurn = g.turnNo)
                val ng = g.with(g.turn, me.copy(mons = me.mons.set(i, flipped))).say("${who(g.turn)} flip summoned ${m.card.name}.")
                val flip = m.card.effect(Trigger.FLIP)?.let { listOf<Task>(Task.Resolve(g.turn, m.card.name, m.uid, it)) }.orEmpty()
                ng.copy(ctx = Ctx(summoned = m.uid), queue = listOf<Task>(Task.Window(Trigger.RESP_SUMMON, 1 - g.turn)) + flip + Task.ClearCtx + ng.queue)
            }
            is Move.ChangePos -> {
                val m = me.mons.first { it?.uid == move.uid }!!
                val i = me.mons.indexOf(m)
                g.with(g.turn, me.copy(mons = me.mons.set(i, m.copy(attackPos = !m.attackPos, posChangedTurn = g.turnNo))))
                    .say("${m.card.name} changes to ${if (m.attackPos) "Defense" else "Attack"} Position.")
            }
            is Move.SetCard -> {
                val c = me.hand[move.hand]
                val slot = me.sts.indexOfFirst { it == null }
                g.with(g.turn, me.copy(hand = me.hand.without(move.hand), sts = me.sts.set(slot, St(g.nextUid, c, false, g.turnNo))))
                    .copy(nextUid = g.nextUid + 1).say("${who(g.turn)} set a card.")
            }
            is Move.Activate -> activate(g, g.turn, move)
            Move.ToBattle -> g.copy(phase = Phase.BATTLE).say("Battle Phase.")
            is Move.Attack -> {
                val (_, m) = findMon(g, move.attacker)!!
                val targetName = move.target?.let { findMon(g, it)?.second?.let { t -> if (t.faceUp) t.card.name else "a face-down monster" } } ?: "directly"
                g.say("${m.card.name} attacks ${if (move.target == null) "directly" else targetName}!")
                    .copy(ctx = Ctx(attacker = move.attacker, target = move.target))
                    .push(Task.Window(Trigger.RESP_ATTACK, 1 - g.turn), Task.Battle(move.attacker, move.target), Task.ClearCtx)
            }
            Move.ToMain2 -> g.copy(phase = Phase.MAIN2).say("Main Phase 2.")
            Move.EndTurn -> g.say("${who(g.turn)} end${if (g.turn == 0) "" else "s"} the turn.").push(Task.Discard(g.turn), Task.NewTurn)
            is Move.Choose -> g
        }
        return run(g, random)
    }

    private fun summon(g: Game, mv: Move.Summon): Game {
        var me = g.p[g.turn]
        val c = me.hand[mv.hand]
        var ng = g
        // Tributes go to the Graveyard.
        var gy = me.gy
        var mons = me.mons
        for (uid in mv.tributes) {
            val i = mons.indexOfFirst { it?.uid == uid }
            gy = gy + mons[i]!!.card
            mons = mons.set(i, null)
        }
        // Equips on tributes go too.
        val sts = me.sts.map { st -> if (st?.equippedTo != null && st.equippedTo in mv.tributes) { gy = gy + st.card; null } else st }
        val slot = mons.indexOfFirst { it == null }
        val m = Mon(g.nextUid, c, faceUp = !mv.set, attackPos = !mv.set, summonedTurn = g.turnNo)
        me = me.copy(hand = me.hand.without(mv.hand), mons = mons.set(slot, m), gy = gy, sts = sts, normalSummoned = true)
        ng = ng.with(g.turn, me).copy(nextUid = g.nextUid + 1)
        if (mv.set) return ng.say("${who(g.turn)} set a monster.")
        ng = ng.say("${who(g.turn)} ${if (mv.tributes.isEmpty()) "summoned" else "tribute summoned"} ${c.name}.")
        return ng.push(Task.SummonDone(g.turn, m.uid, if (mv.tributes.isEmpty()) "normal" else "tribute"))
    }

    private fun activate(g: Game, owner: Int, mv: Move.Activate): Game {
        var me = g.p[owner]
        // A monster's ignition effect.
        if (mv.monUid >= 0) {
            val m = me.mons.first { it?.uid == mv.monUid }!!
            val i = me.mons.indexOf(m)
            val e = m.card.effect(Trigger.IGNITION)!!
            var ng = g.with(owner, me.copy(lp = me.lp - e.cost.lp, mons = me.mons.set(i, m.copy(ignitionTurn = g.turnNo))))
                .say("${m.card.name} activates its effect.")
            if (e.cost.tributeSelf) ng = sendMonsterToGy(ng, owner, m.uid)
            return ng.push(Task.Resolve(owner, m.card.name, m.uid, e, mv.target))
        }
        // A spell or trap, from the hand or set.
        val card: DCard
        var stUid = mv.stUid
        if (mv.hand >= 0) {
            card = me.hand[mv.hand]
            me = me.copy(hand = me.hand.without(mv.hand))
            if (card.sub == SubKind.FIELD) {
                // A new field spell replaces the old one.
                val old = me.field
                me = me.copy(field = St(g.nextUid, card, true, g.turnNo), gy = me.gy + listOfNotNull(old?.card))
            } else {
                val slot = me.sts.indexOfFirst { it == null }
                me = me.copy(sts = me.sts.set(slot, St(g.nextUid, card, true, g.turnNo)))
            }
            stUid = g.nextUid
        } else {
            val st = me.sts.first { it?.uid == mv.stUid }!!
            card = st.card
            me = me.copy(sts = me.sts.set(me.sts.indexOf(st), st.copy(faceUp = true)))
        }
        val e = card.effect(Trigger.ACTIVATE)
        me = me.copy(lp = me.lp - (e?.cost?.lp ?: 0))
        var ng = g.with(owner, me).copy(nextUid = maxOf(g.nextUid, stUid + 1)).say("${who(owner)} activate${if (owner == 0) "" else "s"} ${card.name}.")
        if (card.type == CardType.SPELL) {
            // The opponent may answer a spell with a counter trap.
            ng = ng.push(Task.Window(Trigger.RESP_SPELL, 1 - owner), Task.SpellDone(owner, stUid, e, mv.target), Task.ClearCtx)
        } else {
            ng = ng.push(Task.SpellDone(owner, stUid, e, mv.target))
        }
        return ng
    }

    // ---------- the task queue ----------

    private fun run(g0: Game, random: Random): Game {
        var g = g0
        var guard = 0
        while (g.pending == null && g.queue.isNotEmpty() && !g.over && guard++ < 500) {
            val t = g.queue.first()
            g = g.copy(queue = g.queue.drop(1))
            g = when (t) {
                is Task.Resolve -> resolve(g, t, random)
                is Task.Window -> window(g, t)
                is Task.Respond -> respond(g, t)
                is Task.Battle -> battle(g, t)
                is Task.SpellDone -> spellDone(g, t)
                is Task.SummonDone -> summonDone(g, t)
                is Task.Discard -> discard(g, t)
                is Task.Cleanup -> toGy(g, t.owner, t.stUid)
                Task.NewTurn -> newTurn(g)
                Task.ClearCtx -> g.copy(ctx = Ctx())
            }
            g = checkWin(g)
        }
        return g
    }

    private fun checkWin(g: Game): Game = when {
        g.over -> g
        g.p[0].lp <= 0 && g.p[1].lp <= 0 -> g.copy(winner = 1 - g.turn, queue = emptyList(), pending = null)
        g.p[0].lp <= 0 -> g.copy(winner = 1, queue = emptyList(), pending = null).say("Your LP hit 0.")
        g.p[1].lp <= 0 -> g.copy(winner = 0, queue = emptyList(), pending = null).say("The opponent's LP hit 0.")
        else -> g
    }

    private fun summonDone(g: Game, t: Task.SummonDone): Game {
        val m = findMon(g, t.uid)?.second ?: return g
        var ng = g.copy(ctx = Ctx(summoned = t.uid)).push(Task.Window(Trigger.RESP_SUMMON, 1 - t.owner))
        val e = m.card.effect(Trigger.SUMMON)
        val fits = e != null && (e.summon == "any" || e.summon == t.how || (e.summon == "normal" && t.how == "tribute"))
        val after = ArrayList<Task>()
        if (fits) after += Task.Resolve(t.owner, m.card.name, m.uid, e!!)
        after += Task.ClearCtx
        ng = ng.copy(queue = listOf(ng.queue.first()) + after + ng.queue.drop(1))
        return ng
    }

    /** The responder may activate a set trap (or a set quick-play spell, when attacked). */
    private fun window(g: Game, t: Task.Window): Game {
        val r = g.p[t.responder]
        val options = r.sts.filterNotNull().filter { st ->
            !st.faceUp && st.setTurn < g.turnNo && when (st.card.type) {
                CardType.TRAP -> st.card.effect(t.kind) != null && respondUseful(g, t.responder, st.card.effect(t.kind)!!)
                CardType.SPELL -> st.card.sub == SubKind.QUICK && t.kind == Trigger.RESP_ATTACK && st.card.effect(Trigger.ACTIVATE)?.let { canResolve(g, t.responder, it) } == true
                else -> false
            }
        }
        if (options.isEmpty()) return g
        val what = when (t.kind) {
            Trigger.RESP_ATTACK -> "An attack is coming."
            Trigger.RESP_SUMMON -> "A monster was summoned."
            else -> "A spell was activated."
        }
        return g.copy(pending = Pending(t.responder, Ask.RESPOND, "$what Activate a card?", options.map { Opt(it.card.name, uid = it.uid) }, true, Task.Respond(t.responder, t.kind, -1)))
    }

    private fun respondUseful(g: Game, who: Int, e: Effect): Boolean = when (e.act) {
        Act.DESTROY_SUMMONED -> g.ctx.summoned?.let { uid -> findMon(g, uid)?.let { (i, m) -> e.filter.matches(m.card, atk(g, i, m)) } } == true
        Act.NEGATE_SPELL -> g.p[who].lp > e.cost.lp
        else -> true
    }

    private fun respond(g: Game, t: Task.Respond): Game {
        if (t.pick < 0) return g
        val pd = g.p[t.responder].sts.filterNotNull().filter { !it.faceUp }
        val uid = window(g.copy(pending = null), Task.Window(t.kind, t.responder)).pending?.options?.getOrNull(t.pick)?.uid ?: return g
        val st = pd.firstOrNull { it.uid == uid } ?: return g
        val me = g.p[t.responder]
        val e = st.card.effect(t.kind) ?: st.card.effect(Trigger.ACTIVATE) ?: return g
        val updated = me.copy(lp = me.lp - e.cost.lp, sts = me.sts.set(me.sts.indexOf(st), st.copy(faceUp = true)))
        val ng = g.with(t.responder, updated).say("${who(t.responder)} activate${if (t.responder == 0) "" else "s"} ${st.card.name}!")
        return ng.push(Task.SpellDone(t.responder, st.uid, e, null))
    }

    private fun spellDone(g: Game, t: Task.SpellDone): Game {
        val (_, st) = findSt(g, t.stUid) ?: return g
        if (st.card.type == CardType.SPELL && g.ctx.spellNegated) {
            return toGy(g, t.owner, st.uid).say("${st.card.name} was negated.")
        }
        val e = t.eff
        if (st.card.sub == SubKind.EQUIP) {
            // An equip attaches to its target and stays.
            val target = t.target
            if (target == null || findMon(g, target) == null) return toGy(g, t.owner, st.uid)
            val me = g.p[t.owner]
            val i = me.sts.indexOfFirst { it?.uid == st.uid }
            val m = findMon(g, target)!!.second
            return g.with(t.owner, me.copy(sts = me.sts.set(i, st.copy(faceUp = true, equippedTo = target)))).say("${st.card.name} is equipped to ${m.card.name}.")
        }
        // Once-off cards go to the Graveyard after resolving; continuous and field ones stay.
        val stays = st.card.sub in setOf(SubKind.CONTINUOUS, SubKind.FIELD)
        val tasks = ArrayList<Task>()
        if (e != null) tasks += Task.Resolve(t.owner, st.card.name, st.uid, e, t.target)
        if (!stays) tasks += Task.Cleanup(t.owner, st.uid)
        return g.copy(queue = tasks + g.queue)
    }

    private fun toGy(g: Game, owner: Int, uid: Int): Game {
        val me = g.p[owner]
        if (me.field?.uid == uid) return g.with(owner, me.copy(field = null, gy = me.gy + me.field.card))
        val i = me.sts.indexOfFirst { it?.uid == uid }
        if (i < 0) return g
        return g.with(owner, me.copy(sts = me.sts.set(i, null), gy = me.gy + me.sts[i]!!.card))
    }

    // ---------- effects ----------

    private fun resolve(g: Game, t: Task.Resolve, random: Random): Game {
        val e = t.eff
        val owner = t.owner
        val opp = 1 - owner
        val me = g.p[owner]
        // An optional effect with a target: ask (once).
        if (needsTarget(e) && t.target == null) {
            if (t.asked) {
                val pick = t.choice ?: -1
                val options = targets(g, owner, e)
                if (pick < 0 || pick >= options.size) return g
                return resolve(g, t.copy(target = options[pick]), random)
            }
            val options = targets(g, owner, e)
            if (options.isEmpty()) return g
            return g.copy(pending = Pending(owner, Ask.TARGET, "${t.source}: choose a target.", options.map { Opt(labelFor(g, it), uid = it) }, e.optional, t))
        }
        return when (e.act) {
            Act.DRAW -> (0 until e.amount).fold(g) { acc, _ -> draw(acc, owner) }.say("${who(owner)} draw${if (owner == 0) "" else "s"} ${e.amount}.")
            Act.DAMAGE -> g.with(opp, g.p[opp].copy(lp = g.p[opp].lp - e.amount)).say("${t.source} deals ${e.amount} damage.")
            Act.GAIN_LP -> g.with(owner, me.copy(lp = me.lp + e.amount)).say("${who(owner)} gain${if (owner == 0) "" else "s"} ${e.amount} LP.")
            Act.DESTROY -> {
                val target = t.target ?: return g
                if (findMon(g, target) != null) destroyMonster(g, target, byBattle = false) else findSt(g, target)?.let { (i, st) -> toGy(g, i, st.uid).say("${st.card.name} is destroyed.") } ?: g
            }
            Act.DESTROY_ALL -> {
                var ng = g
                when (e.scope) {
                    Scope.OPP_SPELLTRAPS -> for (st in g.p[opp].spellTraps()) ng = toGy(ng, opp, st.uid)
                    Scope.ALL_MONSTERS -> for (i in 0..1) for (m in g.p[i].monsters()) if (!(i != owner && m.card.has(Act.EFFECT_IMMUNE))) ng = destroyMonster(ng, m.uid, false)
                    Scope.OPP_ATTACK_POS -> for (m in g.p[opp].monsters()) if (m.faceUp && m.attackPos && !m.card.has(Act.EFFECT_IMMUNE)) ng = destroyMonster(ng, m.uid, false)
                    else -> for (m in g.p[opp].monsters()) if (!m.card.has(Act.EFFECT_IMMUNE) && e.filter.matches(m.card, atk(g, opp, m))) ng = destroyMonster(ng, m.uid, false)
                }
                ng.say("${t.source}: everything in its path is destroyed.")
            }
            Act.SPECIAL_DECK, Act.SPECIAL_HAND, Act.SPECIAL_GY, Act.SEARCH -> fetch(g, t, random)
            Act.FUSION -> fusion(g, t)
            Act.BOUNCE -> {
                val (i, m) = findMon(g, t.target ?: return g) ?: return g
                val d = g.p[i]
                val idx = d.mons.indexOf(m)
                val back = if (m.card.sub == SubKind.FUSION) d.copy(mons = d.mons.set(idx, null), extra = d.extra + m.card) else d.copy(mons = d.mons.set(idx, null), hand = d.hand + m.card)
                dropEquips(g.with(i, back), m.uid).say("${m.card.name} returns to the hand.")
            }
            Act.DEFENSE_ALL -> {
                val d = g.p[opp]
                g.with(opp, d.copy(mons = d.mons.map { m -> if (m != null && m.faceUp && m.attackPos) m.copy(attackPos = false) else m })).say("The opponent's monsters drop into Defense Position.")
            }
            Act.NEGATE_ATTACK -> g.copy(ctx = g.ctx.copy(negated = true)).say("The attack is stopped.")
            Act.DESTROY_ATTACKER -> g.ctx.attacker?.let { destroyMonster(g.copy(ctx = g.ctx.copy(negated = true)), it, false) } ?: g
            Act.DESTROY_SUMMONED -> g.ctx.summoned?.let { uid -> findMon(g, uid)?.let { destroyMonster(g, uid, false) } } ?: g
            Act.NEGATE_SPELL -> g.copy(ctx = g.ctx.copy(spellNegated = true))
            Act.BOOST_TURN -> {
                val (i, m) = findMon(g, t.target ?: return g) ?: return g
                val d = g.p[i]
                g.with(i, d.copy(mons = d.mons.set(d.mons.indexOf(m), m.copy(atkTurn = m.atkTurn + e.amount)))).say("${m.card.name} powers up: +${e.amount} ATK this turn.")
            }
            Act.BOOST_SELF -> {
                val (i, m) = findMon(g, t.srcUid) ?: return g
                val d = g.p[i]
                g.with(i, d.copy(mons = d.mons.set(d.mons.indexOf(m), m.copy(atkPerm = m.atkPerm + e.amount)))).say("${m.card.name} grows stronger: +${e.amount} ATK.")
            }
            Act.DISCARD_DRAW -> {
                if (t.choice == null) {
                    if (me.hand.isEmpty()) return g
                    return g.copy(pending = Pending(owner, Ask.CARD, "Discard a card.", me.hand.mapIndexed { i, c -> Opt(c.name, index = i) }, false, t))
                }
                val i = t.choice.coerceIn(0, me.hand.size - 1)
                draw(g.with(owner, me.copy(hand = me.hand.without(i), gy = me.gy + me.hand[i])), owner).say("${who(owner)} discard${if (owner == 0) "" else "s"} and draw${if (owner == 0) "" else "s"}.")
            }
            else -> g
        }
    }

    private fun labelFor(g: Game, uid: Int): String {
        findMon(g, uid)?.let { (i, m) -> return if (m.faceUp || i == 0) "${m.card.name} (${atk(g, i, m)} ATK)" else "Face-down monster" }
        findSt(g, uid)?.let { (i, st) -> return if (st.faceUp || i == 0) st.card.name else "Face-down card" }
        return "?"
    }

    /** Special summons and searches: choose a card from the deck, hand or Graveyard. */
    private fun fetch(g: Game, t: Task.Resolve, random: Random): Game {
        val e = t.eff
        val me = g.p[t.owner]
        val (pile, label) = when (e.act) {
            Act.SPECIAL_DECK, Act.SEARCH -> me.deck to "deck"
            Act.SPECIAL_HAND -> me.hand to "hand"
            else -> me.gy to "Graveyard"
        }
        val options = pile.indices.filter { i ->
            val c = pile[i]
            e.filter.matches(c) && (e.act == Act.SEARCH || (c.type == CardType.MONSTER && (e.act == Act.SPECIAL_GY || c.sub != SubKind.FUSION)))
        }
        if (options.isEmpty()) return g
        if (e.act != Act.SEARCH && me.mons.none { it == null }) return g
        if (t.choice == null) {
            // The same card twice is one choice.
            val distinct = options.distinctBy { pile[it].id }
            return g.copy(pending = Pending(t.owner, Ask.CARD, "${t.source}: choose from your $label.", distinct.map { Opt(pile[it].name, index = it) }, e.optional, t))
        }
        if (t.choice < 0) return g
        val distinct = options.distinctBy { pile[it].id }
        val idx = distinct.getOrNull(t.choice) ?: return g
        val card = pile[idx]
        val rest = pile.without(idx)
        var d = when (e.act) {
            Act.SPECIAL_DECK, Act.SEARCH -> me.copy(deck = rest.shuffled(random))
            Act.SPECIAL_HAND -> me.copy(hand = rest)
            else -> me.copy(gy = rest)
        }
        if (e.act == Act.SEARCH) {
            d = d.copy(hand = d.hand + card)
            return g.with(t.owner, d).say("${who(t.owner)} add${if (t.owner == 0) "" else "s"} ${card.name} to the hand.")
        }
        val slot = d.mons.indexOfFirst { it == null }
        val m = Mon(g.nextUid, card, faceUp = true, attackPos = true, summonedTurn = g.turnNo)
        d = d.copy(mons = d.mons.set(slot, m))
        return g.with(t.owner, d).copy(nextUid = g.nextUid + 1).say("${who(t.owner)} special summon${if (t.owner == 0) "" else "s"} ${card.name}.")
            .push(Task.SummonDone(t.owner, m.uid, "special"))
    }

    private fun fusion(g: Game, t: Task.Resolve): Game {
        val options = fusionOptions(g, t.owner, t.eff)
        if (options.isEmpty()) return g
        val me = g.p[t.owner]
        if (t.choice == null) {
            return g.copy(pending = Pending(t.owner, Ask.CARD, "Fusion: choose a monster.", options.map { Opt("${me.extra[it].name} (${me.extra[it].materials.joinToString(" + ")})", index = it) }, true, t))
        }
        if (t.choice < 0) return g
        val fi = options.getOrNull(t.choice) ?: return g
        val fusionCard = me.extra[fi]
        val (handIdx, fieldUids) = materialsFor(me, fusionCard) ?: return g
        var gy = me.gy + handIdx.map { me.hand[it] }
        val hand = me.hand.filterIndexed { i, _ -> i !in handIdx }
        var mons = me.mons
        for (uid in fieldUids) {
            val i = mons.indexOfFirst { it?.uid == uid }
            gy = gy + mons[i]!!.card
            mons = mons.set(i, null)
        }
        val slot = mons.indexOfFirst { it == null }
        val m = Mon(g.nextUid, fusionCard, faceUp = true, attackPos = true, summonedTurn = g.turnNo)
        val d = me.copy(hand = hand, gy = gy, mons = mons.set(slot, m), extra = me.extra.without(fi))
        var ng = g.with(t.owner, d).copy(nextUid = g.nextUid + 1).say("${fusionCard.materials.joinToString(" and ")} fuse: ${fusionCard.name}!")
        for (uid in fieldUids) ng = dropEquips(ng, uid)
        return ng.push(Task.SummonDone(t.owner, m.uid, "fusion"))
    }

    private fun dropEquips(g: Game, uid: Int): Game {
        var ng = g
        for (i in 0..1) for (st in g.p[i].sts.filterNotNull()) if (st.equippedTo == uid) ng = toGy(ng, i, st.uid)
        return ng
    }

    private fun sendMonsterToGy(g: Game, owner: Int, uid: Int): Game {
        val d = g.p[owner]
        val i = d.mons.indexOfFirst { it?.uid == uid }
        if (i < 0) return g
        return dropEquips(g.with(owner, d.copy(mons = d.mons.set(i, null), gy = d.gy + d.mons[i]!!.card)), uid)
    }

    /** Destroys a monster, sends its equips with it, and queues its "when destroyed" effects. */
    private fun destroyMonster(g: Game, uid: Int, byBattle: Boolean): Game {
        val (i, m) = findMon(g, uid) ?: return g
        var ng = sendMonsterToGy(g, i, uid).say("${m.card.name} is destroyed.")
        val triggers = m.card.effects.filter { it.trigger == Trigger.DESTROYED || (byBattle && it.trigger == Trigger.DESTROYED_BATTLE) }
        for (e in triggers) ng = ng.copy(queue = ng.queue + Task.Resolve(i, m.card.name, -1, e))
        return ng
    }

    private fun draw(g: Game, who: Int): Game {
        val d = g.p[who]
        if (d.deck.isEmpty()) return g.copy(winner = 1 - who).say("${who(who)} can't draw: the deck is empty.")
        return g.with(who, d.copy(deck = d.deck.drop(1), hand = d.hand + d.deck.first()))
    }

    // ---------- battle ----------

    private fun battle(g: Game, t: Task.Battle): Game {
        val (owner, att0) = findMon(g, t.attacker) ?: return g
        val defender = 1 - owner
        // The attack is used, whatever happens next.
        var ng = g.with(owner, g.p[owner].let { d -> d.copy(mons = d.mons.set(d.mons.indexOf(att0), att0.copy(attacks = att0.attacks + 1))) })
        if (g.ctx.negated) return ng
        val att = findMon(ng, t.attacker)!!.second
        val a = atk(ng, owner, att)
        if (t.target == null) {
            if (ng.p[defender].monsters().isNotEmpty()) return ng
            return ng.with(defender, ng.p[defender].let { it.copy(lp = it.lp - a) }).say("$a damage!")
        }
        var (_, tgt) = findMon(ng, t.target) ?: return ng
        // Attacking a face-down monster flips it.
        var flipEffect: Effect? = null
        if (!tgt.faceUp) {
            val d = ng.p[defender]
            tgt = tgt.copy(faceUp = true)
            ng = ng.with(defender, d.copy(mons = d.mons.set(d.mons.indexOfFirst { it?.uid == tgt.uid }, tgt))).say("It was ${tgt.card.name}.")
            flipEffect = tgt.card.effect(Trigger.FLIP)
        }
        val destroyedAttacker: Boolean
        val destroyedTarget: Boolean
        if (tgt.attackPos) {
            val d = atk(ng, defender, tgt)
            when {
                a > d -> { destroyedTarget = true; destroyedAttacker = false; ng = ng.with(defender, ng.p[defender].let { it.copy(lp = it.lp - (a - d)) }).say("${a - d} damage!") }
                a < d -> { destroyedTarget = false; destroyedAttacker = true; ng = ng.with(owner, ng.p[owner].let { it.copy(lp = it.lp - (d - a)) }).say("${d - a} damage back!") }
                else -> { destroyedTarget = a > 0; destroyedAttacker = a > 0 }
            }
        } else {
            val d = def(tgt)
            when {
                a > d -> {
                    destroyedTarget = true; destroyedAttacker = false
                    if (att.card.has(Act.PIERCE)) ng = ng.with(defender, ng.p[defender].let { it.copy(lp = it.lp - (a - d)) }).say("${a - d} piercing damage!")
                }
                a < d -> { destroyedTarget = false; destroyedAttacker = false; ng = ng.with(owner, ng.p[owner].let { it.copy(lp = it.lp - (d - a)) }).say("${d - a} damage back!") }
                else -> { destroyedTarget = false; destroyedAttacker = false }
            }
        }
        fun survives(i: Int, m: Mon): Pair<Boolean, Game> {
            if (!m.card.has(Act.BATTLE_IMMUNE) || m.immuneUsedTurn == ng.turnNo) return false to ng
            val d = ng.p[i]
            val idx = d.mons.indexOfFirst { it?.uid == m.uid }
            return true to ng.with(i, d.copy(mons = d.mons.set(idx, m.copy(immuneUsedTurn = ng.turnNo)))).say("${m.card.name} withstands it!")
        }
        var targetGone = false
        if (destroyedTarget) {
            val (saved, g2) = survives(defender, findMon(ng, tgt.uid)!!.second)
            ng = g2
            if (!saved) { ng = destroyMonster(ng, tgt.uid, true); targetGone = true }
        }
        if (destroyedAttacker && findMon(ng, att.uid) != null) {
            val (saved, g2) = survives(owner, findMon(ng, att.uid)!!.second)
            ng = g2
            if (!saved) ng = destroyMonster(ng, att.uid, true)
        }
        // "When this destroys a monster by battle."
        if (targetGone && findMon(ng, att.uid) != null) att.card.effect(Trigger.BATTLE_DESTROY)?.let { ng = ng.copy(queue = listOf(Task.Resolve(owner, att.card.name, att.uid, it)) + ng.queue) }
        if (flipEffect != null && findMon(ng, tgt.uid) != null) ng = ng.copy(queue = listOf(Task.Resolve(defender, tgt.card.name, tgt.uid, flipEffect)) + ng.queue)
        return ng
    }

    // ---------- turns ----------

    private fun discard(g: Game, t: Task.Discard): Game {
        val d = g.p[t.player]
        if (d.hand.size <= HAND_LIMIT) return g
        if (t.pick == null || t.pick < 0) {
            return g.copy(pending = Pending(t.player, Ask.DISCARD, "Hand limit is $HAND_LIMIT: discard a card.", d.hand.mapIndexed { i, c -> Opt(c.name, index = i) }, false, t.copy(pick = null)))
        }
        val i = t.pick.coerceIn(0, d.hand.size - 1)
        return g.with(t.player, d.copy(hand = d.hand.without(i), gy = d.gy + d.hand[i])).push(Task.Discard(t.player))
    }

    private fun newTurn(g: Game): Game {
        // End of turn: one-turn boosts wear off, attack counts reset.
        var ng = g
        for (i in 0..1) ng = ng.with(i, ng.p[i].let { d -> d.copy(mons = d.mons.map { it?.copy(atkTurn = 0, attacks = 0) }, normalSummoned = false) })
        val next = 1 - g.turn
        ng = ng.copy(turn = next, turnNo = g.turnNo + 1, phase = Phase.MAIN1).say("— ${if (next == 0) "Your" else "Opponent's"} turn —")
        ng = draw(ng, next)
        if (ng.over) return ng
        // Standby Phase effects.
        val tasks = ArrayList<Task>()
        for (m in ng.p[next].monsters()) if (m.faceUp) m.card.effect(Trigger.STANDBY)?.let { tasks += Task.Resolve(next, m.card.name, m.uid, it) }
        for (st in ng.p[next].spellTraps()) if (st.faceUp) st.card.effect(Trigger.STANDBY)?.let { tasks += Task.Resolve(next, st.card.name, st.uid, it) }
        return ng.copy(queue = tasks + ng.queue)
    }
}
