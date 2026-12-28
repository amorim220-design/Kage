"""Efeitos dos ataques dos inimigos, checkpoint e registro. Tudo calculado aqui, sem arte de terceiros.
Uso: python3 ferramentas/faz_inimigos.py   (depois de faz_efeitos.py)"""
import os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy.ndimage import gaussian_filter, map_coordinates

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../app/src/main/assets")
rs = np.random.RandomState(21)


def grava(rgb, al, nome, q=90):
    im = np.dstack([np.clip(rgb, 0, 1), np.clip(al, 0, 1)])
    Image.fromarray((im * 255 + .5).astype(np.uint8), "RGBA").save(f"{A}/{nome}.webp", quality=q, method=6); print(nome, im.shape)


def luz(t, nome, q=90):
    t = np.clip(t, 0, 1); a = t.max(2)
    grava(np.where(a[..., None] > 1e-4, t / np.maximum(a[..., None], 1e-4), 0), a, nome, q)


def quente(f):
    f = np.clip(f, 0, 1.6)
    return np.dstack([np.clip(f * 2.0, 0, 1), np.clip((f - .22) * 1.25, 0, .92), np.clip((f - .75) * 1.2, 0, .75)]) * np.clip(f * 3, 0, 1)[..., None]


def nuvem(h, w, sy, sx, modo="wrap"):
    r = gaussian_filter(rs.rand(h, w), (sy, sx), mode=modo); return (r - r.min()) / np.ptp(r)


# ---- as folhas azuis do Kage em brasa, para o chão que o Guardião racha
for nome in ("pancada", "racha_luz"):
    a = np.asarray(Image.open(f"{A}/vfx/{nome}.webp").convert("RGBA")).astype(float) / 255
    luz(quente(a[..., :3].max(2) * a[..., 3] * .72 + (a[..., :3].min(2) * a[..., 3]) * .5), f"vfx/{nome}_brasa")

# ---- rastro de cinza: corpo escuro de fuligem e fio em brasa (tinta normal, não soma luz)
h, w = 96, 512
y, x = np.mgrid[0:h, 0:w].astype(float)
u, v = x / (w - 1), (y - 8) / (h - 20)
fios = nuvem(h, w, 1.1, 46, "nearest"); fios2 = nuvem(h, w, 3.0, 16, "nearest")
corpo = np.clip(1 - v, 0, 1) ** .9 * np.clip((v + .10) * 12, 0, 1)
falha = np.clip(1.25 - (1 - u) * 1.05 + (fios - .5) * 1.8 * (.35 + v) + (fios2 - .5) * .9, 0, 1)
al = np.clip(corpo * falha * 1.25, 0, 1) * np.clip(u * 7, 0, 1) * np.clip((1 - u) * 26, 0, 1)
fio = np.exp(-((v - .04) * h / 4.6) ** 2) * u ** .5 + np.clip(fios - .62, 0, 1) * 2.6 * np.clip(1 - v * 1.3, 0, 1) * u
manchas = np.clip((fios2 - .60) * 4, 0, 1) * np.clip(1 - v, 0, 1) * u
fio = np.clip(fio + manchas * .55, 0, 1.3)
brasa = quente(fio * .95 + .10)
cinza = np.array([.50, .42, .41]) * (.35 + 1.1 * fios[..., None]) * (1.15 - .75 * np.clip(v, 0, 1)[..., None])
al2 = np.clip(al * .92 + fio * .9 * np.clip(u * 6, 0, 1) * np.clip((1 - u) * 26, 0, 1), 0, 1)
k = np.clip(fio, 0, 1)[..., None]
grava(cinza * (1 - k) + brasa * k, al2, "vfx/fita_cinza")

