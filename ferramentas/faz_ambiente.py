"""Prepara a vida do cenário da F01: fogo, fumaça, lanterna, névoa, clarões do céu e trovoada.

  python3 ferramentas/faz_ambiente.py <pasta com F01-Z0x_A.jpg>

O poste, a lanterna e a lenha são recortes das artes de zona; o resto é calculado aqui.
"""
import os, sys, wave
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy.ndimage import gaussian_filter, map_coordinates

ZONAS = sys.argv[1]
A = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../app/src/main/assets")
rs = np.random.RandomState(5)


def grava(rgb, al, nome, q=90):
    im = np.dstack([np.clip(rgb, 0, 1), np.clip(al, 0, 1)])
    Image.fromarray((im * 255 + .5).astype(np.uint8), "RGBA").save(f"{A}/cena/{nome}.webp", quality=q, method=6)
    print(nome, im.shape)


def luz(t, nome, q=90):
    """imagem para somar: a cor vai cheia e o brilho vira transparência"""
    a = np.clip(t, 0, 1).max(2)
    grava(np.where(a[..., None] > 1e-4, np.clip(t, 0, 1) / np.maximum(a[..., None], 1e-4), 0), a, nome, q)


def nuvem(h, w, sy, sx):
    """ruído que emenda nas quatro bordas"""
    r = gaussian_filter(rs.rand(h, w), (sy, sx), mode="wrap")
    return (r - r.min()) / np.ptp(r)


# ---- fogo: 16 quadros que se repetem sem salto
FH, FW, N = 160, 112, 16
y, x = np.mgrid[0:FH, 0:FW].astype(float)
v = 1 - y / (FH - 1)                       # 0 no pé, 1 no alto
u = (x - FW / 2 + .5) / (FW / 2)
lento, fino = nuvem(FH, FW, 13, 9), nuvem(FH, FW, 6, 4)
desvio = nuvem(FH, FW, 18, 14) - .5
quadros = []
for k in range(N):
    p = k * FH / N
    amostra = lambda im, voltas, dx=0.0: map_coordinates(im, [(y + p * voltas) % FH, (x + dx) % FW], order=1, mode="wrap")
    torce = amostra(desvio, 1) * 1.5 * v
    uu = u + torce + .10 * np.sin(2 * np.pi * (k / N) + v * 5) * v
    n1, n2 = amostra(lento, 1), amostra(fino, 2, 17)
    larg = .60 * np.power(np.clip(1 - v, 0, 1), .62) * np.clip(.45 + v * 5, 0, 1) + .02
    corpo = 1.18 - np.abs(uu) / larg
    f = corpo * 1.05 + (n1 - .5) * 1.9 * (.25 + v) + (n2 - .5) * 1.0 * (.2 + v) - v * .62
    f = np.clip(f, 0, 1.25) * np.clip(v * 14, 0, 1) * np.clip((1 - v) * 7, 0, 1) * np.clip((1 - np.abs(u)) * 6, 0, 1)
    f = gaussian_filter(f, .8)
    r = np.clip(f * 2.1, 0, 1); g = np.clip((f - .20) * 1.45, 0, .86); b = np.clip((f - .70) * 1.1, 0, .55)
    halo = gaussian_filter(f, 9)
    q = np.dstack([r, g, b]) * np.clip(f * 3, 0, 1)[..., None] + np.array([.55, .20, .04]) * halo[..., None] * .5
    quadros.append(q)
luz(np.concatenate(quadros, 1), "fogo", 88)

# ---- claridade quente e bafo de fumaça
n = 128
yy, xx = np.mgrid[0:n, 0:n].astype(float); d = np.hypot(xx - 63.5, yy - 63.5) / 63.5
luz(np.array([1.0, .52, .18]) * (np.clip(1 - d, 0, 1) ** 2.1)[..., None], "luz_quente")
m = np.clip(1.05 - d * 1.15 + (nuvem(n, n, 9, 9) - .5) * 1.1, 0, 1) * np.clip((1 - d) * 3.5, 0, 1)
grava(np.ones((n, n, 3)) * np.array([.60, .67, .885]), gaussian_filter(m, 2) * .8, "fumaca")

# ---- névoa baixa que anda pelo pátio, emenda dos lados
h, w = 96, 1024
m = .55 * nuvem(h, w, 16, 90) + .45 * nuvem(h, w, 9, 34)
m = np.clip((m - .28) * 1.9, 0, 1) * np.sin(np.pi * np.clip((np.arange(h) + .5) / h, 0, 1))[:, None] ** 1.3
grava(np.ones((h, w, 3)) * np.array([.47, .56, .78]), m * .62, "nevoa", 84)

# ---- recortes das artes
def recorta(zona, caixa, pontos, nome, luzinha=1.0, esc=2):
    im = Image.open(f"{ZONAS}/F01-{zona}_A.jpg").convert("RGB").crop(caixa)
    k = 4
    ms = Image.new("L", (im.width * k, im.height * k), 0)
    ImageDraw.Draw(ms).polygon([(px * k, py * k) for px, py in pontos], fill=255)
    ms = ms.filter(ImageFilter.GaussianBlur(k * .55))
    t = (im.width * esc, im.height * esc)
    rgb = np.asarray(im.resize(t, Image.BICUBIC).filter(ImageFilter.UnsharpMask(2, 70, 1))).astype(float) / 255
    grava(rgb * luzinha, np.asarray(ms.resize(t, Image.LANCZOS)).astype(float) / 255, nome)

