"""Prepara as camadas do cenário da F01 a partir das artes originais do jogo.

  python3 ferramentas/faz_cenario.py <pasta com F01-Z0x_A.jpg> <pasta com as camadas originais f01_l0x.png> <pasta de saída>

- f01_l02 e f01_l03: a borda direita passa a continuar na esquerda, sem espelhar; as copas cortadas em linha reta são completadas.
- f01_l04: as colunas vazias das bordas são preenchidas, para as emendas do chão se encontrarem.
- f01_patio: o chão molhado das artes de zona, que liga o terreno às casas.
"""
import sys
import numpy as np
from PIL import Image, ImageFilter
from limpa_borda import limpa

ZONAS, ORIG, SAI = sys.argv[1:4]
rng = np.random.default_rng(7)


def le(p):
    a = np.asarray(Image.open(p).convert("RGBA")).astype(np.float32) / 255
    a = a.copy()
    arte = np.asarray(Image.open(f"{ZONAS}/F01-{p[-7:-4].upper()}.jpg").convert("RGB")).astype(np.float32) / 255
    a[..., :3], a[..., 3] = limpa(a[..., :3], a[..., 3], arte)
    a[..., :3] *= a[..., 3:]
    return a  # cor já multiplicada pela transparência


def grava(a, nome):
    a = np.clip(a, 0, 1).copy()
    al = a[..., 3:]
    a[..., :3] = np.where(al > 1 / 512, a[..., :3] / np.maximum(al, 1e-4), 0)
    Image.fromarray((np.clip(a, 0, 1) * 255).round().astype(np.uint8)).save(f"{SAI}/{nome}", optimize=True)
    print(nome, a.shape)


def sobre(base, cima, x, y):
    """cola `cima` sobre `base`, dando a volta na horizontal"""
    H, W = base.shape[:2]
    y0, y1 = max(0, y), min(H, y + cima.shape[0])
    c = cima[y0 - y:y1 - y]
    col = (np.arange(c.shape[1]) + x) % W
    b = base[y0:y1][:, col]
    base[y0:y1, col] = c + b * (1 - c[..., 3:])


def emenda(a, n):
    """a borda direita encontra a esquerda: cada lado recebe um pouco do reflexo do outro"""
    k = (0.5 * (1 - np.arange(n) / n) ** 1.5)[None, :, None]
    e, d = a[:, :n].copy(), a[:, -n:][:, ::-1].copy()
    a[:, :n] = e * (1 - k) + d * k
    a[:, -n:] = (d * (1 - k) + e * k)[:, ::-1]


