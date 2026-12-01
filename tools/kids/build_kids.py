#!/usr/bin/env python3
"""Builds app/src/main/assets/dialogue/bulma_kids.json: Bulma's play ideas,
family projects, kid-moment prompts and dad-win habits.

    python3 tools/kids/build_kids.py

Ages are in months. Ideas for children under 36 months must not need small
parts (anything that fits through a toilet-roll tube is a choking hazard).
"""
import json
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "app" / "src" / "main" / "assets" / "dialogue" / "bulma_kids.json"

TODDLER = (12, 30)
PRESCHOOL = (30, 60)
PRESCHOOL_SMALL_PARTS = (36, 60)
BOTH = (12, 60)


def idea(id, title, how, ages, minutes, mess, place, energy, small_parts=False):
    lo, hi = ages
    assert not (small_parts and lo < 36), f"{id}: small parts for under-3s"
    assert place in ("indoor", "outdoor", "either") and energy in ("calm", "active") and mess in (0, 1, 2)
    return {"id": id, "title": title, "how": how, "minMonths": lo, "maxMonths": hi, "minutes": minutes,
            "mess": mess, "place": place, "energy": energy, "smallParts": small_parts}


IDEAS = [
    # ---- toddler (about 1 to 2½) ----
    idea("cup_tower", "Cup tower", "Stack plastic cups into a tower and let him knock it down. Then build it again. And again. He'll want about forty goes.", TODDLER, 10, 0, "indoor", "calm"),
    idea("treasure_basket", "Treasure basket", "Fill a basket with safe things from around the house: a wooden spoon, a whisk, a soft scarf, a big lid, a clean sponge. Let him pull them out and explore. Rule of thumb: if it fits through a toilet-roll tube, it's too small.", TODDLER, 15, 0, "indoor", "calm"),
    idea("cushion_mountain", "Cushion mountain", "Pile the sofa cushions on the floor and let him climb, crawl and tumble over them. Stay close and spot him.", TODDLER, 15, 0, "indoor", "active"),
    idea("box_tunnel", "Box tunnel", "Open both ends of a big cardboard box to make a tunnel. Peek through the other end and call his name so he crawls to you.", TODDLER, 15, 0, "indoor", "active"),
    idea("action_songs", "Songs with actions", "Wheels on the Bus, Head Shoulders Knees and Toes, Row Row Row Your Boat with him on your lap. Do the actions big and silly.", TODDLER, 10, 0, "either", "active"),
    idea("scarf_peekaboo", "Scarf peekaboo", "Hide your face, then a teddy, under a scarf and let him pull it off. Then hide a big toy under a blanket for him to find.", TODDLER, 10, 0, "indoor", "calm"),
    idea("posting_box", "Posting box", "Cut a slot in a shoebox lid and let him post big plastic lids through it. Open the box, tip them out, start again.", TODDLER, 10, 0, "indoor", "calm"),
    idea("bath_pouring", "Bath-time pouring", "Cups, a sieve and a small watering can in the bath. Pour, fill, splash. Stay right beside him the whole time: never leave him in water, not even for a second.", TODDLER, 15, 1, "indoor", "calm"),
    idea("pan_band", "Pots and pans band", "Wooden spoons and a few pans on the kitchen floor. Bang out a beat, then copy his. Loud, but he'll love it.", BOTH, 10, 0, "indoor", "active"),
    idea("basket_push", "Laundry basket ride", "Put his teddies in a laundry basket and let him push it around the room. Or put him in it and give him a gentle slow ride.", TODDLER, 10, 0, "indoor", "active"),
    idea("lap_books", "Lap book time", "Sit him on your lap with a board book. Point at the pictures and name them; let him turn the pages, even backwards.", TODDLER, 10, 0, "indoor", "calm"),
    idea("ball_roll", "Ball rolling", "Sit facing each other, legs apart, and roll a big soft ball back and forth. Cheer every catch.", BOTH, 10, 0, "either", "calm"),
    idea("texture_walk", "Texture walk", "Hold his hands and walk barefoot over grass, a towel, a doormat, a cushion. Say the words: soft, scratchy, cold, tickly.", TODDLER, 10, 0, "either", "active"),
    idea("sticky_wall", "Sticky wall", "Tape a sheet of sticky-back plastic to the wall at his height, sticky side out, and let him stick on big paper shapes and fabric scraps.", TODDLER, 15, 0, "indoor", "calm"),
    idea("mirror_faces", "Mirror faces", "Sit together in front of a mirror and pull faces: happy, sad, surprised, grumpy. Name each one.", TODDLER, 5, 0, "indoor", "calm"),
    idea("sock_helper", "Sock helper", "Give him a pile of clean socks and a basket. He puts them in, you say thank you, he tips them out. Helping!", (18, 36), 10, 0, "indoor", "calm"),
    idea("chunky_blocks", "Chunky blocks", "Big blocks on the floor. Build a little tower, let him add one, knock it down together.", TODDLER, 10, 0, "indoor", "calm"),
    idea("nature_basket", "Nature basket walk", "A slow walk outside with a basket. You hold it; he finds leaves, big pine cones, sticks. Look and touch together, and watch for anything heading to his mouth.", TODDLER, 20, 1, "outdoor", "active"),
    # ---- preschooler (about 2½ to 5) ----
    idea("pretend_cafe", "Pretend café", "He runs a café. Play food, a notepad for orders, paper money. Be a fussy customer. Keep small play pieces away from the little one.", PRESCHOOL_SMALL_PARTS, 20, 0, "indoor", "calm", small_parts=True),
    idea("colour_hunt", "Colour hunt", "Pick a colour and race to find five things that colour around the house. Then he picks the next colour.", PRESCHOOL, 10, 0, "indoor", "active"),
    idea("sort_and_count", "Sort and count", "Tip out toy cars or blocks and sort them by colour. Count each pile. Which pile is biggest?", PRESCHOOL, 15, 0, "indoor", "calm"),
    idea("help_cook", "Help me cook", "Real kitchen jobs: washing vegetables, tearing lettuce, stirring, mashing a banana, cracking an egg into a bowl. You do the knives and the hob.", PRESCHOOL, 20, 1, "indoor", "calm"),
    idea("big_box_build", "Big box build", "A big cardboard box becomes a car, a house or a rocket. Crayons, stickers, a paper-plate steering wheel. He's the designer, you're the builder.", PRESCHOOL, 30, 1, "indoor", "calm"),
    idea("obstacle_course", "Living-room obstacle course", "Crawl under the table, walk along a line of tape, jump onto a cushion, throw a sock into a basket. Time him. Then he sets one for you.", PRESCHOOL, 20, 0, "indoor", "active"),
    idea("sponge_painting", "Sponge painting", "Washable paint, sponges cut into shapes, big paper on the floor or outside. Stamp, smear, mix colours.", PRESCHOOL, 20, 2, "either", "calm"),
    idea("play_dough", "Play dough", "Shop-bought play dough: roll snakes, make pizzas, use cookie cutters. Keep it well away from the 1-year-old.", PRESCHOOL_SMALL_PARTS, 20, 1, "indoor", "calm", small_parts=True),
    idea("story_together", "Story ping-pong", "You start a story with one sentence, he adds the next. A dinosaur who goes to the shop? Sure.", PRESCHOOL, 10, 0, "either", "calm"),
    idea("animal_moves", "Animal moves", "Walk like a bear, hop like a frog, slither like a snake, stomp like an elephant. Then he calls the animals.", BOTH, 10, 0, "either", "active"),
    idea("sticker_picture", "Sticker pictures", "A sheet of stickers and paper: make a scene, a face, a road. Peel-off backs go straight in the bin, away from the little one.", PRESCHOOL_SMALL_PARTS, 15, 0, "indoor", "calm", small_parts=True),
    idea("tape_roads", "Tape roads", "Masking-tape roads across the floor: junctions, a car park, a car wash. Drive the toy cars around. Peels off after.", PRESCHOOL, 20, 0, "indoor", "calm"),
    idea("sink_float", "Sink or float", "A bowl of water and a few things to test: a spoon, a cork, a toy, a leaf. Guess first, then drop it in. Stay with him.", PRESCHOOL, 15, 1, "indoor", "calm"),
    idea("scavenger_hunt", "Scavenger hunt", "Outside: find a stick, a yellow thing, a feather, something smooth, something rough, a big leaf.", PRESCHOOL, 20, 1, "outdoor", "active"),
    idea("chalk", "Chalk and hopscotch", "Pavement chalk: draw a road, a giant face, a hopscotch grid. Hop it together.", PRESCHOOL, 20, 1, "outdoor", "active"),
    idea("sock_puppets", "Sock puppet show", "Two old socks, drawn-on faces, the back of the sofa as a stage. He does the voices.", PRESCHOOL, 15, 0, "indoor", "calm"),
    idea("garden_helper", "Garden helper", "Watering the plants, digging with a trowel, finding worms. Give him his own small patch.", PRESCHOOL, 20, 2, "outdoor", "active"),
    idea("tower_challenge", "Tower challenge", "Blocks: who can build the tallest tower? Then build a bridge a car can drive under.", PRESCHOOL, 15, 0, "indoor", "calm"),
    idea("freeze_dance", "Freeze dance", "Music on, dance like mad; music off, freeze like a statue. Whoever wobbles is out (he never is).", BOTH, 10, 0, "indoor", "active"),
    idea("yoga_animals", "Animal yoga", "Cat, dog, cobra, tree, frog. Hold each for three slow breaths. Good before bed.", PRESCHOOL, 10, 0, "indoor", "calm"),
    idea("ice_rescue", "Ice rescue", "Freeze a few big toys in a tub of water the night before. He rescues them with warm water, spoons and a squeezy bottle.", PRESCHOOL, 30, 2, "either", "calm"),
    idea("scooter_ride", "Scooter or balance bike", "A ride round the park on his scooter or balance bike, helmet on. Race to the next tree.", PRESCHOOL, 30, 0, "outdoor", "active"),
    idea("den_reading", "Den and torch reading", "Blankets over the chairs, cushions inside, a torch. Read a book in the den.", BOTH, 30, 0, "indoor", "calm"),
    idea("shape_hunt", "Shape hunt", "Find circles, squares and triangles around the house. Plates, windows, a slice of toast.", PRESCHOOL, 10, 0, "indoor", "active"),
    idea("plate_masks", "Paper plate masks", "Draw an animal face on a paper plate, cut eye holes (you do the cutting), add a string or a lolly-stick handle.", PRESCHOOL, 20, 1, "indoor", "calm"),
    idea("memory_cards", "Memory pairs", "Six pairs of picture cards face down. Turn two at a time. He'll probably beat you.", PRESCHOOL, 10, 0, "indoor", "calm"),
    # ---- both boys ----
    idea("bubble_chase", "Bubble chase", "You blow bubbles, they chase and pop them. Big ones, tiny ones, a cloud of them.", BOTH, 10, 0, "outdoor", "active"),
    idea("water_painting", "Water painting", "A bucket of water and big paintbrushes. Paint the fence, the patio, the wall. It vanishes as it dries, so it never ends.", BOTH, 20, 1, "outdoor", "calm"),
    idea("park_trip", "Park trip", "Swings, slide, sandpit. Push them, catch them at the bottom, sit on the bench for a snack after.", BOTH, 45, 1, "outdoor", "active"),
    idea("blanket_swing", "Teddy picnic", "A blanket on the floor or in the garden, teddies invited, real snacks. Pour pretend tea.", BOTH, 20, 1, "either", "calm"),
    idea("kitchen_disco", "Kitchen disco", "Lights down, music up, a torch as a spotlight. Dance with the little one on your hip and the big one on your feet.", BOTH, 10, 0, "indoor", "active"),
]

