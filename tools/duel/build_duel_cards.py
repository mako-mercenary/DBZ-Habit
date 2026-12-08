#!/usr/bin/env python3
"""Builds app/src/main/assets/duel/duel_cards.json: the cards for Dragon Road duels.

    python3 tools/duel/build_duel_cards.py

Kinds: fighter (power, hp, tags, keywords), technique (effect, amount),
counter (effect: dodge / reflect / endure), transform (needs a tag; +power,
+hp, keyword). Art reuses the Triple Triad card pictures (assets/cards/art).

Keywords: RUSH attacks the turn it's played; REGEN heals 1 at the start of
your turn; RAGE gains +1 power each time it survives damage; FLY attacks the
opponent directly over any defender; PIERCE sends excess damage to the
opponent; BARRIER ignores the first damage it takes.
"""
import json
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "app" / "src" / "main" / "assets" / "duel" / "duel_cards.json"
KEYWORDS = {"RUSH", "REGEN", "RAGE", "FLY", "PIERCE", "BARRIER"}
EFFECTS = {"damage", "blast", "face", "heal", "stun", "draw", "ki"}
COUNTERS = {"dodge", "reflect", "endure"}


def fighter(id, name, cost, power, hp, art, tags=(), kw=(), flavour=""):
    assert set(kw) <= KEYWORDS, id
    return dict(id=id, name=name, kind="fighter", cost=cost, power=power, hp=hp, tags=list(tags), keywords=list(kw), art=art, flavour=flavour)


def technique(id, name, cost, effect, amount, art, flavour=""):
    assert effect in EFFECTS, id
    return dict(id=id, name=name, kind="technique", cost=cost, effect=effect, amount=amount, art=art, flavour=flavour)


def counter(id, name, cost, effect, art, flavour=""):
    assert effect in COUNTERS, id
    return dict(id=id, name=name, kind="counter", cost=cost, effect=effect, amount=0, art=art, flavour=flavour)


def transform(id, name, cost, tag, power, hp, art, kw=(), flavour=""):
    assert set(kw) <= KEYWORDS, id
    return dict(id=id, name=name, kind="transform", cost=cost, tags=[tag], power=power, hp=hp, keywords=list(kw), art=art, flavour=flavour)


