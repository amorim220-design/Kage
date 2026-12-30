"""Luz de cinema: os feixes de luar com a névoa que separa quem luta do fundo, e as bordas escuras da lente.
Uso: python3 ferramentas/faz_luz.py"""
import numpy as np
from PIL import Image
from scipy.ndimage import gaussian_filter, gaussian_filter1d
A = "app/src/main/assets/cena"; rs = np.random.RandomState(11)
W, H = 640, 288; yy, xx = np.mgrid[0:H, 0:W].astype(float); u, v = xx / W, yy / H
# feixes que descem da esquerda para a direita, se abrindo a partir da lua
ang = np.arctan2(xx - (-.12 * W), yy + .75 * H); k = (ang - ang.min()) / (ang.max() - ang.min())
faixas = gaussian_filter1d(rs.randn(900), 14); faixas = faixas / faixas.std(); f = np.interp(k * 899, np.arange(900), np.clip(faixas * .55 + .15, 0, 1.4)); f = gaussian_filter(f, 2.5)
dentro = np.clip(u / .18, 0, 1) * np.clip((1 - u) / .30, 0, 1); feixe = f * dentro * np.clip(v / .10, 0, 1) * np.clip((1 - v) / .45, 0, 1) ** 1.2
nuvem = gaussian_filter(rs.randn(H, W), (12, 46)); nuvem /= nuvem.std(); feixe *= .80 + .22 * nuvem
a = np.clip(feixe * .34, 0, 1) + rs.uniform(-.5, .5, (H, W)) / 255; cor = np.ones((H, W, 3)) * np.array([.62, .74, .95])
Image.fromarray((np.clip(np.dstack([cor * np.clip(a, 0, 1)[..., None], np.ones_like(a)]), 0, 1) * 255).round().astype(np.uint8)[..., :3]).save(f"{A}/luar.webp", quality=92, method=6)
# a borda da lente: só escurece, e o meio fica intacto
d = np.sqrt(((u - .5) / .62) ** 2 + ((v - .52) / .66) ** 2); b = np.clip((d - .62) / .62, 0, 1); b = b * b * (3 - 2 * b) * .74 + .20 * np.clip(1 - v / .22, 0, 1) ** 1.5
b = np.clip(b + rs.uniform(-.5, .5, (H, W)) / 255, 0, .85); Image.fromarray((np.dstack([np.zeros((H, W, 3)), b]) * 255 + .5).astype(np.uint8), "RGBA").save(f"{A}/lente.webp", lossless=True, method=6)