PROJECTS = [
    {"id": "rocket", "title": "Cardboard-box rocket", "steps": [
        "Find a big cardboard box (an appliance box is perfect)",
        "Cut a door in the side (you do the cutting)",
        "Paint or colour the outside together",
        "Make a cone for the top from card or a smaller box",
        "Add windows: foil, drawn, or cut out",
        "Count down from ten and launch!"]},
    {"id": "obstacle", "title": "Backyard obstacle course", "steps": [
        "Plan four stations with him: crawl, jump, balance, throw",
        "Gather the pieces: cushions, a plank or rope line, a hoop, a ball and bucket",
        "Set it up in the garden",
        "Do a slow test run together",
        "Time each other",
        "Hand out medals (paper plates and ribbon)"]},
    {"id": "growth_chart", "title": "Growth-chart wall", "steps": [
        "Pick the spot: a doorframe or a long board",
        "Mark a measuring scale in centimetres",
        "Measure both boys and mark the heights with their names and the date",
        "Take a photo of them next to it",
        "Set a reminder to measure again on each birthday"]},
    {"id": "photo_book", "title": "Family photo book", "steps": [
        "Pick about 30 favourite photos from this year",
        "Sort them by month",
        "Write one line for each: what was happening",
        "Order the prints or the book",
        "Read it together at bedtime"]},
    {"id": "pot_garden", "title": "Garden in a pot", "steps": [
        "Buy cress or sunflower seeds and a pot",
        "Fill the pot with compost together",
        "Plant the seeds",
        "Make a watering chart with stickers",
        "Measure the growth every week"]},
    {"id": "bird_feeder", "title": "Bird feeder", "steps": [
        "Wash out an empty milk carton",
        "Cut a window in two sides (you do the cutting)",
        "Decorate it with him (waterproof pens)",
        "Fill it with bird seed and hang it where you can see it from a window",
        "Keep a list of the birds that visit"]},
    {"id": "car_garage", "title": "Shoebox garage for toy cars", "steps": [
        "Find a shoebox and some card",
        "Cut a garage door and a ramp",
        "Draw parking spaces inside",
        "Decorate it",
        "Park every car in the house"]},
    {"id": "den_kit", "title": "Rainy-day den kit", "steps": [
        "Find a big box or bag",
        "Add two old blankets and some clothes pegs",
        "Add a torch and a few favourite books",
        "Add a cushion or two",
        "Keep it somewhere easy to grab on a wet day"]},
]

