"""Convierte las animaciones de arte/{tiger,jazz,luke} en cuadros de la app y mide dónde va el sombrero.
Uso, desde la raíz del proyecto: python herramientas/gatos.py   (necesita pillow, numpy y scipy)"""
import numpy as np
from PIL import Image, ImageSequence
from scipy import ndimage as nd
OUT = 'app/src/main/res/drawable-nodpi'
MOODS = {'neutral': 'neutral', 'feliz': 'feliz', 'pensando': 'pensando', 'enojado': 'enojado', 'cafe_canje': 'cafe', 'descansando': 'descansando'}
W, H, RIM = 362, 432, 6
disc = np.hypot(*np.mgrid[-RIM:RIM + 1, -RIM:RIM + 1]) <= RIM + .3

def body(a):
    lab, n = nd.label(a); return lab == 1 + np.argmax(nd.sum(a, lab, range(1, n + 1)))
def head(b, rest):
    ys, xs = np.nonzero(b); y0 = ys.min(); x = int(xs[ys < y0 + (ys.max() - y0) * .3].mean())
    for _ in range(4):
        y = int(np.median([np.argmax(b[:, c]) for c in range(x - 9, x + 10)]))
        row = b[min(y + 40, b.shape[0] - 1)]; l = r = x
        while row[l - 1]: l -= 1
        while r + 1 < len(row) and row[r + 1]: r += 1
        if not rest: x = (l + r) // 2
    return x, y

print('// Generado por herramientas/gatos.py')
for cat in ['tiger', 'jazz', 'luke']:
    for src, mood in MOODS.items():
        frames = [np.array(f.convert('RGBA')) for f in ImageSequence.Iterator(Image.open(f'arte/{cat}/{src}.gif'))]
        rest = mood == 'descansando'
        if rest: frames = [np.array(Image.fromarray(f).resize((370, 370), Image.NEAREST)) for f in frames]
        masks = [f[..., 3] > 127 for f in frames]; allm = np.any(masks, 0); ys, xs = np.nonzero(allm)
        by, bx = np.nonzero(body(masks[0])); mid = (bx.min() + bx.max()) // 2
        # Cuerpo centrado, sin cortar corazones ni burbujas; patas apoyadas abajo.
        dx = min(max(W // 2 - mid, RIM - xs.min()), W - RIM - 1 - xs.max()); dy = H - RIM - 2 - ys.max()
        assert xs.min() + dx >= 0 and ys.min() + dy >= 0, (cat, mood)
        pts = []
        for k, (f, m) in enumerate(zip(frames, masks)):
            c = np.zeros((H, W, 4), 'uint8'); y, x = np.nonzero(m); ok = (y + dy < H) & (x + dx < W)
            c[y[ok] + dy, x[ok] + dx] = f[y[ok], x[ok]]; full = c[..., 3] > 127
            rim = nd.binary_dilation(full, disc) & ~full
            c[rim] = (255, 243, 222, 255); c[full, 3] = 255
            Image.fromarray(c).save(f'{OUT}/{cat}_{mood}_{k}.webp', quality=88, method=6)
            pts += head(body(full), rest)
        print(f'        "{cat}_{mood}" to intArrayOf({", ".join(map(str, pts))}),')
