# Saiyan Habits

A personal-use Android habit tracker themed around Dragon Ball Z style training.
Fully offline: no accounts, no backend, no ads, no analytics.

## Status

| Milestone | What | State |
|---|---|---|
| 1 | Project setup, Room schema, habits CRUD, daily check-off, power level | Done |
| 2 | Streaks, transformations, Senzu Beans, reminders | Done |
| 3 | Sagas, spirit bombs, time chamber | Done |
| 4 | Mentors, bonds, reactions, techniques | Done |
| 5 | Story chapters, Dragon Balls, rival | Done |
| 6 | Art manifest, gallery swap, `ART_LIST.md`, polish and animations | Done |
| 7 | Data export/import, final debug APK | Done |
| 8 | History screen, weekly recap | Done |
| 9 | Flexible habits, day notes, achievements, widget, evening nudge, more mentor lines, sound | Done |
| 10 | Mini games with the mentors | Done |
| 11 | Journal with Bulma, daily mentor calls, dialogue-heavy cutscenes | Done |
| 12 | Routines: day checklists and reusable templates | Done |
| 13 | Card battles | Done |
| 14 | Weight tracker with Goku | Done |

### Switched off

Four areas are hidden for now. Nothing behind them is deleted, and each one
comes back by setting its switch to `true` in `GameConfig.kt` and rebuilding:

| Switch | What it hides |
|---|---|
| `GAMES_OPEN` | The mini games: the games button on the home screen and the Train buttons on Roshi's and Vegeta's pages, so chess and the gravity-room sparring. Piccolo's morning meditation stays. |
| `SHOP_OPEN` | The Shop tab (card packs, songs and the book stall). Books you own stay in the library, reached from Piccolo's page. |
| `CARDS_OPEN` | The Cards tab: card battles, the Dragon Road, quick duels and the tournament. Your collection is kept. |
| `KIDS_PLAY_IDEAS_OPEN` | Bulma's play ideas: the Today and Rainy day tabs and the ideas on the home card. Kids & projects still has Projects, Moments and the wins. |

## Build

Needs a JDK (17 or newer) and the Android SDK (platform 37, build-tools 37.0.0).
Point the build at the SDK with the `ANDROID_HOME` environment variable or a
`local.properties` file containing `sdk.dir=/path/to/sdk`.

```
./gradlew assembleDebug        # APK lands in app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # unit tests
```

Every build is signed with the debug key in `app/debug.keystore`, so a newer APK
installs over an older one and keeps your data, whichever machine built it.

## Install on a phone

1. Copy `app-debug.apk` to the phone (download it, or send it to yourself).
2. Open it from the Files app. Android asks once to allow installs from that
   app: allow it, then tap Install.
3. For later versions, install the new APK the same way. It updates in place.

With a USB cable and developer mode on: `adb install -r app/build/outputs/apk/debug/app-debug.apk`.

## How streaks work

- A day counts once it is over. The app records each finished day as perfect
  (everything scheduled was done), a rest day (nothing was scheduled), or missed.
  The record uses your habits as they were that day, so editing a habit later
  never changes past days.
- The overall streak is the run of perfect days. Rest days don't add to it and
  don't break it. Today adds one as soon as everything scheduled is done.
- Each habit also has its own streak: its check-offs since the last scheduled
  day it was missed.
- Forms unlock when the overall streak reaches 7, 30 and 100 days, and stay
  unlocked if the streak later ends.
- A Senzu Bean is earned at every 7th day of a streak (3 at most). After a
  missed day the app offers to spend one, in the app and in a notification at
  8 in the morning. A covered day keeps the streak going but doesn't add to it.

## Flexible habits

In the habit editor:

- **How often:** on the days you pick, or a number of **times a week** on any
  days (1 to 6). A weekly goal is only *due* on the day the rest of the week
  has exactly enough days left for it: 3 times a week with 1 done by Saturday
  is due on Saturday. Any other day it can still be done, and a day it is done
  counts like any check-off. A goal that slips counts as one missed day (a
  Senzu Bean can save it, as usual), and after that it stops being due that week.
  In the week a weekly habit is made, its target is cut to the days left.
- **Each time:** once, or **a count** (2 to 50) with a name for what you count,
  such as 8 glasses. On the home screen each tap adds one; the last tap is the
  check-off and asks for the gravity as usual. The minus button takes one off.
  Undoing the check-off puts the count back to one short.

