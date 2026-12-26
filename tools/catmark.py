"""The cat's head of Green Table Catdoku, around 0, 0. Used in its logo, its icon and, through make-assets.py, the game."""

HEAD = "M-33 -38Q-29 -42 -24 -38L-11 -27Q0 -30 11 -27L24 -38Q29 -42 33 -38Q40 -22 39 -2Q39 32 0 33Q-39 32 -39 -2Q-40 -22 -33 -38Z"
EARS = "M-29.5 -30.5L-16.5 -22.5Q-27 -17 -32.5 -10.5Q-33 -21 -29.5 -30.5ZM29.5 -30.5L16.5 -22.5Q27 -17 32.5 -10.5Q33 -21 29.5 -30.5Z"
EYES = "M-21 0A6 6 0 1 1 -9 0A6 6 0 1 1 -21 0ZM9 0A6 6 0 1 1 21 0A6 6 0 1 1 9 0Z"
NOSE = "M-4.5 10Q0 8.5 4.5 10Q3 15 0 15.5Q-3 15 -4.5 10Z"
MOUTH = "M0 15Q-1 21 -7.5 20.5M0 15Q1 21 7.5 20.5"
WHISKERS = "M-27 11L-44 8M-27 16.5L-43 18.5M27 11L44 8M27 16.5L43 18.5"
STRIPES = "M0 -27V-16M-9 -25.5L-7.5 -18M9 -25.5L7.5 -18"
PARTS = [
    (f"cat-{k.lower()}", globals()[k])
    for k in ("HEAD", "EARS", "EYES", "NOSE", "MOUTH", "WHISKERS", "STRIPES")
]
