#!/usr/bin/env python3
"""Builds app/src/main/assets/dialogue/goku_weight.json: Goku's lines for the
weight tracker.

    python3 tools/dialogue/goku_weight.py

Each answer is a short list of lines Goku says in a row. Answers can use:
{weight} today's weight, {trend} the trend weight, {week} the trend's change
over the last 7 days, {rate} the change per week, {start} the first weight,
{since} the change since the start, {goal} the goal, {toGoal} how far to the
goal, {days} days to the goal at this rate, {low} the lowest weight, {unit}
lb or kg, {count} weigh-ins logged, {streak} days in a row, {dayChange} the change since the weigh-in before, {away} days since the last weigh-in.

Goku's job here is encouragement and plain, safe sense: the trend matters
more than any one day, slow and steady beats crash diets, sleep and food
matter, and if something feels wrong, see a doctor.
"""
import json
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "app" / "src" / "main" / "assets" / "dialogue" / "goku_weight.json"

# ---------- "How am I doing?" — chosen by the situation ----------
STATUS = {
    "none": [
        ["Hey! You haven't weighed in yet.", "Step on the scale in the morning, before breakfast, and tell me the number.", "No judging. I just want to know where we're starting!"],
        ["Nothing on the board yet!", "Every training plan starts with knowing where you are. Even King Kai made me weigh myself before the gravity training.", "Go on, it's just a number."],
    ],
    "first": [
        ["{weight} {unit}. Got it!", "That's your starting line. It's not good or bad, it's just where the road begins.", "Weigh in tomorrow morning too, same time, and we'll start seeing the real picture."],
        ["Okay, first one's in! {weight} {unit}.", "When I started training with Master Roshi I couldn't even lift the turtle shell properly. Look at me now!", "Day one is the hardest. You already did it."],
    ],
    "early": [
        ["Only a few days in, so the numbers are still jumping around. That's normal!", "Your body holds onto water, food, all kinds of stuff from one day to the next.", "Give it two weeks and the trend line will tell us the truth. Keep weighing in!"],
        ["You've weighed in {count} times. Nice!", "The orange line is the one to watch. It smooths out the up-and-down days.", "Right now it's like the start of a fight: everybody's still warming up."],
    ],
    "losing": [
        ["Your trend's down {week} {unit} this week. That's real progress!", "About {rate} {unit} a week. Slow and steady, just like Master Roshi taught me.", "Keep eating real food and keep moving. You're doing great."],
        ["Whoa, look at that line going down!", "{since} {unit} since you started. That's like taking off a weighted training shirt!", "Don't change a thing. Whatever you're doing, it's working."],
        ["Down to {trend} {unit} on the trend.", "You know what I like about this? It's not fast, it's steady. Steady sticks.", "Celebrate a bit! Maybe not with forty bowls of rice like me, though."],
    ],
    "too_fast": [
        ["Hey, you're dropping really fast. Around {rate} {unit} a week.", "I know it feels great, but going too fast can make you tired and weak, and it's hard to keep up.", "Make sure you're eating enough, especially protein, and sleeping. If you feel dizzy or wiped out, talk to a doctor, okay?"],
        ["That's a big drop. {week} {unit} in a week!", "Some of that's probably water, which is fine. But if it keeps going this fast, ease off a bit.", "Even Saiyans need fuel. You can't power up on an empty tank."],
    ],
    "flat": [
        ["Your trend's been flat for a while. That happens to everybody!", "Plateaus are like hitting a wall in training. You don't quit, you change something small.", "Try a bit more walking, or check if the portions crept up. Small tweaks!"],
        ["Hmm, the line's not moving much.", "You know, even when the scale stalls, your body's still changing. Stronger legs, better sleep, more energy.", "Stick with it a couple more weeks. Walls break if you keep hitting them."],
        ["Holding steady at {trend} {unit}.", "If you're happy here, that's a win too. Keeping it steady is a skill!", "If you want to keep going down, pick one small thing to change this week."],
    ],
    "gaining": [
        ["The trend's gone up {week} {unit} this week.", "Hey, no big deal! It happens. Holidays, stress, tired weeks... I gain weight every time Chi-Chi makes dumplings.", "Don't throw the whole plan out. Just get back to your normal stuff tomorrow."],
        ["Little bump up this week.", "A bad week isn't a bad you. Yamcha lost a hundred fights and he still gets up every morning.", "One good day. Then another. That's all it takes."],
    ],
    "gaining_good": [
        ["Your trend's up {week} {unit}, right where you wanted it!", "Building up takes good food and training. Keep both coming!", "Steady gains, just like a Saiyan after a big fight."],
    ],
    "new_low": [
        ["NEW LOW! {weight} {unit}!", "That's the lightest you've been since you started tracking. You should be proud!", "Remember this morning. Next time it's hard, think about how this felt."],
        ["Hey hey hey, a new lowest weight! {low} {unit}!", "That's like hitting a new power level!", "Don't get scared if it bounces up tomorrow. That's just water. The trend's what counts."],
    ],
    "close": [
        ["You're only {toGoal} {unit} from your goal!", "That's so close! It's like being one punch away from winning the World Tournament.", "Keep doing exactly what you're doing. Don't rush the last bit."],
        ["Almost there. {toGoal} {unit} to go!", "At this rate that's around {days} days. You can see the finish line!", "I'm so excited I could eat a whole buffet. Which I might do anyway."],
    ],
    "goal": [
        ["YOU DID IT! You hit your goal!", "Do you know how many people set a goal and never get there? You got there!", "Now the new challenge: keeping it. That's training too. Set a new goal, or just hold the line!"],
        ["Goal reached! {trend} {unit}!", "I'm seriously proud of you. This took real discipline, every single day.", "Let's celebrate! ...With a reasonable meal. Mostly."],
    ],
    "return": [
        ["Hey, you're back! I missed you!", "Doesn't matter how long it's been. What matters is you stepped on the scale today.", "Let's pick up where we left off. No guilt, just the next weigh-in."],
        ["Welcome back! Took a break, huh?", "When I died the first time I was gone for a whole year, and everyone was still happy when I came back!", "The trend line will catch up in a few days. Just keep showing up."],
    ],
    "away": [
        ["It's been {away} days since your last weigh-in.", "That's okay! Life gets busy. I once forgot to eat lunch. Just once.", "Step on the scale tomorrow morning and we'll see where we are. No pressure."],
        ["Hey, haven't seen you on the scale in {away} days!", "Don't be scared of the number. Not knowing is worse than knowing.", "Whatever it says, we'll work with it. That's what training partners do."],
    ],
    "daily_up": [
        ["Up {dayChange} {unit} from yesterday? Don't worry about it!", "Day to day, the scale goes up and down with water, salt, sleep... even a big dinner.", "Look at the orange line instead. That's the real you. And it says {trend} {unit}."],
    ],
}

