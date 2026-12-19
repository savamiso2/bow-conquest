"""45 ability glyphs. Each returns a shapely geometry on the 24 grid."""
import math
from shapely import affinity
from shapely.geometry import Polygon, box
from parts import *

G = {}


def reg(name):
    def d(f):
        G[name] = f
        return f
    return d

# ---------------- SHOT (arrow-borne) ----------------

@reg("knockback_arrow")
def _():
    t = target((7.5, 12), 6.2)
    return U(t, chevron((17.2, 12), 4.2, 0), chevron((22.6, 12), 4.2, 0))


@reg("pull_arrow")
def _():
    t = target((17, 12), 6.2)
    m = me((4.5, 12.6), 9)
    return U(t, m, chevron((7.2 + 2.8, 12), 3.0, 180))


@reg("flash_arrow")
def _():
    return U(star(C, 11.5, 3.6, 4), star(C, 7.4, 3.0, 4, deg=-45))




@reg("gravity_orb")
def _():
    g = disc(C, 2.8)
    for d in (0, 90, 180, 270):
        g = U(g, rot(chevron((12 - 6.2, 12), 3.6, 0, 2.6), d))
    return g


@reg("seeker_arrow")
def _():
    a = arrow((12, 14.5), 90, 14, head=6.6)
    w = U(arc((12, 14.5), 10.0, 125, 200, 2.6), arc((12, 14.5), 10.0, -20, 55, 2.6))
    return U(ko(w, a), a)



@reg("grapple_arrow")
def _():
    w = wall((20.0, 12), 3.6, 21)
    a = arrow((19.6, 9.0), 0, 11.0, head=6.2)
    m = me((4.6, 12.5), 13)
    return U(ko(w, a), a, ko(m, a))





@reg("pierce_arrow")
def _():
    t = target((11, 12), 7.0)
    a = arrow((23.2, 12), 0, 22.5, head=6.4)
    return U(ko(t, a), a)


@reg("silent_arrow")
def _():
    a = arrow((21, 3), -45, 26, head=7.0)
    cutA = mv(rot(box(-4, -0.9, 4, 0.9), 45, origin=(0, 0)), 11.0, 13.0)
    cutB = mv(rot(box(-4, -0.9, 4, 0.9), 45, origin=(0, 0)), 6.2, 17.8)
    return a.difference(cutA).difference(cutB)



@reg("smoke_arrow")
def _():
    return U(disc((6.2, 14.5), 4.8), disc((12.5, 10.5), 6.4), disc((18.2, 14.8), 4.6), box(6.2, 14.5, 18.2, 19.4))




@reg("scaffold_arrow")
def _():
    w = box(1.5, 1.5, 5.3, 22.5)
    plat = box(7.2, 14.2, 22.5, 17.4)
    m = me((15, 7.2), 10.5)
    return U(w, plat, m)


# ---------------- MOVE ----------------

@reg("step")
def _():
    m = me((15.5, 12.5), 17)
    t1 = box(2.0, 9.5, 4.6, 18.5)
    t2 = box(6.4, 7.5, 9.0, 20.5)
    return U(m, t1, t2)


@reg("sprint")
def _():
    return U(chevron((10.5, 12), 7.0, 0, 3.4), chevron((17.0, 12), 7.0, 0, 3.4), chevron((23.5, 12), 7.0, 0, 3.4))


@reg("glide")
def _():
    canopy = arc((12, 13), 11, 195, 345, 3.0)
    m = me((12, 16.2), 11)
    return U(canopy, m)


@reg("jump_pad")
def _():
    pad = wall((12, 20.8), 20, 3.6, 1.2)
    return U(pad, chevron((12, 4.4), 7.0, -90, 3.2), chevron((12, 10.8), 7.0, -90, 3.2))

# ---------------- GUARD / instant ----------------

@reg("shield_wall")
def _():
    big = wall((12, 12.5), 21, 14, 2.4)
    seam = box(11.1, 5, 12.9, 20)
    return big.difference(box(10.6, 0, 13.4, 24))


@reg("ice_wall")
def _():
    def crystal(cx, h):
        return Polygon([(cx, 21.5 - h), (cx + 3.2, 21.5 - h + 3.2), (cx + 3.2, 21.5), (cx - 3.2, 21.5), (cx - 3.2, 21.5 - h + 3.2)])
    return U(crystal(4.5, 13), crystal(12, 19), crystal(19.5, 13))


