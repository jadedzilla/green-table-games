"""Draws each game's logo into art/, and the one for all the games into logo.svg in the main folder. Only needed to change a logo (needs: pip install fonttools brotli shapely).
Letters are Lilita One outlines, built like the game pieces: white face, colored thickness, one ink line outside.
"""

import math, pathlib, re
from fontTools.pens.recordingPen import RecordingPen
from fontTools.svgLib.path import parse_path
from shapely.affinity import translate
from shapely.geometry import Polygon
from shapely.geometry.polygon import orient
from shapely.ops import unary_union
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.pens.boundsPen import BoundsPen
import catmark as cm
import spidermark as sm

root = pathlib.Path(__file__).resolve().parents[1]
font = TTFont(root / "fonts/lilita-one-latin-400-normal.woff2")
gs = font.getGlyphSet()
cmap = font.getBestCmap()
INK, GOLD = "#10231d", ("#ffd869", "#ecae2d", "#a56a0c")


def bounds(ch):
    p = BoundsPen(gs)
    gs[cmap[ord(ch)]].draw(p)
    return p.bounds


CAP = bounds("H")[3]
n = lambda v: f"{v:.1f}".rstrip("0").rstrip(".")


def glyph(
    ch, size, x, y, deg, flip=1
):  # x, y = middle of the letter's foot; flip = -1 turns it backwards
    k = size / CAP
    b = bounds(ch)
    mid = (b[0] + b[2]) / 2
    a = math.radians(deg)
    c, s = math.cos(a) * k, math.sin(a) * k
    pen = SVGPathPen(gs, ntos=n)
    gs[cmap[ord(ch)]].draw(
        TransformPen(
            pen, (c * flip, s * flip, s, -c, x - mid * c * flip, y - mid * s * flip)
        )
    )
    return pen.getCommands()


width = lambda ch, size: (bounds(ch)[2] - bounds(ch)[0]) * size / CAP


def circle(x, y, r):
    return f"M{n(x-r)} {n(y)}A{n(r)} {n(r)} 0 1 1 {n(x+r)} {n(y)}A{n(r)} {n(r)} 0 1 1 {n(x-r)} {n(y)}Z"


def shape(d):
    """An SVG path as an exact area, its curves cut into short straight pieces."""
    pen = RecordingPen()
    parse_path(d, pen)
    rings = []
    for verb, pts in pen.value:
        if verb == "moveTo":
            rings.append([pts[0]])
        elif verb == "lineTo":
            rings[-1].append(pts[0])
        elif verb == "qCurveTo":
            s, u, e = rings[-1][-1], *pts
            rings[-1] += [
                tuple(
                    (1 - t) ** 2 * s[k] + 2 * t * (1 - t) * u[k] + t * t * e[k]
                    for k in (0, 1)
                )
                for t in (i / 12 for i in range(1, 13))
            ]
        elif verb == "curveTo":
            s, u, v, e = rings[-1][-1], *pts
            rings[-1] += [
                tuple(
                    (1 - t) ** 3 * s[k]
                    + 3 * t * (1 - t) ** 2 * u[k]
                    + 3 * t * t * (1 - t) * v[k]
                    + t**3 * e[k]
                    for k in (0, 1)
                )
                for t in (i / 24 for i in range(1, 25))
            ]
    out = Polygon()
    for r in rings:
        out = out.symmetric_difference(Polygon(r).buffer(0))
    return out


parts = lambda p: list(getattr(p, "geoms", [p]))


def sweep(p, a, b):
    """Everything p passes over when it slides in a straight line from a to b."""
    at = lambda q, v: (q[0] + v[0], q[1] + v[1])
    every = [translate(p, *a), translate(p, *b)]
    for g in parts(p):
        for ring in (g.exterior, *g.interiors):
            c = list(ring.coords)
            every += [
                Polygon([at(q, a), at(r, a), at(r, b), at(q, b)]).buffer(0)
                for q, r in zip(c, c[1:])
            ]
    return unary_union(every)


def closed(p, small):
    """p without its small holes, where the background would peep through between letters."""
    return unary_union(
        [
            Polygon(g.exterior, [h for h in g.interiors if Polygon(h).area >= small])
            for g in parts(p)
        ]
    )


def data(p):
    f = lambda v: f"{v:.2f}".rstrip("0").rstrip(".")
    ring = (
        lambda r: "M" + "L".join(f"{f(x)} {f(y)}" for x, y in list(r.coords)[:-1]) + "Z"
    )
    return "".join(
        ring(r)
        for g in parts(p.simplify(0.03))
        for r in (orient(g).exterior, *orient(g).interiors)
    )