CARDS = [
    # ---- fighters ----
    fighter("saibaman", "Saibaman", 1, 2, 1, "saibaman", kw=["RUSH"], flavour="Grown from a seed. Explodes on contact."),
    fighter("krillin", "Krillin", 1, 1, 3, "krillin_destructo_disc", ["human"], flavour="Always first in, never quits."),
    fighter("yamcha", "Yamcha", 1, 2, 2, "yamcha_wolf_fang_fist", ["human"], flavour="Wolf Fang Fist!"),
    fighter("frieza_soldier", "Frieza Soldier", 1, 2, 2, "frieza_soldier", ["villain"], flavour="Replaceable. Knows it."),
    fighter("tien", "Tien", 2, 3, 2, "tien_tri_beam", ["human"], flavour="Three eyes, no blind spots."),
    fighter("raditz", "Raditz", 2, 3, 3, "raditz", ["saiyan", "villain"], flavour="The disappointing brother."),
    fighter("kid_gohan", "Kid Gohan", 2, 2, 3, "kid_gohan_namek", ["saiyan"], kw=["RAGE"], flavour="Hidden power, released by anger."),
    fighter("mercenary_tao", "Mercenary Tao", 2, 4, 1, "mercenary_tao", ["human", "villain"], kw=["RUSH"], flavour="The world's greatest assassin. Allegedly."),
    fighter("goku", "Goku", 3, 3, 4, "goku_saiyan_saga", ["saiyan"], flavour="Raised on Earth. Fights for fun."),
    fighter("vegeta", "Vegeta", 3, 4, 3, "vegeta_saiyan_saga", ["saiyan", "villain"], kw=["RAGE"], flavour="The Prince of all Saiyans."),
    fighter("piccolo", "Piccolo", 3, 2, 5, "piccolo_saiyan_saga", ["namek"], kw=["REGEN"], flavour="Regrows an arm before breakfast."),
    fighter("android_18", "Android 18", 3, 3, 3, "android_18_infinite_energy", ["android"], kw=["BARRIER"], flavour="Infinite energy. Finite patience."),
    fighter("recoome", "Recoome", 3, 2, 6, "recoome", ["villain"], flavour="Strikes a pose first. Always."),
    fighter("chiaotzu", "Chiaotzu", 2, 1, 2, "chiaotzu_telekinesis", ["human"], kw=["FLY"], flavour="Small, floaty, surprisingly dangerous."),
    fighter("nappa", "Nappa", 4, 5, 4, "nappa", ["saiyan", "villain"], flavour="Big, bald, and very loud."),
    fighter("ginyu", "Captain Ginyu", 4, 4, 5, "captain_ginyu", ["villain"], flavour="Leader of the special force. Poses included."),
    fighter("android_17", "Android 17", 4, 4, 4, "android_17", ["android"], kw=["BARRIER"], flavour="Bored, brilliant, untiring."),
    fighter("future_trunks", "Future Trunks", 4, 5, 3, "future_trunks_sword_of_hope", ["saiyan"], kw=["PIERCE"], flavour="Came back in time with a sword."),
    fighter("teen_gohan", "Teen Gohan", 4, 4, 4, "teen_gohan", ["saiyan"], kw=["RAGE"], flavour="The strongest, when pushed too far."),
    fighter("frieza", "Frieza", 5, 6, 5, "frieza_final_form", ["villain"], kw=["FLY"], flavour="Emperor of the universe, in his own words."),
    fighter("perfect_cell", "Perfect Cell", 5, 5, 6, "perfect_cell", ["android", "villain"], kw=["REGEN"], flavour="Perfect, and he'll tell you so."),
    fighter("android_16", "Android 16", 5, 4, 8, "android_16", ["android"], flavour="Gentle giant. Loves birds."),
    fighter("majin_buu", "Majin Buu", 6, 5, 9, "majin_buu", ["villain"], kw=["REGEN"], flavour="Turns you into candy. Then eats you."),
    fighter("broly", "Broly", 7, 7, 8, "broly_legendary_super_saiyan", ["saiyan", "villain"], kw=["RAGE"], flavour="The Legendary Super Saiyan."),
    fighter("vegito", "Vegito", 8, 9, 9, "vegito", ["saiyan"], kw=["PIERCE"], flavour="Two rivals, one unstoppable fighter."),
    # ---- techniques ----
    technique("kamehameha", "Kamehameha", 3, "damage", 4, "goku_frieza_saga", "Deal 4 damage to an enemy fighter."),
    technique("destructo_disc", "Destructo Disc", 2, "damage", 3, "krillin_destructo_disc", "Deal 3 damage to an enemy fighter."),
    technique("special_beam_cannon", "Special Beam Cannon", 4, "damage", 6, "piccolo_special_beam_cannon", "Deal 6 damage to an enemy fighter."),
    technique("final_flash", "Final Flash", 6, "blast", 3, "vegeta_final_flash", "Deal 3 damage to every enemy fighter."),
    technique("tri_beam", "Tri-Beam", 3, "face", 4, "tien_tri_beam", "Deal 4 damage straight to the opponent."),
    technique("solar_flare", "Solar Flare", 1, "stun", 1, "master_roshi_max_power", "Stun an enemy fighter: it skips its next attack."),
    technique("senzu_bean", "Senzu Bean", 2, "heal", 6, "yajirobe_senzu_courier", "Heal one of your fighters by 6."),
    technique("capsule_supplies", "Capsule Supplies", 1, "draw", 2, "bulma_capsule_corp_president", "Draw 2 cards."),
    technique("spirit_bomb", "Spirit Bomb", 7, "face", 8, "king_kai", "Deal 8 damage straight to the opponent."),
    # ---- counters ----
    counter("afterimage", "Afterimage", 1, "dodge", "jackie_chun", "Set face down. When an enemy fighter attacks, that attack misses."),
    counter("ki_barrier", "Ki Barrier", 2, "reflect", "piccolo_cell_saga", "Set face down. When the opponent plays a technique, cancel it."),
    counter("last_stand", "Last Stand", 1, "endure", "vegeta_namek_saga", "Set face down. When one of your fighters would be knocked out, it survives with 1 health."),
    # ---- transformations ----
    transform("super_saiyan", "Super Saiyan", 2, "saiyan", 2, 2, "super_saiyan_goku_namek", flavour="Golden hair, +2 power, +2 health."),
    transform("super_saiyan_2", "Super Saiyan 2", 4, "saiyan", 3, 3, "super_saiyan_2_gohan_cell_games", kw=["PIERCE"], flavour="+3 power, +3 health and Pierce."),
    transform("fuse_with_kami", "Fuse with Kami", 3, "namek", 2, 4, "piccolo_fused_with_kami", kw=["REGEN"], flavour="+2 power, +4 health and Regen."),
]

ids = [c["id"] for c in CARDS]
assert len(ids) == len(set(ids))
OUT.parent.mkdir(parents=True, exist_ok=True)
OUT.write_text(json.dumps(CARDS, indent=1, ensure_ascii=False) + "\n")
kinds = {}
for c in CARDS:
    kinds[c["kind"]] = kinds.get(c["kind"], 0) + 1
print(len(CARDS), "cards", kinds)
