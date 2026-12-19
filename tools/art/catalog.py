"""Characters, skills and categories (mirror of Arcana.java / skill kinds)."""
ARCANA = [
    # id, numeral, name, role, s1, s2, ult
    ("chariot", "VII", "戦車", "ASSAULT", "lunge", "iron_hide", "triumph"),
    ("devil", "XV", "悪魔", "ASSAULT", "chain_arrow", "blood_pact", "hell_pact"),
    ("tower", "XVI", "塔", "ASSAULT", "bounce_flash", "collapse", "judgement"),
    ("hermit", "IX", "隠者", "SNIPER", "hookshot", "lantern_trap", "lone_shot"),
    ("magician", "I", "魔術師", "SNIPER", "phantom", "phase", "kaleidoscope"),
    ("star", "XVII", "星", "SNIPER", "star_leap", "star_mark", "meteor_shower"),
    ("high_priestess", "II", "女教皇", "RECON", "sonar_arrow", "scan_eye", "beast_hunt"),
    ("moon", "XVIII", "月", "RECON", "hunter_mark", "shadow_walk", "new_moon"),
    ("fool", "0", "愚者", "RECON", "gust", "fortune_arrow", "departure_wind"),
    ("emperor", "IV", "皇帝", "DEFENSE", "royal_shield", "edict_stake", "royal_castle"),
    ("hanged_man", "XII", "吊るされた男", "DEFENSE", "hang_trap", "ice_wall", "time_stop"),
    ("justice", "XI", "正義", "DEFENSE", "verdict_arrow", "scales", "sanctuary"),
    ("temperance", "XIV", "節制", "SUPPORT", "heal_arrow", "tonic", "revive"),
    ("sun", "XIX", "太陽", "SUPPORT", "march_banner", "sunspot", "scorching"),
    ("wheel_of_fortune", "X", "運命の輪", "SUPPORT", "gravity_orb", "rewind", "fate_wheel"),
]
# circle = rides on the next arrow, hexagon = movement, rounded square = instant / placed
ARROW = {"chain_arrow", "bounce_flash", "star_mark", "sonar_arrow", "hunter_mark", "verdict_arrow", "scales",
         "heal_arrow", "gravity_orb"}
MOVE = {"lunge", "hookshot", "phase", "star_leap", "shadow_walk", "gust"}


def skills():
    """yield (skill_id, shape, role, slot) in character order"""
    for a in ARCANA:
        for slot, sid in (("s1", a[4]), ("s2", a[5]), ("ult", a[6])):
            if slot == "ult":
                shape = "diamond"
            elif sid in ARROW:
                shape = "circle"
            elif sid in MOVE:
                shape = "hexagon"
            else:
                shape = "square"
            yield sid, shape, a[3], slot, a