# ---- flecha do Vigia: haste, ponta, penas de papel e a cauda de papel em brasa
E = 3; h, w = 64, 420
im = Image.new("RGBA", (w * E, h * E), (0, 0, 0, 0)); d = ImageDraw.Draw(im); m = h * E // 2
d.line((250 * E, m, 398 * E, m), fill=(96, 70, 50, 255), width=int(3.4 * E)); d.line((250 * E, m - E, 398 * E, m - E), fill=(160, 124, 88, 255), width=E)
d.polygon([(394 * E, m - 6 * E), (418 * E, m), (394 * E, m + 6 * E), (399 * E, m)], fill=(214, 206, 190, 255)); d.polygon([(394 * E, m), (418 * E, m), (394 * E, m + 6 * E), (399 * E, m)], fill=(128, 122, 118, 255))
for s in (-1, 1):
    d.polygon([(250 * E, m), (238 * E, m + s * 9 * E), (262 * E, m + s * 8 * E), (280 * E, m)], fill=(232, 216, 178, 255) if s < 0 else (178, 158, 120, 255))
fl = np.asarray(im.resize((w, h), Image.LANCZOS)).astype(float) / 255
y, x = np.mgrid[0:h, 0:w].astype(float)
u = np.clip(x / 300, 0, 1); t = nuvem(h, w, 1.4, 30, "nearest")
c = np.exp(-((y - h / 2 - 2.5 * np.sin(x / 19) * (1 - u)) / (1.5 + 8 * (1 - u) * u + 2.5 * u)) ** 2) * u ** 1.5 * np.clip((315 - x) / 40, 0, 1) * np.clip(.35 + t * 1.5, 0, 1)
for _ in range(26):   # pedacinhos de papel acesos
    px, py = rs.uniform(20, 260), h / 2 + rs.normal() * 9
    c += np.exp(-(((x - px) / rs.uniform(1.6, 4)) ** 2 + ((y - py) / rs.uniform(1, 2)) ** 2)) * (.3 + .6 * px / 260)
b = quente(c * .95) ; bl = np.clip(b.max(2) + gaussian_filter(c, 5) * .35, 0, 1)
b = np.where(bl[..., None] > .01, (b + np.array([.9, .38, .10]) * gaussian_filter(c, 5)[..., None] * .35) / np.maximum(bl[..., None], .01), 0)
fa = fl[..., 3:]
grava(fl[..., :3] * fa + b * (1 - fa), np.clip(fa[..., 0] + bl * (1 - fa[..., 0]), 0, 1), "vfx/flecha")

# ---- mira: um fio de luz que some ao longe
h, w = 16, 256
y, x = np.mgrid[0:h, 0:w].astype(float); u = x / (w - 1)
f = (np.exp(-((y - 7.5) / 1.0) ** 2) * .9 + np.exp(-((y - 7.5) / 3.2) ** 2) * .35) * (1 - u) ** 1.2 * np.clip(u * 12, 0, 1)
luz(f[..., None] * np.array([1.0, .50, .22]), "vfx/mira")

# ---- lampejo na arma e luz neutra
n = 128
yy, xx = np.mgrid[0:n, 0:n].astype(float); X, Y = (xx - 63.5) / 63.5, (yy - 63.5) / 63.5; r = np.hypot(X, Y)
f = np.exp(-(np.abs(Y) / .018)) * np.clip(1 - np.abs(X), 0, 1) ** 2 + np.exp(-(np.abs(X) / .018)) * np.clip(1 - np.abs(Y), 0, 1) ** 2 + np.exp(-(r / .10) ** 2) * 1.2 + np.clip(1 - r, 0, 1) ** 4 * .35
a = np.pi / 4; X2, Y2 = X * np.cos(a) - Y * np.sin(a), X * np.sin(a) + Y * np.cos(a)
f += .45 * (np.exp(-(np.abs(Y2) / .014)) * np.clip(1 - np.abs(X2) * 1.9, 0, 1) ** 2 + np.exp(-(np.abs(X2) / .014)) * np.clip(1 - np.abs(Y2) * 1.9, 0, 1) ** 2)
luz(np.clip(f, 0, 1)[..., None] * np.ones(3), "vfx/lampejo")
luz((np.clip(1 - r, 0, 1) ** 2)[..., None] * np.ones(3), "vfx/brilho")