## Long tasks

- **Sagas** are long goals fought as a boss. You list milestones and give each
  a damage value from 1 to 5; the boss's HP is the total. Finishing a milestone
  deals its damage and pays 10 points per damage. At 0 HP the saga is won and
  pays a victory bonus of 100 plus 20 per HP.
- **Spirit bombs** are long tasks measured by amount (minutes, pages,
  sessions, or anything you type). A bomb has a size (100, 250 or 500 points)
  that is paid out in proportion as it fills. Throwing a full bomb finishes the
  task and pays half its size again.
- **The time chamber** is a 25 or 50 minute focus timer spent on one thing. When
  it ends, the progress it logs is worth 1.5x points:
  - on a habit, it checks the habit off for today and adds half its points again
    (once per habit per day);
  - on a saga milestone, it charges the milestone, which then pays 1.5x when it
    lands, and asks whether it is finished;
  - on a spirit bomb counted in minutes or sessions, it logs the session by
    itself; for any other unit it asks how much you got through.

  The timer runs as a foreground service with a countdown notification, so it
  keeps going with the screen off or the app closed.

## Mentors and bonds

Every habit is trained by a mentor: its category's, or Vegeta for the one habit
flagged as hardest.

- Each check-off gives that mentor 10 bond XP. Bond levels run from 1 to 10.
- Each level from 2 up unlocks a short scene, readable on the Bonds tab.
- Levels 3, 6 and 9 unlock a technique:

  | Mentor | Level 3 | Level 6 | Level 9 |
  |---|---|---|---|
  | Roshi | +20% points on his habits | 4th Senzu Bean slot | Master's Day Off: excuse one of today's habits (every 14 days) |
  | Goku | +20% points on his habits | Kaio-ken: double check-off points for the rest of the day (every 7 days) | Double spirit bomb throw bonus |
  | Piccolo | +20% points on his habits | Time chamber pays 2x instead of 1.5x | A Senzu Bean every 5 streak days instead of 7 |
  | Bulma | +20% points on her habits | +25% points on saga milestones | +50% victory bonus |
  | Vegeta | +30% points on the hardest habit | 100x gravity pays 4x instead of 3x | Every assist deals double damage |

- From bond level 5 a mentor assists in boss fights, adding 1 bonus damage to
  every milestone hit. Bonus damage is worth points (10 per damage, and it
  counts towards the victory bonus) but does not shorten the fight: the boss
  still falls when the last milestone lands.
- One mentor speaks on the home screen each day. Mentors with habits take turns.
  What they talk about, in order of priority: a boss defeated today, a streak
  milestone reached today, a comeback after a missed day, a missed day, or
  nothing in particular.

### Editing the dialogue

All mentor lines are in `app/src/main/assets/dialogue/`, one JSON file per
mentor. Edit, rebuild, done.

- `evening` holds the evening nudges (no placeholders).
- `reactions` holds the home-screen one-liners, a list per trigger:
  `missed_day`, `comeback`, `streak_milestone`, `boss_defeated`, `idle`.
  A mentor's lines for a trigger are used one per day in order, so a list of 16
  takes 16 days to repeat. `{streak}` is replaced by the streak length in
  `streak_milestone` lines, `{boss}` by the boss's name in `boss_defeated` lines.
- `scenes` holds the bond scenes, one per `level` from 2 to 10, each with a
  `title` and `lines`. A line's `speaker` is a mentor's name in capitals,
  `YOU` or `NARRATOR`. Scenes, story chapters and calls can branch: see below.

The bond scenes, the story chapters (`story.json`) and the calls
(`calls_<mentor>.json`) are written in `tools/dialogue/` in a short notation
(`script_dsl.py` explains it) and built with `python3 tools/build_scenes.py`
and `python3 tools/build_calls.py`. Edit those sources rather than the JSON.
A script line can be a reply for you to pick, each with what follows it, or a
check on one of your numbers (streak, power, this week's check-offs and
misses, journal streak, bond level), and lines can name `{top_habit}` or
`{weak_habit}`.

`./gradlew testDebugUnitTest` checks every file: valid JSON, at least 8 lines
per trigger and 8 evening lines, a full scene with a reply to pick for every
level, 30 calls per mentor with every path at least 6 lines long, known
speakers and placeholders. A mistake is reported with its line number.