@reg("vine_curtain")
def _():
    top = box(1.5, 2.0, 22.5, 4.8)
    g = top
    for x, L in ((3.8, 15.5), (9.3, 19.5), (14.7, 13.5), (20.2, 18)):
        g = U(g, box(x - 1.3, 4.8, x + 1.3, 4.8 + L - 3), Polygon([(x, 4.8 + L + 1.2), (x - 2.2, 4.8 + L - 3.2), (x + 2.2, 4.8 + L - 3.2)]))
    return g


@reg("snare")
def _():
    base = disc(C, 11)
    holes = None
    for i in range(-3, 4):
        for j in range(-3, 4):
            cx, cy = 12 + (i + j) * 3.3, 12 + (i - j) * 3.3
            sq = rot(box(cx - 1.7, cy - 1.7, cx + 1.7, cy + 1.7), 45, origin=(cx, cy))
            holes = sq if holes is None else U(holes, sq)
    net = base.difference(holes)
    return U(ring(C, 11, 2.4), net.intersection(disc(C, 9)))


@reg("capture_jammer")
def _():
    r = ring(C, 11, 2.6)
    return U(r, box(7.4, 6.5, 10.6, 17.5), box(13.4, 6.5, 16.6, 17.5))



@reg("watchstone")
def _():
    e = eye((12, 8.5), 21, 11.5)
    stone = wall((12, 19.5), 14, 5.5, 1.6)
    return U(e, stone)


@reg("tripwire")
def _():
    p1 = box(1.5, 10, 4.3, 22)
    p2 = box(19.7, 10, 22.5, 22)
    wire = box(4.3, 14.0, 19.7, 16.4)
    w1 = arc((12, 12), 5.0, 210, 330, 2.4)
    w2 = arc((12, 12), 9.6, 220, 320, 2.4)
    return U(p1, p2, wire, w1, w2)


@reg("supply_box")
def _():
    bx = wall((12, 17), 19, 10, 1.6)
    lid = box(0, 14.4, 24, 16.2)
    a = arrow((12, 1.0), -90, 12, head=6.0)
    b = bx.difference(lid)
    return U(ko(b, a), a)


@reg("first_aid")
def _():
    return plus(C, 10.5, 6.2)


@reg("forward_flag")
def _():
    f = flag((6.5, 21.5), 19.5, 2.6)
    base = box(2.5, 20.5, 10.5, 22.5)
    return U(f, base, chevron((22.0, 17.5), 3.2, 0, 2.6))


@reg("rally")
def _():
    r = ring(C, 11, 2.6)
    return U(r, chevron((12, 6.2), 4.6, -90, 2.8), chevron((12, 12.0), 4.6, -90, 2.8))



@reg("guard_ring")
def _():
    arcs = U(*[arc(C, 11.2, a + 12, a + 78, 2.6) for a in (0, 90, 180, 270)])
    sh = Polygon([(12, 4.8 + 14.0), (6.0, 14.0), (6.0, 6.0), (18.0, 6.0), (18.0, 14.0)])
    sh = Polygon([(6.2, 5.8), (17.8, 5.8), (17.8, 12.6), (12, 18.6), (6.2, 12.6)])
    return U(arcs, mv(sh, 0, 0.3))


@reg("decoy")
def _():
    a = me((16.4, 12.5), 14.5)
    b = me((7.6, 12.5), 14.5)
    b = ko(b, a)
    stripes = U(*[box(0, y, 24, y + 1.8) for y in (8.0, 13.0, 18.0)])
    return U(a, b.difference(stripes))


@reg("listen")
def _():
    d = disc((4.5, 12), 3.0)
    return U(d, arc((4.5, 12), 8.8, -50, 50, 2.6), arc((4.5, 12), 14.0, -45, 45, 2.6), arc((4.5, 12), 19.2, -35, 35, 2.6))


@reg("hawk_release")
def _():
    bird = chevron((12, 4.5), 8.5, -90, 3.4)
    dots = U(box(2, 19.6, 6, 22.2), box(10, 19.6, 14, 22.2), box(18, 19.6, 22, 22.2))
    return U(mirror_x(bird), dots)



@reg("track")
def _():
    def print_(c, deg):
        cx, cy = c
        g = U(disc((cx, cy + 1.2), 2.4), disc((cx, cy - 1.6), 2.4), box(cx - 2.4, cy - 1.6, cx + 2.4, cy + 1.2))
        g = U(g, disc((cx, cy - 6.2), 1.7))
        return rot(g, deg, origin=c)
    return U(print_((6.5, 16.5), 30), print_((17.5, 9.5), 30))

# ---------------- ULT (diamond, drawn a bit more compact) ----------------

@reg("all_out_charge")
def _():
    return U(chevron((12.5, 12), 6.0, 0, 3.6), chevron((19.5, 12), 6.0, 0, 3.6))