def ruido(h, w, passo):
    r = rng.random((h // passo + 3, w // passo + 3)).astype(np.float32)
    return np.asarray(Image.fromarray(r).resize((w, h), Image.BICUBIC))


# ---- chão: preenche as 12 colunas vazias de cada borda com o reflexo do que vem logo depois
c = le(f"{ORIG}/f01_l04.png")
n = 13
c[:, :n] = c[:, n:2 * n][:, ::-1]
c[:, -n:] = c[:, -2 * n:-n][:, ::-1]
grava(c, "f01_l04.png")

# ---- montanhas: só as linhas que têm desenho
grava(le(f"{ORIG}/f01_l01.png")[320:610], "f01_l01.png")

# ---- árvores da frente: iguais, só sem o contorno azulado
grava(le(f"{ORIG}/f01_l05.png"), "f01_l05.png")

# ---- vila ao longe
c = le(f"{ORIG}/f01_l02.png")[:548]
emenda(c, 26)
grava(c, "f01_l02.png")

# ---- casas destruídas, com 70 linhas a mais em cima para os galhos saírem da tela
SOBRA = 70
c = np.concatenate([np.zeros((SOBRA, 1280, 4), np.float32), le(f"{ORIG}/f01_l03.png")[:560]], 0)
emenda(c, 34)
corte = 169 + SOBRA

# os galhos da árvore seca do fundo continuam os troncos que terminavam em linha reta
galho = le(f"{ORIG}/f01_l02.png")[0:240, 0:250].copy()
h, w = galho.shape[:2]
y, x = np.mgrid[0:h, 0:w]
galho *= np.clip(np.minimum.reduce([x / 14, (w - 1 - x) / 40, (h - 1 - y) / 10 + .2]), 0, 1)[..., None]
galho[..., :3] = np.minimum(galho[..., :3] * np.array([.95, .93, .74], np.float32), galho[..., 3:])
galho *= np.clip((44 + np.clip(225 - y, 0, None) * 1.5 - np.abs(x - 64)) / 16, 0, 1)[..., None]  # o pé é só o tronco, sem raminhos cortados


def ramo(cx, pe, esc, vira, giro=0.0):
    """cx, pe: onde o pé do ramo entra no tronco"""
    im = Image.fromarray((np.clip(galho, 0, 1) * 255).astype(np.uint8), "RGBa")
    px = 64.0
    if vira: im = im.transpose(Image.FLIP_LEFT_RIGHT); px = w - px
    im = im.resize((int(w * esc), int(h * esc)), Image.BICUBIC)
    if giro: im = im.rotate(giro, Image.BICUBIC, center=(px * esc, h * esc))
    sobre(atras, np.asarray(im).astype(np.float32) / 255, int(cx - px * esc), int(pe - h * esc))


atras = np.zeros_like(c)
ramo(1192, corte + 30, 1.75, True, 4)
ramo(92, corte + 26, 1.35, False, -14)
ramo(391, corte + 22, 1.32, False, 5)
y = np.arange(c.shape[0])[:, None]
m = np.clip((y - corte - 1 - 12 * ruido(c.shape[0], 1280, 5)) / 5, 0, 1)
c *= m[..., None]

# o fim da vila: a última cerca quebrada, sem a árvore que continuaria no trecho seguinte
fim, fundo = c.copy(), atras.copy()
fundo[:, 640:] = 0
borda = np.interp(np.arange(c.shape[0]), [0, 269, 270, 349, 350, 480, 481, 600], [1132, 1132, 1160, 1160, 1180, 1172, 1184, 1177])
fim *= np.clip(borda[:, None] - np.arange(1280)[None] + (ruido(c.shape[0], 1280, 5) - .5) * 3, 0, 1)[..., None]


def assenta(c, atras):
    """junta os galhos e põe a sombra de contato no chão, logo abaixo da base das casas"""
    c = c + atras * (1 - c[..., 3:])
    al = c[..., 3]
    base = np.array([max(np.nonzero(al[:, i] > .5)[0], default=0) for i in range(1280)], np.float32)
    tem = np.convolve(np.concatenate([base[-9:], base, base[:9]]) > 0, np.ones(19) / 19, "same")[9:-9]
    base = np.where(base > 0, base, 600)
    b = np.concatenate([base[-40:], base, base[:40]])
    base = np.convolve(b, np.ones(41) / 41, "same")[40:-40]
    s = np.zeros_like(c)
    s[..., 3] = .62 * tem * np.clip(1 - (y - base[None] + 12) / 46, 0, 1) ** 1.6 * (y > base[None] - 40)
    s[..., :3] = s[..., 3:] * np.array([.03, .04, .07])
    return c + s * (1 - c[..., 3:])


grava(assenta(c, atras), "f01_l03.png")
grava(assenta(fim, fundo)[:, :1200], "f01_l03_fim.png")

# ---- pátio: quatro trechos da rua molhada das artes de zona, emendados
pedacos = [("Z02", 60, 545, 1000), ("Z03", 110, 566, 1000), ("Z01", 230, 550, 850), ("Z04", 150, 505, 1200)]
H, F = 120, 120
faixa = None
for z, x0, y0, x1 in pedacos:
    a = np.asarray(Image.open(f"{ZONAS}/F01-{z}_A.jpg").convert("RGB")).astype(np.float32)[y0:y0 + H, x0:x1] / 255
    a = a * (0.20 / a.mean()) ** .85 * np.array([.92, 1.02, 1.02], np.float32)  # todos com a mesma luz, no tom do terreno
    if faixa is None: faixa = a; continue
    k = np.linspace(0, 1, F)[None, :, None]; k = np.clip((k - .5 + (ruido(H, F, 12)[..., None] - .5) * .5) * 1.6 + .5, 0, 1)
    faixa = np.concatenate([faixa[:, :-F], faixa[:, -F:] * (1 - k) + a[:, :F] * k, a[:, F:]], 1)
k = np.linspace(0, 1, F)[None, :, None]
faixa = np.concatenate([faixa[:, -F:] * (1 - k) + faixa[:, :F] * k, faixa[:, F:-F]], 1)
faixa = Image.fromarray((np.clip(faixa, 0, 1) * 255).astype(np.uint8)).resize((2048, H), Image.LANCZOS)
a = np.asarray(faixa).astype(np.float32) / 255
v = np.clip((np.arange(H) + 1) / 22, 0, 1)[:, None, None]
v = np.repeat(v, 2048, 1)
grava(np.concatenate([a * v, v], 2), "f01_patio.png")
