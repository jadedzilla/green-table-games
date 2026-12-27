"""Draws the apps' icons (res/drawable/ic_fg.xml, and ic_mono.xml for one-color icons, which Android tints) in the games' own style: the same colors, edges, hard shadows and carving as TileArt and CardArt.
Only needed to change an icon (needs: pip install fonttools brotli skia-pathops)."""

import math, pathlib
import pathops
import catmark as cm
import spidermark as sm
from pathops import Path, PathOp
from fontTools.svgLib.path import parse_path

root = pathlib.Path(__file__).resolve().parents[1]
INK, SHADOW = "#10231D", "#6B10231D"


def svg(d):
    p = Path()
    parse_path(d, p.getPen(glyphSet=None))
    return p


def move(p, dx, dy, k=1):
    return p.transform(k, 0, 0, k, dx, dy)


def op(a, b, how):
    return pathops.op(a, b, how, fix_winding=True)


def sweep(x, y, w, h, r, a, b):
    """A rounded rectangle slid diagonally from a to b: the outline of its thickness."""
    p, k, f = Path(), r * 0.5523, r * 0.29289
    pen = p.getPen(glyphSet=None)
    g = b - a
    x += a
    y += a
    X, Y = x + w, y + h
    q = r * 0.2652  # q: handles of an eighth of a circle
    s = q * math.sqrt(0.5)
    pen.moveTo((x, y + r))
    pen.curveTo((x, y + r - k), (x + r - k, y), (x + r, y))
    pen.lineTo((X - r, y))
    pen.curveTo((X - r + q, y), (X - f - s, y + f - s), (X - f, y + f))
    pen.lineTo((X - f + g, y + f + g))
    pen.curveTo(
        (X - f + s + g, y + f + s + g), (X + g, y + r - q + g), (X + g, y + r + g)
    )
    pen.lineTo((X + g, Y - r + g))
    pen.curveTo((X + g, Y - r + k + g), (X - r + k + g, Y + g), (X - r + g, Y + g))
    pen.lineTo((x + r + g, Y + g))
    pen.curveTo(
        (x + r - q + g, Y + g), (x + f + s + g, Y - f + s + g), (x + f + g, Y - f + g)
    )
    pen.lineTo((x + f, Y - f))
    pen.curveTo((x + f - s, Y - f - s), (x, Y - r + q), (x, Y - r))
    pen.closePath()
    return p


def rect(x, y, w, h, r):
    return sweep(x, y, w, h, r, 0, 0)


def data(p):
    n = lambda v: f"{v:.2f}".rstrip("0").rstrip(".")
    o = []
    for verb, pts in p.segments:
        c = {
            "moveTo": "M",
            "lineTo": "L",
            "curveTo": "C",
            "qCurveTo": "Q",
            "closePath": "Z",
            "endPath": "",
        }[verb]
        if (
            verb == "qCurveTo" and len(pts) > 2
        ):  # TrueType style: the points between are implied
            for i in range(len(pts) - 1):
                e = (
                    pts[-1]
                    if i == len(pts) - 2
                    else (
                        (pts[i][0] + pts[i + 1][0]) / 2,
                        (pts[i][1] + pts[i + 1][1]) / 2,
                    )
                )
                o.append("Q" + " ".join(n(a) + "," + n(b) for a, b in (pts[i], e)))
        else:
            o.append(c + " ".join(n(a) + "," + n(b) for a, b in pts))
    return "".join(o)


def fill(p, color):
    return f'<path android:fillColor="{color}" android:pathData="{data(p)}"/>'


def line(d, color, w):
    return f'<path android:strokeColor="{color}" android:strokeWidth="{w}" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="{d}"/>'


def lit(x, y, w, h, r, edge, rim, face):
    """A front with one flat shade along its lower right."""
    b = rect(x, y, w, h, r)
    return [
        fill(b, rim),
        fill(
            op(
                rect(x - 2 * edge, y - 2 * edge, w + edge, h + edge, r),
                b,
                PathOp.INTERSECTION,
            ),
            face,
        ),
    ]


