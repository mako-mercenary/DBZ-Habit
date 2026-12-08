# Dragon Duel and the Dragon Road

**Dragon Duel** is a separate card game from Card Battle (which stays as it
is): the classic monster / spell / trap duel, with DBZ characters and its own
cards. **The Dragon Road** is a roguelike board-game map you cross by
duelling.

## Plan

1. **Duel engine (built, 2.5.0).** Classic rules (below), 95 cards, the
   computer opponent, practice duels from the Card Battle hub. (2.3.0 had a
   simpler lane-based prototype, now replaced.)
2. **The board map (built, 2.4.0, moved to Dragon Duel in 2.5.0).** One
   region per run: a random 23-spot map, movement cards, 15 turns, fights,
   elites, capsules, Bulma's shop, rest stops, events, Dragon Balls, roaming
   rivals and a boss. Your LP carries from duel to duel.
3. **The run.** Three regions with bosses, run rewards (Zeni, sometimes a
   Triple Triad pack), unlocks that carry over, saving runs between sessions,
   and the link to habits.
4. **Content.** More cards, enemies with themed decks, bosses with signature
   cards, events, items.
5. **Art.** Card frames and backs, a duel mat, map tiles per region, node
   icons, boss portraits.

## Rules

- **Life Points:** 8000 each. A player who must draw from an empty deck loses.
- **Decks:** 40 cards (at most two copies of a card) plus an Extra Deck of
  Fusion monsters. Five cards to start.
- **Turn:** Draw Phase (the first player skips it on turn 1), Standby Phase,
  Main Phase 1, Battle Phase (not on the duel's first turn), Main Phase 2, End
  Phase. Hand limit 6 at the end of the turn.
- **Monsters:** Level, ATK/DEF, Attribute and Type. One Normal Summon or Set
  per turn; Level 5–6 need 1 Tribute, Level 7+ need 2. Set monsters are
  face-down in Defense Position and can be Flip Summoned on a later turn. A
  monster can change position once per turn (not the turn it arrived or after
  attacking).
- **Battle:** each Attack Position monster attacks once. Attack vs Attack: the
  weaker is destroyed, its controller takes the difference; equal, both are
  destroyed. Attack vs Defense: higher ATK destroys the defender with no damage
  (unless the attacker has piercing); higher DEF deals the difference to the
  attacker's controller. Attacking a face-down monster flips it. No monsters:
  attack directly.
- **Spells:** Normal, Quick-Play (set it, then use it when attacked),
  Continuous and Field (stay on the field), Equip (attach to a monster).
- **Traps:** set first, usable from the next turn: when attacked, when the
  opponent summons, or (Counter Traps) when they activate a spell. Continuous
  traps stay face-up.
- **Fusion:** Fusion Dance or Potara Earrings summon a Fusion monster from the
  Extra Deck, using the listed materials from the hand or field.
- **Effects:** On Summon (Normal, Tribute, Fusion, Special), Flip, when
  destroyed (by battle or anything), when it destroys a monster by battle,
  each Standby Phase, once-per-turn ignition effects (some with an LP or
  Tribute cost), and lasting abilities (piercing, attacking twice, surviving
  a battle once per turn, immunity to the opponent's effects, ATK changes,
  attack locks).
- **Simplified:** one response per moment (a trap answers an attack, summon or
  spell; there's no chain of responses to responses). No Ritual or other
  Extra Deck summoning beyond Fusion.

## Files

- Cards: `tools/duel/build_dd_cards.py` → `app/src/main/assets/duel/dd_cards.json`
  (every card has its text; effects are data the engine runs). Art reuses the
  Triple Triad card pictures for now.
- Engine: `domain/dd/DdCards.kt`, `domain/dd/DdEngine.kt`; computer opponent
  and deck building: `domain/dd/DdAi.kt`.
- Screens: `ui/duel/DdScreen.kt` (board and practice duel), `ui/duel/RoadScreen.kt` (map).
