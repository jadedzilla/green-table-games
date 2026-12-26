"""Makes the tables' felt and wood, app/src/main/assets/felt.webp and wood.webp, from photos.
Both are from Poly Haven (CC0), the 2K diffuse JPGs: "Caban" (https://polyhaven.com/a/caban), a wool cloth, and "Walnut Veneer 02" (https://polyhaven.com/a/walnut_veneer_02).
Only the nap and the grain are kept, as gray: the color comes from the app, and large light and dark patches would show where the picture repeats.
Usage: make-tables.py felt <caban_diff_2k.jpg>  or  make-tables.py wood <walnut_veneer_02_diff_2k.jpg>   Needs Pillow and numpy.
"""

import pathlib, sys
import numpy as np
from PIL import Image

N = 1024
name = sys.argv[1]
wide, quality = {"felt": (14, 20), "wood": (2.5, 50)}[
    name
]  # waves longer than this many to a picture are taken out
out = pathlib.Path(__file__).resolve().parents[1] / f"app/src/main/assets/{name}.webp"
g = np.asarray(
    Image.open(sys.argv[2]).convert("L").resize((N, N), Image.LANCZOS)
).astype(float)
f = np.fft.fftfreq(N) * N
blur = np.exp(
    -(f[:, None] ** 2 + f[None, :] ** 2) / (2 * wide**2)
)  # a blur that wraps round, so the edges still meet
g -= np.fft.ifft2(np.fft.fft2(g) * blur).real
g = np.clip(128 + g / g.std() * 32, 0, 255).astype("uint8")
Image.fromarray(g).convert("RGB").save(out, quality=quality, method=6)
seam = (
    lambda a: np.abs(a[0].astype(float) - a[-1]).mean()
    / np.abs(np.diff(a.astype(float), axis=0)).mean()
)
print(
    f"{name} {out.stat().st_size // 1024} KB, step across the seams against elsewhere: {seam(g):.2f} {seam(g.T):.2f}"
)