def tile(x, y, w, h, near, far, rim, face, split, d=5, corner=0.12):
    """near and far: (right wall, bottom wall) colors of the layers behind the front, which meet at split."""
    r, o = w * corner, 1.2
    hull = sweep(x - o, y - o, w + 2 * o, h + 2 * o, r + o, 0, d)
    f = r * 0.29
    under = svg(
        f"M{x-9} {y+h-r}L{x+f} {y+h-f}L{x+w-f} {y+h-f}L{x+w-f+20} {y+h-f+20}L{x-9} {y+h+30}Z"
    )
    out = [fill(move(hull, w * 0.05, w * 0.05), SHADOW), fill(hull, INK)]
    for a, b, (right, bottom) in ((split * d, d, far), (0, split * d, near)):
        s = sweep(x, y, w, h, r, a, b)
        out += [fill(s, right), fill(op(s, under, PathOp.INTERSECTION), bottom)]
    return out + lit(x, y, w, h, r, w * 0.05, rim, face)


def carved(p, w, color, light, dark):
    cut = w * 0.026
    return [fill(p, color)] + [
        fill(op(p, move(p, m * k, m * k), PathOp.DIFFERENCE), c)
        for m, c in ((-cut * 0.6, light), (cut, dark))
        for k in (1, 2 / 3, 1 / 3)
    ]


def card(x, y, w, h, rim, face, more):
    r = w * 0.1
    o = 1.2
    b = rect(x, y, w, h, r)
    edge = rect(x - o / 2, y - o / 2, w + o, h + o, r + o / 2)
    return [
        fill(move(edge, w * 0.045, w * 0.045), "#66081812"),
        *lit(x, y, w, h, r, w * 0.045, rim, face),
        *more,
        line(data(b), INK, o),
    ]


def group(attrs, items):
    return [
        "<group " + " ".join(f'android:{k}="{v}"' for k, v in attrs.items()) + ">",
        *("    " + i for i in items),
        "</group>",
    ]


def tilt(deg, items):
    return group(dict(rotation=deg, pivotX=54, pivotY=80), items)


def turned(p, deg):
    """The same turn as tilt(), made in the outline itself so outlines can be cut from each other."""
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    return p.transform(c, s, -s, c, 54 - 54 * c + 80 * s, 80 - 54 * s - 80 * c)


def mono(game, back, front, sign, keep=None):
    """One flat color: the front (x, y, w, h, r) with the sign cut out, and the back showing behind it across a gap."""
    x, y, w, h, r = front
    gap = 2.6
    shape = op(rect(*front), sign, PathOp.DIFFERENCE)
    if keep:
        shape = op(shape, keep, PathOp.UNION)
    behind = op(
        turned(rect(*back), -14),
        turned(rect(x - gap, y - gap, w + 2 * gap, h + 2 * gap, r + gap), 10),
        PathOp.DIFFERENCE,
    )
    shape = turned(shape, 10)
    a, b = behind.bounds, shape.bounds
    k = 0.78  # centered, since there are no thick edges to balance
    icon(
        game,
        [
            fill(
                move(
                    q,
                    54 - k * (min(a[0], b[0]) + max(a[2], b[2])) / 2,
                    54 - k * (min(a[1], b[1]) + max(a[3], b[3])) / 2,
                    k,
                ),
                "#FFFFFF",
            )
            for q in (behind, shape)
        ],
        "ic_mono",
    )


