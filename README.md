<p align="center"><img src="logo.svg" alt="Green Table Games" width="420"></p>

# Green Table Games

A collection of ad-free, non-predatory mobile games for Android, targeted at seniors, built from one project into three clearly labelled Android apps.
No ads, no account, no internet permission, no scams.

I got mad seeing my grandmother get 12 "YOUR CREDIT CARD IS BEING STOLEN AND YOU HAVE A VIRUS AND ITS EATING YOUR GOLDFISH" scam ads on a "Mahjong For Seniors" app on her Kindle Fire. I couldnt find any good alternatives, so I made some.

## The Games
- Spider Solitaire
- Mahjong
- Sixes: line up tiles by colour or shape, against the computer or each other on one device

## Where things are
- `app/src/main/`: everything the apps share: home screen, dialogs, settings, buttons, saving, sound, logo (`GameActivity`, `Store`, `Art`, `Block`, `Key`, `Sound`, `Pen`). A change here reaches them all.
- `app/src/mahjong/`: `Rules` (boards), `TileArt`, `BoardView` (the table), `Save`, `MainActivity` (screens).
- `app/src/spider/`: `Rules` (deals, moves, hints), `CardArt`, `TableView`, `Save`, `MainActivity`.
- `app/src/sixes/`: `Rules` (moves, scoring, computer players), `TileArt`, `TableView`, `Save`, `MainActivity`. Android only, no browser version.
- `app/src/*/assets/`: fonts, outlines and Spider's list of deals, made from `web/` and `fonts/` by `tools/make-assets.py`. Run it after changing those.
- `web/`: the browser versions and the logos (drawn by `web/shared/tools/make-logo.py`). `python3 build-web.py` puts each one together as a single page in `web/out/`.
- `keys/`: signing keys and their passwords. Keep this folder private and backed up. It is not in the public repository.

## Building (needs the Android SDK)
- All the apps: `./gradlew assembleRelease`
- One app: `./gradlew assembleMahjongRelease`, `./gradlew assembleSpiderRelease` or `./gradlew assembleSixesRelease`

APKs land in `app/build/outputs/apk/<game>/release/`.

The games share one version number. For each update, raise `versionCode` and `versionName` in `app/build.gradle`. An update installs over the old
version, keeping saved games, only when it is signed with that game's own key. A game whose key is
missing from `keys/` is built unsigned, and Android won't install it.

## Releasing
On GitHub, open Actions, choose Release, then Run workflow. It builds and signs the apps from `main` and publishes them as a release named
after the version in `app/build.gradle`. It refuses a version that is already released, so raise the version first.

It needs one repository secret, `SIGNING_KEYS`: the `keys/` folder packed into text. To make it, run
`tar -cz -C keys keys.properties mahjong.keystore spider.keystore sixes.keystore | base64 -w0`. Anyone who has that text can sign apps as you, so paste it only into the secret.

The app IDs, the `MainActivity` names and the save files (`game`, `spider` and `sixes`) must stay as they are, or updates lose shortcuts and progress.
Saves use the web versions' format. The save as the last web-based version left it is kept once more under `save-v2`.

## Checking
- `node tests/native.js <work-folder>`: boards, deals, hints and saves are the same as the web versions', and Sixes keeps to its rules (needs Java, Playwright and `ANDROID_HOME`).
- `python3 tests/play-mahjong.py <screenshot-folder>` and `python3 tests/play-spider.py <screenshot-folder>`: play the installed app on an emulator, upright.
- `node tests/mahjong.js [screenshot-folder]` and `node tests/spider.js [screenshot-folder]`: the browser versions.

`web/spider/deals-*.txt` lists the deals known to be winnable, each with a full solution, found by `web/spider/tools/solve.cpp`.

The icons are drawn by `tools/make-icons.py`, and `logo.svg` by `web/shared/tools/make-logo.py`.

Fonts: Atkinson Hyperlegible, plus Yuji Boku (tiles) and Lilita One (logos) as outlines, all under the SIL Open Font License (see `fonts/`).

Licence: GNU GPL 3, see `LICENSE`.
