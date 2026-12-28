"""Poça de chuva em movimento: 16 quadros que se repetem sem emenda, com o céu refletido e a luz correndo na água.
Uso: python3 ferramentas/faz_pocas.py"""
import numpy as np
from PIL import Image
from scipy.ndimage import gaussian_filter
A = "app/src/main/assets/cena"; rs = np.random.RandomState(5)
W, H, N = 320, 64, 16
yy, xx = np.mgrid[0:H, 0:W].astype(float); u = (xx - W / 2) / (W / 2); v = (yy - H / 2) / (H / 2)
# contorno de poça de verdade: pontas, reentrâncias e uma ilhota
ang = np.arctan2(v, u); r = np.hypot(u, v)
borda = .80 + .07 * np.sin(3 * ang + .6) + .05 * np.sin(5 * ang + 2.1) + .035 * np.sin(9 * ang + .3)
g = gaussian_filter(rs.randn(H, W), (1.6, 6)); g /= g.std()
m = np.clip((borda - r + g * .035) * 9, 0, 1); ilha = np.exp(-(((u - .34) / .10) ** 2 + ((v + .22) / .20) ** 2)) * 1.6; m *= np.clip(1.25 - ilha, 0, 1)
beira = np.clip(gaussian_filter(m, (2.2, 4)) - .25, 0, 1) * (1 - np.clip(gaussian_filter(m, (3, 7)) * 1.35 - .28, 0, 1))
ondas = [(rs.uniform(1.0, 5.5) * rs.choice([-1, 1]), rs.uniform(5, 15), rs.choice([1, 1, 2, 2, 3]) * rs.choice([-1, 1]), rs.uniform(0, 6.28)) for _ in range(26)]
textura = gaussian_filter(rs.randn(H, W), (.7, 3)); textura /= textura.std()
folha = Image.new("RGBA", (W * 4, H * 4))
for q in range(N):
    t = q / N * 2 * np.pi; h = np.zeros((H, W)); prof = 1 + .7 * (1 - (v + 1) / 2)           # mais apertadas ao fundo
    for kx, ky, w, f in ondas: h += np.sin(u * kx * prof * 3.0 + v * ky * prof * 1.25 + w * t + f)
    h /= 5.1; fio = np.exp(-((h - .95) / .26) ** 2); largo = np.clip(h * .5 + .35, 0, 1)
    fundo = (v + 1)[..., None] / 2; ceu = np.array([.60, .69, .90]) * (1 - fundo) ** 1.3 + np.array([.12, .17, .30]) * (1 - (1 - fundo) ** 1.3)
    cor = ceu * (.72 + .55 * largo[..., None] + .05 * textura[..., None]) + (fio * (.55 + .45 * np.clip(-v + .4, 0, 1)))[..., None] * np.array([.42, .48, .56])
    cor = cor * (1 - .60 * beira[..., None]) + np.array([.55, .64, .80]) * (.34 * beira * (v < -.1))[..., None]
    alfa = m * (.86 + .14 * fio)
    im = Image.fromarray((np.clip(np.dstack([np.clip(cor, 0, 1), alfa]), 0, 1) * 255).astype(np.uint8), "RGBA")
    folha.paste(im, (q % 4 * W, q // 4 * H))
folha.save(f"{A}/poca.webp", quality=90, method=6); print("poca", folha.size)
f = Image.new("RGB", folha.size, (60, 66, 84)); f.paste(folha, (0, 0), folha); f.crop((0, 0, 640, 256)).resize((1280, 512), Image.LANCZOS).save("/tmp/z.png")
