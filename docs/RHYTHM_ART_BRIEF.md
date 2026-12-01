# Art brief: Vegeta's rhythm game (gravity room push-ups)

Personal-use artwork for the rhythm game in the Saiyan Habits app. Please make
every image listed below, as separate PNG files, named exactly as listed, and
return them together in one folder (or a zip).

The reference for the overall look is the mock-up the owner made: a gravity
room, Vegeta doing push-ups at the far end of a glowing four-lane note
highway. **The highway, the notes, the lane buttons, the score, combo,
stamina and power panels are all drawn by the app.** Do not paint any of
those into the pictures. These images are only the room and Vegeta, as
separate layers, so the app can animate him on top of the room.

## Style (applies to every image)

- Bright anime cel-shading, clean dark outlines, saturated colours.
- Lighting: a warm red-magenta glow from the room's lights, with cool blue
  from the window. The same lighting on every image so the layers match.
- No text, no logos, no UI, no borders, no watermark.

## How the layers fit together

```
+--------------------------------------+
|          gravity room (bg)           |   <- rhythm_bg.png fills the screen
|                                      |
|          [ Vegeta sprite ]           |   <- one pose at a time, placed here,
|   ___________________________        |      centred, hands on the far end
|   \     note highway        /        |      of the highway
|    \   (drawn by the app)  /         |
|     \____________________/          |
+--------------------------------------+
```

The camera looks down the highway towards Vegeta, as in the mock-up: he
faces the viewer head-on, low to the floor, about a third of the way down
the screen.

## The images

### 1. `rhythm_bg.png`: the gravity room, empty

- **Size:** 1086 × 1448 px (portrait). No transparency.
- **What:** the interior of a round, high-tech training room: curved metal
  walls with glowing pink-white light strips, a thick central pillar on the
  right, a round window on the right showing a planet in space, a glossy
  reflective red floor.
- **Empty:** no characters, no highway, no notes, nothing on the floor in
  the middle. The middle of the floor, from about 30% to 100% of the height,
  must be plain floor (the app draws the highway there).
- **Perspective:** eye level just above the floor, looking straight ahead,
  with the vanishing point in the centre at about 33% from the top.

### 2. Vegeta's push-up poses (4 images, the same framing)

All four must be **exactly the same size, the same camera angle and the same
placement**, so that swapping one for another looks like movement, not a
jump. **His hands stay in exactly the same place in all four**, near the
bottom of the image, because they rest on the end of the highway.

- **Size:** 1024 × 768 px each (landscape).
- **Background:** transparent (real transparency, not a painted
  checkerboard).
- **View:** head-on from the front and slightly above, as in the mock-up:
  face towards the viewer, hands flat on the floor in front of him, shoulder
  width apart, body and legs stretching back away from the viewer.
- **Outfit:** his usual training look: navy sleeveless bodysuit, white
  gloves and white boots.
- **No floor, no shadow, no reflection** (the app adds his shadow).
- **Fill:** he fills about 85% of the width; his hands touch the bottom
  edge area, his hair stops a little below the top edge.

| # | File | Pose |
|---|---|---|
| 2a | `rhythm_vegeta_down.png` | **Down / resting position.** Chest a few centimetres above the floor, elbows bent out to the sides, gritted teeth, focused glare at the viewer. This is the pose shown most of the time. |
| 2b | `rhythm_vegeta_half.png` | **Halfway.** Arms half straightened, chest halfway up, straining. |
| 2c | `rhythm_vegeta_up.png` | **Up / top of the push-up.** Arms straight, body in a straight plank, confident fierce expression, a few sweat drops. |
| 2d | `rhythm_vegeta_struggle.png` | **Collapsed / struggling.** Chest flat on the floor, arms splayed, one fist clenched, head lifted, teeth gritted, sweating heavily, clearly crushed by the gravity and furious about it. Hands still in the same spot as the other poses. |

### 3. Super Saiyan versions (2 images, optional but recommended)

Shown while the power meter is active (double points). Same rules as the
poses above: same size, angle, placement and hand position.

| # | File | Pose |
|---|---|---|
| 3a | `rhythm_vegeta_ss_down.png` | Same as 2a, but Super Saiyan: spiky golden hair, teal eyes, a golden aura with crackles around his body. |
| 3b | `rhythm_vegeta_ss_up.png` | Same as 2c, Super Saiyan, with the golden aura flaring. |

## Checklist before sending

- [ ] 7 files (5 if skipping the Super Saiyan pair), named exactly as above.
- [ ] `rhythm_bg.png` is 1086 × 1448 and has no characters, highway or text.
- [ ] The Vegeta images are all 1024 × 768 with transparent backgrounds.
- [ ] Laid on top of each other, his hands line up in every pose.
- [ ] No text, logos, UI or borders anywhere.

## Tips for the image tool

- Generate `rhythm_vegeta_down.png` first. Then for each other pose, give it
  that image as the reference and ask for "the same character, same camera
  angle, same framing and same hand position, but ...". This keeps the poses
  consistent.
- If the tool can't make transparent backgrounds, ask for a flat, plain,
  bright green background instead (no gradients, no shadows). The app's
  tools can remove it, but real transparency is better.
