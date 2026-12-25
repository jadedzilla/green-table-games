"""Makes the apps' data files from fonts/ and web/, so both versions look and deal the same.
Only needed after changing a font, a logo, the Chinese characters or Spider's deals (needs: pip install fonttools brotli)."""
import json, pathlib, re
from fontTools.ttLib import TTFont
root = pathlib.Path(__file__).resolve().parents[1]
for w, n in ((400, "regular"), (700, "bold")):
    f = TTFont(root / f"fonts/atkinson-hyperlegible-latin-{w}-normal.woff2"); f.flavor = None; f.save(root / f"app/src/main/assets/{n}.ttf")
def outlines(game, names, more=()):
    logo = list(dict.fromkeys(re.findall(r'<path [^>]*?\bd="([^"]*)"', (root / f"web/{game}/logo.svg").read_text())))  # the wall is drawn twice
    assert len(logo) == len(names) and all(d[0] == "M" for d in logo)
    rows = [f"{k}\t{v}" for k, v in more] + [f"logo-{k}\t{v}" for k, v in zip(names, logo)]
    out = root / f"app/src/{game}/assets"; out.mkdir(parents=True, exist_ok=True); (out / "outlines.txt").write_text("\n".join(rows) + "\n"); print(game, len(rows), "outlines")
han = json.loads(re.search(r"const HAN=(\{.*?\});\n", (root / "web/mahjong/game.js").read_text())[1])
outlines("mahjong", ("word", "ink", "wall", "lit", "tails", "folds", "band", "text"), han.items())
outlines("spider", ("word", "ink", "wall", "lit", "legs", "mark", "tails", "folds", "band", "text"))
outlines("sixes", ("word", "ink", "wall", "lit", "star", "tails", "folds", "band", "text"))
# only the numbers of the deals: the solutions stay out of the app
deals = [" ".join([str(k)] + [l.split()[0] for l in (root / f"web/spider/deals-{k}.txt").read_text().splitlines() if l]) for k in (1, 2, 4)]
(root / "app/src/spider/assets/deals.txt").write_text("\n".join(deals) + "\n")