@reg("blast_arrow")
def _():
    s = star((12, 12), 11.5, 4.4, 8, deg=-90)
    hole = disc(C, 3.0)
    return U(s.difference(hole.buffer(GAP)), hole)


@reg("thunder_arrow")
def _():
    g = Polygon([(15.5, 1.0), (6.0, 13.0), (11.6, 13.0), (8.5, 23.0), (18.0, 10.4), (12.6, 10.4)])
    return affinity.scale(g, 1.12, 1.0, origin=C)



@reg("sniper_stance")
def _():
    r = ring(C, 9.2, 2.6)
    ticks = U(box(10.7, 0.5, 13.3, 6.0), box(10.7, 18.0, 13.3, 23.5), box(0.5, 10.7, 6.0, 13.3), box(18.0, 10.7, 23.5, 13.3))
    return U(r, ko(ticks, disc(C, 6.6), gap=0.01), disc(C, 2.2))


@reg("triple_light")
def _():
    base = (12, 21.5)
    g = arrow((12, 2.0), -90, 19.5, head=6.0)
    for d in (-30, 30):
        tip = (12 + 13.5 * math.sin(math.radians(d)), 21.5 - 13.5 * math.cos(math.radians(d)))
        g = U(g, arrow(tip, -90 + d, 13.5, head=5.6))
    return g



@reg("arrow_rain")
def _():
    a = arrow((12, 22.6), 90, 14, head=6.0)
    b = arrow((5.2, 17.6), 90, 9.4, head=5.4)
    c = arrow((18.8, 17.6), 90, 9.4, head=5.4)
    return U(a, b, c)



@reg("hawk_eye")
def _():
    e = eye((12, 13), 20.5, 11.5)
    rays = U(bar((12, 1.0), (12, 4.6), 2.6), bar((5.0, 4.4), (7.0, 6.4), 2.6), bar((19.0, 4.4), (17.0, 6.4), 2.6))
    return U(e, rays)



@reg("clairvoyance")
def _():
    m = me((12, 12.6), 11.5)
    g = m
    for k in range(8):
        a = math.radians(k * 45 + 22.5)
        cx, cy = 12 + 9.8 * math.cos(a), 12 + 9.8 * math.sin(a)
        g = U(g, disc((cx, cy), 1.5))
    return g



@reg("tailwind")
def _():
    a = arrow((21.0, 8.5), 0, 18, head=6.0)
    return U(a, box(3.5, 13.6, 17.5, 16.2), box(7.0, 18.6, 14.5, 21.2))



@reg("iron_fortress")
def _():
    body = box(4.0, 8.0, 20.0, 21.0)
    for x in (4.0, 10.4, 16.8):
        body = U(body, box(x, 3.0, x + 3.2, 8.0))
    gate = U(box(9.6, 14.0, 14.4, 21.0), disc((12, 14.0), 2.4))
    return body.difference(gate)




@reg("frost_field")
def _():
    arm = U(box(10.8, 1.0, 13.2, 12), chevron((12, 6.4), 3.0, -90, 2.4))
    g = disc(C, 2.4)
    for k in range(6):
        g = U(g, rot(arm, k * 60))
    return g


@reg("lockdown")
def _():
    dome = arc((12, 16.4), 10.0, 180, 360, 2.8)
    ground = box(3.0, 17.8, 21.0, 20.4)
    return U(dome, ground, disc((12, 12.6), 2.6))



@reg("full_resupply")
def _():
    p = plus((12, 15), 7.6, 4.4)
    return U(p, chevron((12, 1.6), 6.0, -90, 3.0))


@reg("war_banner")
def _():
    pole = box(6.5, 2.0, 9.1, 22.0)
    pen = Polygon([(9.1, 2.0), (20.5, 2.0), (16.6, 7.0), (20.5, 12.0), (9.1, 12.0)])
    return U(pole, pen)



@reg("maelstrom")
def _():
    return U(arc(C, 11.2, 0, 240, 2.6), arc(C, 7.4, 120, 360, 2.4), disc(C, 2.4))


# ---------------- v2 (2026-12) new glyphs ----------------

@reg("iron_hide")
def _():
    # chest plate: shoulders + body with a centre seam
    body = Polygon([(4.0, 4.0), (9.0, 4.0), (12, 7.0), (15.0, 4.0), (20.0, 4.0), (21.5, 9.5), (18.0, 11.0), (18.0, 21.5), (6.0, 21.5), (6.0, 11.0), (2.5, 9.5)])
    return body.difference(box(11.1, 9.5, 12.9, 22))