# How far each drawing's middle is from the icon's, right and down, and its size after centring. The middle is halfway between that of the box
# and that of the smallest circle around it, so it looks right in round and square icons; soft shadows don't count
MIDDLE = {
    ("games", "ic_fg"): (-0.88, -0.19, 1),
    ("mahjong", "ic_fg"): (0.3, -0.34, 1),
    ("spider", "ic_fg"): (-0.25, 0.77, 1),
    ("solitaire", "ic_fg"): (-0.25, 0.77, 1),
    ("sixes", "ic_fg"): (-2.05, -0.52, 1),
    ("dominoes", "ic_fg"): (-4.3, 0.9, 0.99),
    ("checkers", "ic_fg"): (0.28, -0.07, 0.95),
    ("reversi", "ic_fg"): (-0.18, -0.12, 0.98),
    ("catdoku", "ic_fg"): (1.41, 0.59, 0.95),
    ("buttons", "ic_fg"): (-2.6, 1.1, 0.95),
    ("games", "ic_mono"): (0.01, -2.5, 1),
    ("mahjong", "ic_mono"): (0.28, -0.69, 1),
    ("spider", "ic_mono"): (0.18, -0.74, 1),
    ("solitaire", "ic_mono"): (0.18, -0.74, 1),
    ("sixes", "ic_mono"): (0.09, -0.8, 1),
    ("dominoes", "ic_mono"): (0.45, -0.72, 1),
    ("checkers", "ic_mono"): (-0.07, -0.38, 1),
    ("reversi", "ic_mono"): (-0.07, 0.05, 1),
    ("catdoku", "ic_mono"): (0.15, -0.7, 1),
}


def icon(game, items, name="ic_fg"):
    x, y, k = MIDDLE.get((game, name), (0, 0, 1))
    if (x, y, k) != (0, 0, 1):
        items = group(
            dict(
                pivotX=round(54 + x, 2),
                pivotY=round(54 + y, 2),
                scaleX=k,
                scaleY=k,
                translateX=-x,
                translateY=-y,
            ),
            items,
        )
    body = "\n".join("    " + i for i in items)
    (root / f"app/src/{game}/res/drawable/{name}.xml").write_text(
        f'<!-- Made by tools/make-icons.py. Stays inside the 66dp safe circle, so no launcher shape cuts it -->\n<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n{body}\n</vector>\n'
    )


GREEN, BONE = ("#1A7D3C", "#146530"), ("#BBA77E", "#9C8860")
han = next(
    l.split("\t")[1]
    for l in (root / "app/src/mahjong/assets/mahjong.txt")
    .read_text(encoding="utf-8")
    .splitlines()
    if l.startswith("中\t")
)
glyph = svg(han)
x0, y0, x1, y1 = glyph.bounds
k = 33 / (y1 - y0)
glyph = move(glyph, 54 - (x0 + x1) / 2 * k, 53 - (y0 + y1) / 2 * k, k)
icon(
    "mahjong",
    group(
        dict(
            pivotX=51.22,
            pivotY=57.17,
            scaleX=0.7804,
            scaleY=0.7804,
            translateX=2.78,
            translateY=-3.17,
        ),
        tilt(-14, tile(30, 28, 38, 50, GREEN, BONE, "#23914A", "#2FAE57", 0.38))
        + tilt(
            10,
            tile(
                35, 28, 38, 50, BONE, ("#2FAE57", "#1A7D3C"), "#DCCBA2", "#F6EACB", 0.62
            )
            + carved(glyph, 38, "#D3221F", "#1AFFFFFF", "#24060A1C"),
        ),
    ),
)
mono("mahjong", (30, 28, 38, 50, 5), (35, 28, 38, 50, 5), glyph)


def web(cx, cy, R):
    at = lambda k, r: (
        lambda a: f"{cx + math.cos(a) * r:.2f},{cy + math.sin(a) * r * 1.18:.2f}"
    )(k * math.pi / 4 + math.pi / 8)
    return "".join(f"M{cx},{cy}L{at(i, R)}" for i in range(8)) + "".join(
        f"M{at(0, R * f)}"
        + "".join(f"Q{at(i - .5, R * f * .74)} {at(i, R * f)}" for i in range(1, 9))
        for f in (0.34, 0.64, 0.94)
    )