## Story, Dragon Balls and the rival

- **Story.** Eight chapters, reached from the book icon on the home screen.
  Chapter 1 is open from the start; chapters 2 to 7 unlock at power levels
  100, 300, 700, 1,500, 3,000 and 6,000; chapter 8 unlocks at form 3. A newly
  unlocked chapter is announced on the home screen. Opening a chapter counts
  as reading it.
- **Dragon Balls.** Write real-life rewards as wishes under Settings. Each
  perfect week (Monday to Sunday, every scheduled habit done on every day, at
  least one day with something scheduled; a day saved by a Senzu Bean does not count)
  earns a Dragon Ball, up to seven. Weeks are judged once they have finished. With
  seven Dragon Balls, summon the dragon from the home screen and claim one wish; the
  Dragon Balls reset.
- **Rival.** The home screen shows last week's power gain as a rival figure.
  Mid-week it compares this week so far with where last week stood by the same
  weekday; once this week passes last week's whole total, the rival is beaten.

The story text is in `app/src/main/assets/dialogue/story.json`, in the same
line format as the bond scenes, and is checked by the unit tests (one chapter
per unlock, 120 to 400 words each, known speakers).

## History and the weekly recap

- **History** (the calendar icon on the home screen) shows your best and
  current streak, perfect days, and the share of scheduled habits you've done.
  Below that is a calendar: gold for a perfect day, green for a day saved by a
  Senzu Bean, red for a missed day, faint for a rest day. Tap a day to see what you
  checked off and the power it earned. Then a chart of your power level over
  the last 30 or 90 days, or since you started.
- **Weekly recap.** The first time you open the app in a new week, last week's
  recap opens by itself: each day's colour, power gained against your rival
  (the week before), whether you earned a Dragon Ball, your most-trained habit,
  the mentor who trained you most, and any saga milestones, bosses and spirit
  bombs. It only appears if something happened that week, and only once. You
  can open it again from History.

The "strong week" threshold for the recap headline is in `GameConfig.kt`.

## Card battles

The Card Battle card on the home screen opens the section. It's a 3 x 3 card
game played on the board picture (art key `card_board`): each card has four
numbers, one per side, and placing a card next to the opponent's flips it if
your facing number is higher. Most cards owned when the board is full wins.

- **Rules.** Open (both hands face up) and Elemental for everyone: up to two
  squares are charged with an element, +1 to a matching card's numbers there,
  -1 to any other. Medium challengers and above add Same and Combo (the Plus
  rule is switched off). Same: if two or more of your card's sides equal the
  sides they touch, those cards flip. Combo: cards flipped by Same flip their
  own weaker neighbours.
- **Cards.** 161 in all (`app/src/main/assets/cards/cards.json`, built by
  `tools/build_cards.py`): 135 found in packs and challengers' decks, 15
  signature cards (one per challenger, only won by beating them), and 11 bond
  cards (bond 5 and bond 10 with each mentor, and Vegito for all five at 10).
  You start with ten. Numbers come from rarity; 10 shows as A.
- **Daily pack.** Finish every habit that counts today for a pack of five.
- **Challengers.** Ten, plus each mentor once you reach bond 9 with them.
  One is picked each day and stays all day. Each match they bring their
  signature card and nine random others, harder ones rarer cards. Your first
  win of the day lets you pick one card from their deck.
- **Losing.** They take your best card from the hand you played, or you can
  redo one of today's habits: it's unticked, and if you check it off again
  before midnight you keep the card. Once a card has changed hands either way,
  rematches that day are just for fun. A challenger always plays the cards
  they've taken from you, so you can win them back. You never drop below five
  cards.
- **Whose card is whose.** Yours are blue with a YOU tag in the corner, theirs
  red with their initials; a captured card changes colour and tag. The ? button
  explains every rule.
- **Card pictures.** All 161 are in `app/src/main/assets/cards/art/` as
  `<card id>.webp` (480 x 600; the 768 x 960 originals live in the owner's
  Drive folder). A `.png` of the same name also works. The brief they were
  made from is `docs/CARD_ART_BRIEF.md`. A card with no picture shows its
  initials.


### Dragon Duel and the Dragon Road

