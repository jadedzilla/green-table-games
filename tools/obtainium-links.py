#!/usr/bin/env python3
"""Prints the Obtainium links for the release notes: tools/obtainium-links.py <folder with the APKs>

Every app is in the same release, so each link carries a filter that lets only its own APK through.
Stops with an error if a filter doesn't fit exactly one APK, or an APK has no link.
"""

import json, pathlib, re, sys
from urllib.parse import quote

REPO = "jadedzilla/green-table-games"
APPS = {
    "Games": "Green Table Games",
    "Mahjong": "Mahjong",
    "Solitaire": "Solitaire",
    "Spider": "Spider",
    "Sixes": "Sixes",
    "Dominoes": "Dominoes",
    "Checkers": "Checkers",
    "Reversi": "Reversi",
    "Catdoku": "Catdoku",
    "Buttons": "Buttons",
}


def link(game, name):
    # No + or % in the filter: the page that opens Obtainium decodes the address twice
    app = {
        "id": f"com.greentable.{game.lower()}",
        "url": f"https://github.com/{REPO}",
        "author": REPO.split("/")[0],
        "name": name,
        "additionalSettings": json.dumps({"apkFilterRegEx": only(game)}),
    }
    return "https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/" + quote(
        json.dumps(app, separators=(",", ":")), safe=""
    )


def only(game):
    return f"^GreenTable{game}-[0-9][0-9.]*[.]apk$"


apks = sorted(p.name for p in pathlib.Path(sys.argv[1]).glob("*.apk"))
left = set(apks)
for game in APPS:
    fits = [a for a in apks if re.search(only(game), a)]
    if len(fits) != 1:
        sys.exit(f'The filter for {game} fits {fits or "nothing"}')
    left.discard(fits[0])
if left:
    sys.exit(f"No link for {sorted(left)}")

print("### Get updates with Obtainium\n")
print(
    "Open a link on your phone or tablet to add that app to [Obtainium](https://github.com/ImranR98/Obtainium). Each one downloads and updates only its own app.\n"
)
for game, name in APPS.items():
    print(f"- [{name}]({link(game, name)})")
