"""Draws each game's logo into web/<game>/logo.svg, and the one for both games into logo.svg in the main folder. Only needed to change a logo (needs: pip install fonttools brotli).
Letters are Lilita One outlines, built like the game pieces: white face, coloured thickness, one ink line outside."""
import math, pathlib
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.pens.boundsPen import BoundsPen
root = pathlib.Path(__file__).resolve().parents[3]
font = TTFont(root / "fonts/lilita-one-latin-400-normal.woff2"); gs = font.getGlyphSet(); cmap = font.getBestCmap()
INK, GOLD = "#10231d", "#f0b93a"
def bounds(ch):
    p = BoundsPen(gs); gs[cmap[ord(ch)]].draw(p); return p.bounds
CAP = bounds("H")[3]
n = lambda v: f"{v:.1f}".rstrip("0").rstrip(".")
def glyph(ch, size, x, y, deg):          # x, y = middle of the letter's foot
    k = size / CAP; b = bounds(ch); mid = (b[0] + b[2]) / 2; a = math.radians(deg); c, s = math.cos(a) * k, math.sin(a) * k
    pen = SVGPathPen(gs, ntos=n); gs[cmap[ord(ch)]].draw(TransformPen(pen, (c, s, s, -c, x - mid * c, y - mid * s))); return pen.getCommands()
width = lambda ch, size: (bounds(ch)[2] - bounds(ch)[0]) * size / CAP
def circle(x, y, r): return f"M{n(x-r)} {n(y)}A{n(r)} {n(r)} 0 1 1 {n(x+r)} {n(y)}A{n(r)} {n(r)} 0 1 1 {n(x-r)} {n(y)}Z"

