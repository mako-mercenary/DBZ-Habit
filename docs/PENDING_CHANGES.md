# Pending changes

> **All built (2.0.0).** Everything below has been implemented: renames,
> fishing removed and the hover-bike hidden, Piccolo's morning meditation,
> Zeni earning, the shop, duplicate trade-ins, background music, owned
> badges and the tournament, the to-do list, Bulma's kids and projects
> corner, core habits and minimum versions with habits-first card Zeni, and
> Vegeta's grades and timing calibration. Kept as the record of what was
> agreed.

> Vegeta tracks received (see "New Vegeta tracks" below). Waiting for the go-ahead.
>
> **Built (1.8.0):** 23, Vegeta's rhythm game redesign with the owner's art
> (push-ups, stamina, power meter, daily official run), and the Zeni wallet
> it pays into.
>
> **Built (1.9.0):** the shop (4, 8, 20, 21, 24, 26) with the owner's art, as a
> bottom-bar tab (the bar now slides sideways): Standard and Epic packs, blind
> song buys (the 18 new tracks), song previews, Bulma's lines. Also Zeni from
> habits (10 x difficulty, taken back on undo), the perfect-day bonus and card
> battle wins (5). Not yet: Zeni from meditation and tournaments, duplicate
> trade-ins (16), background music (19, 25), the earn-first nudge (waits for
> core habits).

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

19. **Background music.** In Settings, choose the music for the main menu
    (the app outside games) and, separately, for the shop, from the songs
    you own. Either one song on repeat, or several songs in turn.
20. **Songs in the shop are bought blind:** buying a song unlocks a random
    one you don't have yet.
21. **The shop sells random card packs, not chosen cards.** No buying a
    specific card or rarity tier. (Replaces "six cards on sale each day" and
    "card of the week" below.)
22. **Do first, before the rest of this list:** polish the look of Vegeta's
    rhythm game, and design a polished look for the shop.

23. **Vegeta's rhythm game, redesigned** to the owner's mock-up
    (`docs/mockup_rhythm.png`): a gravity room, Vegeta at the far end of a
    four-lane highway (blue, green, yellow, red), score top left, gravity
    level and combo top right, a power meter on the left, a stamina panel on
    the right.
    - Vegeta does push-ups to the music: while no note is being hit he's in
      the down position; each correct hit is one push-up (up, then down);
      a miss drops him flat on the floor, struggling.
    - The streak is push-ups in a row.
    - Bonuses for accuracy over a song: 50%, 75% and 100% notes hit.
    - Once a day, an official run: a random song (from those owned) at a
      random difficulty, paying Zeni and bond with Vegeta. After that, free
      play with any song and difficulty, for fun only. (Same pattern as the
      card battle.)
24. **Packs (21):** two types. Standard: 5 random cards, daily-pack odds.
    Epic pack: includes one epic you don't own yet; once you own every epic,
    it gives two cards you don't own from below epic instead.
25. **Music (19):** plays across the whole app outside the games, off by
    default, with its own volume.

26. **Shop look**, to the owner's mock-up (`docs/mockup_shop.jpg`): Capsule
    Corp shop with Bulma behind the counter and a speech bubble, Zeni
    balance top right, a "Card packs" row of pack wrappers with prices and
    an info button, a "Song tracks" list (thumbnail, play preview, name,
    difficulty stars, price, Buy), and Shop / Collection / Play tabs at the
    bottom. Art (background with Bulma, pack wrappers, song thumbnails) to
    come from the owner as separate pictures; panels, prices and buttons
    drawn in code.

## Decided

- **Mock-ups vs decisions:** where a mock-up contradicts an earlier decision,
  the decision wins (two pack types; songs bought blind).
- **Rhythm game details (23):** stamina drains on misses and refills on hits;
  at zero Vegeta collapses and the song ends early. The power meter fills
  with the streak and, when full, gives 10 seconds of Super Saiyan double points. The
  daily official run pays 40 Zeni and 5 bond with Vegeta, plus 20 / 40 / 100
  Zeni at 50% / 75% / 100% accuracy.
- **Rhythm art:** brief in `docs/RHYTHM_ART_BRIEF.md` (room background,
  four push-up poses, two optional Super Saiyan poses).