# ---- onda rasteira do Guardião: crista de pedra e brasa que corre pelo chão (4 quadros)
q = []; h, w = 112, 192
y, x = np.mgrid[0:h, 0:w].astype(float); u = x / (w - 1); chao = h - 8
for k in range(4):
    n1 = nuvem(h, w, 7, 6); n2 = nuvem(h, w, 2.5, 2.5)
    alt = (86 * np.exp(-((u - .66) / .17) ** 2) + 34 * np.exp(-((u - .38) / .20) ** 2)) * (1 + .10 * np.sin(k * 1.57))
    vv = (chao - y) / np.maximum(alt, 1)
    f = np.clip(1.15 - vv + (n1 - .5) * 1.3 * np.clip(vv, 0, 1.2) + (n2 - .5) * .6, 0, 1.2) * (y < chao) * np.clip((1 - u) * 9, 0, 1) * np.clip(u * 5, 0, 1) * (alt > 3)
    t = quente(f * .95) + np.array([.6, .22, .05]) * gaussian_filter(f, 8)[..., None] * .5
    a = np.clip(t.max(2), 0, 1); cor = np.where(a[..., None] > .01, t / np.maximum(a[..., None], .01), 0)
    ped = Image.new("L", (w * 2, h * 2), 0); dp = ImageDraw.Draw(ped); luzp = Image.new("L", (w * 2, h * 2), 0); dl = ImageDraw.Draw(luzp)
    for _ in range(15):
        cx = rs.uniform(.30, .88); hh = 46 * np.exp(-((cx - .66) / .22) ** 2) * rs.uniform(.2, 1.35); s = rs.uniform(2.5, 8)
        pts = [(2 * (cx * w + s * np.cos(g) * rs.uniform(.7, 1.2)), 2 * (chao - hh + s * np.sin(g) * rs.uniform(.6, 1.1))) for g in np.linspace(0, 6.28, 7)[:-1]]
        dp.polygon(pts, fill=255); dl.polygon([(px - 1.5, py - 2.5) for px, py in pts], fill=255)
    p1 = np.asarray(ped.resize((w, h), Image.LANCZOS)).astype(float) / 255; p2 = np.asarray(luzp.resize((w, h), Image.LANCZOS)).astype(float) / 255
    pedra = np.array([.12, .10, .11]) + np.array([.30, .20, .14]) * (p2 * (1 - p1) + .4 * p2)[..., None]
    cor = cor * (1 - p1[..., None]) + pedra * p1[..., None]; a = np.maximum(a, p1)
    q.append(np.dstack([cor, a]))
q = np.concatenate(q, 1); grava(q[..., :3], q[..., 3], "vfx/onda_brasa")

# ---- coluna de cinza que sobe do chão (6 quadros)
q = []; h, w = 288, 144
y, x = np.mgrid[0:h, 0:w].astype(float); u = (x - w / 2 + .5) / (w / 2); v = 1 - y / (h - 1)
n1, n2 = nuvem(h, w, 15, 9), nuvem(h, w, 5, 4)
for k in range(6):
    t = k / 5; sobe = min(1.0, .45 + t * 1.6); some = np.clip((1 - t) * 1.5, 0, 1)
    am = lambda im, vel: map_coordinates(im, [(y + k * vel) % h, x], order=1, mode="wrap")
    a1, a2 = am(n1, 37), am(n2, 61)
    larg = .30 + .26 * (1 - v) ** 3 + .16 * t + .10 * v
    f = (1.25 - np.abs(u + (a1 - .5) * .7 * v) / larg) + (a2 - .5) * 1.2 + (a1 - .5) * .9 - np.clip((v - sobe * .86) * 6, 0, 3)
    f = np.clip(f, 0, 1.3) * np.clip((1 - np.abs(u)) * 5, 0, 1) * np.clip((1 - v) * 8, 0, 1)
    nucleo = np.clip(f * (1.05 - t * .55) - .12 - v * .28 - t * .30, 0, 1.2)
    b = quente(nucleo); fum = np.clip(f * .95, 0, 1) * (.86 - .25 * t)
    kk = np.clip(nucleo * 2.4, 0, 1)[..., None]
    cor = (np.array([.17, .13, .16]) * (.55 + .9 * a2[..., None])) * (1 - kk) + b * kk
    q.append(np.dstack([cor, np.clip(np.maximum(fum, kk[..., 0]), 0, 1) * some]))