path = lambda d, color: f'<path android:fillColor="{color}" android:pathData="{d}"/>'
SPIDER = group(
    dict(translateX=56, translateY=55.5),
    [
        line(sm.LEGS, sm.BLACK, sm.LEG),
        path(sm.BODY, sm.BLACK),
        path(sm.HEAD, sm.BLACK),
        path(sm.MARK, sm.RED),
    ],
)
icon(
    "spider",
    group(
        dict(translateX=9.41, translateY=8.28, scaleX=0.84, scaleY=0.84),
        tilt(
            -14,
            card(
                32,
                28,
                40,
                54,
                "#8F1F12",
                "#C8321F",
                [
                    line(data(rect(35.6, 31.6, 32, 46, 2.4)), "#F7D9B8", 1.1),
                    line(web(51.6, 54.6, 14.4), "#F7D9B8", 0.9),
                ],
            ),
        )
        + tilt(10, card(36, 28, 40, 54, "#D3DEDB", "#FFFFFF", SPIDER)),
    ),
)
legs = svg(sm.LEGS)
legs.stroke(2.9, pathops.LineCap.ROUND_CAP, pathops.LineJoin.ROUND_JOIN, 4)
legs.convertConicsToQuads(0.02)
body = op(svg(sm.BODY), svg(sm.HEAD), PathOp.UNION)
diamond = (
    lambda x, y, s: f"M{x:.2f},{y - s:.2f}L{x + s * .72:.2f},{y:.2f}L{x:.2f},{y + s:.2f}L{x - s * .72:.2f},{y:.2f}Z"
)
SUITS = [
    diamond(51.6 + i * 6.4, 54.6 + j * 5.1, 7.5 if i == j == 0 else 3.6)
    for i in range(-2, 3)
    for j in range(-4, 5)
    if (i + j) % 2 == 0
]
heart = move(
    svg("M0 46C-12 26-46 6-46-18C-46-46-10-50 0-24C10-50 46-46 46-18C46 6 12 26 0 46Z"),
    56,
    56,
    0.33,
)
icon(
    "solitaire",
    group(
        dict(translateX=9.41, translateY=8.28, scaleX=0.84, scaleY=0.84),
        tilt(
            -14,
            card(
                32,
                28,
                40,
                54,
                "#153E78",
                "#2A66B8",
                [
                    line(data(rect(35.6, 31.6, 32, 46, 2.4)), "#D6E6FA", 1.1),
                    path("".join(SUITS), "#D6E6FA"),
                ],
            ),
        )
        + tilt(
            10, card(36, 28, 40, 54, "#D3DEDB", "#FFFFFF", [fill(heart, "#D3221F")])
        ),
    ),
)
mono("solitaire", (32, 28, 40, 54, 4.5), (36, 28, 40, 54, 4.5), heart)
mono(
    "spider",
    (32, 28, 40, 54, 4.5),
    (36, 28, 40, 54, 4.5),
    move(op(legs, body, PathOp.UNION), 56, 55.5),
    move(svg(sm.MARK), 56, 55.5),
)

star = svg(
    "M"
    + "L".join(
        f"{54 + math.sin(a) * r:.2f} {55 - math.cos(a) * r:.2f}"
        for i in range(10)
        for a, r in ((math.pi * i / 5, 17 if i % 2 == 0 else 7.2),)
    )
    + "Z"
)
dot = svg("M36 52A14 14 0 1 1 64 52A14 14 0 1 1 36 52Z")
DARK = ("#46535A", "#333E44")
icon(
    "sixes",
    group(
        dict(pivotX=54, pivotY=54, scaleX=0.8, scaleY=0.8, translateY=-1),
        tilt(
            -14,
            tile(29, 31, 42, 42, DARK, DARK, "#1C2327", "#2B343A", 0.5, 2.5)
            + [fill(dot, "#F2432F")],
        )
        + tilt(
            10,
            tile(33, 32, 42, 42, DARK, DARK, "#1C2327", "#2B343A", 0.5, 2.5)
            + [fill(star, "#FFC928")],
        ),
    ),
)
mono("sixes", (29, 31, 42, 42, 5.5), (33, 32, 42, 42, 5.5), star)


def plate(cx, cy, w, sides, rim, face, sign=()):
    return tile(
        cx - w / 2, cy - w / 2, w, w, sides[0], sides[1], rim, face, 0.5, 4, 0.5
    ) + list(sign)


