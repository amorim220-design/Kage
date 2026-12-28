"""Desenha as folhas de efeito dos golpes (assets/vfx). Tudo é feito por conta, sem arte de terceiros.
Uso: python3 ferramentas/faz_efeitos.py"""
import os
import numpy as np
from PIL import Image
from scipy.ndimage import gaussian_filter

SAIDA = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../app/src/main/assets/vfx")
rs = np.random.RandomState(11)

def cor(b, meio=(.16, .72, 1.0), fundo=(.02, .20, .75)):
    """intensidade -> azul fundo, ciano, branco"""
    b = np.clip(b, 0, 1.6)[..., None]
    f, m = np.array(fundo), np.array(meio)
    k1, k2 = np.clip(b / .45, 0, 1), np.clip((b - .45) / .55, 0, 1)
    return (f * (1 - k1) + m * k1) * np.clip(b * 2.2, 0, 1) * (1 - k2) + k2 * (m * (1 - k2) + np.ones(3) * k2)

def salva(nome, quadros):
    t = np.clip(np.concatenate(quadros, 1), 0, 1)
    a = t.max(2)
    rgb = np.where(a[..., None] > 1e-4, t / np.maximum(a[..., None], 1e-4), 0)   # o PNG guarda a cor sem o alfa multiplicado
    im = np.dstack([rgb, a])
    Image.fromarray((np.clip(im, 0, 1) * 255 + .5).astype(np.uint8), "RGBA").save(f"{SAIDA}/{nome}.webp", quality=90, method=6)
    print(nome, t.shape)

def polar(n):
    y, x = np.mgrid[0:n, 0:n].astype(float)
    x, y = x - n / 2 + .5, y - n / 2 + .5
    return np.hypot(x, y), np.arctan2(y, x)

def fita(n, raio, a0, a1, cauda, ponta, larg, forca):
    """lâmina de luz: afiada na borda de fora e na ponta, com cerdas que se desfazem para dentro e para trás"""
    r, a = polar(n)
    u = np.mod(a - a0, 2 * np.pi) / (a1 - a0)
    u = np.where(u > 1.12, u - 2 * np.pi / (a1 - a0), u)
    p = (u - cauda) / max(ponta - cauda, .01)
    dentro = (p > 0) & (p < 1)
    p = np.clip(p, 0, 1)
    # engorda até perto do fim e fecha em ponta, como uma lua
    w = larg * np.power(p, .75) * np.sqrt(np.clip((1 - p) / .30, 0, 1)) + 1.5
    d = (raio - r) / w                       # 0 na borda de fora, 1 na de dentro
    cerdas = np.interp(r, np.arange(n), gaussian_filter(rs.rand(n), .8))
    cerdas = (cerdas - cerdas.min()) / (np.ptp(cerdas) + 1e-6)
    corpo = np.clip(1 - d, 0, 1) ** 1.1 * np.clip(d * w / 2.0 + 1, 0, 1)
    falha = np.clip(1.25 - (1 - p) * 1.1 + (cerdas - .55) * 1.5 * (.35 + d), 0, 1.15)
    b = np.where(dentro, corpo * falha * (.25 + .95 * np.power(p, 1.1)), 0)
    fio = np.exp(-((r - raio + 2.2) / 2.0) ** 2) * np.where(dentro, np.power(p, .8), 0)
    b = (b * 1.05 + fio * .9) * forca
    return b

def brilha(b, k=1.0):
    n = b.shape[0]
    return cor(b) + cor(np.clip(gaussian_filter(b, n * .012) * .55, 0, .44)) * .6 * k + np.array([.05, .35, 1.0]) * gaussian_filter(b, n * .045)[..., None] * .75 * k

N = 384
R = 160
arco = []
for c, p, f in [(0, .58, 1), (.0, 1, 1), (.22, 1, .92), (.50, 1, .66), (.76, 1, .36)]:
    arco.append(brilha(fita(N, R, np.radians(-150), np.radians(38), c, p, 74, f * 1.15)))
