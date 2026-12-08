# Dragon Road

A separate card game from Card Battle (which stays as it is): a lane-based
card duel, later played across a roguelike board-game map.

## Plan

1. **Duel engine and Quick Duel (built, 2.3.0).** Rules, the computer
   opponent, 40 starter cards, quick duels with random decks from the Card
   Battle hub.
2. **The board map (built, 2.4.0).** One region per run for now: a random
   map of 23 spots from the start (bottom) to the boss (top); three movement
   cards (1 to 6) in hand, moving exactly that many steps; 15 turns before the
   boss comes for you; fights, elites, capsules, Bulma's shop, rest stops, six
   events, two Dragon Balls and the boss (Vegeta); two rivals (Raditz, Nappa)
   who close in on you. Your duel life carries over between fights (25 to
   start, 30 at most); wins pay run Zeni and a card for your deck. The run is
   kept while the app is open.
3. **The run.** Three regions with bosses, a deck that grows during the run,
   run rewards (Zeni, sometimes a Triple Triad pack), unlocks that carry over,
   and the link to habits (energy or bonuses: to decide).
4. **Content.** About 120 duel cards, around 15 enemies and 6 bosses, events,
   items and Bulma's travelling shop.
5. **Art.** Map tiles per region, node icons, a duel board, card frames and
   boss portraits (an art brief, as for the books).

## Duel rules (step 1)

- 20 life each; three fighter lanes and two face-down counter slots a side.
- Ki: +1 maximum every turn (to 10), refilled each turn; cards cost ki.
- A turn ends with **Attack** (each ready fighter hits the lane opposite; the
  defender strikes back; an empty lane means the hit goes to the opponent's
  life) or **Charge** (no attack, +2 ki next turn, up to 4 banked).
- Fighters can attack from the turn after they arrive (Rush: at once).
- Techniques: damage, blast (all enemy fighters), face damage, heal, stun,
  draw, ki. Counters: Afterimage (an attack misses), Ki Barrier (cancels a
  technique), Last Stand (a fighter survives with 1). Transformations power
  up a fighter with the right tag (Saiyan, Namekian).
- Keywords: Rush, Regen, Rage, Fly, Pierce, Barrier.
- Decks: 20 cards (12 fighters, 5 techniques, 2 counters, 1 transformation);
  start with 4 cards (5 for whoever goes second), draw 1 a turn, hand limit
  7; an empty deck costs growing fatigue damage. After 40 rounds the higher
  life wins.

Cards are built from `tools/duel/build_duel_cards.py` into
`app/src/main/assets/duel/duel_cards.json`, using the Triple Triad card art.
The engine is `domain/duel/Duel.kt`, the opponent `domain/duel/DuelAi.kt`.
In tests, the computer opponent beats an attack-only player at least 36
games in 40, and AI-vs-AI duels last about 8 rounds with the first player
winning about half the time.