# ---------- "Give me a tip" ----------
TIPS = [
    ["Weigh yourself at the same time every day.", "First thing in the morning, after the bathroom, before you eat. That's the fairest number you'll get!"],
    ["Protein is your best friend!", "Eggs, chicken, fish, beans, yogurt. It keeps you full and helps your muscles. Chi-Chi always puts some on my plate first."],
    ["Fill half your plate with vegetables.", "They're big, they're filling, and they don't have many calories. You can eat a LOT of broccoli. Trust me, I've tried."],
    ["Walk more! It sounds simple because it is.", "A walk after dinner, parking further away, taking the stairs. It all adds up, like ki."],
    ["Drink water before meals.", "Sometimes your body says 'hungry' when it means 'thirsty'. A glass of water first, then see how you feel."],
    ["Sleep is training too!", "When you don't sleep enough, you get hungrier the next day. Even I take naps. Lots of naps."],
    ["Don't go to the grocery store hungry.", "I did that once and came home with nothing but meat buns. Eat first, then shop!"],
    ["Plan your meals for the week on Sunday.", "Chi-Chi does this and it's like magic. When there's a plan, you don't end up eating whatever's in the cupboard at midnight."],
    ["Eat slowly. Really slowly.", "It takes a while for your stomach to tell your brain it's full. Put the fork down between bites!"],
    ["Keep snacks you want to eat less of out of sight.", "If the cookies are on the counter, you'll eat cookies. If the fruit's on the counter... you get it!"],
    ["Your calorie habit is a great tool.", "Staying under your number most days matters way more than being perfect every day. Good days beat perfect days."],
    ["Don't crash diet.", "Eating way too little makes you tired, cranky and hungry, and the weight usually comes back. Slow and steady wins fights."],
    ["Lift something heavy a few times a week.", "Muscle helps your body burn more, and you'll feel strong. You don't need a gravity chamber, just a few good exercises."],
    ["Watch out for drinks.", "Soda, juice, fancy coffee... they're sneaky. They don't fill you up but they add up fast."],
    ["Have a plan for weekends.", "A lot of progress disappears on Saturday and Sunday. Enjoy yourself, just don't throw the whole week away."],
    ["Take a photo every few weeks.", "Sometimes the scale's stuck but your clothes fit better. Pictures show what the numbers don't."],
    ["One bad meal doesn't ruin anything.", "It's one meal! The next one's a fresh start. Don't turn one slip into a whole bad day."],
    ["Find exercise you actually like.", "I love fighting, so I train all day. If you love hiking or swimming or playing with your kids, do that!"],
    ["Play with your kids. Seriously!", "Chasing a toddler around the park is a workout. Gohan wore me out more than Frieza sometimes."],
    ["Write down what you eat for a few days.", "Not forever, just to see. People are usually surprised. I was surprised. I eat a lot."],
    ["Stress makes people eat.", "When you're stressed, try a walk, some deep breaths, or Piccolo's meditation before you reach for food."],
    ["Celebrate the small stuff.", "First kilo down, first week in a row, first time choosing water over soda. Every win counts!"],
]

