package com.saiyanhabits.domain.dd

import com.saiyanhabits.domain.MiniJson

/**
 * Dragon Duel: a card duel with the classic monster/spell/trap rules, using
 * DBZ characters. This file holds the card data; the rules are in DdEngine.
 */

enum class CardType { MONSTER, SPELL, TRAP }

/** Monster: NORMAL / EFFECT / FUSION. Spell: NORMAL / QUICK / CONTINUOUS / EQUIP / FIELD. Trap: NORMAL / CONTINUOUS / COUNTER. */
enum class SubKind { NORMAL, EFFECT, FUSION, QUICK, CONTINUOUS, EQUIP, FIELD, COUNTER }

enum class Attribute { LIGHT, DARK, FIRE, WATER, EARTH, WIND, DIVINE }

/** When an effect happens. */
enum class Trigger {
    /** A spell or trap's effect when activated. */
    ACTIVATE,
    /** When this monster is summoned (see Effect.summon). */
    SUMMON,
    /** When this monster is flipped face-up. */
    FLIP,
    /** When this monster is destroyed by battle. */
    DESTROYED_BATTLE,
    /** When this monster is destroyed by anything. */
    DESTROYED,
    /** When this monster destroys a monster by battle. */
    BATTLE_DESTROY,
    /** During each of your Standby Phases, while face-up. */
    STANDBY,
    /** Once per turn, in your Main Phase, by choice. */
    IGNITION,
    /** Always on while face-up. */
    STATIC,
    /** A set trap or quick-play spell: when the opponent declares an attack. */
    RESP_ATTACK,
    /** A set trap: when the opponent summons a monster. */
    RESP_SUMMON,
    /** A set counter trap: when the opponent activates a spell. */
    RESP_SPELL,
}

/** What an effect does. */
enum class Act {
    DRAW, DAMAGE, GAIN_LP,
    /** Destroy one target (see scope). */
    DESTROY,
    /** Destroy everything in scope. */
    DESTROY_ALL,
    SPECIAL_DECK, SPECIAL_HAND, SPECIAL_GY,
    /** Add a card from the deck to the hand. */
    SEARCH,
    /** Return a monster to its owner's hand. */
    BOUNCE,
    /** Change the opponent's monsters to face-up Defense Position. */
    DEFENSE_ALL,
    NEGATE_ATTACK, DESTROY_ATTACKER, DESTROY_SUMMONED, NEGATE_SPELL,
    /** +amount ATK to a target until the end of the turn. */
    BOOST_TURN,
    /** +amount ATK to this monster, permanently. */
    BOOST_SELF,
    /** Fusion Summon from the Extra Deck. */
    FUSION,
    /** Discard 1, then draw 1. */
    DISCARD_DRAW,
    // Static abilities.
    PIERCE, DOUBLE_ATTACK, BATTLE_IMMUNE, EFFECT_IMMUNE,
    /** +amount ATK to monsters matching the filter (equip: the equipped monster). */
    BOOST_STATIC,
    /** The opponent's monsters lose amount ATK. */
    OPP_ATK_DOWN,
    /** The opponent's monsters with amount or more ATK can't attack. */
    ATTACK_LOCK,
}

/** Which cards an effect can touch. */
enum class Scope {
    NONE, SELF,
    OPP_MONSTER, OPP_FACEUP_MONSTER, OPP_SPELLTRAP, OPP_CARD, ANY_MONSTER,
    OWN_MONSTER, OWN_FACEUP_MONSTER,
    OPP_MONSTERS, ALL_MONSTERS, OPP_SPELLTRAPS, OPP_ATTACK_POS,
}

data class Filter(
    val race: String? = null,
    val attribute: Attribute? = null,
    /** The card's name contains this. */
    val name: String? = null,
    val maxAtk: Int? = null,
    val minAtk: Int? = null,
    val maxLevel: Int? = null,
    val type: CardType? = null,
) {
    fun matches(c: DCard, atk: Int = c.atk): Boolean =
        (race == null || c.race == race) &&
            (attribute == null || c.attribute == attribute) &&
            (name == null || c.name.contains(name)) &&
            (maxAtk == null || atk <= maxAtk) &&
            (minAtk == null || atk >= minAtk) &&
            (maxLevel == null || (c.type == CardType.MONSTER && c.level <= maxLevel)) &&
            (type == null || c.type == type)
}

data class Cost(val lp: Int = 0, val tributeSelf: Boolean = false, val discard: Int = 0)

