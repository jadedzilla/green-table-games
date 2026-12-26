"""Plays Green Table Mahjong. Usage: python3 play-mahjong.py <screenshot-dir>. Clears the app's progress first."""

import random, time
from emulator import *

app = App("com.greentable.mahjong", "game")
save = app.save


def links(T):
    U, L, R = [], [], []
    for i, a in enumerate(T):
        n = [(j, b) for j, b in enumerate(T) if j != i and abs(a[1] - b[1]) < 2]
        U.append([j for j, b in n if b[2] > a[2] and abs(b[0] - a[0]) < 2])
        L.append([j for j, b in n if b[2] == a[2] and -3 < b[0] - a[0] <= -2])
        R.append([j for j, b in n if b[2] == a[2] and 2 <= b[0] - a[0] < 3])
    return U, L, R


def solve(T):
    U, L, R = links(T)
    live0 = {i for i, t in enumerate(T) if t[4]}
    for _ in range(20000):
        live = set(live0)
        out = []
        while live:
            f = {}
            for i in live:
                if not any(j in live for j in U[i]) and not (
                    any(j in live for j in L[i]) and any(j in live for j in R[i])
                ):
                    f.setdefault(T[i][3], []).append(i)
            p = [v for v in f.values() if len(v) > 1]
            if not p:
                break
            a, b = random.sample(random.choice(p), 2)
            out.append((a, b))
            live -= {a, b}
        if not live:
            return out


def spots(T, b, dp):  # the same sizing as BoardView.fit
    w, h = b[2] - b[0], b[3] - b[1]
    m = (5 if w < 600 * dp else 12) * dp
    k = 0.15
    X = [t[0] / 2 - t[2] * k for t in T]
    Y = [t[1] / 2 * 4 / 3 - t[2] * k for t in T]
    bw, bh = max(X) - min(X) + 1 + k, max(Y) - min(Y) + 4 / 3 + k
    W = int(min((w - 2 * m) / bw, (h - 2 * m) / bh, 125 * dp))
    return [
        (
            b[0] + (w - bw * W) / 2 + (x - min(X)) * W + W / 2,
            b[1] + (h - bh * W) / 2 + (y - min(Y)) * W + W * 2 / 3,
        )
        for x, y in zip(X, Y)
    ]


def left(u):
    return next((int(t.split()[0]) for t, b, a in u if t.endswith("tiles left")), None)


sh(f"pm clear {app.id}; logcat -c")
app.start()
ok(wait("Play level 1", 90), "opens on the home screen")
shot("1-home")
click("Play level 1")
ok(wait("How to play"), "first game explains the rules")
shot("2-how")
click("Got it")
u = ui()
shot("3-board")
T = save()["games"]["level"]["tiles"]
ok(left(u) == len(T), "tile count shown")
click("Hint", u)
shot("4-hint")
plan = solve(T)
S = spots(T, find("Mahjong board", u), dp())
U, L, R = links(T)
shut = next(i for i in range(len(T)) if U[i])
a, b = plan[0]
press(*S[shut])
press(*S[a])
time.sleep(1.5)
shot("5-selected")
press(*S[b])
time.sleep(2.5)
u = ui()
ok(left(u) == len(T) - 2, "a pair clears")
click("Undo", u)
u = ui()
ok(left(u) == len(T), "undo brings it back")
click("Shuffle", u)
shot("6-shuffled")
u = ui()
G = save()["games"]["level"]
ok(
    sorted(t[3] for t in G["tiles"]) == sorted(t[3] for t in T) and len(G["undo"]) == 1,
    "shuffle keeps the same tiles",
)
click("Undo", u)
ok(save()["games"]["level"]["tiles"] == T, "undo restores the board after a shuffle")
press(*S[a])
press(*S[b])
time.sleep(2)
app.start()
ok(wait("Continue level 1", 90), "progress survives closing the app")
click("Continue level 1")
ok(left(ui()) == len(T) - 2, "same board after reopening")
for a, b in plan[1:]:
    press(*S[a])
    press(*S[b])
ok(wait("Level 1 cleared"), "clearing the board wins")
shot("7-win")
ok(save()["level"] == 2, "moves on to level 2")
click("Play level 2")
shot("8-level2")
click("Game menu")
shot("9-paused")
click("Settings")
shot("10-settings")
click("Numbers on tiles off")
click("Wood")
u = ui()
shot("11-wood")
ok(
    find("Numbers on tiles on", u) and save()["look"] == "brown",
    "settings change and are saved",
)
click("Done", u)
shot("12-wood-board")
sh("input keyevent 4")
time.sleep(2.5)
ok(wait("Daily puzzle"), "back returns home")
shot("13-wood-home")
click("Daily puzzle")
shot("14-daily")
sh("input keyevent 4")
time.sleep(2)
ok(wait("Settings"), "back again returns home")
done(app)
