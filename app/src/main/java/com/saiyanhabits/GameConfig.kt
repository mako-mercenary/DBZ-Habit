package com.saiyanhabits

/**
 * Every tuning number in the game lives here. Change a value, rebuild, done.
 *
 * Points already earned are stored with each check-off, so changing a number
 * only affects check-offs made after the change.
 */
object GameConfig {

    // ---- Areas switched off ----
    // Set one to true and rebuild to bring it back; nothing behind them is deleted.

    /** The mini games (chess with Roshi, Vegeta's gravity-room sparring): the home games button and the mentor pages' Train buttons. Piccolo's meditation stays. */
    const val GAMES_OPEN = false

    /** The Capsule Corp shop tab (card packs, songs, the book stall). */
    const val SHOP_OPEN = false

    /** The Cards tab: card battles, the Dragon Road, quick duels and the tournament. */
    const val CARDS_OPEN = false

    /** Bulma's play ideas for the kids (the Today and Rainy day tabs, and the ideas on the home card). Projects, moments and wins stay. */
    const val KIDS_PLAY_IDEAS_OPEN = false

    // ---- Power level ----

    /** Power level of a brand new fighter. */
    const val STARTING_POWER_LEVEL = 5

    /** Points for one check-off = this x difficulty x gravity multiplier. */
    const val BASE_POINTS_PER_COMPLETION = 10

    // ---- Habit difficulty ----

    const val MIN_DIFFICULTY = 1
    const val MAX_DIFFICULTY = 3
    const val DEFAULT_DIFFICULTY = 1

    // ---- Flexible habits ----

    /** Most times a week a weekly-target habit can ask for (every day is a habit on all 7 days). */
    const val MAX_WEEKLY_TARGET = 6
    const val DEFAULT_WEEKLY_TARGET = 3

    /** Most a counted habit can ask for in a day, e.g. 8 glasses of water. */
    const val MAX_DAILY_TARGET = 50
    const val DEFAULT_DAILY_TARGET = 8

    // ---- Gravity training (point multipliers) ----

    const val GRAVITY_NORMAL_MULTIPLIER = 1
    const val GRAVITY_10X_MULTIPLIER = 2
    const val GRAVITY_100X_MULTIPLIER = 3

    // ---- Streaks and transformations ----

    /**
     * Overall streak (days in a row with every scheduled habit done) needed to
     * unlock form 1, form 2, form 3. Once unlocked, a form is kept for good.
     */
    val FORM_STREAK_THRESHOLDS = listOf(7, 30, 100)

    // ---- Healing beans ----

    /** One bean is earned each time the overall streak reaches a multiple of this. */
    const val BEAN_STREAK_INTERVAL = 7

    /** Most beans that can be held at once. */
    const val MAX_HEALING_BEANS = 3

    /** Default time of the evening nudge, in minutes after midnight (21:00). */
    const val EVENING_NUDGE_DEFAULT_MINUTES = 21 * 60

    /** Hour of the morning (0-23) when the app checks for a missed day and offers a bean. */
    const val MORNING_CHECK_HOUR = 8

    // ---- Sagas (boss fights) ----

    /** A milestone's weight is the damage it deals. Weights run from 1 to this. */
    const val MAX_MILESTONE_WEIGHT = 5

    /** Points for finishing a milestone = this x its weight. */
    const val MILESTONE_POINTS_PER_WEIGHT = 10

    /** Power bonus for defeating a boss = base + per-HP x the boss's total HP. */
    const val SAGA_VICTORY_BONUS_BASE = 100
    const val SAGA_VICTORY_BONUS_PER_HP = 20

    // ---- Spirit bombs ----

    /**
     * Total points a spirit bomb pays out as it fills, by size: small, medium,
     * large. Each bit of progress pays its share.
     */
    val SPIRIT_BOMB_SIZE_POINTS = listOf(100, 250, 500)

    /** Extra bonus for throwing a full bomb, as a percentage of its size points. */
    const val SPIRIT_BOMB_THROW_BONUS_PERCENT = 50

    // ---- Time chamber (focus timer) ----

    /** Session lengths on offer, in minutes. */
    val FOCUS_SESSION_MINUTES = listOf(25, 50)

