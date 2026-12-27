"""Makes the apps' data files from fonts/, art/, tools/solitaire/ and tools/spider/.
Only needed after changing a font, a logo, the Chinese characters or the card games' deals (needs: pip install fonttools brotli).
"""

import json, pathlib, re
import catmark
from fontTools.ttLib import TTFont

root = pathlib.Path(__file__).resolve().parents[1]
for w, n in ((400, "regular"), (700, "bold")):
    f = TTFont(root / f"fonts/atkinson-hyperlegible-latin-{w}-normal.woff2")
    f.flavor = None
    f.save(root / f"app/src/main/assets/{n}.ttf")


def outlines(game, names, more=()):
    logo = list(
        dict.fromkeys(
            re.findall(
                r'<path [^>]*?\bd="([^"]*)"',
                (
                    root / ("logo.svg" if game == "games" else f"art/{game}.svg")
                ).read_text(),
            )
        )
    )  # the wall is drawn twice
    assert len(logo) == len(names) and all(d[0] == "M" for d in logo)
    rows = [f"{k}\t{v}" for k, v in more] + [
        f"{game}-{k}\t{v}" for k, v in zip(names, logo)
    ]
    out = root / f"app/src/{game}/assets"
    out.mkdir(parents=True, exist_ok=True)
    (out / f"{game}.txt").write_text("\n".join(rows) + "\n")
    print(game, len(rows), "outlines")


han = json.loads((root / "fonts/tile-characters.json").read_text(encoding="utf-8"))
outlines(
    "mahjong",
    ("word", "ink", "wall", "lit", "tails", "folds", "band", "text"),
    han.items(),
)
outlines(
    "spider",
    (
        "word",
        "ink",
        "wall",
        "lit",
        "legs",
        "body",
        "head",
        "mark",
        "tails",
        "folds",
        "band",
        "text",
    ),
)
outlines(
    "solitaire", ("word", "ink", "wall", "lit", "ace", "tails", "folds", "band", "text")
)
outlines(
    "sixes", ("word", "ink", "wall", "lit", "star", "tails", "folds", "band", "text")
)
outlines("reversi", ("word", "ink", "wall", "lit", "tails", "folds", "band", "text"))
outlines("checkers", ("word", "ink", "wall", "lit", "tails", "folds", "band", "text"))
outlines(
    "dominoes", ("word", "ink", "wall", "lit", "dot", "tails", "folds", "band", "text")
)
outlines(
    "catdoku",
    (
        "word",
        "ink",
        "wall",
        "lit",
        "ears",
        "eyes",
        "shine",
        "nose",
        "mouth",
        "tails",
        "folds",
        "band",
        "text",
    ),
    catmark.PARTS,
)
outlines(
    "buttons",
    ("word", "ink", "wall", "lit", "ring", "holes", "tails", "folds", "band", "text"),
)
outlines("games", ("word", "ink", "wall", "lit", "tails", "folds", "band", "text"))
# only the numbers of the deals: the solutions stay out of the app
for game, kinds, name in (
    ("spider", (1, 2, 4), "deals"),
    ("solitaire", (1, 3), "solitaire-deals"),
):
    deals = [
        " ".join(
            [str(k)]
            + [
                l.split()[0]
                for l in (root / f"tools/{game}/deals-{k}.txt").read_text().splitlines()
                if l
            ]
        )
        for k in kinds
    ]
    (root / f"app/src/{game}/assets/{name}.txt").write_text("\n".join(deals) + "\n")