def logo(game, word, side, under):
    H, GAP, BEND, TURN = 118, 7, 16, 4.5
    round_ = {"mahjong": "O"}.get(game)
    ws = [H * 1.06 if ch == round_ else 54 if (game, ch) == ("spider", "I") else width(ch, H) for ch in word]
    total = sum(ws) + GAP * (len(ws) - 1); x = -total / 2; paths = []; art = ""
    for ch, w in zip(word, ws):
        cx = x + w / 2; u = cx / (total / 2); y = BEND * u * u; deg = TURN * u; x += w + GAP
        up = lambda h: (cx + h * math.sin(math.radians(deg)), y - h * math.cos(math.radians(deg)))
        if ch == round_:                  # the one-dot tile
            px, py = up(H / 2); r = H * .53; paths.append(circle(px, py, r))
            art += f'<g transform="translate({n(px)} {n(py)})"><circle r="{n(r*.76)}" fill="none" stroke="#14803c" stroke-width="{n(r*.15)}"/>'
            art += "".join(f'<ellipse cy="{n(-r*.5)}" rx="{n(r*.085)}" ry="{n(r*.135)}" fill="#1f3f94" transform="rotate({i*36})"/>' for i in range(10))
            art += f'<circle r="{n(r*.25)}" fill="#d3221f"/></g>'
        elif (game, ch) == ("spider", "I"):  # a spider for the dot
            paths.append(glyph("I", H * .5, cx, y, deg)); px, py = up(H * .81); r = 32; paths.append(circle(px, py, r))
            legs = "".join(f"M{s*5} {a}Q{s*b} {c} {s*d} {e}" for s in (-1, 1) for a, b, c, d, e in ((-4, 13, -20, 15, -21), (-1, 18, -13, 23, -9), (3, 18, 2, 23, 10), (6, 13, 9, 14, 21)))
            art += f'<g transform="translate({n(px)} {n(py)})"><path d="{legs}" fill="none" stroke="{INK}" stroke-width="3.2" stroke-linecap="round" stroke-linejoin="round"/><ellipse cy="6" rx="9" ry="11" fill="{INK}"/><circle cy="-8" r="6.5" fill="{INK}"/><path d="M-4 2H4L-4 11H4Z" fill="#d3221f"/></g>'
        else: paths.append(glyph(ch, H, cx, y, deg))
    D, O = 13, 7                          # thickness, ink width
    d = "".join(paths); use = lambda k, extra: f'<use href="#lw" x="{n(k)}" y="{n(k)}" {extra}/>'
    N = 45 if game == "games" else 9; steps = [D * i / N for i in range(N, -1, -1)]  # more slices for the one shown large
    ink = "".join(use(k, "") for k in steps); wall = "".join(use(k, "") for k in steps)
    # ribbon: follows the same bend, with folded tails behind
    R = 215 if game == "mahjong" else 178; y0 = -H - 75; h = 46; bend = lambda x: BEND * 1.6 * (x / R) ** 2
    arc = lambda y, a, b: f"M{a} {n(y+bend(a))}Q{(a+b)/2} {n(y-bend(R))} {b} {n(y+bend(b))}"
    band = f"{arc(y0,-R,R)}L{R} {n(y0+h+bend(R))}Q0 {n(y0+h-bend(R))} {-R} {n(y0+h+bend(R))}Z"
    tail = lambda s: f"M{s*(R-26)} {n(y0+16+bend(R))}L{s*(R+38)} {n(y0+24+bend(R))}L{s*(R+22)} {n(y0+24+h/2+bend(R))}L{s*(R+38)} {n(y0+24+h+bend(R))}L{s*(R-26)} {n(y0+14+h+bend(R))}Z"
    fold = lambda s: f"M{s*R} {n(y0+h+bend(R))}L{s*(R-26)} {n(y0+h+bend(R)-3)}L{s*(R-26)} {n(y0+14+h+bend(R))}Z"
    text = "GREEN TABLE"; T = 30 if game == "mahjong" else 27; tw = [14 if c == " " else width(c, T) for c in text]; tt = sum(tw) + 4.5 * (len(text) - 1); x = -tt / 2; small = ""
    for ch, w in zip(text, tw):
        c = x + w / 2; x += w + 4.5
        if ch != " ": small += glyph(ch, T, c, y0 + h / 2 + T / 2 + bend(c), math.degrees(math.atan(2 * BEND * 1.6 * c / R ** 2)))
    half = max(total / 2, R + 38) + O + D + 9
    top = y0 - bend(R) - 4; bottom = BEND + D + O + 3
    sides = "".join(f'<use href="#lw" x="{n(k)}" y="{n(k-2.5)}"/>' for k in steps if k > 2.6); more = ""
    body = f'<g fill="{under}">{wall}</g><g fill="{side}">{sides}</g>'
    if game == "games":                   # the icons' green fade (ic_bg.xml), stretched once across the whole word
        box = f'x="{n(-half)}" y="{n(-H-20)}" width="{n(2*half)}" height="{n(H+20+bottom)}"'
        more = f'<radialGradient id="lg" gradientUnits="userSpaceOnUse" cx="0" cy="0" r="1" gradientTransform="translate(0 {n(-H*.62)}) scale({n(half*1.12)} {n(H*1.5)})"><stop stop-color="#1fa277"/><stop offset=".5" stop-color="#0f6a4e"/><stop offset="1" stop-color="#042a1e"/></radialGradient><clipPath id="lu">{wall}</clipPath><clipPath id="ls">{sides}</clipPath>'
        body = f'<g clip-path="url(#lu)"><rect {box} fill="url(#lg)"/><rect {box} fill="{INK}" opacity=".45"/></g><rect {box} fill="url(#lg)" clip-path="url(#ls)"/>'
    front = '<use href="#lw" fill="#d3dedb"/><g clip-path="url(#lc)"><use href="#lw" x="-3.5" y="-3.5" fill="#fff"/></g>'
    if game == "games": front = '<use href="#lw" fill="#d3dedb"/><g clip-path="url(#lc)"><use href="#lw" x="-1.9" y="-1.9" fill="#fff" stroke="#d3dedb" stroke-width="3.8" stroke-linejoin="round"/></g>'  # shade that follows the outline: widest at the lower right, none at the upper left
    rays = ""
    if game == "games":                   # faint, soft rays on the ribbon, from its middle, closer together towards the ends as it is so wide
        c = y0 + h / 2 - bend(R) * .1; far = R * 1.3; K = 24; spot = lambda i: f"{n(far * math.sin(i * math.pi / K))} {n(c - far * .36 * math.cos(i * math.pi / K))}"
        fan = "".join(f"M0 {n(c)}L{spot(2*i-.5)} {spot(2*i+.5)}Z" for i in range(K))
        more += f'<clipPath id="lb"><path d="{band}"/></clipPath><filter id="lf" x="-10%" y="-10%" width="120%" height="120%"><feGaussianBlur stdDeviation="2.2"/></filter>'
        rays = f'<g clip-path="url(#lb)"><path d="{fan}" fill="#fbd97c" opacity=".8" filter="url(#lf)"/></g><path d="{band}" fill="none" stroke="{INK}" stroke-width="5" stroke-linejoin="round"/>\n'
    svg = f'''<svg {'xmlns="http://www.w3.org/2000/svg"' if game == "games" else 'id="logo"'} viewBox="{n(-half)} {n(top)} {n(2*half)} {n(bottom-top)}" role="img" aria-label="Green Table {word.title()}">
<defs><path id="lw" d="{d}"/><clipPath id="lc"><use href="#lw"/></clipPath>{more}</defs>
<g fill="{INK}" stroke="{INK}" stroke-width="{2*O}" stroke-linejoin="round">{ink}</g>
{body}
{front}
{art}
<g stroke="{INK}" stroke-width="5" stroke-linejoin="round"><path d="{tail(-1)}{tail(1)}" fill="#cf8f1d"/><path d="{fold(-1)}{fold(1)}" fill="#7d4f0c"/><path d="{band}" fill="{GOLD}"/></g>
{rays}<path d="{small}" fill="{INK}"/>
</svg>'''
    (root / ("logo.svg" if game == "games" else f"web/{game}/logo.svg")).write_text(svg + "\n"); print(game, len(svg), "bytes", n(2*half), "x", n(bottom-top))
logo("mahjong", "MAHJONG", "#2fae57", "#1a7d3c")
logo("spider", "SPIDER", "#d8402c", "#8f1f12")
logo("games", "GAMES", None, None)
