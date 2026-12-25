"""Draws the apps' icons (res/drawable/ic_fg.xml, and ic_mono.xml for one-colour icons, which Android tints) in the games' own style: the same colours, edges, hard shadows and carving as TileArt and CardArt.
Only needed to change an icon (needs: pip install fonttools brotli skia-pathops)."""
import math, pathlib
import pathops
from pathops import Path, PathOp
from fontTools.svgLib.path import parse_path
root = pathlib.Path(__file__).resolve().parents[1]
INK, SHADOW = "#10231D", "#6B10231D"
def svg(d): p = Path(); parse_path(d, p.getPen(glyphSet=None)); return p
def move(p, dx, dy, k=1): return p.transform(k, 0, 0, k, dx, dy)
def op(a, b, how): return pathops.op(a, b, how, fix_winding=True)
def sweep(x, y, w, h, r, a, b):
    """A rounded rectangle slid diagonally from a to b: the outline of its thickness."""
    p, k, f = Path(), r * .5523, r * .29289; pen = p.getPen(glyphSet=None); g = b - a; x += a; y += a; X, Y = x + w, y + h; q = r * .2652  # q: handles of an eighth of a circle
    s = q * math.sqrt(.5); pen.moveTo((x, y + r)); pen.curveTo((x, y + r - k), (x + r - k, y), (x + r, y)); pen.lineTo((X - r, y)); pen.curveTo((X - r + q, y), (X - f - s, y + f - s), (X - f, y + f))
    pen.lineTo((X - f + g, y + f + g)); pen.curveTo((X - f + s + g, y + f + s + g), (X + g, y + r - q + g), (X + g, y + r + g)); pen.lineTo((X + g, Y - r + g)); pen.curveTo((X + g, Y - r + k + g), (X - r + k + g, Y + g), (X - r + g, Y + g))
    pen.lineTo((x + r + g, Y + g)); pen.curveTo((x + r - q + g, Y + g), (x + f + s + g, Y - f + s + g), (x + f + g, Y - f + g)); pen.lineTo((x + f, Y - f)); pen.curveTo((x + f - s, Y - f - s), (x, Y - r + q), (x, Y - r)); pen.closePath(); return p
def rect(x, y, w, h, r): return sweep(x, y, w, h, r, 0, 0)
def data(p):
    n = lambda v: f"{v:.2f}".rstrip("0").rstrip("."); o = []
    for verb, pts in p.segments:
        c = {"moveTo": "M", "lineTo": "L", "curveTo": "C", "qCurveTo": "Q", "closePath": "Z", "endPath": ""}[verb]
        if verb == "qCurveTo" and len(pts) > 2:  # TrueType style: the points between are implied
            for i in range(len(pts) - 1): e = pts[-1] if i == len(pts) - 2 else ((pts[i][0] + pts[i + 1][0]) / 2, (pts[i][1] + pts[i + 1][1]) / 2); o.append("Q" + " ".join(n(a) + "," + n(b) for a, b in (pts[i], e)))
        else: o.append(c + " ".join(n(a) + "," + n(b) for a, b in pts))
    return "".join(o)
def fill(p, color): return f'<path android:fillColor="{color}" android:pathData="{data(p)}"/>'
def line(d, color, w): return f'<path android:strokeColor="{color}" android:strokeWidth="{w}" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="{d}"/>'
def lit(x, y, w, h, r, edge, rim, face):
    """A front with one flat shade along its lower right."""
    b = rect(x, y, w, h, r); return [fill(b, rim), fill(op(rect(x - 2 * edge, y - 2 * edge, w + edge, h + edge, r), b, PathOp.INTERSECTION), face)]
def tile(x, y, w, h, near, far, rim, face, split, d=5):
    """near and far: (right wall, bottom wall) colours of the layers behind the front, which meet at split."""
    r, o = w * .12, 1.2; hull = sweep(x - o, y - o, w + 2 * o, h + 2 * o, r + o, 0, d); f = r * .29
    under = svg(f"M{x-9} {y+h-r}L{x+f} {y+h-f}L{x+w-f} {y+h-f}L{x+w-f+20} {y+h-f+20}L{x-9} {y+h+30}Z"); out = [fill(move(hull, w * .05, w * .05), SHADOW), fill(hull, INK)]
    for (a, b, (right, bottom)) in ((split * d, d, far), (0, split * d, near)): s = sweep(x, y, w, h, r, a, b); out += [fill(s, right), fill(op(s, under, PathOp.INTERSECTION), bottom)]
    return out + lit(x, y, w, h, r, w * .05, rim, face)