A separate card game: the classic monster / spell / trap duel with DBZ
characters. 8000 LP, five monster and five Spell/Trap zones, Normal Summons
with Tributes for Level 5+, face-down Sets and Flip Summons, Attack and Defense
Positions, Normal, Quick-Play, Continuous, Equip and Field Spells, Normal,
Continuous and Counter Traps, and Fusion monsters (Gotenks, Gogeta, Vegito,
Piccolo fused with Kami) from the Extra Deck. 95 cards, each with its own
text. From the Card Battle hub: "Start a run" crosses the Dragon Road map to
its boss with your LP and deck carried from duel to duel; "Quick duel" is a
practice duel with random decks. Rules, plan and files: `docs/DRAGON_ROAD.md`.

### Favourite hand

When picking five cards, choose them and tap "Save as favourite". From then
on your favourite five are already selected each time you pick a hand, so you
can go straight to Fight!; "Use favourite" brings them back after changing
the selection. If you've traded or lost one of them, the rest are still
picked and the hand picker says how many are missing.

### Random Battle

From the Card Battle hub, free to play: five of your cards, drawn at random,
against a random opponent with five random cards (at a random difficulty).
Win and you keep all five of theirs; lose and they take all five of yours,
unless you paid 100 Zeni to protect them before the fight. Leaving the match
early counts as a loss. A draw changes nothing. Play as many as you like
until you win one; then it's done for the day. Cards still at stake from a
challenger are never drawn, and a loss never leaves you under five cards.

### Tournament

From the Card Battle hub: eight fighters (you and seven random character
cards, each playing its own card plus random extras), three rounds:
quarter-final (easy or medium), semi-final (hard), final (very hard). Three
entries a day: the first free, then 30 and 100 Zeni. Each round won pays a
random card and/or 25-100 Zeni; the champion also gets a Standard pack and
500 Zeni. Lose a round and you're out, but no cards change hands, and
tournament matches don't affect the daily challenger. A draw replays the
round. The other matches are decided by card strength, with some luck.
Announcer and challenger lines are in
`app/src/main/assets/dialogue/tournament.json`.

### Owned badges

Cards outside the collection show whether they're new to you: "NEW" if you
don't have it, "x2" and so on for how many you own (in packs, after a win,
and in tournament rewards).

## Routines

The routines card on the home screen opens your checklists. A routine is a
named list of things to do on one day: a morning routine, a gym session, a
Sunday reset.

- **Days.** Pick a day (today, the next two weeks, or any later day with
  something planned) and add a routine from scratch or from a template.
  You can plan up to 60 days ahead. Each item you check off on the day gives
  +5 power; unchecking it takes the 5 back. Items on other days can be planned
  and edited, but only checked off on the day itself.
- **Templates.** Save a routine once and reuse it. "Plan on days" copies it
  onto any days you pick (every day, weekdays, or by hand). Any day's routine
  can be saved as a new template. Each planned day is its own copy, so editing
  a template never changes days already planned, and deleting a template
  keeps them.

Deleting a day's routine takes back the power its checked items gave.
Routines are included in exports.

## Journal

The journal card on the home screen opens Bulma's journal. Each day she gives
you one prompt from 150 (ten topics: your day, gratitude, goals, curiosity,
setbacks, wins, people, the future, body and energy, and silly ones). None
repeats until you've written to all of them. Once a day you can ask her for a
different one. You can also write freely, with no prompt.

An entry of 50 words or more is finished. The day's first finished entry gives
+15 bond XP with Bulma and +20 power; later entries that day are saved but give
nothing extra. Bulma replies to each save. Entries can be searched, edited and
deleted (deleting one takes back what it earned), and they're included in
exports. The prompts are in `app/src/main/assets/dialogue/journal.json`.

## Weight with Goku

The Weigh-in card on the home screen (or "Weigh-in with Goku" on Goku's bond
page) opens the weight tracker. Log one reading a day; today's first weigh-in
pays what a difficulty-1 Workouts habit would: the same points (with Goku's
perks), +10 bond XP with Goku and +25 Zeni. Correcting today's number doesn't
pay twice. You can fill in earlier days for the chart, but they don't pay.
Deleting a reading takes back what it paid.

- **Chart:** the scale readings as blue dots and the trend as an orange line,
  with the goal as a dashed line. The trend is a moving average that smooths
  out day-to-day water and salt. Pick 2 weeks, 1 month, 3 months, 1 year or
  everything; tap or drag to read a day.
