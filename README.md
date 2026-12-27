<p align="center"><img src="logo.svg" alt="Green Table Games" width="420"></p>

# Green Table Games

A collection of ad-free, non-predatory mobile games for Android, targeted at seniors, built from one project into clearly labelled Android apps: one for each game, and one with all of them.
No ads, no account, no internet permission, no scams.

I got mad seeing my grandmother get 12 "YOUR CREDIT CARD IS BEING STOLEN AND YOU HAVE A VIRUS AND ITS EATING YOUR GOLDFISH" scam ads on a "Mahjong For Seniors" app on her Kindle Fire. I couldnt find any good alternatives, so I made some.

## The Games
- Solitaire: the classic one, drawing one card or three
- Spider: solitaire with two packs
- Mahjong: Classic, with stacked tiles, or Slide, where tiles slide on a flat board to meet their match. Each comes in Easy, Normal and Expert
- Sixes: line up tiles by color or shape, against the computer or each other on one device
- Dominoes, for two to four players
- Checkers
- Reversi
- Catdoku: find every cat its place, one to a row, a column and a color
- Buttons: line up three or more sewing buttons to sew a quilt, over 300 levels
- Green Table Games: all of these in one app, with a menu, and an icon for each game that can be turned off

## Where things are
- `app/src/main/`: everything the apps share: home screen, dialogs, settings, buttons, saving, sound, logo (`Screen`, `GameActivity`, `Store`, `Art`, `Block`, `Key`, `Sound`, `Pen`). A change here reaches them all.
- `app/src/mahjong/`: `Rules` (stacked boards), `Slide` (the sliding game's rules and boards), `TileArt`, `BoardView` and `SlideView` (their tables), `Table` (what those share), `Save`, `MainActivity` (screens).
- `app/src/solitaire/`, `app/src/spider/`: `Rules` (deals, moves, hints), `TableView`, `Save`, `MainActivity`.
- `app/src/cards/`: what those two share: the cards (`CardArt`) and the fireworks for a win (`Fireworks`).
- `app/src/sixes/`: `Rules` (moves, scoring, computer players), `TileArt`, `TableView`, `Save`, `MainActivity`.
- `app/src/versus/`: what Sixes, Reversi, Checkers and Dominoes share: choosing players (`PlayersActivity`), and for the last three also turns, the computer's moves, how a game ends (`MatchActivity`, `Match`, `MatchSave`) and a board of squares (`BoardView`).
- `app/src/reversi/`, `app/src/checkers/`: `Rules` (moves, computer player), `Board`, `MainActivity`.
- `app/src/dominoes/`: `Rules`, `Chain` (how the line folds), `TileArt`, `TableView`, `MainActivity`.
- `app/src/catdoku/`: `Rules` (making boards, hints), `CatArt`, `BoardView`, `Save`, `MainActivity`.
- `app/src/buttons/`: `Rules` (moves, levels, hints), `Moves` (how many each level allows, made by `tests/java/ButtonsLevels.java`), `ButtonArt`, `BoardView`, `Save`, `MainActivity`.
- `app/src/games/`: Green Table Games. Only its menu is here (`MainActivity`, `Box`); the games themselves come from the folders above. It keeps its own saved games, apart from the separate apps.
- `app/src/*/assets/`: fonts, outlines and the card games' lists of deals, made from `fonts/`, `art/`, `tools/solitaire/` and `tools/spider/` by `tools/make-assets.py`. Run it after changing those.
- `art/`: the games' logos, drawn by `tools/make-logo.py`.
- `tools/solitaire/`, `tools/spider/`: the deals known to be winnable, each with a full solution, and the solvers that found them.
- `keys/`: signing keys and their passwords. Keep this folder private and backed up. It is not in the public repository.

## Building (needs the Android SDK)
- All the apps: `./gradlew assembleRelease`
- One app: `./gradlew assembleMahjongRelease`, and the same with `Solitaire`, `Spider`, `Sixes`, `Dominoes`, `Checkers`, `Reversi`, `Catdoku`, `Buttons` or `Games`

APKs land in `app/build/outputs/apk/<game>/release/`.

The games share one version number. For each update, raise `versionCode` and `versionName` in `app/build.gradle`. An update installs over the old
version, keeping saved games, only when it is signed with that game's own key. A game whose key is
missing from `keys/` is built unsigned, and Android won't install it.

## Releasing
On GitHub, open Actions, choose Release, then Run workflow. It builds and signs the apps from `main` and publishes them as a release named
after the version in `app/build.gradle`. It refuses a version that is already released, so raise the version first.
The notes end with an [Obtainium](https://github.com/ImranR98/Obtainium) link for each app, made by `tools/obtainium-links.py`. Add new games to its list, or the release stops.

It needs two repository secrets, as one holds at most 48 KB. Each is a part of the `keys/` folder packed into text:
- `SIGNING_KEYS`: `keys.properties` and the keys of the first nine apps. It stays as it is.
- `SIGNING_KEYS_2`: the keys of newer games, now Buttons, and `more.properties` with only their lines of `keys.properties`. To make it, run
`(cd keys && grep '^buttons\.' keys.properties > more.properties && tar -cz more.properties buttons.keystore) | base64 -w0`. For another new game, add its lines and its keystore too.

Anyone who has these texts can sign apps as you, so paste them only into the secrets.

The app IDs, the `MainActivity` names and the save files (`game` for Mahjong, and otherwise the name of the app) must stay as they are, or updates lose shortcuts and progress.
Saves use the format of the web-based versions from before 1.0. The save as the last of those left it is kept once more under `save-v2`.

## Checking
- `tests/check.sh <work-folder>`: levels, daily games and hints haven't changed, old saves still open, every Solitaire deal can be won, the games between players keep to their rules, and Catdoku's boards have one answer each, every Buttons level can be done (needs Java and `ANDROID_HOME`).
- `python3 tests/play-mahjong.py <screenshot-folder>` and `python3 tests/play-spider.py <screenshot-folder>`: play the installed app on an emulator, upright.

The icons are drawn by `tools/make-icons.py`, and `logo.svg` by `tools/make-logo.py`.

Fonts: Atkinson Hyperlegible, plus Yuji Boku (tiles) and Lilita One (logos) as outlines, all under the SIL Open Font License (see `fonts/`).

The tables' felt and wood are made by `tools/make-tables.py` from [Caban](https://polyhaven.com/a/caban) and [Walnut Veneer 02](https://polyhaven.com/a/walnut_veneer_02) by Poly Haven (CC0).

Licence: GNU GPL 3, see `LICENSE`.