BLACK, WHITE = ("#39444A", "#283136"), ("#D8CFBA", "#B5AA91")
turn = lambda items: group(
    dict(
        pivotX=54, pivotY=54, scaleX=0.8, scaleY=0.8, translateX=-1.5, translateY=-1.5
    ),
    items,
)
icon(
    "reversi",
    turn(
        plate(42, 46, 42, (WHITE, BLACK), "#12181B", "#252D31")
        + plate(65, 62, 42, (BLACK, WHITE), "#DDD5C3", "#FFFDF6")
    ),
)
gap = 2.6
round_ = lambda cx, cy, r: rect(cx - r, cy - r, 2 * r, 2 * r, r)


def discs(game, back, front):
    both = op(back, front, PathOp.UNION).bounds
    k = 0.8
    icon(
        game,
        [
            fill(
                move(
                    q,
                    54 - k * (both[0] + both[2]) / 2,
                    54 - k * (both[1] + both[3]) / 2,
                    k,
                ),
                "#FFFFFF",
            )
            for q in (back, front)
        ],
        "ic_mono",
    )


discs(
    "reversi",
    op(round_(42, 46, 21), round_(65, 62, 21 + gap), PathOp.DIFFERENCE),
    op(round_(65, 62, 21), round_(65, 62, 16.5), PathOp.DIFFERENCE),
)
crown = move(
    svg("M24 66L19 36L36 48L50 27L64 48L81 36L76 66Z"), 63 - 23.5, 60 - 22.5, 0.47
)
hoop = op(round_(63, 60, 20.5), round_(63, 60, 18.8), PathOp.DIFFERENCE)
RED, IVORY = ("#8E2015", "#6B150D"), ("#BBA77E", "#9C8860")
icon(
    "checkers",
    turn(
        plate(
            43,
            45,
            44,
            (IVORY, IVORY),
            "#DCCBA2",
            "#FAF1D8",
            [
                fill(
                    op(round_(43, 45, 16), round_(43, 45, 14), PathOp.DIFFERENCE),
                    "#CDB98C",
                )
            ],
        )
        + plate(
            63,
            60,
            50,
            (RED, RED),
            "#A32A1C",
            "#D13F2C",
            [fill(hoop, "#97261A"), line(data(crown), INK, 3), fill(crown, "#FFC928")],
        )
    ),
)
discs(
    "checkers",
    op(round_(43, 45, 22), round_(63, 60, 25 + gap), PathOp.DIFFERENCE),
    op(round_(63, 60, 25), crown, PathOp.DIFFERENCE),
)


def spots(x, y, w, n, r=0.1):
    return [
        round_(x + w * (0.5 + a * 0.25), y + w * (0.5 + b * 0.25), w * r)
        for a, b in {
            2: ((-1, -1), (1, 1)),
            3: ((-1, -1), (0, 0), (1, 1)),
            4: ((-1, -1), (1, 1), (1, -1), (-1, 1)),
            5: ((-1, -1), (1, 1), (1, -1), (-1, 1), (0, 0)),
        }[n]
    ]


def bone(x, y, w, a, b):
    return (
        tile(x, y, w, w * 2, IVORY, BLACK, "#DCCBA2", "#F8EED4", 0.5, 4, 0.14)
        + [line(f"M{x + w * .16} {y + w}H{x + w * .84}", "#B39E72", 1.2)]
        + [fill(q, "#16202B") for q in spots(x, y, w, a) + spots(x, y + w, w, b)]
    )


icon(
    "dominoes",
    turn(tilt(-14, bone(31, 25, 29, 2, 4)) + tilt(10, bone(41, 25, 29, 5, 3))),
)
sign = rect(41 + 5, 54 - 1, 19, 2, 1)
for q in spots(41, 25, 29, 5, 0.105) + spots(41, 54, 29, 3, 0.105):
    sign = op(sign, q, PathOp.UNION)
mono("dominoes", (31, 25, 29, 58, 4), (41, 25, 29, 58, 4), sign)