- **Trend change by week:** a bar for each of the last ten weeks.
- **The numbers:** change this week, since the start, the pace per week (fitted
  over the last four weeks), how far to the goal and roughly when you'll get
  there, your lowest reading and your weigh-in streak.
- **Milestones:** a star for every 5 lb (or 2 kg) on the trend.
- **Talk to Goku:** ask how you're doing (he reads your numbers: first
  weigh-in, early days, losing, too fast, a plateau, a bump, a new low, close
  to the goal, goal reached, back after a break), for a tip, for a pep talk, why
  the scale went up, or for a story. His lines are in
  `app/src/main/assets/dialogue/goku_weight.json`, built by
  `python3 tools/dialogue/goku_weight.py`.
- **Settings:** pounds or kilograms, and the goal weight.

Readings are stored in kilograms and included in exports. The unit and goal
are kept on the phone. The thresholds (trend smoothing, "too fast", "close")
are in `GameConfig.kt`.

## Mentor calls

Each mentor can be called once a day from their page in Bonds, for +5 bond XP.
Each has 30 calls: advice, stories about themselves, fun facts about what
they teach, check-ins that read your real numbers, and gossip about the
others. You pick replies as the call goes, and the mentor answers accordingly.

Once a day, one mentor rings at a random time between 10:00 and 20:00. A card
appears on the home screen; picking up within the hour adds +5 bond XP. The
ringing can be switched off in Settings. The call log, from any mentor's page,
replays past calls with the replies you chose.

## Day notes

Write a line about today from the card on the home screen, or about any past
day from that day in the History calendar. Days with a note get a dot in the
calendar.

## Achievements and titles

41 achievements, for check-offs, perfect days, streaks, power level, forms,
bosses, spirit bombs, the time chamber, bonds, the story, wishes and notes.
They are worked out from what's already in the app, so past training counts.
The number unlocked earns a title, shown under the power level; tap it to see
every achievement and how close you are. The titles and how many achievements
each needs are in `GameConfig.kt`; the last one needs all of them. An
achievement that has been announced stays unlocked even if you undo the
check-off that earned it.

## Home-screen widget

Long-press the home screen, choose Widgets, and drag out **Today's training**.
It shows your power level, streak and today's habits; tap a habit to check it
off at normal gravity (or add one to a count), or tap anything else to open the
app. Make it taller to see more habits. It updates as soon as anything changes
in the app, and every 30 minutes so the day rolls over.

## Evening nudge and sound

Settings > Extras:

- **Evening nudge:** at 9 pm (change the time there), if anything that counts
  today is still open, the mentor who trains most of it says so in a
  notification. Nothing comes if you're done.
- **Sound effects:** check-offs, boss hits, victories, transformations, spirit
  bomb throws, level-ups and the dragon. The sounds are listed in
  [`SOUND_LIST.md`](SOUND_LIST.md); to use your own, put the file in
  `app/src/main/assets/sound/`, point its key at it in `manifest.json` there,
  and rebuild.

## Mini games

Games with the mentors, from the controller icon on the home screen or the
Train button on a mentor's page. Each finished game gives that mentor 10 bond
XP, up to 20 a day per mentor (in `GameConfig.kt`), so games add to the bond
without replacing check-offs.

- **Roshi: chess.** You play white against four levels, from napping to
  serious. Hints, take-backs, promotion, resigning; the game saves itself. The
  engine is in `domain/games/Chess.kt` and is checked against the standard
  perft move counts.
  - **Saiyan Saga board:** textured wasteland rock squares in a gold frame,
    over a painted dusk backdrop. You lead the Z Fighters (white: Goku king,
    Piccolo queen, Tien rooks, Krillin bishops, Gohan knights, Yamcha pawns);
    Roshi plays the Saiyan invaders (black: Vegeta king, Nappa queen, Great
    Ape rooks, Raditz bishops, Saiyan space pods as knights, Saibamen pawns). Each
    piece is a painted figurine on a gold-rimmed (heroes) or black (villains)
    base. The game screen is laid out like a classic phone chess app: Roshi
    in a speech bubble, a slim row for each side, the board edge to edge with
    calm stone squares and coordinates in the corners, dots where a piece can
    go and rings round what it can take, and Resign / Hint / Take back as
    icons along the bottom. Pieces slide, captures burst, a
    king in check glows red, and each side's strip shows the enemies it has
    defeated and who's ahead. To castle, pick up the king and tap the rook
    (it gets a gold ring) or the orb two squares over; the rook slides across
    too. The figurines and backdrop are bundled and can be swapped under
    Settings > Art > "Chess: Saiyan Saga"; without them the pieces fall back
    to round tokens with initials. `docs/CHESS_ART_BRIEF.md` has the prompts
    they were made from. Themes live in `ui/games/ChessTheme.kt`, ready for
    more boards.
  - **Zeni for how you play:** a win pays 30 / 60 / 120 / 200 by level and a
    draw a third of that; a game with no hints or take-backs adds 25%, mate
    within 30 moves adds 25%, and every enemy piece taken pays (pawn 1,
    knight or bishop 3, rook 5, queen 9, times 25% / 50% / 100% / 150% by
    level), even in a loss. The first 3 finished games a day pay. All in
    `GameConfig.kt`.