    /** Progress logged by a finished session is worth this many times its normal points. */
    const val FOCUS_POINT_MULTIPLIER = 1.5

    // ---- Mentor bonds ----

    /** Bond XP a mentor gains each time one of their habits is checked off. */
    const val BOND_XP_PER_CHECK_OFF = 10

    /**
     * Total bond XP needed to reach each bond level, starting with level 1.
     * The number of entries is the highest level.
     */
    val BOND_LEVEL_XP = listOf(0, 30, 80, 150, 250, 400, 600, 850, 1150, 1500)

    /** Bond level from which a mentor joins boss fights as an assist. */
    const val ASSIST_MIN_BOND_LEVEL = 5

    /** Bonus damage each assisting mentor adds to a milestone hit. */
    const val ASSIST_DAMAGE_PER_MENTOR = 1

    /** Overall streak lengths the mentors comment on. */
    val STREAK_REACTION_MILESTONES = listOf(3, 7, 14, 21, 30, 50, 75, 100, 150, 200, 365)

    // ---- Techniques (perks unlocked at bond levels 3, 6 and 9) ----

    val TECHNIQUE_BOND_LEVELS = listOf(3, 6, 9)

    /** Roshi, Goku, Piccolo and Bulma level 3: extra points on the habits that mentor trains, in percent. */
    const val TECHNIQUE_HABIT_BOOST_PERCENT = 20

    /** Vegeta level 3: extra points on the hardest habit, in percent. */
    const val TECHNIQUE_HARDEST_BOOST_PERCENT = 30

    /** Roshi level 6: extra healing bean slots. */
    const val TECHNIQUE_EXTRA_BEAN_SLOTS = 1

    /** Roshi level 9: days before a habit can be excused again. */
    const val TECHNIQUE_DAY_OFF_COOLDOWN_DAYS = 14

    /** Goku level 6: what check-off points are multiplied by on the day it is used, and days before it can be used again. */
    const val TECHNIQUE_KAIOKEN_MULTIPLIER = 2
    const val TECHNIQUE_KAIOKEN_COOLDOWN_DAYS = 7

    /** Goku level 9: what the spirit bomb throw bonus is multiplied by. */
    const val TECHNIQUE_BOMB_THROW_MULTIPLIER = 2

    /** Piccolo level 6: replaces FOCUS_POINT_MULTIPLIER. */
    const val TECHNIQUE_FOCUS_POINT_MULTIPLIER = 2.0

    /** Piccolo level 9: replaces BEAN_STREAK_INTERVAL. */
    const val TECHNIQUE_BEAN_STREAK_INTERVAL = 5

    /** Bulma level 6: extra points on saga milestones, in percent. */
    const val TECHNIQUE_MILESTONE_BOOST_PERCENT = 25

    /** Bulma level 9: extra victory bonus, in percent. */
    const val TECHNIQUE_VICTORY_BOOST_PERCENT = 50

    /** Vegeta level 6: replaces GRAVITY_100X_MULTIPLIER. */
    const val TECHNIQUE_GRAVITY_100X_MULTIPLIER = 4

    /** Vegeta level 9: what every assist's bonus damage is multiplied by. */
    const val TECHNIQUE_ASSIST_DAMAGE_MULTIPLIER = 2

    // ---- Story ----

    /**
     * Power level at which each story chapter unlocks: chapter 1, chapter 2,
     * and so on. One more chapter follows the last entry: the finale, which
     * unlocks by form instead.
     */
    val STORY_CHAPTER_POWER_LEVELS = listOf(5, 100, 300, 700, 1500, 3000, 6000)

    /** Form that unlocks the final chapter. */
    const val STORY_FINAL_CHAPTER_FORM = 3

    // ---- Wish orbs ----

    /** Orbs needed to summon the dragon. One is earned per perfect week, and no more are held than this. */
    const val WISH_ORBS_NEEDED = 7

    // ---- Weekly recap ----

    /** Perfect days that make a week a "strong week" in the Monday recap. */
    const val RECAP_STRONG_WEEK_PERFECT_DAYS = 5

    // ---- Achievements ----

