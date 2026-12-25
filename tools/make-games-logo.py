"""Draws the logo for the two games together, logo.svg in the main folder (shown in README.md): the lettering of the game logos with a tile and a card from the icons.
Only needed to change the logo (needs: pip install fonttools brotli skia-pathops)."""
import pathlib, re, runpy
root = pathlib.Path(__file__).resolve().parents[1]
words, icons = runpy.run_path(str(root / "web/shared/tools/make-logo.py")), runpy.run_path(str(root / "tools/make-icons.py"))
def svg(items):
    """The icons' Android drawing as SVG."""
    def tag(m):
        a = dict(re.findall(r'android:(\w+)="([^"]*)"', m[1])); hexa = lambda c: (("#" + c[3:], int(c[1:3], 16) / 255) if len(c) == 9 else (c, 1)); o = f'<path d="{a["pathData"]}"'
        fill, see = hexa(a.get("fillColor", "none")); o += f' fill="{fill}"' + (f' fill-opacity="{see:.2f}"' if see < 1 else "")
        if "strokeColor" in a: o += f' stroke="{a["strokeColor"]}" stroke-width="{a["strokeWidth"]}" stroke-linecap="round" stroke-linejoin="round"'
        return o + "/>"
    s = "\n".join(items); s = re.sub(r"<path ([^>]*)/>", tag, s)
    return re.sub(r'<group android:translateX="([^"]*)" android:translateY="([^"]*)">', r'<g transform="translate(\1 \2)">', s).replace("</group>", "</g>")
tile = icons["tile"](35, 28, 38, 50, icons["BONE"], ("#2FAE57", "#1A7D3C"), "#DCCBA2", "#F6EACB", .62) + icons["carved"](icons["glyph"], 38, "#D3221F", "#1AFFFFFF", "#24060A1C")
card = icons["card"](36, 28, 40, 54, "#D3DEDB", "#FFFFFF", icons["SPIDER"])
text, half, top, bottom = words["draw"]("games", "GAMES", "#0f6a4e", "#094936")  # the green of the games' background
at = lambda x, y, k, turn, items: f'<g transform="translate({x} {y}) rotate({turn}) scale({k}) translate(-56 -55)">\n{svg(items)}\n</g>'
SIDE = 442
rest = text.split("\n", 1)[1]
(root / "logo.svg").write_text(f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="{-SIDE} {top - 6:.1f} {2 * SIDE} {bottom - top + 12:.1f}" role="img" aria-label="Green Table Games">
{at(-332, -86, 3.5, -12, tile)}
{at(338, -86, 3.35, 12, card)}
{rest}
''')