MOMENT_PROMPTS = [
    "What made your 3-year-old laugh today?",
    "Any new words from the little one?",
    "What did the boys do together today?",
    "What question did your 3-year-old ask that you couldn't answer?",
    "What's the little one into this week?",
    "A funny thing one of them said, word for word.",
    "What made you proud of them today?",
    "What was the hardest moment today, and how did it end?",
    "A first: anything they did for the first time?",
    "What did your 3-year-old pretend to be today?",
    "What's the little one's new favourite food?",
    "A small moment you want to remember.",
    "What did they teach you today?",
    "How did bedtime go?",
    "Who did they ask for today: you, mum, grandparents, a friend?",
]

DAD_WINS = [
    {"name": "15 minutes of floor play", "detail": "Phone away, on the floor, their game."},
    {"name": "Read a bedtime story", "detail": "One book each, or one they agree on."},
    {"name": "Outside time with the boys", "detail": "A walk, the park or the garden."},
    {"name": "Phone away at dinner", "detail": "Talk, listen, be silly."},
    {"name": "10 minutes one-on-one with each boy", "detail": "Each one gets you to himself."},
    {"name": "Bath time with the boys", "detail": "Splashes, songs and pyjamas."},
    {"name": "Tell them one thing you're proud of", "detail": "Something they did, not something they are."},
]

INTRO = [
    "Okay, two tiny test subjects, one genius dad. Here's today's plan.",
    "I've crunched the numbers. These will keep them busy and you sane.",
    "Engineers prototype. Parents improvise. Today we do both.",
    "Fresh ideas, tested on absolutely no one. Kidding. Mostly.",
    "Your lab assistants need entertaining. I've got you.",
]

ids = [i["id"] for i in IDEAS]
assert len(ids) == len(set(ids))
book = {"ideas": IDEAS, "projects": PROJECTS, "momentPrompts": MOMENT_PROMPTS, "dadWins": DAD_WINS, "intro": INTRO}
OUT.write_text(json.dumps(book, indent=1, ensure_ascii=False) + "\n")
print(len(IDEAS), "ideas,", len(PROJECTS), "projects,", len(MOMENT_PROMPTS), "prompts,", len(DAD_WINS), "dad wins")