# ---------- "I'm struggling" ----------
STRUGGLE = [
    ["Hey. It's okay to have a hard time.", "Getting healthier isn't a straight line. It's more like a fight: you get knocked down, you get back up.", "You're still here, still tracking. That's what counts."],
    ["You know what I do when I'm losing a fight?", "I don't think about the whole fight. I just think about the next move.", "So don't think about the whole goal right now. What's the next good choice? Just that one."],
    ["Everybody struggles. Even me!", "I couldn't beat Frieza for a long time. I could've given up, but I kept training.", "You don't have to be perfect. You just have to keep going."],
    ["Feeling down about the number?", "That number doesn't say how good a parent you are, how hard you work, or how strong you're getting.", "It's just one way to measure one thing. Be kind to yourself."],
    ["Hard week, huh?", "Here's my plan: drink some water, go for a short walk, and get a good night's sleep.", "Tomorrow, just weigh in. That's it. Small steps get you back on track."],
    ["I believe in you. I really do.", "I've seen you show up for your habits, your kids, your studying. That takes strength.", "This is just one more thing you're getting stronger at."],
    ["If you slipped up, so what?", "Vegeta slips up all the time and he's still the Prince of all Saiyans. Don't tell him I said that.", "Get back on it at the next meal. Not tomorrow, not Monday. The next meal."],
    ["Maybe the goal feels too far away.", "Try a smaller one! Just the next five pounds. Or just one good week.", "Big goals are made of little ones, like a Spirit Bomb is made of little bits of energy."],
    ["Sometimes the hardest part is the brain, not the body.", "Talk to someone if it's getting heavy. Your friends, your family, a doctor.", "Asking for help isn't weak. Even I needed everyone's energy for the Spirit Bomb!"],
    ["You're tired of it. I get it.", "Then make it easier for a while. Pick one thing to do well, like your calorie habit, and let the rest be okay.", "Easy and steady beats hard and quitting."],
]

# ---------- "Why did the scale go up?" ----------
FLUCTUATION = [
    ["Okay, here's the thing about scales.", "Your body can swing a couple of pounds in a single day just from water.", "Salty food, a big dinner, a hard workout, poor sleep... they all make you hold water for a bit. It's not fat!"],
    ["Fat doesn't show up overnight.", "To actually gain a pound of fat you'd need to eat a LOT extra. Like, me-at-a-buffet extra.", "So if it jumped overnight, it's water. It'll come back down."],
    ["That's why I like the orange line!", "It's the trend. It takes every weigh-in and smooths out the bumps.", "If the orange line's going the right way, you're doing great, whatever today says."],
    ["After a workout your muscles hold onto extra water to recover.", "So sometimes training hard makes the scale go UP for a day or two!", "Funny, right? Just keep going. It sorts itself out."],
]

# ---------- "Tell me something" ----------
STORIES = [
    ["When I was little, Grandpa Gohan used to make me carry firewood up the mountain every day.", "I thought it was just chores. Turns out it was training!", "Everyday stuff counts. Carrying groceries, playing with your kids, all of it."],
    ["Did you know I eat about forty bowls of rice in one sitting?", "Saiyans burn a LOT of energy. Please don't copy me on this one.", "Seriously. Chi-Chi made me put that in."],
    ["King Kai's planet has ten times Earth's gravity.", "The first day I couldn't even walk! By the end I could run around it in seconds.", "That's what happens when you keep doing hard things. They get easier."],
    ["Master Roshi made me deliver milk every morning.", "Up and down the mountain, every single day, before breakfast.", "It's boring, but boring stuff done every day is how you get strong!"],
    ["Vegeta weighs himself every morning too.", "He'd never admit it, but I saw the scale in his gravity room.", "So you're in good company! Grumpy company, but good."],
    ["Gohan used to hate training.", "He wanted to study instead. So he did both, a little bit every day.", "You don't have to love every part of it. You just have to keep showing up."],
    ["The Senzu Bean fills you up for ten days.", "I wish real food worked like that! Then again, I'd miss eating.", "Okay, I'd really miss eating."],
    ["Krillin and I trained together as kids.", "He wasn't the strongest, but he never stopped coming back.", "That's the best kind of fighter, and the best kind of anything."],
]

GREETINGS = [
    "Hey! Ready for today's weigh-in?",
    "Hiya! Let's see how you're doing.",
    "Morning! Or afternoon. I lose track when I'm training.",
    "Oh, it's you! Perfect timing, I was just thinking about lunch. Again.",
    "Hey there, training partner!",
]

LOGGED = [
    "Got it! Thanks for weighing in.",
    "Logged! Every weigh-in makes the trend smarter.",
    "Nice! That's another one on the board.",
    "Done! Showing up is half the training.",
    "Okay! I wrote it down. Well, the app did. I'm not great with pencils.",
]

book = {
    "status": STATUS, "tips": TIPS, "struggle": STRUGGLE, "fluctuation": FLUCTUATION,
    "stories": STORIES, "greetings": GREETINGS, "logged": LOGGED,
}
OUT.write_text(json.dumps(book, indent=1, ensure_ascii=False) + "\n")
n = sum(len(v) for v in STATUS.values()) + len(TIPS) + len(STRUGGLE) + len(FLUCTUATION) + len(STORIES)
print(f"{n} answers, {len(GREETINGS)} greetings, {len(LOGGED)} log lines")