    /** Titles, earned by the number of achievements unlocked, lowest first. */
    val TITLES = listOf(
        0 to "Trainee",
        3 to "Fighter",
        7 to "Warrior",
        12 to "Elite warrior",
        18 to "Champion",
        25 to "Legendary warrior",
    )

    /** The title for unlocking every achievement in the game. */
    const val TOP_TITLE = "Mightiest in the universe"

    // ---- Mini games ----

    /** Bond XP a finished mini game gives its mentor. */
    const val MINIGAME_BOND_XP_PER_PLAY = 10

    /** Most bond XP mini games can give one mentor in a day, so they never replace check-offs. */
    const val MINIGAME_DAILY_BOND_XP_CAP = 20

    // ---- Animation timing (milliseconds) ----

    /** The dragon rising when it is summoned. */
    const val DRAGON_SUMMON_MILLIS = 2000

    /** Boss flinch and damage number when a milestone lands. */
    const val BOSS_HIT_MILLIS = 900

    /** Full-screen victory when a boss reaches 0 HP. */
    const val VICTORY_MILLIS = 1900

    /** Spirit bomb leaving the screen when it is thrown. */
    const val BOMB_THROW_MILLIS = 1300

    /** Length of the full-screen power-up when a new form unlocks. */
    const val TRANSFORMATION_MILLIS = 1900

    /** How long the power level takes to count up after a check-off. */
    const val POWER_COUNT_UP_MILLIS = 900

    /** How long the floating "+points" label stays on screen. */
    const val POWER_GAIN_LABEL_MILLIS = 1200

    /** Hover-bike run: the rider sprite's width as a share of the screen width. */
    const val BIKE_SPRITE_WIDTH = 0.62f

    /** Hover-bike run: how far the rider sprite tilts at full steer, in degrees. */
    const val BIKE_SPRITE_LEAN_DEGREES = 9f

    /** Hover-bike run: the skyline's width as a share of the screen width; the extra lets it slide. */
    const val BIKE_SKYLINE_WIDTH = 1.3f

    /** Hover-bike run: how far below the horizon the skyline's foot sits, as a share of the screen height. */
    const val BIKE_SKYLINE_OVERLAP = 0.015f

    /** Hover-bike run: how far the skyline slides per metre the bike moves sideways, as a share of the screen width. */
    const val BIKE_SKYLINE_PARALLAX = 0.012f

    /**
     * Hover-bike run: how wide each roadside building picture stands, in metres, by slot
     * (dome, shop, apartments, office tower); its height follows the picture's proportions.
     */
    val BIKE_CUTOUT_BUILDING_WIDTHS = floatArrayOf(18f, 14f, 17f, 22f)

    /** Hover-bike run: how far building pictures are turned from facing down the road towards it, in degrees. */
    const val BIKE_CUTOUT_BUILDING_ANGLE = 35f

    /** Hover-bike run: how wide a hover car picture stands, in metres. */
    const val BIKE_CUTOUT_CAR_WIDTH = 2.3f

    /** Hover-bike run: how tall a palm tree picture stands, in metres. */
    const val BIKE_CUTOUT_PALM_HEIGHT = 8f

    /** Hover-bike run: how tall a pedestrian picture stands, in metres. */
    const val BIKE_CUTOUT_PERSON_HEIGHT = 1.75f

    /** Hover-bike run: out of every 100 block sides, how many have someone on the pavement. */
    const val BIKE_PEOPLE_PER_100_BLOCKS = 60

    /** Hover-bike run: the chase camera's height above the road, in metres. */
    const val BIKE_CAMERA_HEIGHT = 2.2f

    /** Hover-bike run: how far behind the bike the chase camera rides, in metres. */
    const val BIKE_CAMERA_BACK = 5f

    /** Hover-bike run: the height of the point ahead the camera looks at, in metres. */
    const val BIKE_CAMERA_LOOK_HEIGHT = 1.3f

    /** Hover-bike run: how far ahead of the bike the camera looks, in metres. */
    const val BIKE_CAMERA_LOOK_AHEAD = 20f

    // ---- Journal and calls ----

    /** Words a journal entry needs before it counts as finished. */
    const val JOURNAL_MIN_WORDS = 50