- **Piccolo: morning meditation.** Not in the games list any more: from
  4 AM a card on the home screen (and a notification at 4 AM, channel
  "Morning meditation") suggests it until you've done it; it's also under
  "Meditate" on Piccolo's page. Guided breathing (calm 4-6, box, 4-7-8) for 1
  to 10 minutes, with an aura that swells and settles with each breath and a
  soft vibration at each change. The first session of the day (a minute or
  more) gives 5 bond XP with Piccolo and 15 Zeni; afterwards you can tick off
  one of today's habits. His lines are in
  `app/src/main/assets/dialogue/meditation.json`.
- **Vegeta: gravity-room rhythm.** Tap four lanes in time with a song. Notes
  are made from the music itself (beat detection), more of them on harder
  levels; combos raise the gravity up to 100x. Songs are listed in
  `app/src/main/assets/music/manifest.json` (title and file; MP3, WAV, OGG or
  M4A). A song is analysed once, the first time it's played. Vegeta does a
  push-up at the end of the highway for every note hit and hits the floor on a
  miss. Misses drain stamina (at zero the song ends early); a streak fills the
  power meter, and when it is full Vegeta goes Super Saiyan for 10 seconds of
  double points.
  Once a day an official run (a song and gravity picked for the day) pays
  Zeni and bond with Vegeta, plus an accuracy bonus at 50%, 75% and 100%;
  after that, free play is just for fun. The room and Vegeta's poses are in
  `app/src/main/assets/games/rhythm/`. Each song gets a grade (S at 95% of
  notes hit, A at 85%, B at 70%, otherwise C); the song list shows your best
  score and grade at the chosen gravity. "Calibrate timing" plays a beat to
  tap along to and measures how late the phone's sound is, so the notes line
  up with what you hear.
- **Bulma: hover-bike run** (set aside). The code and art are kept for a
  rework, but there is no way to open it for now (`listed = false` in
  `MiniGame`). Goku has no game at the moment; his fishing game was removed
  (past plays stay in the history).

The mentors' lines during their games are in the dialogue files under `game`,
`game_done` and `game_lost`.

## Core habits and minimum versions

- **Core habits.** In a habit's editor, switch on "Core habit". Once any
  habit is core, only core habits count towards the streak, a perfect day,
  the daily card pack and the evening nudge; the others are marked "Bonus"
  and still earn points and Zeni. With no core habits, everything counts, as
  before.
- **Minimum version.** Give a habit a small version for bad days ("put on gym
  clothes, one set"). When checking off, pick "Minimum version": it counts
  for the streak, for half the points and Zeni.

## Zeni

Zeni is the shop's money, kept as a ledger in the database.

- **Habits:** every check-off pays 25 Zeni, or 50 when that habit is on a
  streak (done on its last scheduled day too). A minimum version pays half.
  Undoing a check-off takes it back.
- **All core habits done** (every habit that counts today, if none are
  core): +100 Zeni, or +200 while your overall streak is going.
- **Card battles:** challenger wins pay 50 / 100 / 150 / 250 by difficulty
  (10 for a friendly rematch); tournaments pay as described below.
- **Vegeta's daily run** pays 40 plus an accuracy bonus, **Piccolo's
  meditation** 15, a **to-do** 5, a **finished book** 50.
- **Trade-ins:** spare cards trade for Zeni in Card Battle's collection (tap a
  card marked x2 or more): common 40, rare 100, epic 300, legendary 1,000,
  signature 500, bond 1,500. You always keep one of each, and never go below
  the five cards a hand needs.

