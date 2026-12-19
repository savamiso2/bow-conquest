"""Characters, skills and categories (mirror of Arcana.java / skill kinds)."""
ARCANA = [
    # id, numeral, name, role, s1, s2, ult
    ("chariot", "VII", "戦車", "ASSAULT", "step", "smoke_arrow", "all_out_charge"),
    ("devil", "XV", "悪魔", "ASSAULT", "grapple_arrow", "pull_arrow", "blast_arrow"),
    ("tower", "XVI", "塔", "ASSAULT", "sprint", "flash_arrow", "thunder_arrow"),
    ("hermit", "IX", "隠者", "SNIPER", "silent_arrow", "scaffold_arrow", "sniper_stance"),
    ("magician", "I", "魔術師", "SNIPER", "pierce_arrow", "decoy", "triple_light"),
    ("star", "XVII", "星", "SNIPER", "glide", "jump_pad", "arrow_rain"),
    ("high_priestess", "II", "女教皇", "RECON", "seeker_arrow", "tripwire", "hawk_eye"),
    ("moon", "XVIII", "月", "RECON", "track", "vine_curtain", "clairvoyance"),
    ("fool", "0", "愚者", "RECON", "listen", "hawk_release", "tailwind"),
    ("emperor", "IV", "皇帝", "DEFENSE", "shield_wall", "guard_ring", "iron_fortress"),
    ("hanged_man", "XII", "吊るされた男", "DEFENSE", "snare", "ice_wall", "frost_field"),
    ("justice", "XI", "正義", "DEFENSE", "watchstone", "capture_jammer", "lockdown"),
    ("temperance", "XIV", "節制", "SUPPORT", "first_aid", "supply_box", "full_resupply"),
    ("sun", "XIX", "太陽", "SUPPORT", "rally", "forward_flag", "war_banner"),
    ("wheel_of_fortune", "X", "運命の輪", "SUPPORT", "knockback_arrow", "gravity_orb", "maelstrom"),
]
ARROW = {"knockback_arrow", "flash_arrow", "pull_arrow", "gravity_orb", "seeker_arrow", "grapple_arrow",
         "pierce_arrow", "silent_arrow", "smoke_arrow", "scaffold_arrow"}
MOVE = {"step", "sprint", "glide", "jump_pad"}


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