def carved(p, w, color, light, dark):
    cut = w * .026; return [fill(p, color)] + [fill(op(p, move(p, m * k, m * k), PathOp.DIFFERENCE), c) for m, c in ((-cut * .6, light), (cut, dark)) for k in (1, 2 / 3, 1 / 3)]
def card(x, y, w, h, rim, face, more):
    r = w * .1; o = 1.2; b = rect(x, y, w, h, r); edge = rect(x - o / 2, y - o / 2, w + o, h + o, r + o / 2)
    return [fill(move(edge, w * .045, w * .045), "#66081812"), *lit(x, y, w, h, r, w * .045, rim, face), *more, line(data(b), INK, o)]
def group(attrs, items): return ["<group " + " ".join(f'android:{k}="{v}"' for k, v in attrs.items()) + ">", *("    " + i for i in items), "</group>"]
def tilt(deg, items): return group(dict(rotation=deg, pivotX=54, pivotY=80), items)
def turned(p, deg):
    """The same turn as tilt(), made in the outline itself so outlines can be cut from each other."""
    a = math.radians(deg); c, s = math.cos(a), math.sin(a); return p.transform(c, s, -s, c, 54 - 54 * c + 80 * s, 80 - 54 * s - 80 * c)
def mono(game, back, front, sign, keep=None):
    """One flat colour: the front (x, y, w, h, r) with the sign cut out, and the back showing behind it across a gap."""
    x, y, w, h, r = front; gap = 2.6; shape = op(rect(*front), sign, PathOp.DIFFERENCE)
    if keep: shape = op(shape, keep, PathOp.UNION)
    behind = op(turned(rect(*back), -14), turned(rect(x - gap, y - gap, w + 2 * gap, h + 2 * gap, r + gap), 10), PathOp.DIFFERENCE)
    shape = turned(shape, 10); a, b = behind.bounds, shape.bounds; k = .78  # centred, since there are no thick edges to balance
    icon(game, [fill(move(q, 54 - k * (min(a[0], b[0]) + max(a[2], b[2])) / 2, 54 - k * (min(a[1], b[1]) + max(a[3], b[3])) / 2, k), "#FFFFFF") for q in (behind, shape)], "ic_mono")
def icon(game, items, name="ic_fg"):
    body = "\n".join("    " + i for i in items)
    (root / f"app/src/{game}/res/drawable/{name}.xml").write_text(f'<!-- Made by tools/make-icons.py. Stays inside the 66dp safe circle, so no launcher shape cuts it -->\n<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n{body}\n</vector>\n')

GREEN, BONE = ("#1A7D3C", "#146530"), ("#BBA77E", "#9C8860")
han = next(l.split("\t")[1] for l in (root / "app/src/mahjong/assets/outlines.txt").read_text(encoding="utf-8").splitlines() if l.startswith("中\t"))
glyph = svg(han); x0, y0, x1, y1 = glyph.bounds; k = 33 / (y1 - y0); glyph = move(glyph, 54 - (x0 + x1) / 2 * k, 53 - (y0 + y1) / 2 * k, k)
icon("mahjong", group(dict(pivotX=51.22, pivotY=57.17, scaleX=.7804, scaleY=.7804, translateX=2.78, translateY=-3.17),
    tilt(-14, tile(30, 28, 38, 50, GREEN, BONE, "#23914A", "#2FAE57", .38)) +
    tilt(10, tile(35, 28, 38, 50, BONE, ("#2FAE57", "#1A7D3C"), "#DCCBA2", "#F6EACB", .62) + carved(glyph, 38, "#D3221F", "#1AFFFFFF", "#24060A1C"))))
mono("mahjong", (30, 28, 38, 50, 5), (35, 28, 38, 50, 5), glyph)