data class Effect(
    val trigger: Trigger,
    val act: Act,
    val amount: Int = 0,
    val scope: Scope = Scope.NONE,
    val filter: Filter = Filter(),
    val cost: Cost = Cost(),
    /** "You can": the controller may skip it. */
    val optional: Boolean = true,
    /** For SUMMON triggers: normal, tribute, fusion or any. */
    val summon: String = "any",
)

data class DCard(
    val id: String,
    val name: String,
    val type: CardType,
    val sub: SubKind,
    val level: Int = 0,
    val atk: Int = 0,
    val def: Int = 0,
    val attribute: Attribute = Attribute.EARTH,
    val race: String = "",
    /** The card text: the effect in words, or flavour for normal monsters. */
    val text: String = "",
    val effects: List<Effect> = emptyList(),
    /** Fusion monsters: the names (contained) of the two materials. */
    val materials: List<String> = emptyList(),
    /** Fusion monsters: the spell that summons them ("Fusion Dance" or "Potara Earrings"). */
    val fusionBy: String = "",
    /** The picture, from the Triple Triad card art. */
    val art: String = "",
) {
    val tributes: Int get() = when {
        type != CardType.MONSTER || sub == SubKind.FUSION -> 0
        level >= 7 -> 2
        level >= 5 -> 1
        else -> 0
    }
    fun effect(t: Trigger): Effect? = effects.firstOrNull { it.trigger == t }
    fun has(a: Act): Boolean = effects.any { it.trigger == Trigger.STATIC && it.act == a }
    val typeLine: String get() = when (type) {
        CardType.MONSTER -> "[$race / ${sub.name.lowercase().replaceFirstChar { it.uppercase() }}]"
        CardType.SPELL -> "[Spell / ${if (sub == SubKind.QUICK) "Quick-Play" else sub.name.lowercase().replaceFirstChar { it.uppercase() }}]"
        CardType.TRAP -> "[Trap / ${sub.name.lowercase().replaceFirstChar { it.uppercase() }}]"
    }
}

object DdCards {
    fun parse(text: String): List<DCard> = (MiniJson.parse(text) as List<*>).map { it as Map<*, *> }.map { o ->
        fun s(k: String) = o[k] as? String ?: ""
        fun n(k: String) = (o[k] as? Number)?.toInt() ?: 0
        DCard(
            id = s("id"),
            name = s("name"),
            type = CardType.valueOf(s("type").uppercase()),
            sub = SubKind.valueOf(s("sub").uppercase()),
            level = n("level"),
            atk = n("atk"),
            def = n("def"),
            attribute = if (s("attribute").isBlank()) Attribute.EARTH else Attribute.valueOf(s("attribute").uppercase()),
            race = s("race"),
            text = s("text"),
            effects = (o["effects"] as? List<*>).orEmpty().map { it as Map<*, *> }.map { e -> parseEffect(e) },
            materials = (o["materials"] as? List<*>).orEmpty().map { it.toString() },
            fusionBy = s("fusionBy"),
            art = s("art"),
        )
    }

    private fun parseEffect(e: Map<*, *>): Effect {
        fun s(k: String) = e[k] as? String
        fun n(k: String) = (e[k] as? Number)?.toInt()
        val f = e["filter"] as? Map<*, *> ?: emptyMap<Any, Any>()
        val c = e["cost"] as? Map<*, *> ?: emptyMap<Any, Any>()
        return Effect(
            trigger = Trigger.valueOf(s("trigger")!!.uppercase()),
            act = Act.valueOf(s("act")!!.uppercase()),
            amount = n("amount") ?: 0,
            scope = s("scope")?.let { Scope.valueOf(it.uppercase()) } ?: Scope.NONE,
            filter = Filter(
                race = f["race"] as? String,
                attribute = (f["attribute"] as? String)?.let { Attribute.valueOf(it.uppercase()) },
                name = f["name"] as? String,
                maxAtk = (f["maxAtk"] as? Number)?.toInt(),
                minAtk = (f["minAtk"] as? Number)?.toInt(),
                maxLevel = (f["maxLevel"] as? Number)?.toInt(),
                type = (f["type"] as? String)?.let { CardType.valueOf(it.uppercase()) },
            ),
            cost = Cost(
                lp = (c["lp"] as? Number)?.toInt() ?: 0,
                tributeSelf = c["tributeSelf"] == true,
                discard = (c["discard"] as? Number)?.toInt() ?: 0,
            ),
            optional = e["optional"] != false,
            summon = s("summon") ?: "any",
        )
    }
}