head, ears, nose, eyes = (
    move(svg(cm.HEAD), 60, 53, 0.43),
    move(svg(cm.EARS), 60, 53, 0.43),
    move(svg(cm.NOSE), 60, 53, 0.43),
    op(round_(60 - 6.45, 53, 2.7), round_(60 + 6.45, 53, 2.7), PathOp.UNION),
)
mouth, whiskers = data(move(svg(cm.MOUTH), 60, 53, 0.43)).replace("Z", ""), data(
    move(svg(cm.WHISKERS), 60, 53, 0.43)
).replace("Z", "")
PINK, TEAL = ("#B8447C", "#8F2D5E"), ("#2F9AA3", "#1F7780")
front = [
    line(whiskers, INK, 1.1),
    line(data(head), INK, 2.6),
    fill(head, "#D97A22"),
    fill(op(move(head, -1.2, -1.2), head, PathOp.INTERSECTION), "#F9A548"),
    fill(ears, "#F7B7A5"),
    fill(eyes, INK),
    fill(
        op(round_(60 - 7.2, 52, 0.85), round_(60 + 5.7, 52, 0.85), PathOp.UNION),
        "#FFFFFF",
    ),
    fill(nose, "#C8365F"),
    line(mouth, INK, 1.2),
]
icon(
    "catdoku",
    group(
        dict(pivotX=54, pivotY=54, scaleX=0.8, scaleY=0.8, translateY=-1),
        tilt(-14, tile(29, 31, 44, 44, PINK, PINK, "#D977AC", "#F3A0CB", 0.5, 3, 0.14))
        + tilt(
            10,
            tile(37, 30, 46, 46, TEAL, TEAL, "#58BFC6", "#86DCE0", 0.5, 3, 0.14)
            + front,
        ),
    ),
)
face = op(
    op(
        move(head, 60 - 60 * 1.22, 53 - 53 * 1.22, 1.22),
        move(eyes, 60 - 60 * 1.22, 53 - 53 * 1.22, 1.22),
        PathOp.DIFFERENCE,
    ),
    move(nose, 60 - 60 * 1.22, 53 - 53 * 1.22, 1.22),
    PathOp.DIFFERENCE,
)
mono("catdoku", (29, 31, 44, 44, 6), (37, 30, 46, 46, 6), face)


def holes(x, y, far, r):
    out = round_(x - far, y - far, r)
    for a, b in ((1, -1), (-1, 1), (1, 1)):
        out = op(out, round_(x + a * far, y + b * far, r), PathOp.UNION)
    return out


def dent(p, inner, dark, sign):
    """The dent in a button's middle, lit from the upper left, and its holes."""
    hoop = op(p, inner, PathOp.DIFFERENCE)
    return [
        fill(move(hoop, 0.9, 0.9), "#66FFFFFF"),
        fill(hoop, dark),
        fill(move(sign, 0.7, 0.7), "#80FFFFFF"),
        fill(sign, INK),
    ]


NAVY = ("#1B4685", "#123263")
icon(
    "buttons",
    turn(
        tilt(
            -14,
            tile(25, 27, 40, 40, NAVY, NAVY, "#2A63B6", "#3F82DE", 0.5, 4, 0.24)
            + dent(
                rect(31, 33, 28, 28, 6),
                rect(33, 35, 24, 24, 4.5),
                "#2A63B6",
                holes(45, 47, 5, 3),
            ),
        )
        + plate(
            64,
            62,
            44,
            (("#8E2015", "#6B150D"),) * 2,
            "#BF3325",
            "#E4503C",
            dent(
                round_(64, 62, 15.5),
                round_(64, 62, 13.3),
                "#BF3325",
                holes(64, 62, 5.2, 3.1),
            ),
        )
    ),
)
discs(
    "buttons",
    op(
        turned(
            op(rect(25, 27, 40, 40, 9.6), holes(45, 47, 5.5, 3.4), PathOp.DIFFERENCE),
            -14,
        ),
        round_(64, 62, 22 + gap),
        PathOp.DIFFERENCE,
    ),
    op(round_(64, 62, 22), holes(64, 62, 6, 3.8), PathOp.DIFFERENCE),
)