def web(cx, cy, R):
    at = lambda k, r: (lambda a: f"{cx + math.cos(a) * r:.2f},{cy + math.sin(a) * r * 1.18:.2f}")(k * math.pi / 4 + math.pi / 8)
    return "".join(f"M{cx},{cy}L{at(i, R)}" for i in range(8)) + "".join(f"M{at(0, R * f)}" + "".join(f"Q{at(i - .5, R * f * .74)} {at(i, R * f)}" for i in range(1, 9)) for f in (.34, .64, .94))
SPIDER = group(dict(translateX=56, translateY=55.5), [
    line("M4,-6L9.5,-13L8,-20M-4,-6L-9.5,-13L-8,-20M5,-4L13,-8L15.5,-14M-5,-4L-13,-8L-15.5,-14M5,-1L13.5,2L16,9M-5,-1L-13.5,2L-16,9M4,1L10.5,9L10,18M-4,1L-10.5,9L-10,18", "#16202B", 2.7),
    '<path android:fillColor="#16202B" android:pathData="M0,-1C6,-1 9,4 9,9C9,15 5,19 0,19C-5,19 -9,15 -9,9C-9,4 -6,-1 0,-1Z"/>', '<path android:fillColor="#16202B" android:pathData="M-6,-5A6,6 0 1 1 6,-5A6,6 0 1 1 -6,-5Z"/>',
    '<path android:fillColor="#D3221F" android:pathData="M0,3.5L4,9L0,14.5L-4,9Z"/>', '<path android:fillColor="#FFFFFF" android:pathData="M-3.9,-7A1.5,1.5 0 1 1 -0.9,-7A1.5,1.5 0 1 1 -3.9,-7ZM0.9,-7A1.5,1.5 0 1 1 3.9,-7A1.5,1.5 0 1 1 0.9,-7Z"/>'])
icon("spider", group(dict(translateX=9.41, translateY=8.28, scaleX=.84, scaleY=.84),
    tilt(-14, card(32, 28, 40, 54, "#8F1F12", "#C8321F", [line(data(rect(35.6, 31.6, 32, 46, 2.4)), "#F7D9B8", 1.1), line(web(51.6, 54.6, 14.4), "#F7D9B8", .9)])) +
    tilt(10, card(36, 28, 40, 54, "#D3DEDB", "#FFFFFF", SPIDER))))
legs = svg("M4,-6L9.5,-13L8,-20M-4,-6L-9.5,-13L-8,-20M5,-4L13,-8L15.5,-14M-5,-4L-13,-8L-15.5,-14M5,-1L13.5,2L16,9M-5,-1L-13.5,2L-16,9M4,1L10.5,9L10,18M-4,1L-10.5,9L-10,18"); legs.stroke(2.9, pathops.LineCap.ROUND_CAP, pathops.LineJoin.ROUND_JOIN, 4); legs.convertConicsToQuads(.02)
body = op(svg("M0,-1C6,-1 9,4 9,9C9,15 5,19 0,19C-5,19 -9,15 -9,9C-9,4 -6,-1 0,-1Z"), svg("M-6,-5A6,6 0 1 1 6,-5A6,6 0 1 1 -6,-5Z"), PathOp.UNION)
mono("spider", (32, 28, 40, 54, 4.5), (36, 28, 40, 54, 4.5), move(op(legs, body, PathOp.UNION), 56, 55.5), move(svg("M0,3.5L4,9L0,14.5L-4,9Z"), 56, 55.5))

star = svg("M" + "L".join(f"{54 + math.sin(a) * r:.2f} {55 - math.cos(a) * r:.2f}" for i in range(10) for a, r in ((math.pi * i / 5, 17 if i % 2 == 0 else 7.2),)) + "Z")
dot = svg("M36 52A14 14 0 1 1 64 52A14 14 0 1 1 36 52Z")
DARK = ("#46535A", "#333E44")
icon("sixes", group(dict(pivotX=54, pivotY=54, scaleX=.8, scaleY=.8, translateY=-1),
    tilt(-14, tile(29, 31, 42, 42, DARK, DARK, "#1C2327", "#2B343A", .5, 2.5) + [fill(dot, "#F2432F")]) +
    tilt(10, tile(33, 32, 42, 42, DARK, DARK, "#1C2327", "#2B343A", .5, 2.5) + [fill(star, "#FFC928")])))
mono("sixes", (29, 31, 42, 42, 5.5), (33, 32, 42, 42, 5.5), star)