The amounts are in `GameConfig.kt`.

## Kids & projects with Bulma

Bulma is the projects, creativity and kids expert. Her corner opens from the
"Play ideas" card on the home screen, or "Kids & projects" on her page.

- **Your boys:** names and birth months (tap Edit), so every idea matches
  their ages as they grow. Until set: a 1-year-old and a 3-year-old.
- **Today:** one play idea per child, the same all day, with time needed,
  mess level, indoors or out, and "Another idea". Ideas for under-3s never
  need small parts (anything that fits through a toilet-roll tube is too
  small), there are no balloons, and water play always says to supervise.
- **Rainy day:** pick the energy (burn it off or calm it down), the time you
  have and who's playing; Bulma picks an indoor idea.
- **Projects:** a board of family projects (cardboard rocket, backyard
  obstacle course, growth chart, photo book and more), each broken into
  steps. Starting one adds it to the to-do list, tagged to Bulma.
- **Moments:** a kid moments journal with a daily prompt from Bulma, which
  child it's about, and an optional photo (kept on the phone, not in the
  export).
- **Dad wins:** everyday habits with the boys ("15 minutes of floor play",
  "Read a bedtime story" and others), added as Bulma habits with one tap.
- **Parenting calls:** ten of Bulma's daily calls are about the kids
  (tantrums, bedtime, screens, first words, big-brother jealousy, picky
  eating, play, tiredness, potty training, safety), each reminding you she
  isn't a substitute for your doctor or health visitor.

The ideas, projects, prompts and dad wins are built from
`tools/kids/build_kids.py` into `app/src/main/assets/dialogue/bulma_kids.json`.

## To-do list

One-off jobs, from the To-do card on the home screen. Each can have a due
day (today, tomorrow or any date), a mentor tag, and steps (a how-to
checklist, one step per line). The list groups them as overdue, today, this
week, later and anytime; the home card shows what's due today or overdue,
with tick boxes. Each finished to-do pays 5 Zeni (taken back if you untick
it).

## Books

Twenty titles (26 books, counting the volumes of a series) written by people
in the game, in every genre: Vegeta's four-volume history of his planet,
Roshi's dragon myth and training manual, Yamcha's romance novel (under a
pen name) and his comeback memoir, Krillin's three detective cases,
Piccolo's poems and philosophy, Chi-Chi's cookbook, Bulma's travel guide,
Gohan's childhood field guide and grown-up study guide, Vegeta's training
manual and secret diary, Mr. Satan's ghostwritten self-help, King Kai's
jokes, a Red Ribbon Army pamphlet, Oolong's get-rich schemes, Goku's
postcards from Snake Way, and an anonymous lost notebook.

- **Buying:** the shop's Books section offers three random books a day, 50
  Zeni each. Books you own never come back; tomorrow brings three more.