- **Super Saiyan is automatic (built in 1.8.1):** when the power meter fills,
  Vegeta goes Super Saiyan by himself; no tap needed.
- **The shop is a bottom-bar tab**, like Cards. With six tabs the bottom bar
  scrolls sideways (swipe left and right). Because the bar already does the
  job, the mock-up's Shop / Collection / Play buttons are left out.
- **Shop art:** brief in `docs/SHOP_ART_BRIEF.md` (shop interior, two Bulma
  poses, two pack wrappers, mystery disc, Zeni coin, pack-opening burst,
  optional song thumbnails).
- **Pack prices (agreed):** Standard 500 Zeni, Epic 1,500 Zeni.
- **Epic pack contents (agreed):** five cards, one of them
  the guaranteed unowned epic (or the two unowned lower cards); the rest at
  the daily pack's odds.

- **Goku:** his Bonds page has no game for now. Leave it empty.
- **Meditation (6):** both: a home-screen card from 4:00 AM, and a
  notification at 4:00 AM, from Piccolo.
- **Tournament bracket (10):** 8 players, three matches (quarter-final,
  semi-final, final). Confirmed.
- **To-do list (17):** each to-do can have an optional due date and optional
  step-by-step instructions (a checklist of how to do it).
- **To-do extras (17):** each finished to-do earns 5 Zeni, and a to-do can be
  tagged to a mentor.
- **Duplicate trade-ins (16):** common 40, rare 100, epic 300, legendary
  1,000, signature 500, bond 1,500 Zeni.
- **Zeni earning and shop prices:** as suggested below (all of the
  "Suggested" section is agreed).
- **Bulma (18):** build all six ideas: play ideas of the day by age,
  rainy-day rescue, family projects board, kid moments journal, dad-win
  habits, and parenting calls.

## Still open

- Nothing blocking. (Rhythm and shop art received and in use; pack prices and contents agreed.)


## Agreed details (first suggested by Claude)

- **Zeni amounts** (all would live in GameConfig):
  - Habit check-off: 10 Zeni × difficulty (10 / 20 / 30).
  - Perfect day bonus: +50.
  - Card battle win: 50 (easy), 100 (medium), 150 (hard), 250 (very hard);
    a friendly rematch win: 10. Losing: nothing.
  - Tournament: 100 per round won, +500 for winning it.
- **Shop prices:**
  - ~~Cards by rarity~~ (replaced by 21). Signature and bond cards are never
    sold, in packs or otherwise.
  - Vegeta tracks: 200 each (lowered from 800), random unlock (20).
- ~~Shop stock: six cards on sale each day~~ (replaced by 21: random packs
  only). Songs are sold blind (20) until all are owned.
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

## New Vegeta tracks

18 new songs from the owner, re-encoded to 96 kbps (33 MB in all) and staged
in `app/src/main/assets/music/`. They are not in `manifest.json` yet, so the
game doesn't show them; the shop sells them (200 Zeni each). Happy, Move
Forward Fearlessly and Battle of the Best stay free, as now.

| Title | File |
|---|---|
| Dark Half | `dark_half.mp3` |
| Escape To Freedom | `escape_to_freedom.mp3` |
| Sky Is In Our Hands | `sky_is_in_our_hands.mp3` |
| Lost Courage | `lost_courage.mp3` |
| Lonesome Wind | `lonesome_wind.mp3` |
| Capture The Dragon | `capture_the_dragon.mp3` |
| Dance To The Tower | `dance_to_the_tower.mp3` |
| Ancient Mystery | `ancient_mystery.mp3` |
| Open Wings | `open_wings.mp3` |
| Hurricane Challenger | `hurricane_challenger.mp3` |
| Like a Burning Wind | `like_a_burning_wind.mp3` |
| Grandpa Gohan's House | `grandpa_gohan_s_house.mp3` |
| Opening | `opening.mp3` |
| Skill Shop | `skill_shop.mp3` |
| BUDO Asian Spirit | `budo_asian_spirit.mp3` |
| Impulse to Victory | `impulse_to_victory.mp3` |
| Wild Soul | `wild_soul.mp3` |
| Go For It | `go_for_it.mp3` |
