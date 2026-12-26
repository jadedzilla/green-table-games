"""Makes the tables' felt, app/src/main/assets/felt.webp, from a photo of wool cloth.
The photo is "Caban" from Poly Haven (https://polyhaven.com/a/caban, CC0): download the 2K diffuse JPG.
Only the nap is kept, as grey: the colour comes from the app, and large light and dark patches would show where the picture repeats.
Usage: make-felt.py <caban_diff_2k.jpg>   Needs Pillow and numpy."""
import pathlib, sys
import numpy as np
from PIL import Image
N = 1024
out = pathlib.Path(__file__).resolve().parents[1] / "app/src/main/assets/felt.webp"
g = np.asarray(Image.open(sys.argv[1]).convert("L").resize((N, N), Image.LANCZOS)).astype(float)
f = np.fft.fftfreq(N) * N
wide = np.exp(-(f[:, None] ** 2 + f[None, :] ** 2) / (2 * 14 ** 2))  # a blur that wraps round, so the edges still meet
g -= np.fft.ifft2(np.fft.fft2(g) * wide).real
g = np.clip(128 + g / g.std() * 32, 0, 255).astype("uint8")
Image.fromarray(g).convert("RGB").save(out, quality=20, method=6)
seam = lambda a: np.abs(a[0].astype(float) - a[-1]).mean() / np.abs(np.diff(a.astype(float), axis=0)).mean()
print(f"felt {out.stat().st_size // 1024} KB, step across the seams against elsewhere: {seam(g):.2f} {seam(g.T):.2f}")