@reg("blood_pact")
def _():
    d = drop((12, 14.5), 7.2)
    return d.difference(plus((12, 15.0), 3.6, 2.2).buffer(0.01))


@reg("hell_pact")
def _():
    a = ring((8.0, 12), 6.0, 2.6)
    b = ring((16.0, 12), 6.0, 2.6)
    b = ko(b, a)
    # re-cut so the links interlock (upper crossing goes to a)
    return U(a.difference(disc((12, 7.6), 1.6).buffer(GAP)), b)


@reg("collapse")
def _():
    ground = wall((12, 20.8), 20, 3.6, 1.2)
    return U(ground, chevron((12, 9.0), 7.0, 90, 3.2), chevron((12, 15.2), 7.0, 90, 3.2))


@reg("phase")
def _():
    m = me((15.5, 13.0), 15)
    ghost = me((6.5, 13.0), 15).difference(U(*[box(0, y, 24, y + 1.8) for y in (8.0, 13.0, 18.0)]))
    return U(ko(ghost, m), m, arc((11, 12), 11.0, 200, 250, 2.4))


@reg("star_mark")
def _():
    s = star(C, 11.5, 4.8, 5)
    return s.difference(disc((12, 12.8), 2.2).buffer(GAP))


@reg("hunter_mark")
def _():
    t = ring(C, 10.0, 2.6)
    x = U(bar((7.0, 7.0), (17.0, 17.0), 3.0), bar((17.0, 7.0), (7.0, 17.0), 3.0))
    return U(t, x)


@reg("new_moon")
def _():
    return disc(C, 10.5).difference(disc((16.5, 9.0), 9.0))


@reg("fortune_arrow")
def _():
    def card(deg):
        return rot(wall((12, 12.5), 8.5, 13.5, 1.4), deg, origin=(12, 22))
    a = card(-30)
    b = card(30)
    c = card(0)
    return U(ko(a, c), ko(b, c), c.difference(disc((12, 11.5), 2.0)))


@reg("time_stop")
def _():
    top = Polygon([(4.5, 2.5), (19.5, 2.5), (13.4, 11.2), (10.6, 11.2)])
    bot = Polygon([(10.6, 12.8), (13.4, 12.8), (19.5, 21.5), (4.5, 21.5)])
    caps = U(box(3.0, 1.0, 21.0, 3.4), box(3.0, 20.6, 21.0, 23.0))
    return U(top, bot, caps)


@reg("scales")
def _():
    beam = box(3.0, 5.0, 21.0, 7.4)
    post = box(10.7, 5.0, 13.3, 20.0)
    base = box(6.5, 19.0, 17.5, 21.6)
    pan_l = arc((6.0, 11.5), 4.6, 0, 180, 2.4)
    pan_r = arc((18.0, 11.5), 4.6, 0, 180, 2.4)
    return U(beam, post, base, pan_l, pan_r)


@reg("tonic")
def _():
    neck = box(10.0, 2.5, 14.0, 9.0)
    flask = disc((12, 15.0), 7.0)
    return U(neck, flask).difference(box(6, 13.0, 18, 14.6))


@reg("sunspot")
def _():
    g = disc(C, 5.0)
    for k in range(8):
        a = k * 45
        g = U(g, rot(box(10.9, 0.8, 13.1, 4.6), a))
    return g


@reg("rewind")
def _():
    # rewind button: two fat chevrons pointing back + a ring
    return U(ring(C, 11.0, 2.4), chevron((6.6, 12), 5.0, 180, 3.2), chevron((12.8, 12), 5.0, 180, 3.2))


ALIAS = {
    "lunge": "step", "triumph": "all_out_charge", "chain_arrow": "pull_arrow", "bounce_flash": "flash_arrow",
    "judgement": "thunder_arrow", "hookshot": "grapple_arrow", "lantern_trap": "watchstone", "lone_shot": "sniper_stance",
    "phantom": "decoy", "kaleidoscope": "clairvoyance", "star_leap": "jump_pad", "meteor_shower": "arrow_rain",
    "sonar_arrow": "seeker_arrow", "scan_eye": "hawk_eye", "beast_hunt": "track", "shadow_walk": "sprint",
    "gust": "listen", "departure_wind": "tailwind", "royal_shield": "shield_wall", "edict_stake": "guard_ring",
    "royal_castle": "iron_fortress", "hang_trap": "snare", "verdict_arrow": "knockback_arrow", "sanctuary": "lockdown",
    "heal_arrow": "first_aid", "revive": "full_resupply", "march_banner": "war_banner", "scorching": "blast_arrow",
    "fate_wheel": "maelstrom",
}
for _new, _old in ALIAS.items():
    G[_new] = G[_old]