salva("arco", arco)
giro = []
for c, p, f in [(0, .5, 1), (.0, .97, 1), (.16, 1, .95), (.46, 1, .68), (.74, 1, .36)]:
    giro.append(brilha(fita(N, R, np.radians(-200), np.radians(140), c, p, 62, f * 1.15)))
salva("giro", giro)

# estocada: fuso comprido com pontas
est = []
y, x = np.mgrid[0:128, 0:512].astype(float)
for k in range(4):
    t = k / 3
    b = np.zeros((128, 512))
    for i in range(26):
        yy = 64 + rs.normal() * (5 + 17 * t)
        x0, x1 = 20 + rs.rand() * 190 + 120 * t, 505 - rs.rand() * 130
        m = np.clip((x - x0) / max(x1 - x0, 1), 0, 1)
        e = np.where((x > x0) & (x < x1), np.sin(np.pi * np.power(m, 1.8)), 0)
        b += np.exp(-((y - yy) / (1.1 + 1.6 * rs.rand())) ** 2) * e * (.35 + .5 * rs.rand())
    m = np.clip((x - 10) / 495, 0, 1)
    b += np.exp(-((y - 64) / (1 + 9 * (1 - t) * np.sin(np.pi * np.power(m, 2.2)))) ** 2) * np.sin(np.pi * np.power(m, 2.0)) * 1.3 * (1 - t)
    b *= (1 - .6 * t)
    est.append(cor(b) + np.array([.05, .35, 1.0]) * gaussian_filter(b, 9)[..., None] * .8)
salva("estocada", est)

# estouro do acerto: riscos saindo do centro; a versão clara recebe a cor na hora
def estouro(tinge):
    q = []
    n = 256
    r, a = polar(n)
    ang = rs.rand(46) * 2 * np.pi
    vel = .35 + .65 * rs.rand(46)
    lar = .010 + .022 * rs.rand(46)
    for k in range(5):
        t = [.10, .34, .58, .80, .97][k]
        b = np.zeros((n, n))
        for i in range(46):
            r1 = 122 * vel[i] * t ** .6
            r0 = r1 * np.clip(t * 1.05 - .12, 0, .93)
            da = np.abs(np.mod(a - ang[i] + np.pi, 2 * np.pi) - np.pi) * r
            m = np.clip((r - r0) / max(r1 - r0, 1), 0, 1)
            b += np.where((r > r0) & (r < r1), np.exp(-(da / (.6 + lar[i] * 95 * (1 - t) * (1 - m) + .5)) ** 2) * (1 - m ** 3), 0)
        b *= 1 - t ** 3
        b += np.exp(-(r / (17 * (1 - t) + 1)) ** 2) * 1.2 * (1 - t)
        q.append(cor(b) + np.array([.05, .35, 1.0]) * gaussian_filter(b, 8)[..., None] * .8 if tinge else
                 cor(b, (1, .62, .20), (.55, .16, .02)) + np.array([1.0, .38, .06]) * gaussian_filter(b, 8)[..., None] * .7)
    return q
salva("estouro", estouro(True))
salva("brasa", estouro(False))

# raio: caminho quebrado com galhos
raios = []
for k in range(4):
    im = np.zeros((128, 512))
    def risca(x0, y0, x1, y1, w, passos, tremor):
        px = np.linspace(x0, x1, passos)
        py = np.linspace(y0, y1, passos) + np.concatenate([[0], rs.normal(size=passos - 2) * tremor, [0]])
        for i in range(passos - 1):
            l = max(int(np.hypot(px[i + 1] - px[i], py[i + 1] - py[i])), 1) * 2
            for s in np.linspace(0, 1, l):
                cx, cy = px[i] + (px[i + 1] - px[i]) * s, py[i] + (py[i + 1] - py[i]) * s
                ix, iy = int(cx), int(cy)
                if 3 < ix < 508 and 3 < iy < 124:
                    g = np.exp(-((np.arange(iy - 3, iy + 4)[:, None] - cy) ** 2 + (np.arange(ix - 3, ix + 4)[None] - cx) ** 2) / w)
                    im[iy - 3:iy + 4, ix - 3:ix + 4] = np.maximum(im[iy - 3:iy + 4, ix - 3:ix + 4], g)
        return px, py
    px, py = risca(4, 64, 508, 64, 3.2, 15, 15)
    for i in (3, 6, 9, 11):
        risca(px[i], py[i], px[i] + 60 + 40 * rs.rand(), np.clip(py[i] + rs.choice([-1, 1]) * (22 + 25 * rs.rand()), 8, 120), 1.2, 5, 5)
    raios.append(cor(im * 1.15) + np.array([.05, .4, 1.0]) * (gaussian_filter(im, 5)[..., None] * 1.6 + gaussian_filter(im, 14)[..., None] * 1.3))
