#!/bin/bash
# Checks the rules of all the games, without a device. Usage: tests/check.sh <work-folder>
# Needs Java and ANDROID_HOME; fetches a small JSON library once.
# expected.txt holds fingerprints of every board, deal and hint: if one changes, players would find a different game under the same level or day.
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd); mkdir -p "${1:?give a work folder}"; out=$(cd "$1" && pwd); src=$root/app/src
[ -f "$out/json.jar" ] || curl -sSfL -o "$out/json.jar" https://repo1.maven.org/maven2/org/json/json/20240303/json-20240303.jar
lib="$out/json.jar:$(ls -d "$ANDROID_HOME"/platforms/*/android.jar | sort | tail -1)"
rm -rf "$out/classes"; mkdir "$out/classes"
javac -nowarn -d "$out/classes" -cp "$lib" "$src"/main/java/com/greentable/app/{Chance,Store}.java "$src"/{mahjong,solitaire,spider,sixes}/java/com/greentable/*/{Rules,Save}.java "$src"/mahjong/java/com/greentable/mahjong/Slide.java "$src"/versus/java/com/greentable/versus/{Match,MatchSave}.java "$src"/{reversi,checkers,dominoes,catdoku,buttons}/java/com/greentable/*/Rules.java "$src"/buttons/java/com/greentable/buttons/Moves.java "$src"/dominoes/java/com/greentable/dominoes/Chain.java "$root"/tests/java/*.java 2> >(grep -v '^Picked up' >&2)
run() { java -cp "$out/classes:$lib" "com.greentable.$@"; }
same() { local want; want=$(sed -n "s/^$1 //p" "$root/tests/expected.txt"); [ "$(sha256sum < "$2" | cut -d' ' -f1)" = "$want" ] && echo "$1: all $(wc -l < "$2") as expected" || { echo "$1: CHANGED, see $2"; return 1; }; }
boards() { run mahjong.Boards "$2" > "$out/$1.txt"; same "$1" "$out/$1.txt"; }
slides() { run mahjong.Slides "$2" > "$out/$1.txt"; same "$1" "$out/$1.txt"; }
deals() { run spider.Deals "$root/tools/spider" "$src/spider/assets/deals.txt" > "$out/deals.txt"; same deals "$out/deals.txt"; }
jobs=(); (boards boardsEasy 0) & jobs+=($!); (boards boards 1) & jobs+=($!); (boards boardsExpert 2) & jobs+=($!); (deals) & jobs+=($!); (slides slidesEasy 0) & jobs+=($!); (slides slides 1) & jobs+=($!); (slides slidesExpert 2) & jobs+=($!); (run mahjong.MahjongSaves "$root/tests/saves/mahjong.txt") & jobs+=($!); (run spider.SpiderSaves "$root/tests/saves/spider.txt") & jobs+=($!); (run solitaire.SolitaireGames "$root/tools/solitaire" "$src/solitaire/assets/solitaire-deals.txt") & jobs+=($!); (run sixes.SixesGames) & jobs+=($!); (run reversi.ReversiGames) & jobs+=($!); (run checkers.CheckersGames) & jobs+=($!); (run dominoes.DominoGames) & jobs+=($!); (run catdoku.CatdokuBoards) & jobs+=($!); (run buttons.ButtonsLevels) & jobs+=($!)
bad=0; for j in "${jobs[@]}"; do wait "$j" || bad=1; done
[ $bad = 0 ] && echo "all passed" || { echo "FAILED"; exit 1; }
