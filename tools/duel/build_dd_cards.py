#!/usr/bin/env python3
"""Builds app/src/main/assets/duel/dd_cards.json: the cards for Dragon Duel.

    python3 tools/duel/build_dd_cards.py

Dragon Duel uses the classic monster / spell / trap rules (see
domain/dd/DdEngine.kt). Every card has its own text; effects are data the
engine understands:

  trigger: activate | summon | flip | destroyed_battle | destroyed |
           battle_destroy | standby | ignition | static |
           resp_attack | resp_summon | resp_spell
  act:     draw | damage | gain_lp | destroy | destroy_all | special_deck |
           special_hand | special_gy | search | bounce | defense_all |
           negate_attack | destroy_attacker | destroy_summoned | negate_spell |
           boost_turn | boost_self | fusion | discard_draw | pierce |
           double_attack | battle_immune | effect_immune | boost_static |
           opp_atk_down | attack_lock
  scope:   opp_monster | opp_faceup_monster | opp_spelltrap | opp_card |
           any_monster | own_monster | own_faceup_monster | opp_monsters |
           all_monsters | opp_spelltraps | opp_attack_pos
  filter:  race, attribute, name, maxAtk, minAtk, maxLevel, type
  cost:    lp, tributeSelf

Art reuses the Triple Triad card pictures in assets/cards/art.
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "app" / "src" / "main" / "assets" / "duel" / "dd_cards.json"
ART = ROOT / "app" / "src" / "main" / "assets" / "cards" / "art"

TRIGGERS = {"activate", "summon", "flip", "destroyed_battle", "destroyed", "battle_destroy", "standby", "ignition", "static",
            "resp_attack", "resp_summon", "resp_spell"}
ACTS = {"draw", "damage", "gain_lp", "destroy", "destroy_all", "special_deck", "special_hand", "special_gy", "search", "bounce",
        "defense_all", "negate_attack", "destroy_attacker", "destroy_summoned", "negate_spell", "boost_turn", "boost_self",
        "fusion", "discard_draw", "pierce", "double_attack", "battle_immune", "effect_immune", "boost_static", "opp_atk_down",
        "attack_lock"}
SCOPES = {"none", "self", "opp_monster", "opp_faceup_monster", "opp_spelltrap", "opp_card", "any_monster", "own_monster",
          "own_faceup_monster", "opp_monsters", "all_monsters", "opp_spelltraps", "opp_attack_pos"}
ATTRS = {"LIGHT", "DARK", "FIRE", "WATER", "EARTH", "WIND", "DIVINE"}


def fx(trigger, act, amount=0, scope=None, optional=True, summon=None, cost=None, **flt):
    assert trigger in TRIGGERS and act in ACTS, (trigger, act)
    assert scope is None or scope in SCOPES, scope
    e = {"trigger": trigger, "act": act, "amount": amount}
    if scope:
        e["scope"] = scope
    if not optional:
        e["optional"] = False
    if summon:
        e["summon"] = summon
    if cost:
        e["cost"] = cost
    if flt:
        e["filter"] = flt
    return e


def monster(id, name, level, atk, defn, attribute, race, text, art, *effects, sub=None):
    assert attribute in ATTRS
    return dict(id=id, name=name, type="monster", sub=sub or ("effect" if effects else "normal"), level=level, atk=atk, def_=defn,
                attribute=attribute, race=race, text=text, effects=list(effects), art=art)


def fusion(id, name, level, atk, defn, attribute, race, materials, by, text, art, *effects):
    m = monster(id, name, level, atk, defn, attribute, race, text, art, *effects, sub="fusion")
    m["materials"] = materials
    m["fusionBy"] = by
    return m


def spell(id, name, sub, text, art, *effects):
    assert sub in {"normal", "quick", "continuous", "equip", "field"}
    return dict(id=id, name=name, type="spell", sub=sub, text=text, effects=list(effects), art=art)


def trap(id, name, sub, text, art, *effects):
    assert sub in {"normal", "continuous", "counter"}
    return dict(id=id, name=name, type="trap", sub=sub, text=text, effects=list(effects), art=art)


CARDS = [
    # ===================== Normal monsters =====================
    monster("frieza_soldier", "Frieza Force Soldier", 3, 1200, 1000, "DARK", "Alien",
            "A foot soldier of the galactic empire. Armour standard issue, loyalty optional, survival unlikely.", "frieza_soldier"),
    monster("red_ribbon_soldier", "Red Ribbon Soldier", 3, 1100, 1200, "DARK", "Warrior",
            "Drilled, uniformed and outmatched by a boy with a stick. He still shows up for every shift.", "red_ribbon_soldier"),
    monster("yamcha", "Yamcha, Desert Wolf", 4, 1600, 1200, "EARTH", "Warrior",
            "Former desert bandit. His Wolf Fang Fist has felled many opponents, though rarely the ones that mattered.", "yamcha_wolf_fang_fist"),
    monster("tien", "Tien, Third Eye", 4, 1700, 1100, "WIND", "Warrior",
            "A disciplined fighter whose third eye misses nothing. Trained by a rival school, true to his own path.", "tien_tri_beam"),
    monster("burter", "Burter", 4, 1500, 1200, "WIND", "Alien",
            "The fastest in the universe, by his own account. The Ginyu Force's blue blur.", "burter"),
    monster("jeice", "Jeice", 4, 1600, 1100, "FIRE", "Alien",
            "Red Magma of the Ginyu Force. Never seen without a dramatic pose.", "jeice"),
    monster("tambourine", "Tambourine", 4, 1600, 1000, "WIND", "Demon",
            "A winged demon of the Demon King. Hunts martial artists for sport.", "tambourine"),
    monster("trex", "Paozu Tyrannosaurus", 4, 1800, 1000, "EARTH", "Dinosaur",
            "The king of the valley, until a small boy with a tail moved in next door.", "kid_goku"),
    monster("nappa", "Nappa", 5, 2100, 1800, "EARTH", "Saiyan",
            "An elite Saiyan bruiser. Loud, bald and very fond of blowing up cities.", "nappa"),
    monster("dodoria", "Dodoria", 5, 2000, 1700, "DARK", "Alien",
            "Frieza's spiked enforcer. Strong, cruel, and not nearly as fast as he thinks.", "dodoria"),
    monster("ox_king", "Ox-King", 5, 1900, 2000, "FIRE", "Warrior",
            "A giant of a man and a softer heart. Once guarded a mountain of fire; now mostly guards the snack cupboard.", "ox_king"),
    monster("recoome", "Recoome", 6, 2200, 2400, "DARK", "Alien",
            "The Ginyu Force's heavy hitter. Takes enormous punishment and poses through all of it.", "recoome"),
    monster("android_16", "Android 16", 7, 2700, 2500, "EARTH", "Android",
            "A towering machine built to destroy, who would rather watch the birds.", "android_16"),

    # ===================== Effect monsters =====================
    monster("saibaman", "Saibaman", 2, 800, 400, "EARTH", "Plant",
            "When this card is destroyed by battle: you can Special Summon 1 \"Saibaman\" from your deck.", "saibaman",
            fx("destroyed_battle", "special_deck", name="Saibaman")),
    monster("krillin", "Krillin", 3, 1200, 1400, "LIGHT", "Warrior",
            "When this card is Normal Summoned: you can destroy 1 face-up monster your opponent controls with 1000 or less ATK.", "krillin_destructo_disc",
            fx("summon", "destroy", scope="opp_faceup_monster", summon="normal", maxAtk=1000)),
    monster("chiaotzu", "Chiaotzu", 2, 600, 800, "WIND", "Warrior",
            "FLIP: Destroy 1 Spell or Trap your opponent controls.", "chiaotzu_telekinesis",
            fx("flip", "destroy", scope="opp_spelltrap")),
    monster("puar", "Puar", 1, 200, 300, "WIND", "Beast",
            "FLIP: Draw 1 card.", "puar",
            fx("flip", "draw", 1, optional=False)),
    monster("oolong", "Oolong", 2, 700, 700, "EARTH", "Beast",
            "When this card is destroyed by battle: draw 1 card.", "oolong",
            fx("destroyed_battle", "draw", 1, optional=False)),
    monster("bulma", "Bulma, Genius Inventor", 2, 500, 1000, "LIGHT", "Human",
            "When this card is Normal Summoned: you can add 1 Spell from your deck to your hand.", "bulma_capsule_corp",
            fx("summon", "search", summon="normal", type="SPELL")),
    monster("dr_brief", "Dr. Brief", 3, 800, 1600, "LIGHT", "Human",
            "Once per turn: you can discard 1 card, then draw 1 card.", "dr_brief",
            fx("ignition", "discard_draw")),
    monster("kid_goku", "Kid Goku", 3, 1400, 1000, "EARTH", "Saiyan",
            "If this card attacks a Defense Position monster, inflict piercing battle damage to your opponent.", "kid_goku",
            fx("static", "pierce")),
    monster("kid_gohan", "Kid Gohan", 3, 1000, 1200, "LIGHT", "Saiyan",
            "When this card is destroyed by battle: inflict 1000 damage to your opponent.", "kid_gohan_namek",
            fx("destroyed_battle", "damage", 1000, optional=False)),
    monster("goten", "Goten", 3, 1300, 1000, "LIGHT", "Saiyan",
            "When this card is Normal Summoned: you can Special Summon 1 \"Kid Trunks\" from your hand.", "goten",
            fx("summon", "special_hand", summon="normal", name="Kid Trunks")),
    monster("kid_trunks", "Kid Trunks", 3, 1400, 900, "LIGHT", "Saiyan",
            "When this card is Normal Summoned: you can Special Summon 1 \"Goten\" from your hand.", "kid_trunks",
            fx("summon", "special_hand", summon="normal", name="Goten")),
    monster("goku", "Goku", 4, 1800, 1500, "EARTH", "Saiyan",
            "Once per turn, this card cannot be destroyed by battle.", "goku_saiyan_saga",
            fx("static", "battle_immune")),
    monster("vegeta", "Vegeta, Saiyan Prince", 4, 1900, 1300, "DARK", "Saiyan",
            "When this card destroys a monster by battle: it gains 300 ATK.", "vegeta_saiyan_saga",
            fx("battle_destroy", "boost_self", 300, optional=False)),
    monster("piccolo", "Piccolo", 4, 1700, 1800, "DARK", "Namekian",
            "During each of your Standby Phases: gain 500 LP.", "piccolo_saiyan_saga",
            fx("standby", "gain_lp", 500, optional=False)),
    monster("kami", "Kami", 4, 1000, 2000, "LIGHT", "Namekian",
            "FLIP: Gain 1000 LP.", "kami",
            fx("flip", "gain_lp", 1000, optional=False)),
    monster("raditz", "Raditz", 4, 1800, 1400, "DARK", "Saiyan",
            "If this card attacks a Defense Position monster, inflict piercing battle damage to your opponent.", "raditz",
            fx("static", "pierce")),
    monster("android_18", "Android 18", 4, 1600, 1600, "LIGHT", "Android",
            "When this card is Normal Summoned: you can destroy 1 Spell or Trap your opponent controls.", "android_18_infinite_energy",
            fx("summon", "destroy", scope="opp_spelltrap", summon="normal")),
    monster("android_17", "Android 17", 4, 1700, 1500, "DARK", "Android",
            "If this card attacks a Defense Position monster, inflict piercing battle damage to your opponent.", "android_17",
            fx("static", "pierce")),
    monster("future_trunks", "Future Trunks", 4, 1900, 1200, "LIGHT", "Saiyan",
            "When this card destroys a monster by battle: draw 1 card.", "future_trunks_sword_of_hope",
            fx("battle_destroy", "draw", 1, optional=False)),
    monster("tao", "Mercenary Tao", 4, 1800, 900, "DARK", "Warrior",
            "When this card is Normal Summoned: inflict 500 damage to your opponent.", "mercenary_tao",
            fx("summon", "damage", 500, summon="normal", optional=False)),
    monster("zarbon", "Zarbon", 4, 1700, 1400, "DARK", "Alien",
            "When this card is destroyed by battle: you can Special Summon 1 \"Zarbon, Monster Form\" from your deck.", "zarbon",
            fx("destroyed_battle", "special_deck", name="Zarbon, Monster")),
    monster("zarbon_monster", "Zarbon, Monster Form", 5, 2200, 1500, "DARK", "Alien",
            "The beautiful warrior's true, monstrous strength. Rarely shown, never forgotten.", "zarbon_monster_form"),
    monster("guldo", "Guldo", 3, 1100, 1300, "DARK", "Alien",
            "FLIP: Return 1 monster your opponent controls to the hand.", "guldo",
            fx("flip", "bounce", scope="opp_monster")),
    monster("master_roshi", "Master Roshi", 4, 1200, 1800, "LIGHT", "Warrior",
            "Once per turn: this card gains 1500 ATK until the end of this turn.", "master_roshi_max_power",
            fx("ignition", "boost_turn", 1500, scope="own_faceup_monster", name="Master Roshi")),
    monster("mr_satan", "Mr. Satan", 4, 500, 500, "EARTH", "Warrior",
            "When this card is destroyed: gain 1500 LP. The crowd still loves him.", "mr_satan_the_champ",
            fx("destroyed", "gain_lp", 1500, optional=False)),
    monster("videl", "Videl", 4, 1500, 1300, "LIGHT", "Warrior",
            "When this card is Normal Summoned: you can Special Summon 1 \"Great Saiyaman\" from your hand.", "videl_satan_city_hero",
            fx("summon", "special_hand", summon="normal", name="Great Saiyaman")),
    monster("great_saiyaman", "Great Saiyaman", 4, 1800, 1200, "LIGHT", "Saiyan",
            "When this card is Normal Summoned: you can Special Summon 1 \"Videl\" from your hand.", "great_saiyaman",
            fx("summon", "special_hand", summon="normal", name="Videl")),
    monster("android_19", "Android 19", 4, 1500, 1500, "DARK", "Android",
            "When this card destroys a monster by battle: gain 1000 LP.", "android_19",
            fx("battle_destroy", "gain_lp", 1000, optional=False)),
    monster("dende", "Dende", 2, 400, 800, "LIGHT", "Namekian",
            "Once per turn: gain 800 LP.", "dende",
            fx("ignition", "gain_lp", 800)),
    monster("yajirobe", "Yajirobe", 3, 1300, 1100, "EARTH", "Warrior",
            "When this card is Normal Summoned: you can add 1 \"Senzu Bean\" from your deck to your hand.", "yajirobe_senzu_courier",
            fx("summon", "search", summon="normal", name="Senzu Bean")),
    monster("korin", "Korin", 2, 300, 1200, "LIGHT", "Beast",
            "FLIP: Add 1 \"Senzu Bean\" from your deck to your hand.", "korin",
            fx("flip", "search", name="Senzu Bean")),
    monster("kibito", "Kibito", 3, 1000, 1800, "LIGHT", "God",
            "You can Tribute this card: gain 2000 LP.", "kibito",
            fx("ignition", "gain_lp", 2000, cost={"tributeSelf": True})),
    monster("nail", "Nail", 4, 1600, 1700, "EARTH", "Namekian",
            "During each of your Standby Phases: gain 300 LP.", "nail",
            fx("standby", "gain_lp", 300, optional=False)),
    monster("bardock", "Bardock", 5, 2000, 1600, "DARK", "Saiyan",
            "When this card is Tribute Summoned: you can add 1 Saiyan monster from your deck to your hand.", "bardock",
            fx("summon", "search", summon="tribute", race="Saiyan", type="MONSTER")),
    monster("frieza_first", "Frieza, First Form", 6, 2300, 2000, "DARK", "Alien",
            "When this card is destroyed by battle: you can Special Summon 1 \"Frieza, Final Form\" from your deck.", "frieza_second_form",
            fx("destroyed_battle", "special_deck", name="Frieza, Final Form")),
    monster("ginyu", "Captain Ginyu", 6, 2400, 2000, "DARK", "Alien",
            "When this card is Tribute Summoned: you can Special Summon 1 Level 4 or lower Alien monster from your deck.", "captain_ginyu",
            fx("summon", "special_deck", summon="tribute", race="Alien", maxLevel=4)),
    monster("king_piccolo", "King Piccolo", 6, 2400, 2000, "DARK", "Demon",
            "When this card is Tribute Summoned: you can Special Summon 1 \"Tambourine\" from your deck.", "king_piccolo",
            fx("summon", "special_deck", summon="tribute", name="Tambourine")),
    monster("dabura", "Dabura", 6, 2300, 1900, "DARK", "Demon",
            "When this card is Tribute Summoned: you can destroy 1 monster your opponent controls with 2000 or less ATK.", "dabura",
            fx("summon", "destroy", scope="opp_monster", summon="tribute", maxAtk=2000)),
    monster("turles", "Turles", 6, 2400, 1800, "DARK", "Saiyan",
            "During each of your Standby Phases: this card gains 300 ATK.", "turles",
            fx("standby", "boost_self", 300, optional=False)),
    monster("supreme_kai", "Supreme Kai", 5, 1800, 2200, "LIGHT", "God",
            "Monsters your opponent controls lose 300 ATK.", "supreme_kai",
            fx("static", "opp_atk_down", 300)),
    monster("cooler", "Cooler", 7, 2700, 2300, "DARK", "Alien",
            "Once per turn: you can inflict 600 damage to your opponent.", "cooler_final_form",
            fx("ignition", "damage", 600)),
    monster("majin_buu", "Majin Buu", 7, 2600, 2600, "DARK", "Majin",
            "Once per turn, this card cannot be destroyed by battle.", "majin_buu",
            fx("static", "battle_immune")),
    monster("ss_goku", "Super Saiyan Goku", 7, 2800, 2300, "LIGHT", "Saiyan",
            "Your opponent's card effects cannot destroy, target or return this card.", "super_saiyan_goku_namek",
            fx("static", "effect_immune")),
    monster("super_vegeta", "Super Vegeta", 7, 2700, 2100, "DARK", "Saiyan",
            "Once per turn: you can pay 1000 LP to destroy 1 monster your opponent controls.", "super_vegeta",
            fx("ignition", "destroy", scope="opp_monster", cost={"lp": 1000})),
    monster("ss2_gohan", "Super Saiyan 2 Gohan", 7, 2700, 2400, "LIGHT", "Saiyan",
            "When this card destroys a monster by battle: inflict 500 damage to your opponent.", "super_saiyan_2_gohan_cell_games",
            fx("battle_destroy", "damage", 500, optional=False)),
    monster("frieza_final", "Frieza, Final Form", 8, 2900, 2600, "DARK", "Alien",
            "When this card is Tribute Summoned: you can destroy 1 card your opponent controls.", "frieza_final_form",
            fx("summon", "destroy", scope="opp_card", summon="tribute")),
    monster("perfect_cell", "Perfect Cell", 8, 3000, 2500, "DARK", "Android",
            "During each of your Standby Phases: gain 500 LP.", "perfect_cell",
            fx("standby", "gain_lp", 500, optional=False)),
    monster("kid_buu", "Kid Buu", 8, 2800, 2200, "DARK", "Majin",
            "This card can attack twice during each Battle Phase.", "kid_buu",
            fx("static", "double_attack")),
    monster("broly", "Broly, Legendary Super Saiyan", 8, 3000, 2000, "EARTH", "Saiyan",
            "When this card destroys a monster by battle: it gains 500 ATK.", "broly_legendary_super_saiyan",
            fx("battle_destroy", "boost_self", 500, optional=False)),

    # ===================== Fusion monsters (Extra Deck) =====================
    fusion("gotenks", "Gotenks", 7, 2600, 2200, "LIGHT", "Saiyan", ["Goten", "Kid Trunks"], "Fusion Dance",
           "\"Goten\" + \"Kid Trunks\"\nMust be Fusion Summoned with \"Fusion Dance\". When this card is Fusion Summoned: you can destroy 1 monster your opponent controls with 2000 or less ATK.",
           "gotenks_super_saiyan_3",
           fx("summon", "destroy", scope="opp_monster", summon="fusion", maxAtk=2000)),
    fusion("gogeta", "Gogeta", 10, 3600, 3000, "LIGHT", "Saiyan", ["Goku", "Vegeta"], "Fusion Dance",
           "\"Goku\" + \"Vegeta\"\nMust be Fusion Summoned with \"Fusion Dance\". When this card is Fusion Summoned: destroy all monsters your opponent controls.",
           "gogeta_super_saiyan",
           fx("summon", "destroy_all", scope="opp_monsters", summon="fusion", optional=False)),
    fusion("vegito", "Vegito", 10, 3500, 3000, "LIGHT", "Saiyan", ["Goku", "Vegeta"], "Potara",
           "\"Goku\" + \"Vegeta\"\nMust be Fusion Summoned with \"Potara Earrings\". Your opponent's card effects cannot destroy, target or return this card. This card can attack twice during each Battle Phase.",
           "vegito",
           fx("static", "effect_immune"), fx("static", "double_attack")),
    fusion("piccolo_kami", "Piccolo, Fused with Kami", 8, 2900, 2800, "DARK", "Namekian", ["Piccolo", "Kami"], "Fusion Dance",
           "\"Piccolo\" + \"Kami\"\nMust be Fusion Summoned with \"Fusion Dance\". During each of your Standby Phases: gain 1000 LP.",
           "piccolo_fused_with_kami",
           fx("standby", "gain_lp", 1000, optional=False)),

    # ===================== Spells =====================
    spell("senzu_bean", "Senzu Bean", "normal", "Gain 2000 LP.", "yajirobe_senzu_courier",
          fx("activate", "gain_lp", 2000, optional=False)),
    spell("kamehameha", "Kamehameha", "normal", "Destroy 1 monster your opponent controls with 2000 or less ATK.", "goku_frieza_saga",
          fx("activate", "destroy", scope="opp_monster", optional=False, maxAtk=2000)),
    spell("special_beam_cannon", "Special Beam Cannon", "normal", "Pay 1000 LP: destroy 1 monster your opponent controls.", "piccolo_special_beam_cannon",
          fx("activate", "destroy", scope="opp_monster", optional=False, cost={"lp": 1000})),
    spell("spirit_bomb", "Spirit Bomb", "normal", "Pay 2000 LP: destroy all monsters your opponent controls.", "king_kai",
          fx("activate", "destroy_all", scope="opp_monsters", optional=False, cost={"lp": 2000})),
    spell("explosive_wave", "Explosive Wave", "normal", "Destroy all monsters on the field.", "majin_vegeta",
          fx("activate", "destroy_all", scope="all_monsters", optional=False)),
    spell("destructo_disc", "Destructo Disc", "quick", "Destroy 1 face-up monster your opponent controls with 1500 or less ATK.", "krillin_destructo_disc",
          fx("activate", "destroy", scope="opp_faceup_monster", optional=False, maxAtk=1500)),
    spell("masenko", "Masenko", "normal", "Inflict 1000 damage to your opponent.", "kid_gohan_namek",
          fx("activate", "damage", 1000, optional=False)),
    spell("capsule_delivery", "Capsule Corp Delivery", "normal", "Draw 2 cards.", "bulma_capsule_corp_president",
          fx("activate", "draw", 2, optional=False)),
    spell("dragon_wish", "Wish upon the Dragon", "normal", "Special Summon 1 monster from your Graveyard.", "shenron",
          fx("activate", "special_gy", optional=False)),
    spell("dr_brief_lab", "Capsule Lab Search", "normal", "Add 1 Level 4 or lower monster from your deck to your hand.", "dr_brief",
          fx("activate", "search", optional=False, type="MONSTER", maxLevel=4)),
    spell("fusion_dance", "Fusion Dance", "normal", "Fusion Summon 1 Fusion Monster that lists \"Fusion Dance\", using monsters from your hand or field as material.", "gotenks_super_saiyan_3",
          fx("activate", "fusion", optional=False, name="Fusion Dance")),
    spell("potara", "Potara Earrings", "normal", "Fusion Summon 1 Fusion Monster that lists \"Potara Earrings\", using monsters from your hand or field as material.", "kibito_kai",
          fx("activate", "fusion", optional=False, name="Potara")),
    spell("kaioken", "Kaioken", "quick", "Pay 500 LP: 1 face-up monster you control gains 1000 ATK until the end of this turn.", "goku_super_saiyan_2",
          fx("activate", "boost_turn", 1000, scope="own_faceup_monster", optional=False, cost={"lp": 500})),
    spell("instant_transmission", "Instant Transmission", "quick", "Return 1 monster your opponent controls to the hand.", "goku_frieza_saga",
          fx("activate", "bounce", scope="opp_monster", optional=False)),
    spell("solar_flare", "Solar Flare", "quick", "Change all face-up Attack Position monsters your opponent controls to Defense Position.", "tien_tri_beam",
          fx("activate", "defense_all", optional=False)),
    spell("power_pole", "Power Pole", "equip", "Equip only to a monster you control. It gains 500 ATK.", "kid_goku",
          fx("activate", "boost_static", 500, scope="own_faceup_monster", optional=False), fx("static", "boost_static", 500)),
    spell("z_sword", "Z Sword", "equip", "Equip only to a Saiyan monster you control. It gains 800 ATK.", "future_trunks_sword_of_hope",
          fx("activate", "boost_static", 800, scope="own_faceup_monster", optional=False, race="Saiyan"), fx("static", "boost_static", 800)),
    spell("gravity_chamber", "Gravity Chamber", "field", "All Saiyan monsters on the field gain 400 ATK.", "vegeta_namek_saga",
          fx("static", "boost_static", 400, race="Saiyan")),
    spell("planet_namek", "Planet Namek", "field", "All Namekian monsters on the field gain 500 ATK.", "grand_elder_guru",
          fx("static", "boost_static", 500, race="Namekian")),
    spell("time_chamber", "Hyperbolic Time Chamber", "continuous", "During each of your Standby Phases: gain 500 LP.", "mr_popo",
          fx("standby", "gain_lp", 500, optional=False)),
    spell("dark_tournament", "Martial Arts Tournament", "continuous", "All Warrior monsters you control gain 300 ATK.", "tournament_announcer",
          fx("static", "boost_static", 300, race="Warrior")),

    # ===================== Traps =====================
    trap("afterimage", "Afterimage Technique", "normal", "When an opponent's monster declares an attack: negate the attack.", "jackie_chun",
         fx("resp_attack", "negate_attack", optional=False)),
    trap("counterattack", "Counter Blast", "normal", "When an opponent's monster declares an attack: destroy the attacking monster.", "vegeta_final_flash",
         fx("resp_attack", "destroy_attacker", optional=False)),
    trap("ki_explosion", "Ki Explosion", "normal", "When an opponent's monster declares an attack: destroy all Attack Position monsters your opponent controls.", "majin_vegeta",
         fx("resp_attack", "destroy_all", scope="opp_attack_pos", optional=False)),
    trap("capsule_pitfall", "Capsule Pitfall", "normal", "When your opponent summons a monster with 1500 or more ATK: destroy that monster.", "pilaf",
         fx("resp_summon", "destroy_summoned", optional=False, minAtk=1500)),
    trap("ki_deflect", "Ki Deflection", "counter", "When your opponent activates a Spell: pay 1000 LP; negate the activation, and destroy it.", "piccolo_cell_saga",
         fx("resp_spell", "negate_spell", optional=False, cost={"lp": 1000})),
    trap("gravity_field", "Gravity Field", "continuous", "Monsters your opponent controls with 2000 or more ATK cannot declare an attack.", "king_kai",
         fx("static", "attack_lock", 2000)),
    trap("namek_revival", "Revival on Namek", "normal", "Special Summon 1 monster from your Graveyard.", "porunga",
         fx("activate", "special_gy", optional=False)),
    trap("senzu_stash", "Senzu Stash", "normal", "Gain 1500 LP.", "korin",
         fx("activate", "gain_lp", 1500, optional=False)),
]


def main():
    ids = [c["id"] for c in CARDS]
    assert len(ids) == len(set(ids)), "duplicate ids"
    names = {c["name"] for c in CARDS}
    for c in CARDS:
        assert (ART / f"{c['art']}.webp").exists() or (ART / f"{c['art']}.png").exists(), f"{c['id']}: no art {c['art']}"
        assert c["text"], c["id"]
        if c["type"] == "monster":
            c["def"] = c.pop("def_")
            assert 1 <= c["level"] <= 12
            if c["sub"] == "normal":
                assert not c["effects"], c["id"]
            for m in c.get("materials", []):
                assert any(m in n for n in names), f"{c['id']}: no material {m}"
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(CARDS, indent=1, ensure_ascii=False) + "\n")
    kinds = {}
    for c in CARDS:
        key = f"{c['type']}/{c['sub']}"
        kinds[key] = kinds.get(key, 0) + 1
    print(len(CARDS), "cards", kinds)


if __name__ == "__main__":
    main()