    /** Bond XP with Bulma for the day's first finished journal entry. */
    const val JOURNAL_BOND_XP = 15

    /** Power for the day's first finished journal entry. */
    const val JOURNAL_POWER = 20

    /** How many times a day Bulma will swap the prompt for another. */
    const val JOURNAL_SWAPS_PER_DAY = 1

    /** An entry this long gets Bulma's "long entry" reaction. */
    const val JOURNAL_LONG_WORDS = 200

    /** Bond XP for answering a mentor's daily call. */
    const val CALL_BOND_XP = 5

    /** Extra bond XP for picking up within [CALL_PICKUP_WINDOW_MINUTES] of the phone ringing. */
    const val CALL_QUICK_PICKUP_BONUS_XP = 5

    /** How long after a mentor rings a pickup counts as quick. */
    const val CALL_PICKUP_WINDOW_MINUTES = 60

    /** The window, in hours of the day, in which a mentor may ring: from the first up to the second. */
    val CALL_RING_HOURS = 10 to 20

    // ---- Routines ----

    /** Power for each routine item checked off. */
    const val ROUTINE_ITEM_POWER = 5

    /** How many days ahead a routine can be planned. */
    const val ROUTINE_PLAN_DAYS_AHEAD = 60

    // ---- Vegeta's rhythm game ----

    /** Zeni for the day's official run, whatever the result (if anything was hit). */
    const val RHYTHM_RUN_ZENI = 40

    /** Bond XP with Vegeta for the day's official run. */
    const val RHYTHM_RUN_BOND_XP = 5

    /** Extra Zeni for hitting at least 50%, 75% and 100% of the notes in the official run. */
    val RHYTHM_ACCURACY_BONUS = listOf(50 to 20, 75 to 40, 100 to 100)

    /** Stamina, out of 100: lost per miss, regained per hit. */
    const val RHYTHM_STAMINA_MISS = 8
    const val RHYTHM_STAMINA_HIT = 2

    /** Hits in a row to fill the power meter, and how long Super Saiyan lasts once tapped. */
    const val RHYTHM_POWER_HITS = 30
    const val RHYTHM_POWER_SECONDS = 10

    // ---- Piccolo's morning meditation ----

    /** From this hour Piccolo suggests meditating: a card on the home screen and a notification. */
    const val MEDITATION_HOUR = 4

    /** Paid for the first counted session of the day. */
    const val MEDITATION_BOND_XP = 5
    const val MEDITATION_ZENI = 15

    // ---- Zeni ----

    /** Zeni for checking off a habit, whatever its difficulty; more while that habit is on a streak. */
    const val ZENI_PER_HABIT = 25
    const val ZENI_PER_HABIT_ON_STREAK = 50

    /** A habit's minimum version earns this share of the points and Zeni (it still counts for the streak). */
    const val MINIMUM_VERSION_SHARE = 0.5

    /** Extra Zeni once a day when every habit that counts today (the core ones, if set) is done; more while the overall streak is going. */
    const val ZENI_PERFECT_DAY = 100
    const val ZENI_PERFECT_DAY_ON_STREAK = 200

    /** Zeni for beating a card challenger with cards at stake: easy, medium, hard, very hard. */
    val ZENI_CARD_WIN = listOf(50, 100, 150, 250)

    /** Zeni for winning a friendly rematch (no cards at stake). */
    const val ZENI_CARD_FRIENDLY_WIN = 10

    /** Zeni for trading in a spare card: common, rare, epic, legendary. */
    val TRADE_IN_BY_RARITY = listOf(40, 100, 300, 1000)

    /** Zeni for trading in a spare signature card or bond card. */
    const val TRADE_IN_SIGNATURE = 500
    const val TRADE_IN_BOND = 1500

    /** One-time gifts of Zeni, each paid once, the first time the app opens with it. */
    const val ZENI_WELCOME_GIFT = 100
    const val ZENI_SECOND_GIFT = 200

    /** Zeni for finishing a to-do. */
    const val ZENI_PER_TODO = 5

    // ---- Random Battle ----

    /** Zeni to protect your five cards in a Random Battle (paid per battle). */
    const val RANDOM_BATTLE_PROTECT_ZENI = 100

    // ---- Card tournament ----

