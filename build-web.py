"""Builds each game's single-page app: web/shared + web/<game> + fonts -> web/out/<game>.html. For the browser; the Android apps don't use it"""
import base64, json, pathlib, re
root = pathlib.Path(__file__).resolve().parent
web = root / "web"

def font(weight):
    data = base64.b64encode((root / f"fonts/atkinson-hyperlegible-latin-{weight}-normal.woff2").read_bytes()).decode()
    return f"@font-face{{font-family:Atk;font-weight:{weight};src:url(data:font/woff2;base64,{data}) format('woff2')}}"

def build(game):
    read = lambda path: (web / path).read_text(encoding="utf-8")
    # parts.html: a "<!-- NAME -->" line, then what goes in that place in shell.html
    bits = re.split(r"<!-- ([A-Z]+) -->\n", read(f"{game}/parts.html"))[1:]
    parts = {k: v.strip() for k, v in zip(bits[::2], bits[1::2])}
    parts["ID"] = game
    parts["LOGO"] = read(f"{game}/logo.svg").strip()
    parts["CSS"] = (read("shared/style.css") + read(f"{game}/style.css")).replace("/*FONTS*/", font(400) + "\n" + font(700))
    parts["JS"] = "\n".join(read(p) for p in ("shared/core.js", f"{game}/game.js", "shared/boot.js"))
    if game == "spider":  # only deals the solver has won are offered
        deals = {k: [int(line.split()[0]) for line in read(f"spider/deals-{k}.txt").splitlines() if line] for k in (1, 2, 4)}
        table = "{" + ",".join(f"{k}:{json.dumps(v, separators=(',', ':'))}" for k, v in deals.items()) + "}"
        parts["JS"], n = re.subn(r"/\*SEEDS\*/.*?/\*END\*/", lambda _: table, parts["JS"])
        assert n == 1
    page = read("shared/shell.html")
    for _ in range(2):  # twice, because the parts use @@ID@@ too
        page = re.sub(r"@@([A-Z]+)@@", lambda m: parts[m[1]], page)
    out = web / "out" / f"{game}.html"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(page, encoding="utf-8")
    print(f"{game}: {len(page) // 1024} KB")

for game in ("mahjong", "spider"):
    build(game)