P = (80, 465, 150, 615)   # poste e lanterna da Z03
recorta("Z03", P, [(4, 9), (7, 6), (13, 8), (16, 12), (24, 12), (36, 10), (37, 16), (26, 18), (16, 18), (16, 50), (17, 90), (18, 122), (22, 134), (12, 139), (3, 137), (5, 122), (5, 60)], "poste", 1.35)
recorta("Z03", (94, 480, 126, 530), [(13, 3), (17, 3), (18, 9), (22, 11), (26, 16), (27, 26), (25, 36), (22, 40), (23, 45), (8, 45), (9, 40), (6, 36), (4, 26), (5, 16), (9, 11), (13, 9)], "lanterna", 1.45, 3)
recorta("Z03", (520, 538, 630, 582), [(6, 26), (12, 14), (30, 9), (52, 7), (70, 8), (86, 15), (103, 24), (106, 32), (92, 37), (70, 36), (46, 40), (24, 38), (10, 35)], "lenha", 1.9)

# ---- céu: três regiões da nuvem acesas por dentro (na posição delas na imagem) e dois raios distantes
ceu = np.asarray(Image.open(f"{A}/parallax/f01_l00.jpg").convert("RGB").resize((640, 360), Image.LANCZOS)).astype(float) / 255
y, x = np.mgrid[0:360, 0:640].astype(float)
br = gaussian_filter(ceu.mean(2), 1.2); br = br / gaussian_filter(br, 26)
pedacos = []
for cx, cy in ((120, 92), (330, 80), (530, 96)):
    r = np.hypot((x - cx) / 118, (y - cy) / 88)
    m = np.clip(1 - r, 0, 1) ** 1.5
    b = m * np.clip((br - .62) * 1.7, .10, 1.5)
    t = np.array([.60, .66, 1.0]) * b[..., None] * .75 + np.array([1, 1, 1]) * (m ** 3 * .30)[..., None]
    pedacos.append(t[:192, cx - 120:cx + 120])
luz(np.concatenate(pedacos, 1), "clarao")


def raio(semente):
    r = np.random.RandomState(semente)
    k = 3; W, H = 150, 230
    im = Image.new("L", (W * k, H * k), 0); d = ImageDraw.Draw(im)
    def ramo(px, py, ang, comp, larg, nivel):
        while comp > 0 and py < H - 12:
            passo = r.uniform(5, 12); a = ang + r.normal() * .55
            qx, qy = px + np.sin(a) * passo, py + np.cos(a) * passo
            d.line((px * k, py * k, qx * k, qy * k), fill=int(255 * min(1, larg / 1.7)), width=max(1, int(larg * k)))
            if nivel < 2 and r.rand() < .17: ramo(qx, qy, ang + r.choice([-1, 1]) * r.uniform(.5, 1.0), comp * r.uniform(.2, .45), larg * .5, nivel + 1)
            px, py = qx, qy; comp -= passo; larg *= .985
    ramo(W * .5, 6, r.uniform(-.25, .25), 230, 1.7, 0)
    b = np.asarray(im.resize((W, H), Image.LANCZOS)).astype(float) / 255
    fim = np.clip((H - np.arange(H)) / 60, 0, 1)[:, None] * np.clip(np.arange(H) / 14, 0, 1)[:, None]
    b = b * fim
    return b[..., None] * np.array([.95, .93, 1.0]) + gaussian_filter(b, 3)[..., None] * np.array([.55, .50, 1.0]) * .9 + gaussian_filter(b, 12)[..., None] * np.array([.40, .38, .95]) * 1.1
luz(np.concatenate([raio(3), raio(12)], 1), "raio_longe")

# ---- trovoada ao longe: grave, sem estalo, com ecos
for i in range(2):
    sr = 22050; T = 4.2; m = int(sr * T); t = np.arange(m) / sr
    ruido = rs.randn(m)
    F = np.fft.rfft(ruido); fr = np.fft.rfftfreq(m, 1 / sr)
    s = np.fft.irfft(F * np.exp(-(fr / 95) ** 1.1) * np.clip(fr / 32, 0, 1) ** 2, m)
    s2 = np.fft.irfft(np.fft.rfft(rs.randn(m)) * np.exp(-(fr / 330) ** 1.2) * np.clip(fr / 60, 0, 1), m)
    env = np.zeros(m)
    for k in range(6):
        t0 = .05 + k * rs.uniform(.30, .55); env += rs.uniform(.45, 1.0) * np.exp(-np.clip(t - t0, 0, None) / rs.uniform(.35, .8)) * np.clip((t - t0) / .18, 0, 1)
    s = s / s.std() * env + s2 / s2.std() * env * .28 * np.exp(-t / .9)
    s *= np.clip((T - t) / .9, 0, 1)
    s = np.tanh(s / np.abs(s).max() * 1.6) * .8
    with wave.open(f"{A}/sons/trovoada{i}.wav", "wb") as f:
        f.setnchannels(1); f.setsampwidth(2); f.setframerate(sr); f.writeframes((s * 32767).astype("<i2").tobytes())