- **Reading:** the Library (from the shop, or Piccolo's page) holds your
  shelf. Pages turn with a swipe or the buttons; the app remembers your
  page, and a home card shows what you're reading.
- **Finishing** a book pays 50 Zeni and 15 bond XP with Piccolo.
- **Calling Piccolo** (the Call button while reading) gets his take on the
  book: one at the start, one from halfway, and one once you've finished,
  when he asks for your grade (S to D) and compares it with his own.

The books are written in `tools/books/src/*.md` and built with
`python3 tools/books/build_books.py` into `app/src/main/assets/books/books.json`.
Covers and illustrations (see `docs/BOOK_ART_BRIEF.md`) go in
`app/src/main/assets/books/art/` as `cover_<id>` and the illustration names;
until then books get plain cloth covers and pages skip the pictures.

## Background music

Off by default. In Settings, under Music: switch it on, set its volume, and
choose songs (any song in the game, bought or not) for the main menu and, separately, the
shop. Pick one song to repeat it, or several to play them in turn; with no
shop songs picked, the shop plays the menu's. It plays everywhere outside the
games, pauses while a shop preview plays, and stops when the app is out of
sight.

## The Capsule Corp shop

The Shop tab (the bottom bar slides sideways for it) spends Zeni. Bulma runs
the counter; her lines are in `app/src/main/assets/dialogue/shop.json`.

- **Card packs:** a Standard pack (5 cards at the daily pack's odds) and an
  Epic pack, 1,000 Zeni (5 cards including an epic you don't own yet; once you own every
  epic, two lower cards you don't own instead).
- **Songs:** bought blind: a random song you don't own yet, for Vegeta's
  game. Three songs are free from the start (`"free": true` in
  `app/src/main/assets/music/manifest.json`). Song pictures are in
  `app/src/main/assets/music/thumbs/`, named after the song file. Tap a song
  you own to hear a preview.
- Prices are in `GameConfig.kt` (`SHOP_PACK_STANDARD`, `SHOP_PACK_EPIC`,
  `SHOP_SONG`); the shop's pictures are in `app/src/main/assets/shop/`.

## Look

Royal-blue panels in bevelled gold frames, slanted gold label tabs, and chunky
outlined lettering in the Bangers display font (see [CREDITS.md](CREDITS.md)).
The frames, tabs, watermarks and the green scouter screen are drawn in code in
`ui/components/DbzFrames.kt`, `ScouterReadout.kt` and `DbzNavBar.kt`, so they fit
any size; colours are in `ui/theme/Theme.kt`. The home background image shows
behind every screen.

## Art

Every image is listed in `app/src/main/assets/art/manifest.json`, which maps a
key to a file in the same folder. [`ART_LIST.md`](ART_LIST.md) lists each key,
where it is used and the size to make it.

- **Swap by file:** put a PNG with the same name in `app/src/main/assets/art/`
  and rebuild. No code changes. This includes the launcher icon (`app_icon.png`).
- **Swap on the phone:** Settings > Art lists every image; pick one from your
  gallery and it is copied into the app and used instead of the bundled file.
  "Reset" goes back to the bundled one. (The launcher icon can't be changed this
  way: Android bakes it in at build time.)
- The bundled placeholders are original, generated by
  `tools/placeholder_art.py`. Rerunning it overwrites every image in the folder.

## Your data

Settings > Your data:

- **Export data** saves everything (habits, check-offs, day records, streaks,
  Senzu Beans, sagas, spirit bombs, bonds, techniques, story progress, Dragon Balls,
  wishes, counts and day notes) to one JSON file, wherever you choose: the phone, a cloud drive, an
  email to yourself.
- **Import data** replaces everything in the app with an export, after a
  confirmation that shows what the file holds. It happens in one step: if
  anything in the file is wrong, nothing changes. Reminders are rescheduled for
  the imported habits.
- Pictures picked under Settings > Art aren't included; keep the originals.
- An export can be imported into the same version of the app or a later one
  (from 1.0.0 on). One made by a newer version is refused with an explanation
  rather than half-imported.
- Settings in Settings > Extras and which achievements have been announced
  stay on the phone and aren't exported.

## Reminders

Each habit can have a reminder time. On its scheduled days, a notification
appears at that time if the habit isn't done yet. A weekly goal reminds you
each day until that week's target is reached. Reminders are run by Android's
WorkManager, which can deliver a few minutes late when the phone is saving
battery.

## Tuning

All points, multipliers, streak thresholds, Senzu Bean limits, saga and spirit bomb payouts, timer lengths, bond levels, technique strengths, story unlock levels, the Dragon Ball count and animation timings are in
[`app/src/main/java/com/saiyanhabits/GameConfig.kt`](app/src/main/java/com/saiyanhabits/GameConfig.kt).
Points are stored with each check-off, so a change only affects check-offs made afterwards.

## Layout

```
app/src/main/java/com/saiyanhabits/
  GameConfig.kt      tuning numbers
  domain/            rules with no Android code: points, schedules, streaks, Senzu Beans, forms,
                     boss fights, spirit bombs, bonds, techniques, mentor reactions,
                     story unlocks, Dragon Balls, the rival
  data/              Room entities, DAOs, database, migrations, repositories
  reminders/         notifications and the WorkManager jobs behind them
  chamber/           the time chamber: session state and its foreground service
  ui/                Compose screens (home, habits, sagas, time chamber, bonds, story,
                     settings), navigation, theme, shared components
app/src/main/assets/dialogue/   mentor one-liners and bond scenes (one JSON file per
                                mentor) and the story chapters (story.json)
app/schemas/         Room schema per database version, for migrations
app/src/test/        unit tests
```
