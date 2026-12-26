"""Plays Green Table Spider. Usage: python3 play-spider.py <screenshot-dir>. Clears the app's progress first."""

import pathlib, time
from emulator import *

app = App("com.greentable.spider", "spider")
save = app.save


class Game:  # the rules again, in short, to know where every card is
    def __init__(s, g):
        s.cols = [[list(c) for c in p] for p in g["cols"]]
        s.stock = [list(p) for p in g["stock"]]
        s.done = 0

    def run(s, c):
        n = min(1, len(c))
        while (
            0 < n < len(c)
            and c[-n - 1][2]
            and c[-n - 1][1] == c[-n][1]
            and c[-n - 1][0] == c[-n][0] + 1
        ):
            n += 1
        return n

    def sweep(s, i):
        if s.run(s.cols[i]) == 13:
            del s.cols[i][-13:]
            s.done += 1
            s.up(i)

    def up(s, i):
        if s.cols[i]:
            s.cols[i][-1][2] = 1

    def move(s, f, t, n):
        s.cols[t] += s.cols[f][-n:]
        del s.cols[f][-n:]
        s.sweep(t)
        s.up(f)

    def deal(s):
        for i, c in enumerate(s.stock.pop()):
            s.cols[i].append([c[0], c[1], 1, c[3]])
        for i in range(10):
            s.sweep(i)


class Table:  # the same sizing as TableView
    def __init__(s, u, d):
        s.d = d
        tool, home, w = find("Undo", u), find("Home", u), find("Card table", u)[2]
        # upright: the stage lies between the top bar and the rack, which is 10% of the height, above the buttons
        h = find("Card table", u)[3]
        rack = max(56, min(h / d * 0.1, 140)) * d
        s.top = home[3] + 8 * d
        s.bottom = tool[1] - 10 * d - rack
        s.w = w
        m = 12 * d if w >= 600 * d else 4 * d
        s.W = int(min((w - 2 * m) / 10.63, (s.bottom - s.top) / 4.6, 130 * d))
        s.H = s.W * 1.42
        step = min(s.W * 1.3, (w - 2 * m - s.W) / 9)
        s.x = [(w - step * 9 - s.W) / 2 + i * step for i in range(10)]

    def y(s, col, j):
        m = (12 if s.w >= 600 * s.d else 5) * s.d
        room = s.bottom - s.top - m - 10 * s.d - s.H
        nd = sum(not c[2] for c in col)
        nu = max(0, len(col) - nd - 1)
        dn, up = s.W * 0.22, s.W * 0.56
        if nd * dn + nu * up > room:
            dn = max(s.W * 0.1, min(dn, (room - nu * up) / max(1, nd)))
            if nd * dn + nu * up > room:
                up = max(s.W * 0.12, (room - nd * dn) / max(1, nu))
        return s.top + m + sum(up if c[2] else dn for c in col[:j])

    def at(s, g, i, n):
        c = g.cols[i]
        return s.x[i] + s.W / 2, s.y(c, max(0, len(c) - n)) + s.W * 0.06

    def drag(s, g, f, t, n):
        a, b = s.at(g, f, n), s.at(g, t, 1)
        b = b[0], b[1] + s.W * 0.3
        return [
            (a[0] + (b[0] - a[0]) * k / 5, a[1] + (b[1] - a[1]) * k / 5)
            for k in range(6)
        ]


sh(f"pm clear {app.id}; logcat -c")
app.start()
ok(wait("Play deal 1", 90), "opens on the home screen")
time.sleep(3)
shot("1-home")
u = ui()
click("Two suits", u)
u = ui()
ok(find("Two suits, medium", u), "suits can be chosen")
shot("2-home-two")
click("One suit", u)
click("Play deal 1")
ok(wait("How to play"), "first game explains the rules")
shot("3-how")
click("Got it")
time.sleep(3)
u = ui()
shot("4-table")
ok(find("0 of 8 runs done", u) and find("Deal (5)", u), "a new deal")
T = Table(u, dp())
first = save()["games"]["s1"]
key = lambda g: (g["cols"], g["stock"], g["done"])
sol = (
    (pathlib.Path(__file__).parent / "../tools/spider/deals-1.txt")
    .read_text()
    .split("\n")[0]
    .split()[1:]
)
plan = [m if m == "D" else tuple(map(int, m.split(","))) for m in sol]
click("Hint", u)
shot("5-hint")
g = Game(first)
f, t, n = plan[0]
touch([(T.drag(g, f, t, n), 500)], app)
time.sleep(1.5)
s = save()["games"]["s1"]
ok([(q["f"], q["t"], q["n"]) for q in s["undo"]] == [plan[0]], "a drag moves a card")
click("Undo", u)
ok(key(save()["games"]["s1"]) == key(first), "undo puts it back")
x, y = T.at(g, f, 1)
sh(f"input swipe {int(x)} {int(y)} {int(x)} {int(T.bottom - 20)} 250")
time.sleep(1.5)
ok(not save()["games"]["s1"]["undo"], "a stray drop goes back")
press(x, y)
time.sleep(1.5)
s = save()["games"]["s1"]["undo"]
ok(len(s) == 1 and s[0]["f"] == f, "a tap sends a card to its best spot")
app.start()
ok(wait("Continue deal 1", 90), "progress survives closing the app")
click("Continue deal 1")
ok(len(save()["games"]["s1"]["undo"]) == 1, "same game after reopening")
click("Undo", u)
click("Deal (5)", u)
shot("6-dealt")
ok(find("Deal (4)"), "deals a row")
click("Undo", u)
ok(key(save()["games"]["s1"]) == key(first), "undo takes the row back")
# the whole known solution, by touch
g = Game(first)
half = len(plan) // 2
db = find("Deal (5)")


def go(moves):
    c = []
    for m in moves:
        if m == "D":
            c.append(([((db[0] + db[2]) / 2, (db[1] + db[3]) / 2)], 1500))
            g.deal()
        else:
            c.append((T.drag(g, *m), 350))
            g.move(*m)
    touch(c, app)
    time.sleep(3)


go(plan[:half])
s = save()["games"]["s1"]
ok(
    len(s["undo"]) == half
    and [[c[:3] for c in p] for p in s["cols"]] == [[c[:3] for c in p] for p in g.cols],
    f"{half} moves by touch, every card where it should be",
)
shot("7-middle")
go(plan[half:-1])
shot("8-nearly")
go(plan[-1:])
ok(wait("Deal 1 won"), "finishing eight runs wins")
shot("9-win")
s = save()
ok(s["won"] == 1 and s["level"]["1"] == 2, "the win is counted")
click("Play deal 2")
time.sleep(3)
shot("10-deal2")
click("Game menu")
shot("11-paused")
click("Settings")
shot("12-settings")
click("Four-color suits off")
click("Wood")
shot("13-wood")
s = save()
ok(s["four"] and s["look"] == "brown", "settings change and are saved")
click("Done")
shot("14-wood-table")
click("Game menu")
click("Skip to the next deal")
time.sleep(3)
ok(find("Deal 3"), "a deal can be skipped")
sh("input keyevent 4")
time.sleep(2.5)
ok(wait("Daily deal"), "back returns home")
click("Four suits")
time.sleep(2)
shot("15-wood-home")
click("Daily deal")
time.sleep(3)
shot("16-daily")
s = save()["games"]["daily"]
ok(s["suits"] == 4, "the daily deal uses the chosen suits")
sh("input keyevent 4")
time.sleep(2)
ok(wait("Settings"), "back again returns home")
done(app)