# all the games together: a tile, a card and a checker
small = lambda p, x, y, k: move(p, x, y, k)
tileface = move(glyph, 0, 0)
a, b, c, d = tileface.bounds
tileface = move(tileface, 38 - (a + c) / 2 * 0.72, 44 - (b + d) / 2 * 0.72, 0.72)
ace = small(
    svg(
        "M0 -11C4 -4 11 0 11 5.5C11 10 5 11.5 2 7.5C2 11 3 13 5 14.5H-5C-3 13 -2 11 -2 7.5C-5 11.5 -11 10 -11 5.5C-11 0 -4 -4 0 -11Z"
    ),
    67,
    44,
    0.85,
)


def spun(deg, x, y, items):
    return group(dict(rotation=deg, pivotX=x, pivotY=y), items)


king = move(crown, 54 - 63 * 0.8, 73 - 60 * 0.8, 0.8)
hoop = op(round_(54, 73, 15.6), round_(54, 73, 14.2), PathOp.DIFFERENCE)
icon(
    "games",
    group(
        dict(pivotX=54, pivotY=57, scaleX=0.72, scaleY=0.72, translateY=-3),
        spun(
            8,
            67,
            46,
            card(51, 23, 32, 44, "#D3DEDB", "#FFFFFF", [fill(ace, "#16202B")]),
        )
        + spun(
            -10,
            38,
            46,
            tile(
                23,
                24,
                30,
                40,
                BONE,
                ("#2FAE57", "#1A7D3C"),
                "#DCCBA2",
                "#F6EACB",
                0.62,
                4,
            )
            + carved(tileface, 30, "#D3221F", "#1AFFFFFF", "#24060A1C"),
        )
        + plate(
            54,
            73,
            38,
            (RED, RED),
            "#A32A1C",
            "#D13F2C",
            [fill(hoop, "#97261A"), line(data(king), INK, 2.4), fill(king, "#FFC928")],
        ),
    ),
)


def spin(p, deg, x, y):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    return p.transform(c, s, -s, c, x - x * c + y * s, y - x * s - y * c)


hole, slot = round_(54, 73, 19 + gap), spin(
    rect(23 - gap, 24 - gap, 30 + 2 * gap, 40 + 2 * gap, 3.6 + gap), -10, 38, 46
)
parts = [
    op(
        op(
            spin(op(rect(51, 23, 32, 44, 3.4), ace, PathOp.DIFFERENCE), 8, 67, 46),
            slot,
            PathOp.DIFFERENCE,
        ),
        hole,
        PathOp.DIFFERENCE,
    ),
    op(
        spin(op(rect(23, 24, 30, 40, 3.6), tileface, PathOp.DIFFERENCE), -10, 38, 46),
        hole,
        PathOp.DIFFERENCE,
    ),
    op(round_(54, 73, 19), king, PathOp.DIFFERENCE),
]
icon(
    "games",
    [fill(move(q, 54 - 0.74 * 53, 54 - 0.74 * 57.5, 0.74), "#FFFFFF") for q in parts],
    "ic_mono",
)
# that app shows every game by its own icon, in its menu and next to its own
for game in (
    "mahjong",
    "solitaire",
    "spider",
    "sixes",
    "reversi",
    "checkers",
    "dominoes",
    "catdoku",
    "buttons",
):
    for kind, copy in (("ic_fg", "pic"), ("ic_mono", "mono")):
        (root / f"app/src/games/res/drawable/{copy}_{game}.xml").write_text(
            (root / f"app/src/{game}/res/drawable/{kind}.xml").read_text()
        )
    launcher = (root / "app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml").read_text()
    folder = root / "app/src/games/res/mipmap-anydpi-v26"
    folder.mkdir(exist_ok=True)
    (folder / f"ic_{game}.xml").write_text(
        launcher.replace("ic_fg", f"pic_{game}").replace("ic_mono", f"mono_{game}")
    )