def logo(game, word, fade):
    H, GAP, BEND, TURN = 118, 7, 16, 4.5
    round_ = {"mahjong": "O"}.get(game)
    ws = [
        (
            H * 1.06
            if ch == round_
            else (
                122
                if game in ("catdoku", "buttons") and ch == "O"
                else (
                    72
                    if (game, ch) == ("dominoes", "I")
                    else (
                        84
                        if (game, ch) == ("solitaire", "A")
                        else (
                            54
                            if ch == "I" and game not in ("reversi", "solitaire")
                            else width(ch, H)
                        )
                    )
                )
            )
        )
        for ch in word
    ]
    total = sum(ws) + GAP * (len(ws) - 1)
    x = -total / 2
    paths = []
    art = ""
    for at_, (ch, w) in enumerate(zip(word, ws)):
        cx = x + w / 2
        u = cx / (total / 2)
        y = BEND * u * u
        deg = TURN * u
        x += w + GAP
        up = lambda h: (
            cx + h * math.sin(math.radians(deg)),
            y - h * math.cos(math.radians(deg)),
        )
        if ch == round_:  # the one-dot tile
            px, py = up(H / 2)
            r = H * 0.53
            paths.append(circle(px, py, r))
            art += f'<g transform="translate({n(px)} {n(py)})"><circle r="{n(r*.76)}" fill="none" stroke="#14803c" stroke-width="{n(r*.15)}"/>'
            art += "".join(
                f'<ellipse cy="{n(-r*.5)}" rx="{n(r*.085)}" ry="{n(r*.135)}" fill="#1f3f94" transform="rotate({i*36})"/>'
                for i in range(10)
            )
            art += f'<circle r="{n(r*.25)}" fill="#d3221f"/></g>'
        elif (game, ch) == ("spider", "I"):  # a spider for the dot
            paths.append(glyph("I", H * 0.5, cx, y, deg))
            px, py = up(H * 0.81)
            r = 32
            paths.append(circle(px, py, r))
            art += f'<g transform="translate({n(px)} {n(py)}) scale(1.15)"><path d="{sm.LEGS}" fill="none" stroke="{sm.BLACK}" stroke-width="{sm.LEG}" stroke-linecap="round" stroke-linejoin="round"/>'
            art += (
                "".join(
                    f'<path d="{d}" fill="{c}"/>'
                    for d, c in (
                        (sm.BODY, sm.BLACK),
                        (sm.HEAD, sm.BLACK),
                        (sm.MARK, sm.RED),
                    )
                )
                + "</g>"
            )
        elif (game, ch) == ("solitaire", "A"):  # the ace of spades
            px, py = up(H / 2)
            a = math.radians(deg)
            at = lambda u, v: (
                px + u * math.cos(a) - v * math.sin(a),
                py + u * math.sin(a) + v * math.cos(a),
            )
            pt = lambda u, v: " ".join(map(n, at(u, v)))
            W, V, q = 42, H / 2 + 3, 10
            paths.append(
                f"M{pt(q-W,-V)}L{pt(W-q,-V)}Q{pt(W,-V)} {pt(W,q-V)}L{pt(W,V-q)}Q{pt(W,V)} {pt(W-q,V)}L{pt(q-W,V)}Q{pt(-W,V)} {pt(-W,V-q)}L{pt(-W,q-V)}Q{pt(-W,-V)} {pt(q-W,-V)}Z"
            )
            spade = re.sub(
                r"(-?\d+) (-?\d+)",
                lambda m: pt(int(m[1]) * 0.36, int(m[2]) * 0.36 + 34),
                "M0 -48C10 -28,44 -12,44 14C44 34,18 40,6 24Q8 40,20 48L-20 48Q-8 40,-6 24C-18 40,-44 34,-44 14C-44 -12,-10 -28,0 -48Z",
            )
            art += f'<path d="{glyph("A", 62, *at(0, 9), deg)}{spade}" fill="#16202b"/>'
        elif (game, ch) == ("sixes", "I"):  # and here a star
            paths.append(glyph("I", H * 0.5, cx, y, deg))
            px, py = up(H * 0.81)
            paths.append(circle(px, py, 32))
            star = [
                (px + math.sin(a) * r, py + 1.5 - math.cos(a) * r)
                for i in range(10)
                for a, r in ((math.pi * i / 5, 24 if i % 2 == 0 else 11.5),)
            ]
            art += f'<path d="M{"L".join(f"{n(a)} {n(b)}" for a, b in star)}Z" fill="#ffc928" stroke="{INK}" stroke-width="3.6" stroke-linejoin="round"/>'
        elif (game, ch) == ("catdoku", "O"):  # a cat
            px, py = up(H * 0.5)
            at = lambda d, k=1.55: re.sub(
                r"([MLQ])([^MLQZ]*)",
                lambda m: m[1]
                + " ".join(
                    n(float(v) * k + (py + 5 if i % 2 else px))
                    for i, v in enumerate(m[2].split())
                ),
                d,
            )
            paths.append(at(cm.HEAD))
            eyes = "".join(circle(px + s * 15 * 1.55, py + 5, 9.3) for s in (-1, 1))
            shine = "".join(
                circle(px + s * 15 * 1.55 - 2.6, py + 1.5, 2.8) for s in (-1, 1)
            )
            art += f'<path d="{at(cm.EARS)}" fill="#f59ab8"/><path d="{eyes}" fill="{INK}"/><path d="{shine}" fill="#fff"/><path d="{at(cm.NOSE)}" fill="#e8557f"/><path d="{at(cm.MOUTH)}" fill="none" stroke="{INK}" stroke-width="4.5" stroke-linecap="round" stroke-linejoin="round"/>'
        elif (game, ch) == ("buttons", "O"):  # a button
            px, py = up(H * 0.5)
            paths.append(circle(px, py, 60))
            holes = "".join(
                circle(px + a * 14, py + b * 14, 8.5) for a in (-1, 1) for b in (-1, 1)
            )
            art += f'<path d="{circle(px, py, 42)}" fill="none" stroke="#b9281b" stroke-width="6"/><path d="{holes}" fill="{INK}"/>'
        elif (game, ch) == ("dominoes", "I"):  # a whole domino: a one over a five
            px, py = up(H / 2)
            a = math.radians(deg)
            at = lambda u, v: (
                px + u * math.cos(a) - v * math.sin(a),
                py + u * math.sin(a) + v * math.cos(a),
            )
            pt = lambda u, v: " ".join(map(n, at(u, v)))
            W, V, q = 30, H / 2 + 1, 11
            paths.append(
                f"M{pt(q-W,-V)}L{pt(W-q,-V)}Q{pt(W,-V)} {pt(W,q-V)}L{pt(W,V-q)}Q{pt(W,V)} {pt(W-q,V)}L{pt(q-W,V)}Q{pt(-W,V)} {pt(-W,V-q)}L{pt(-W,q-V)}Q{pt(-W,-V)} {pt(q-W,-V)}Z"
            )
            pips = [(0, -28.5)] + [
                (u, v + 28.5) for u, v in ((0, 0), (-1, -1), (1, -1), (-1, 1), (1, 1))
            ]
            pips = [
                (b * 14 - 0.8, (v - m) * 14 + m - 0.8)
                for b, v in pips
                for m in (math.copysign(28.5, v),)
            ]
            art += f'<path d="{"".join(circle(*at(*c), 5.9) for c in pips)}M{pt(1-W+6,-1.8)}L{pt(W-9,-1.8)}L{pt(W-9,1.8)}L{pt(1-W+6,1.8)}Z" fill="{INK}"/>'
        else:
            paths.append(
                glyph(ch, H, cx, y, deg, -1 if (game, at_) == ("reversi", 4) else 1)
            )  # the second R is reversed
    D, O = 13, 7  # thickness, ink width
    d = "".join(paths)
    face = shape(d)
    wall = sweep(face, (0, 0), (D, D))
    lit = sweep(face, (2.5, 0), (D, D - 2.5)).intersection(
        wall
    )  # the lit part never reaches past the wall
    ink = closed(wall.buffer(O, quad_segs=12), 700)
    # ribbon: follows the same bend, with folded tails behind
    R = 215 if game == "mahjong" else 178
    y0 = -H - 75
    h = 46
    bend = lambda x: BEND * 1.6 * (x / R) ** 2
    arc = (
        lambda y, a, b: f"M{a} {n(y+bend(a))}Q{(a+b)/2} {n(y-bend(R))} {b} {n(y+bend(b))}"
    )
    band = f"{arc(y0,-R,R)}L{R} {n(y0+h+bend(R))}Q0 {n(y0+h-bend(R))} {-R} {n(y0+h+bend(R))}Z"
    tail = (
        lambda s: f"M{s*(R-26)} {n(y0+16+bend(R))}L{s*(R+38)} {n(y0+24+bend(R))}L{s*(R+22)} {n(y0+24+h/2+bend(R))}L{s*(R+38)} {n(y0+24+h+bend(R))}L{s*(R-26)} {n(y0+14+h+bend(R))}Z"
    )
    fold = (
        lambda s: f"M{s*R} {n(y0+h+bend(R))}L{s*(R-26)} {n(y0+h+bend(R)-3)}L{s*(R-26)} {n(y0+14+h+bend(R))}Z"
    )
    text = "GREEN TABLE"
    T = 30 if game == "mahjong" else 27
    tw = [14 if c == " " else width(c, T) for c in text]
    tt = sum(tw) + 4.5 * (len(text) - 1)
    x = -tt / 2
    small = ""
    for ch, w in zip(text, tw):
        c = x + w / 2
        x += w + 4.5
        if ch != " ":
            small += glyph(
                ch,
                T,
                c,
                y0 + h / 2 + T / 2 + bend(c),
                math.degrees(math.atan(2 * BEND * 1.6 * c / R**2)),
            )
    half = max(total / 2, R + 38) + O + D + 9
    top = y0 - bend(R) - 4
    bottom = BEND + D + O + 3
    # the icons' fade, in the logo's own color, stretched once across the whole word
    more = (
        f'<radialGradient id="lg" gradientUnits="userSpaceOnUse" cx="0" cy="0" r="1" gradientTransform="translate(0 {n(-H*.62)}) scale({n(half*1.6)} {n(H*2.1)})">'
        + "".join(
            f'<stop offset="{o}" stop-color="{c}"/>' for o, c in zip((0, 0.5, 1), fade)
        )
        + "</radialGradient>"
    )
    more += (
        f'<radialGradient id="lr" gradientUnits="userSpaceOnUse" cx="0" cy="0" r="1" gradientTransform="translate(0 {n(y0+h/2)}) scale({n(R*1.6)} 110)">'
        + "".join(
            f'<stop offset="{o}" stop-color="{c}"/>' for o, c in zip((0, 0.5, 1), GOLD)
        )
        + "</radialGradient>"
    )  # and on the ribbon
    body = f'<path d="{data(wall)}" fill="url(#lg)"/><path d="{data(wall)}" fill="{INK}" opacity=".45"/><path d="{data(lit)}" fill="url(#lg)"/>'
    front = '<use href="#lw" fill="#d3dedb"/><g clip-path="url(#lc)"><use href="#lw" x="-1.9" y="-1.9" fill="#fff" stroke="#d3dedb" stroke-width="3.8" stroke-linejoin="round"/></g>'  # shade that follows the outline: widest at the lower right, none at the upper left
    svg = f"""<svg {'xmlns="http://www.w3.org/2000/svg"' if game == "games" else 'id="logo"'} viewBox="{n(-half)} {n(top)} {n(2*half)} {n(bottom-top)}" role="img" aria-label="Green Table {word.title()}">
<defs><path id="lw" d="{d}"/><clipPath id="lc"><use href="#lw"/></clipPath>{more}</defs>
<path d="{data(ink)}" fill="{INK}"/>
{body}
{front}
{art}
<g stroke="{INK}" stroke-width="5" stroke-linejoin="round"><path d="{tail(-1)}{tail(1)}" fill="#cf8f1d"/><path d="{fold(-1)}{fold(1)}" fill="#7d4f0c"/><path d="{band}" fill="url(#lr)"/></g>
<path d="{small}" fill="{INK}"/>
</svg>"""
    (root / ("logo.svg" if game == "games" else f"art/{game}.svg")).write_text(
        svg + "\n"
    )
    print(game, len(svg), "bytes", n(2 * half), "x", n(bottom - top))


logo("mahjong", "MAHJONG", ("#43cf72", "#23954a", "#0a3d1d"))
logo("spider", "SPIDER", ("#f0604a", "#c5321f", "#4f0d06"))
logo("solitaire", "SOLITAIRE", ("#3473cb", "#2a66b8", "#153e78"))
logo("sixes", "SIXES", ("#55a9ff", "#1d66c4", "#08264f"))
logo("reversi", "REVERSI", ("#8a979e", "#434f56", "#12181b"))
logo("checkers", "CHECKERS", ("#ffb24a", "#d0730f", "#4f2703"))
logo("dominoes", "DOMINOES", ("#b98cff", "#6d3fc0", "#26104c"))
logo("catdoku", "CATDOKU", ("#ff9ac9", "#d64a92", "#571039"))
logo("buttons", "BUTTONS", ("#ffe066", "#d9a514", "#5c4203"))
logo(
    "games", "GAMES", ("#1fa277", "#0f6a4e", "#042a1e")
)  # the icons' own greens, from ic_bg.xml
