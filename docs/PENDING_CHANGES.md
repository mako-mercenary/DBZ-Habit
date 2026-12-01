# Pending changes

Changes agreed with the owner, held here until they say go. Nothing in this
file is built yet. "Suggested" items are Claude's proposals, not yet agreed.

## Requested

1. **Rename wish orbs to Dragon Balls.** Everywhere the app says "wish orb(s)"
   (home, perfect-week reward, wishes, the dragon scene, notifications, help
   text, README).
2. **Rename healing beans to Senzu Beans.** Everywhere the app says "healing
   bean(s)" or "bean(s)" for the streak saver.
3. **Scrap Goku's mini game (fishing) completely.** Remove the game, its
   screen and its place in the games list. Past plays stay in the history and
   their bond XP is kept. The Ki River shooter stays on hold.
4. **A shop, spending Zeni.**
5. **Zeni, earned from card battles and habits.**
6. **Meditation is no longer a mini game.** Instead, Piccolo suggests it first
   thing each morning, any time after 4:00 AM.
7. **Vegeta's rhythm game gets more tracks, unlocked in the shop.**
8. **The shop sells cards and Vegeta's tracks.**
9. **Card Battle: show whether a card is already in your collection** (when
   picking a card after a win, in packs, and in the shop).
10. **Card Battle tournament mode.** A bracket where you face three opponents
    in turn. Any character card in the game can be a challenger, with the
    same rules as daily challengers: their own card plus random cards.

## Questions to settle before building

- **3 (Goku):** with fishing gone, Goku's Bonds page has no "Train" game.
  Leave it empty, or point it at something else (e.g. the card battle)?
- **6 (Meditation):** how should Piccolo's suggestion work?
  a. A card on the home screen from 4:00 AM, plus
  b. optionally a notification at a time you pick (4:00 AM itself would wake
     you; most people would want their own wake-up time), and
  c. should meditating count for anything (a check-off, bond XP with Piccolo,
     Zeni)? The breathing timer itself would stay, opened from his suggestion.
- **7 (Tracks):** Vegeta's songs come from you (MP3s), as before. How many new
  tracks to start with?
- **10 (Tournament):** how often can you enter (any time, once a day, once a
  week)? Is there an entry fee in Zeni? What does winning give?
- **"Face off against 3 different":** an 8-player bracket (quarter-final,
  semi-final, final: three matches) is what's written below. Confirm.

## Suggested (Claude)

- **Zeni amounts** (all would live in GameConfig):
  - Habit check-off: 10 Zeni × difficulty (10 / 20 / 30).
  - Perfect day bonus: +50.
  - Card battle win: 50 (easy), 100 (medium), 150 (hard), 250 (very hard);
    a friendly rematch win: 10. Losing: nothing.
  - Tournament: 100 per round won, +500 for winning it.
- **Shop prices:**
  - Cards by rarity: common 150, rare 400, epic 1,200, legendary 4,000.
    Signature and bond cards are never for sale (beat the challenger / reach
    the bond).
  - Vegeta tracks: 800 each.
- **Shop stock:** six cards on sale each day, rotating at midnight, so there's
  a reason to check in daily; one "card of the week" at a discount. Tracks
  are always on sale until bought.
- **Owned marker:** a small badge on every card outside your collection
  screen: "NEW" if you don't have it, "×2" etc. if you do.
- **Tournament format:** 8 entrants, you plus 7 random character cards as
  challengers; difficulty rises each round (quarter-final easy/medium,
  semi-final hard, final very hard). Lose a round and you're out; no cards
  are lost in tournaments (the stakes are the entry fee). Win it for a
  choice of one card from all three opponents' decks plus Zeni.
- **Core habits (from the habit check-in):** mark a few habits as core; only
  those count toward the streak and perfect day, the rest are bonus. Plus a
  "minimum version" per habit that still counts on a bad day.
- **Shrink the current habits** (owner's call, done in the app, no code):
  CDL study → "10 practice questions"; workout 3×/week with a "put on gym
  clothes, one set" minimum; calories as a weekly goal (e.g. 4 days/week).
- **Earn-first nudge:** Zeni from card battles only once the day's core habits
  are done, so the game pays out after the habits, not instead of them.
