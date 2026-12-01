# Art brief: the Capsule Corp shop

Personal-use artwork for the shop in the Saiyan Habits app. Please make every
image listed below as separate PNG files, named exactly as listed, and return
them together in one folder (or a zip).

The reference for the overall look is the owner's mock-up: a bright Capsule
Corp shop, Bulma leaning on the counter, shelves of glowing card packs and
music discs behind her. **All text, prices, buttons, panels, the Zeni
balance, the speech bubble and the pack names are drawn by the app.** Do not
paint any words, numbers, logos with lettering or UI into the pictures.

## Style (applies to every image)

- Bright anime cel-shading, clean dark outlines, saturated colours, the same
  look as the card art and the rhythm game.
- Lighting: clean white and warm gold shop lights, with a soft blue glow from
  the window. The same lighting on every image so the layers match.
- No text, no lettering, no numbers, no UI, no borders, no watermark. A plain
  round "C"-style capsule emblem without words is fine.

## How the screen fits together

```
+--------------------------------------+
|  shop_bg.png (top of the screen)     |  <- the shop interior, counter at the bottom
|        [ Bulma sprite ]  ( bubble )  |  <- Bulma stands behind the counter;
|  ====== counter ===================  |     the app draws her speech bubble
+--------------------------------------+
|  CARD PACKS (drawn by the app)       |
|   [standard pack]   [epic pack]      |  <- pack wrapper pictures
+--------------------------------------+
|  SONG TRACKS (drawn by the app)      |
|   [mystery disc]  Mystery track  Buy |  <- songs are bought blind
+--------------------------------------+
|  Home  Habits  ...  Cards  Shop      |  <- the app's own bottom bar
+--------------------------------------+
```

## The images

### 1. `shop_bg.png`: the shop interior, without Bulma

- **Size:** 1080 × 900 px (landscape-ish). No transparency.
- **What:** the inside of the Capsule Corp shop. On the left, a tall white
  capsule-shaped machine and a small computer screen showing a music
  waveform. In the middle background, a big window looking out on West City
  (round domed buildings, blue sky). On the right, lit wall shelves holding
  glowing card packs and music discs (gold and purple vinyl records).
  Across the bottom 20%, the front of a shop counter, seen from the
  customer's side.
- **Empty:** nobody behind the counter (Bulma is a separate layer). Keep the
  area above the counter in the centre-left fairly plain, as she stands
  there, and leave the upper-right quarter calm enough for a speech bubble.

### 2. Bulma behind the counter (2 images, same framing)

Both must be **exactly the same size, angle and placement**, so swapping one
for the other looks like a change of expression, not a jump.

- **Size:** 700 × 760 px each. **Transparent background** (real
  transparency, not a painted checkerboard).
- **Framing:** Bulma from the waist up, as seen from across the counter, her
  forearms resting on the bottom edge of the image (the app lines that edge
  up with the counter). She fills about 80% of the width.
- **Outfit:** her Capsule Corp look from the mock-up: short teal bob, a navy
  sleeveless jacket over a white top, a red scarf, gold earrings.
- **No counter, no floor, no shadow.**

| # | File | Pose |
|---|---|---|
| 2a | `shop_bulma_idle.png` | Leaning forward, chin resting on one hand, a friendly confident smile, looking at the viewer. Shown most of the time. |
| 2b | `shop_bulma_cheer.png` | Both hands up in a happy cheer or a thumbs-up, big open smile, eyes bright. Shown when you buy something or a pack opens. |

### 3. Card pack wrappers (2 images)

Sealed foil trading-card packs, standing upright, facing the viewer, with a
crimped seal at the top and bottom edges.

- **Size:** 600 × 840 px each. **Transparent background** around the pack.
- **The pack fills** about 90% of the height, centred.
- **No text or names on the pack:** the app writes the name and price under
  it.

| # | File | Pack |
|---|---|---|
| 3a | `shop_pack_standard.png` | The Standard pack: fiery orange and red foil with bright energy rays and lightning, a heroic Saiyan warrior in an orange-and-blue gi bursting out of the centre, fists clenched, mid-shout. |
| 3b | `shop_pack_epic.png` | The Epic pack: deep purple and violet foil with crackling lightning and gold sparkles, a fierce Saiyan prince in blue armour with a white chest plate, arms folded, golden aura. It should look clearly rarer and more special than 3a. |

### 4. Small pictures (3 images)

| # | File | Size | What |
|---|---|---|---|
| 4a | `shop_song_mystery.png` | 512 × 512, transparent | A glowing vinyl music disc half out of a Capsule Corp capsule, with a big white question-mark shape of light above it (a shape, not a letter in a font). Used for "buy a random song". |
| 4b | `shop_zeni_coin.png` | 256 × 256, transparent | A single shiny gold coin, seen face-on, with a simple embossed "Z" shape. (The one letter is fine here.) |
| 4c | `shop_pack_burst.png` | 1024 × 1024, transparent | A burst of golden light rays and sparkles from the centre, for the moment a pack is torn open. No pack or cards in it, just the light. |

### 5. Song thumbnails (optional)

Only if it's easy. One small picture per song for the music list. Skip these
and the app uses the disc from 4a for every song.

- **Size:** 480 × 270 px each, no transparency.
- **What:** a dynamic anime scene matching the song's mood (training,
  battle, travel, calm), no text.
- **Names:** `song_<file>.png`, where `<file>` is the song's file name
  without `.mp3`. For example `song_dark_half.png`, `song_wild_soul.png` or
  `song_go_for_it.png`.
- The 21 songs: happy, move_forward_fearlessly, battle_of_the_best,
  dark_half, escape_to_freedom, sky_is_in_our_hands, lost_courage,
  lonesome_wind, capture_the_dragon, dance_to_the_tower, ancient_mystery,
  open_wings, hurricane_challenger, like_a_burning_wind,
  grandpa_gohan_s_house, opening, skill_shop, budo_asian_spirit,
  impulse_to_victory, wild_soul, go_for_it.

## Checklist before sending

- [ ] 9 files (plus any song thumbnails), named exactly as above.
- [ ] `shop_bg.png` is 1080 × 900, with nobody behind the counter and no text.
- [ ] Both Bulma images are 700 × 760 and transparent, with her arms on the
      bottom edge in the same place.
- [ ] Both packs are 600 × 840 and transparent, with no writing on them.
- [ ] No text, logos with lettering, numbers, UI or borders anywhere.

## Tips for the image tool

- Generate `shop_bulma_idle.png` first. For the cheer pose, give it that
  image as the reference and ask for "the same character, same framing, same
  size and arm position on the bottom edge, but ...".
- Generate the Standard pack first and use it as the reference for the Epic
  pack ("the same pack shape and size, but purple, rarer, ...").
- If the tool can't make transparent backgrounds, ask for a flat, plain,
  bright green background instead (no gradients, no shadows). The app's
  tools can remove it, but real transparency is better.