q = np.concatenate(q, 1); grava(q[..., :3], q[..., 3], "vfx/coluna", 86)

# ---- lanterna de pedra do checkpoint, pintada em partes com luz de lua pela esquerda
E = 2; W, H = 260, 430
pedra = gaussian_filter(rs.rand(H * E, W * E), 1.2); pedra = (pedra - pedra.mean()) / pedra.std()
manch = gaussian_filter(rs.rand(H * E, W * E), 9); manch = (manch - manch.mean()) / manch.std()
rach = np.abs(gaussian_filter(rs.rand(H * E, W * E), 7) - .5); rach = np.clip(1 - rach / np.percentile(rach, 5), 0, 1)
tela = np.zeros((H * E, W * E, 4)); cxp = W * E / 2


def parte(pts, tom=1.0, volume=1.0, topo=0.0, liquen=.5, plano=False):
    """polígono simétrico (meia largura, y) sombreado como volume redondo"""
    global tela
    ys = np.array([p[1] for p in pts], float) * E; ls = np.array([p[0] for p in pts], float) * E
    yy, xx = np.mgrid[0:H * E, 0:W * E].astype(float)
    larg = np.interp(yy[:, 0], ys, ls, left=0, right=0)[:, None] + gaussian_filter(rs.randn(H * E), 5)[:, None] * 2.2
    dentro = np.clip(larg - np.abs(xx - cxp), 0, 1.6) / 1.6 * ((yy >= ys[0]) & (yy <= ys[-1]))
    s = np.clip((xx - cxp) / np.maximum(larg, 1), -1, 1)
    luzz = .30 + .62 * np.clip(-s * .75 + .45, 0, 1) * volume - .20 * np.clip(s, 0, 1) ** 2
    alt = (yy - ys[0]) / max(ys[-1] - ys[0], 1)
    luzz = luzz * (1.0 - .32 * alt) + topo * np.exp(-((yy - ys[0]) / (5 * E)) ** 2)
    luzz = luzz + pedra * .040 + manch * .045 - rach * .10
    borda = np.clip((np.abs(xx - cxp) - larg + 5 * E) / (5 * E), 0, 1)
    luzz -= borda ** 2 * .10
    base = np.array([.40, .46, .60]) * tom
    mus = np.clip((manch + .4 - alt * 1.6) * .9, 0, 1) * liquen
    c = base * luzz[..., None] * (1 - .55 * mus[..., None]) + np.array([.20, .30, .20]) * luzz[..., None] * .75 * mus[..., None]
    c = np.clip(c, .012, 1); a = dentro[..., None]
    tela = np.dstack([tela[..., :3] * (1 - a) + c * a, np.maximum(tela[..., 3], dentro)])


def sombra(y0, alt, forca):
    yy = np.mgrid[0:H * E, 0:W * E][0]; k = np.clip(1 - (yy - y0 * E) / (alt * E), 0, 1) * (yy >= y0 * E) * forca
    tela[..., :3] *= (1 - k)[..., None]


parte([(92, 392), (98, 402), (100, 424)], .72, topo=.10)                      # laje
parte([(66, 366), (74, 376), (76, 396)], .84, topo=.14); sombra(392, 8, .5)    # base
parte([(33, 236), (29, 262), (31, 320), (42, 356), (50, 370)], .92, liquen=.35); sombra(366, 6, .4)  # fuste
parte([(36, 286), (37, 292), (36, 298)], 1.0, topo=.10, liquen=.1)            # anel
parte([(40, 236), (62, 216), (66, 210)][::-1], .90, topo=.16); sombra(238, 14, .5)  # mesa, por baixo
parte([(70, 198), (72, 204), (68, 212)], 1.05, topo=.20, liquen=.6)
parte([(44, 140), (46, 168), (46, 200)], .86, liquen=.15)                      # casa do fogo
parte([(11, 72), (20, 88), (30, 98), (52, 112), (82, 126), (112, 134), (114, 140), (104, 146)], 1.02, topo=.05, liquen=1.0); sombra(146, 16, .65)  # telhado
parte([(7, 40), (15, 50), (16, 58), (9, 68), (13, 76)], 1.0, topo=.10, liquen=.6)   # ponta
# pontas viradas do telhado
im = Image.new("L", (W * E, H * E), 0); d = ImageDraw.Draw(im)
for s in (-1, 1):
    d.polygon([((130 + s * 96) * E, 128 * E), ((130 + s * 124) * E, 112 * E), ((130 + s * 120) * E, 128 * E), ((130 + s * 104) * E, 146 * E), ((130 + s * 88) * E, 142 * E)], fill=255)
