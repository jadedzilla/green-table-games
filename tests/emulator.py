"""Shared by play-mahjong.py and play-spider.py: drives the installed app on an emulator through real taps (needs adb root)."""

import html, json, re, subprocess, sys, time

ADB = "/opt/asdk/platform-tools/adb"
OUT = sys.argv[1]
bad = 0


class App:
    def __init__(self, package, prefs):
        self.id, self.prefs = package, f"/data/data/{package}/shared_prefs/{prefs}.xml"

    def start(self):
        sh(f"am force-stop {self.id}; am start -n {self.id}/{self.id}.MainActivity")

    def save(self):
        return json.loads(
            html.unescape(
                re.search(
                    r'<string name="save">(.*?)</string>', sh(f"cat {self.prefs}"), re.S
                )[1]
            )
        )


def sh(c, raw=False):
    r = subprocess.run(
        [ADB, "exec-out" if raw else "shell", c], capture_output=True, timeout=300
    ).stdout
    return r if raw else r.decode(errors="replace")


def ok(v, name):
    global bad
    bad += not v
    print("ok  " if v else "FAIL", name, flush=True)


def shot(n):
    open(f"{OUT}/{n}.png", "wb").write(sh("screencap -p", True))


def ui():
    for _ in range(6):
        x = sh(
            "rm -f /sdcard/u.xml; uiautomator dump /sdcard/u.xml >/dev/null; cat /sdcard/u.xml"
        )
        if "<node" in x and "com.greentable" in x:
            break
        time.sleep(2)
    o = []
    for n in re.findall(r"<node [^>]*>", x):
        a = dict(re.findall(r'([\w-]+)="([^"]*)"', n))
        b = list(map(int, re.findall(r"-?\d+", a["bounds"])))
        o.append((html.unescape(a["text"] or a["content-desc"]), b, a))
    return o


def find(name, u=None):
    return next((b for t, b, a in (u or ui()) if t == name), None)


def press(x, y):
    sh(f"input tap {round(x)} {round(y)}")


def click(name, u=None):
    b = find(name, u)
    ok(b, f"'{name}' is there")
    if b:
        press((b[0] + b[2]) / 2, (b[1] + b[3]) / 2)
        time.sleep(2.5)


def wait(name, s=40):
    t = time.time()
    while time.time() - t < s:
        if find(name):
            return True
        time.sleep(1)
    return False


def dp():
    return int(re.findall(r"\d+", sh("wm density"))[-1]) / 160


def touch(paths, app):
    """Plays many touches at once: each is [(x, y), ...] followed along, then a pause in ms. One "monkey" script, as "input" takes seconds to start every time."""
    o = ["type= raw events", "count= 1", "speed= 1.0", "start data >>"]
    for pts, rest in paths:
        for i, (x, y) in enumerate(pts):
            o += [
                f"DispatchPointer(0,0,{0 if i == 0 else 2},{x:.0f},{y:.0f},1,1,0,1,1,0,0)",
                "UserWait(25)",
            ]
        o += [
            f"DispatchPointer(0,0,1,{pts[-1][0]:.0f},{pts[-1][1]:.0f},1,1,0,1,1,0,0)",
            f"UserWait({rest})",
        ]
    subprocess.run(
        [ADB, "shell", "cat > /data/local/tmp/touch.txt"],
        input="\n".join(o).encode() + b"\n",
    )
    return sh(f"monkey -p {app.id} -f /data/local/tmp/touch.txt 1")


def done(app):
    log = sh("logcat -d")
    ok(
        "FATAL EXCEPTION" not in log and f"ANR in {app.id}" not in log,
        "no crashes or freezes",
    )
    print("ALL PASSED" if not bad else f"{bad} FAILED")
    sys.exit(bad > 0)
