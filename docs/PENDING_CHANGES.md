# Pending changes

> **REMINDER FOR CLAUDE: before implementing anything in this file, ask the
> owner to upload the new Vegeta tracks (MP3s).**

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

11. **Hide Bulma's hover-bike game.** Keep the code and assets in the app, but
    remove every way to open it, so it can be reworked later.
12. **Meditation earns a little bond XP with Piccolo and a little Zeni.**
13. **Polish Vegeta's rhythm game**, both its look and how it plays.
14. **Tournament entries:** three a day. The first is free, the second costs
    30 Zeni, the third 100 Zeni.
15. **Tournament rewards:** each round won gives a random card and/or 25-100
    Zeni (random). Winning the tournament gives a random pack plus 500 Zeni.
16. **Duplicate cards can be traded for Zeni**, at any time.
17. **A to-do list.**
18. **Bulma becomes the projects, creativity and kids expert**, helping with
    the owner's two sons (1 and 3 years old).

## Decided

- **Goku:** his Bonds page has no game for now. Leave it empty.
- **Meditation (6):** both: a home-screen card from 4:00 AM, and a
  notification at 4:00 AM, from Piccolo.
- **Tournament bracket (10):** 8 players, three matches (quarter-final,
  semi-final, final). Confirmed.
- **To-do list (17):** each to-do can have an optional due date and optional
  step-by-step instructions (a checklist of how to do it).
- **Bulma (18):** build all six ideas: play ideas of the day by age,
  rainy-day rescue, family projects board, kid moments journal, dad-win
  habits, and parenting calls.

## Questions to settle before building

- **6 (Meditation):** how should Piccolo's suggestion work?
  a. A card on the home screen from 4:00 AM, plus
  b. optionally a notification at a time you pick (4:00 AM itself would wake
     you; most people would want their own wake-up time), and
  c. should meditating count for anything (a check-off, bond XP with Piccolo,
     Zeni)? The breathing timer itself would stay, opened from his suggestion.
- **7 (Tracks):** the owner will upload MP3s; number not decided yet.
- **16 (Duplicates):** trade value per rarity (suggested below).
- **17 (To-do list):** earn Zeni per task (suggested 5)? Can a to-do be
  tagged to a mentor (e.g. Bulma for a project)?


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
  are lost in tournaments (the entry fee is the stake).
- **Duplicate trade-in values:** common 40, rare 100, epic 300, legendary
  1,000 Zeni (about a quarter of the shop price, so trading never beats
  buying back). Signature and bond duplicates: 500 / 1,500.
- **Meditation pay:** 5 bond XP with Piccolo and 15 Zeni, once a day.
- **Vegeta game polish:** hit effects and ki-blast particles on perfect
  hits, a combo meter that powers Vegeta up (aura, then Super Saiyan glow at
  high combos), a proper results screen with grades (S/A/B/C), per-song best
  scores and grades in the track list, difficulty levels per track, and a
  short practice/calibration screen for audio delay.
- **To-do list:** quick-add one-off tasks, optional due date, a "today"
  section on the home screen, small Zeni per task (5), and tasks that can be
  tagged to a mentor.
- **Bulma, projects and kids:**
  - *Play ideas of the day*, matched to each child's age: for the 1-year-old,
    simple sensory and movement play (stacking cups, a box of safe textured
    items, crawling obstacle courses with cushions, songs with actions); for
    the 3-year-old, pretend play, sorting and counting games, simple crafts,
    "help me cook" jobs, building with blocks or boxes. Each idea with time
    needed, mess level, and indoor or outdoor. Ideas for 1-year-olds avoid
    small parts (choking hazard).
  - *Projects board*: family projects broken into steps (a cardboard-box
    rocket, a backyard obstacle course, a growth-chart wall, a photo book),
    with Bulma tracking progress the way she tracks the card collection.
  - *Kid moments journal*: a quick log for first words, funny things they
    said, milestones and photos, with Bulma's prompts ("What made the
    3-year-old laugh today?"), separate from the personal journal.
  - *Dad wins*: habits like "15 minutes of floor play" or "read a bedtime
    story" that count like any other habit.
  - *Rainy-day rescue*: a button for an indoor idea right now, filtered by
    how much energy you have and how long you've got.
  - *Calls from Bulma about parenting*: tips on routines, tantrums, sleep and
    play, in her voice, with a reminder that she isn't a substitute for the
    paediatrician.
- **Core habits (from the habit check-in):** mark a few habits as core; only
  those count toward the streak and perfect day, the rest are bonus. Plus a
  "minimum version" per habit that still counts on a bad day.
- **Shrink the current habits** (owner's call, done in the app, no code):
  CDL study → "10 practice questions"; workout 3×/week with a "put on gym
  clothes, one set" minimum; calories as a weekly goal (e.g. 4 days/week).
- **Earn-first nudge:** Zeni from card battles only once the day's core habits
  are done, so the game pays out after the habits, not instead of them.