m = np.asarray(im.filter(ImageFilter.GaussianBlur(1.1))).astype(float) / 255
yy, xx = np.mgrid[0:H * E, 0:W * E]
c = np.array([.40, .46, .60]) * (np.where(xx < cxp, .74, .34) + pedra * .04 + manch * .05)[..., None]
tela = np.dstack([tela[..., :3] * (1 - m[..., None]) + c * m[..., None], np.maximum(tela[..., 3], m)])
# janela: vazada em cruz, com o oco escuro; o fogo é desenhado pelo app por cima
im = Image.new("L", (W * E, H * E), 0); d = ImageDraw.Draw(im)
d.rounded_rectangle((104 * E, 152 * E, 156 * E, 194 * E), 7 * E, fill=255)
jan = np.asarray(im.filter(ImageFilter.GaussianBlur(1.3))).astype(float) / 255
tela[..., :3] = tela[..., :3] * (1 - jan[..., None]) + np.array([.030, .034, .055]) * jan[..., None]
mold = np.clip(gaussian_filter(jan, 3) * 2 - jan * 2, 0, 1) * np.where(yy > 172 * E, 1, .4)
tela[..., :3] += mold[..., None] * np.array([.10, .12, .17])
# capim no pé
im = Image.new("RGBA", (W * E, H * E), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
for _ in range(150):
    px = rs.uniform(18, 242); hh = rs.uniform(8, 30) * (1.25 if abs(px - 130) > 60 else .6); g = rs.normal() * 7; t = rs.uniform(.6, 1.3)
    d.line((px * E, 427 * E, (px + g * .4) * E, (427 - hh * .6) * E, (px + g) * E, (427 - hh) * E), fill=(int(34 * t), int(50 * t), int(46 * t), 255), width=int(rs.uniform(1.4, 3) * E / 1.6))
g = np.asarray(im).astype(float) / 255; tela = np.dstack([tela[..., :3] * (1 - g[..., 3:]) + g[..., :3] * g[..., 3:], np.maximum(tela[..., 3], g[..., 3])])
im = Image.fromarray((np.clip(tela, 0, 1) * 255).astype(np.uint8), "RGBA").resize((W, H), Image.LANCZOS)
im.save(f"{A}/cena/lanterna_pedra.webp", quality=92, method=6); print("lanterna_pedra", im.size)

# ---- registro R01: rolo de pergaminho com cordão
E = 4; W, H = 120, 84
im = Image.new("RGBA", (W * E, H * E), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
d.rounded_rectangle((16 * E, 26 * E, 104 * E, 58 * E), 6 * E, fill=(214, 190, 142, 255))
a = np.asarray(im).astype(float) / 255; yy, xx = np.mgrid[0:H * E, 0:W * E].astype(float)
s = np.clip(1.12 - ((yy / E - 38) / 20) ** 2 * .75, .25, 1.15) + gaussian_filter(rs.randn(H * E, W * E), (2, 9)) * 1.0
a[..., :3] *= s[..., None]
im = Image.fromarray((np.clip(a, 0, 1) * 255).astype(np.uint8), "RGBA"); d = ImageDraw.Draw(im)
for x0 in (10, 100):
    d.rounded_rectangle((x0 * E, 22 * E, (x0 + 10) * E, 62 * E), 4 * E, fill=(92, 56, 36, 255)); d.rectangle(((x0 + 2) * E, 24 * E, (x0 + 4) * E, 60 * E), fill=(150, 98, 62, 255))
d.rectangle((55 * E, 25 * E, 65 * E, 59 * E), fill=(150, 44, 40, 255)); d.rectangle((56 * E, 25 * E, 58 * E, 59 * E), fill=(206, 84, 66, 255)); d.ellipse((52 * E, 34 * E, 68 * E, 50 * E), fill=(178, 58, 48, 255)); d.ellipse((55 * E, 36 * E, 61 * E, 42 * E), fill=(226, 118, 92, 255))
d.line((60 * E, 50 * E, 66 * E, 74 * E), fill=(170, 54, 46, 255), width=2 * E); d.line((58 * E, 50 * E, 53 * E, 70 * E), fill=(140, 40, 36, 255), width=2 * E)
im = im.rotate(-14, Image.BICUBIC, center=(60 * E, 42 * E)).resize((W, H), Image.LANCZOS); im.save(f"{A}/cena/registro.webp", quality=92, method=6)

# ---- buracos do Guardião na segunda etapa: as rachaduras acesas tinham sido apagadas no recorte
from scipy.ndimage import label
for nome in ("b01_p2_idle", "b01_p2_raise", "b01_p2_slam"):
    p = f"{A}/sprites/{nome}.png"; a = np.asarray(Image.open(p).convert("RGBA")).astype(float) / 255
    cheio = a[..., 3] > .5
    marca, q = label(~cheio); areas = np.bincount(marca.ravel()); fora = set(np.unique(np.r_[marca[0], marca[-1], marca[:, 0], marca[:, -1]]))
    buraco = np.isin(marca, [i for i in range(1, q + 1) if i not in fora and areas[i] < 260])
    claro = cheio & (a[..., :3].min(2) > .42) & (a[..., 2] > a[..., 0] * .92)     # restos esbranquiçados do fundo
    m = np.clip(gaussian_filter((buraco | claro).astype(float), .8) * 1.6, 0, 1)
    if m.sum() < 20: continue
    calor = np.clip(.26 + gaussian_filter((buraco | claro).astype(float), 2.4) * .55 + (gaussian_filter(rs.rand(*m.shape), 1.5) - .5) * 1.3, .20, .95)
    cor = quente(calor)
    a[..., :3] = a[..., :3] * (1 - m[..., None]) + cor * m[..., None]; a[..., 3] = np.maximum(a[..., 3], np.where(buraco, 1, 0))
    Image.fromarray((np.clip(a, 0, 1) * 255 + .5).astype(np.uint8), "RGBA").save(p, optimize=True); print(nome, int(buraco.sum()), int(claro.sum()))

# andar e cair de joelhos na segunda etapa: as poses da primeira com o mesmo fogo por dentro
medidas = open(f"{A}/sprites/medidas.txt").read().splitlines()
for de, para in (("b01_p1_walk", "b01_p2_walk"), ("b01_p1_stagger", "b01_p2_stagger")):
    a = np.asarray(Image.open(f"{A}/sprites/{de}.png").convert("RGBA")).astype(float) / 255; r2 = np.random.RandomState(9)
    dentro = gaussian_filter((a[..., 3] > .5).astype(float), 3) > .93
    g = gaussian_filter(r2.rand(*dentro.shape), 7); g = (g - g.mean()) / g.std(); f2 = gaussian_filter(r2.rand(*dentro.shape), 1.6); f2 = (f2 - f2.mean()) / f2.std()
    y = np.mgrid[0:a.shape[0], 0:a.shape[1]][0] / a.shape[0]
    m = np.clip((g + f2 * .55 - .85 + np.clip(y - .5, 0, 1) * .5) * 2.2, 0, 1) * dentro
    m = gaussian_filter(m, .7); cor = quente(np.clip(.18 + gaussian_filter(m, 2.4) * .48 + f2 * .10, .2, .95))
    a[..., :3] = a[..., :3] * (1 - m[..., None]) + cor * m[..., None]
    Image.fromarray((np.clip(a, 0, 1) * 255 + .5).astype(np.uint8), "RGBA").save(f"{A}/sprites/{para}.png", optimize=True)
    medidas = [l for l in medidas if not l.startswith(para + " ")] + [l.replace(de, para, 1) for l in medidas if l.startswith(de + " ")]
open(f"{A}/sprites/medidas.txt", "w").write("\n".join(medidas) + "\n")

# ---- sons
import wave
SR = 32000


def som(nome, s, vol=.85):
    s = s / np.abs(s).max(); s = np.tanh(s * 1.4) / np.tanh(1.4) * vol; n = min(200, len(s) // 8); s[-n:] *= np.linspace(1, 0, n)
    with wave.open(f"{A}/sons/{nome}.wav", "wb") as f:
        f.setnchannels(1); f.setsampwidth(2); f.setframerate(SR); f.writeframes((s * 32767).astype("<i2").tobytes())


def sopro(T, f0, f1, larg, forma):
    """ruído com o tom varrendo de f0 a f1"""
    n = int(SR * T); t = np.linspace(0, 1, n); r = rs.randn(n); out = np.zeros(n); passo = 512
    jan = np.hanning(passo * 2)
    for i in range(0, n - passo * 2, passo):
        k = (i + passo) / n; fc = f0 * (f1 / f0) ** k; F = np.fft.rfft(r[i:i + passo * 2] * jan); fr = np.fft.rfftfreq(passo * 2, 1 / SR)
        out[i:i + passo * 2] += np.fft.irfft(F * np.exp(-(np.log(np.maximum(fr, 20) / fc) / larg) ** 2), passo * 2)
    return out / (np.abs(out).max() + 1e-9) * forma(t)


tt = lambda T: np.arange(int(SR * T)) / SR
cai = lambda T, tau: np.exp(-tt(T) / tau)
# Errante: lâmina velha, pesada e arrastada
b = sopro(.34, 420, 1500, .55, lambda t: np.sin(np.pi * np.clip(t * 1.25, 0, 1)) ** 1.6); g = sopro(.34, 2600, 3400, .22, lambda t: np.sin(np.pi * np.clip(t * 1.5, 0, 1)) ** 3) * .35
som("golpe_errante", b + g + np.sin(2 * np.pi * 92 * tt(.34)) * cai(.34, .10) * .45, .8)
# Vigia: corda do arco e papel em brasa
T = .36; t = tt(T); c = np.sin(2 * np.pi * (170 + 60 * np.exp(-t / .02)) * t) * cai(T, .06) + .5 * np.sin(2 * np.pi * 512 * t) * cai(T, .03)
som("flecha", c * .8 + sopro(T, 3200, 1100, .5, lambda q: np.exp(-q * 4) * np.clip(q * 30, 0, 1)) * .9, .7)
# Guardião: braçada, e a coluna de cinza
som("garra", sopro(.5, 180, 620, .7, lambda q: np.sin(np.pi * np.clip(q * 1.15, 0, 1)) ** 1.4) + np.sin(2 * np.pi * 58 * tt(.5)) * cai(.5, .16) * .7, .9)
T = .9; som("coluna", sopro(T, 90, 420, .9, lambda q: np.clip(q * 18, 0, 1) * np.exp(-q * 3.2)) + sopro(T, 900, 2600, .8, lambda q: np.clip(q * 12, 0, 1) * np.exp(-q * 4)) * .5 + np.sin(2 * np.pi * 47 * tt(T)) * cai(T, .22) * .9, .85)
# aviso do golpe: um tinido curto
T = .26; t = tt(T); som("aviso", np.sin(2 * np.pi * 2350 * t) * cai(T, .06) + .6 * np.sin(2 * np.pi * 3720 * t) * cai(T, .04) + .3 * np.sin(2 * np.pi * 5480 * t) * cai(T, .025), .5)
# lanterna que acende
T = 1.5; t = tt(T); som("acende", sopro(T, 260, 1300, .8, lambda q: np.clip(q * 14, 0, 1) * np.exp(-q * 7)) * .8 + sum(a * np.sin(2 * np.pi * f * t) * np.exp(-t / d) * np.clip((t - s0) * 80, 0, 1) for f, a, d, s0 in ((392, .5, .45, .06), (587.3, .42, .5, .14), (880, .28, .42, .24))), .75)