salva("raio", raios)

# pancada no chão: leque de luz para cima, com pedras escuras na versão tinta
pan = []
h, w = 288, 448
y, x = np.mgrid[0:h, 0:w].astype(float)
cx, cy = w / 2, h - 34
r = np.hypot(x - cx, (y - cy) * 1.05)
a = np.arctan2(cy - y, x - cx)
ang = np.pi * (.03 + .94 * rs.rand(70))
vel = .35 + .65 * rs.rand(70)
for k in range(5):
    t = [.12, .32, .55, .78, .96][k]
    b = np.zeros((h, w))
    for i in range(70):
        al = 215 * vel[i] * (.55 + .45 * np.sin(ang[i])) * t ** .5
        r0 = al * np.clip(t * 1.1 - .25, 0, .92)
        da = np.abs(a - ang[i]) * r
        m = np.clip((r - r0) / max(al - r0, 1), 0, 1)
        b += np.where((r > r0) & (r < al) & (y < cy + 3), np.exp(-(da / (1 + 9 * (1 - t) * (1 - m))) ** 2) * (1 - m ** 2), 0)
    b *= .8 * (1 - t ** 2.5)
    b += np.exp(-(np.hypot((x - cx) / (120 * (.4 + t)), (y - cy) / 9)) ** 2) * 1.3 * (1 - t)
    pan.append(cor(b) + np.array([.05, .35, 1.0]) * gaussian_filter(b, 11)[..., None] * .9)
salva("pancada", pan)

# chão rachado: escuro e aceso
def rachadura():
    esc = np.zeros((128, 512))
    for i in range(12):
        ang = i / 12 * 2 * np.pi + rs.normal() * .15
        px, py = 256.0, 64.0
        for q in range(6):
            ang += rs.normal() * .45
            m = 24 + 22 * rs.rand()
            nx, ny = px + np.cos(ang) * m * 1.5, py + np.sin(ang) * m * .34
            for s in np.linspace(0, 1, 60):
                ix, iy = px + (nx - px) * s, py + (ny - py) * s
                jx, jy = int(ix), int(iy)
                if 4 < jx < 507 and 4 < jy < 123:
                    g = np.exp(-((np.arange(jy - 3, jy + 4)[:, None] - iy) ** 2 + (np.arange(jx - 3, jx + 4)[None] - ix) ** 2) / (3.6 - q * .5))
                    esc[jy - 3:jy + 4, jx - 3:jx + 4] = np.maximum(esc[jy - 3:jy + 4, jx - 3:jx + 4], g)
            px, py = nx, ny
    return esc
e = rachadura()
Image.fromarray((np.dstack([np.full_like(e, .02), np.full_like(e, .03), np.full_like(e, .06), np.clip(gaussian_filter(e, .8) * 1.1, 0, .85)]) * 255).astype(np.uint8), "RGBA").save(f"{SAIDA}/racha.webp", quality=90)
salva("racha_luz", [cor(e * .95) + np.array([.05, .4, 1.0]) * gaussian_filter(e, 5)[..., None] * 1.5])

r, a = polar(128)
g = np.clip(1 - r / 63, 0, 1)
salva("luz", [np.dstack([g ** 2.4 * .35 + g ** 7, g ** 2.0 * .72 + g ** 7 * .3, g ** 1.7])])