    /** Entry fees for the day's tournaments: the first is free. Three a day. */
    val TOURNAMENT_FEES = listOf(0, 30, 100)

    /** Zeni for a round won, when the round pays Zeni: a random amount in this range. */
    const val TOURNAMENT_ROUND_ZENI_MIN = 25
    const val TOURNAMENT_ROUND_ZENI_MAX = 100

    /** Zeni for winning the whole tournament (plus a Standard pack). */
    const val TOURNAMENT_CHAMPION_ZENI = 500

    // ---- Books ----

    /** Books on sale in the shop each day, picked at random from those you don't own. */
    const val BOOKS_PER_DAY = 3

    /** What a book costs in the shop. */
    const val BOOK_PRICE = 50

    /** Paid when you finish a book: Zeni, and bond XP with Piccolo. */
    const val BOOK_FINISH_ZENI = 50
    const val BOOK_FINISH_BOND_XP = 15

    // ---- The Capsule Corp shop ----

    /** A Standard pack: five random cards at the daily pack's odds. */
    const val SHOP_PACK_STANDARD = 500

    /** An Epic pack: one epic you don't own yet (or two unowned lower cards once every epic is yours). */
    const val SHOP_PACK_EPIC = 1000

    /** A random song you don't own yet, for Vegeta's game. */
    const val SHOP_SONG = 200

    /** How long a song preview in the shop plays, in milliseconds. */
    const val SHOP_PREVIEW_MS = 15_000L

    // ---- Weight (Goku) ----

    /** The first weigh-in of a day pays what a difficulty-1 Workouts habit would (points, Goku bond XP and Zeni). */
    const val WEIGHT_REWARD_DIFFICULTY = 1

    /** How quickly the trend line follows the scale: 0.1 means each day moves it a tenth of the way. */
    const val WEIGHT_TREND_SMOOTHING = 0.1

    /** The weekly rate is fitted over the trend for this many days. */
    const val WEIGHT_RATE_WINDOW_DAYS = 28

    /** A trend moving less than this per week counts as holding steady. */
    const val WEIGHT_FLAT_KG_PER_WEEK = 0.1

    /** Losing more than this share of body weight a week, Goku suggests easing off. */
    const val WEIGHT_TOO_FAST_PERCENT_PER_WEEK = 1.2

    /** Within this of the goal, Goku says you're close. */
    const val WEIGHT_CLOSE_KG = 2.5

    /** A gap this long between weigh-ins makes the next one a return. */
    const val WEIGHT_AWAY_DAYS = 7

    /** A day-to-day jump this big gets Goku's "that's just water" talk. */
    const val WEIGHT_DAILY_UP_KG = 0.4

    /** Fewer weigh-ins than this, or less than a week of them, and it's too early to read the trend. */
    const val WEIGHT_EARLY_COUNT = 5

    /** Milestones are marked every this much lost (or gained) on the trend. */
    const val WEIGHT_MILESTONE_LB = 5.0
    const val WEIGHT_MILESTONE_KG = 2.0

    /** The scale readings the log accepts, in kilograms. */
    const val WEIGHT_MIN_KG = 25.0
    const val WEIGHT_MAX_KG = 350.0

    // ---- Chess (Roshi) ----

    /** Zeni for beating Roshi, by level: Napping, Casual, Focused, Serious. A draw pays a third. */
    val CHESS_WIN_ZENI = intArrayOf(30, 60, 120, 200)

    /** Zeni per point of the enemy's pieces you took (pawn 1, knight or bishop 3, rook 5, queen 9), in percent, by level. Paid win, lose or draw. */
    val CHESS_CAPTURE_ZENI_PERCENT = intArrayOf(25, 50, 100, 150)

    /** Extra share of the win (or draw) Zeni for a game with no hints and no take-backs. */
    const val CHESS_CLEAN_BONUS_PERCENT = 25

    /** Extra share of the win Zeni for checkmate within this many of your moves. */
    const val CHESS_QUICK_WIN_MOVES = 30
    const val CHESS_QUICK_BONUS_PERCENT = 25

    /** Finished games a day that pay Zeni. */
    const val CHESS_PAID_GAMES_PER_DAY = 3
}
