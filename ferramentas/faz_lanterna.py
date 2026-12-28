"""Lanterna de pedra do checkpoint, pintada com pedaços da própria arte da fase: a forma, a luz e a sombra vêm da
lanterna que já existe no Santuário do Sino (F01-Z04_A), a pedra e o mato vêm do caminho (F01-L04).
Uso: python3 ferramentas/faz_lanterna.py <pasta com as imagens originais>"""
import sys
import numpy as np
from PIL import Image, ImageDraw
from scipy.ndimage import gaussian_filter, map_coordinates, binary_erosion, distance_transform_edt
I, A = sys.argv[1], "app/src/main/assets"
rs = np.random.RandomState(12)
K = 5                                   # pontos por ponto da pintura original
X0, Y0, LW, LH = 346, 366, 52, 92       # recorte em volta da lanterna no santuário
W, H = LW * K, LH * K
sant = Image.open(f"{I}/F01-Z04_A.jpg").convert("RGB")
chao = Image.open(f"{A}/parallax/f01_l04.png").convert("RGBA")

# ---- forma, traçada sobre a pintura (coordenadas da pintura)
def lado(dir_, esq, cx=371.4):
    return dir_ + [(2 * cx - x, y) for x, y in reversed(dir_)] if esq is None else dir_ + esq
telhado = [(368.6, 371.6), (371.2, 370.2), (374.2, 371.4), (375.6, 373.8), (374.6, 376.2), (376.4, 378.0), (380.0, 381.0), (385.0, 384.0), (389.2, 384.4), (390.6, 385.2), (389.8, 387.4), (386.0, 389.6), (380.6, 390.4),
           (362.0, 390.2), (357.0, 389.4), (353.8, 387.6), (352.9, 385.2), (354.6, 384.8), (358.6, 383.2), (363.4, 380.2), (367.4, 377.8), (368.8, 376.0), (367.2, 373.8)]
casa = [(362.6, 389.0), (380.4, 389.0), (379.6, 396.0), (379.8, 405.0), (363.8, 405.0), (363.2, 396.0)]
prato = [(357.8, 404.6), (361.0, 404.0), (382.0, 404.0), (385.4, 404.8), (385.0, 407.2), (382.2, 409.4), (379.2, 412.0), (364.8, 412.2), (361.0, 410.0), (358.2, 407.4)]
haste = [(364.4, 411.0), (379.2, 411.0), (378.6, 418.0), (379.0, 426.0), (380.4, 434.0), (383.2, 441.4), (361.0, 441.8), (363.6, 434.0), (364.6, 426.0), (365.0, 418.0)]
base1 = [(359.2, 440.8), (384.6, 440.2), (386.4, 442.6), (386.0, 447.0), (358.0, 447.6), (357.6, 443.0)]
base2 = [(354.6, 446.8), (371.0, 446.0), (389.4, 446.4), (391.4, 449.4), (390.6, 456.4), (353.4, 456.6), (352.6, 450.0)]
janela = [(367.0, 393.2), (376.2, 393.2), (376.4, 402.4), (366.8, 402.4)]
def mapa(p, rug=1.1):
    im = Image.new("L", (W, H), 0); ImageDraw.Draw(im).polygon([((x - X0) * K, (y - Y0) * K) for x, y in p], fill=255)
    m = gaussian_filter(np.asarray(im) / 255., 1.6)
    borda = gaussian_filter(rs.randn(H, W), 3.2); borda /= borda.std(); fina = gaussian_filter(rs.randn(H, W), 1.1); fina /= fina.std()
    return np.clip((m - .5 + (borda * .11 + fina * .06) * rug * np.clip(m * 4, 0, 1)) * 3.2 + .5, 0, 1) * (m > .06)       # quinas gastas, sem reta de computador

# ---- pedra: pedaços das lajes e degraus do caminho, colados uns sobre os outros
ch = np.asarray(chao).astype(float) / 255
lajes = [(446, 322, 540, 352), (302, 318, 330, 348), (322, 308, 352, 336), (342, 300, 372, 330), (364, 292, 400, 318), (270, 338, 306, 354), (1008, 330, 1040, 356), (1022, 318, 1056, 340), (945, 390, 990, 404)]
pedra = np.zeros((H, W, 3)); peso = np.zeros((H, W, 1))
for n in range(420):
    x0, y0, x1, y1 = lajes[n % len(lajes)]
    w = rs.randint(16, min(34, x1 - x0) + 1) if x1 - x0 > 17 else x1 - x0; h = rs.randint(10, min(26, y1 - y0) + 1)
    sx = rs.randint(x0, x1 - w + 1); sy = rs.randint(y0, y1 - h + 1); p = ch[sy:sy + h, sx:sx + w]
    esc = 2.6; im = Image.fromarray((p * 255).astype(np.uint8), "RGBA").resize((int(w * esc), int(h * esc)), Image.LANCZOS)
    if rs.rand() < .5: im = im.transpose(Image.FLIP_LEFT_RIGHT)
    p = np.asarray(im.rotate(rs.randint(-14, 15), Image.BICUBIC, expand=False)).astype(float) / 255
    hh, ww = p.shape[:2]; yy, xx = np.mgrid[-1:1:hh * 1j, -1:1:ww * 1j]; v = np.clip(1.25 - (np.abs(xx) ** 3 + np.abs(yy) ** 3) ** (1 / 3) * 1.25, 0, 1) * (p[..., 3] > .9)
    px, py = rs.randint(-ww // 2, W - ww // 2), rs.randint(-hh // 2, H - hh // 2)
    a0, b0 = max(0, -px), max(0, -py); a1, b1 = min(ww, W - px), min(hh, H - py)
    v = v[b0:b1, a0:a1, None]; alvo = slice(py + b0, py + b1), slice(px + a0, px + a1)
    pedra[alvo] = pedra[alvo] * (1 - v) + p[b0:b1, a0:a1, :3] * v; peso[alvo] = np.maximum(peso[alvo], v)
L = pedra @ [.3, .59, .11]
miudo = L - gaussian_filter(L, 9); miudo = miudo + .9 * (miudo - gaussian_filter(miudo, 1.6)); miudo /= miudo.std()                # as pinceladas da pedra, sem a luz delas
tom = pedra - L[..., None]; tom = gaussian_filter(tom, (5, 5, 0))       # e as variações de cor

# ---- luz e sombra da lanterna pintada
rec = np.asarray(sant.crop((X0, Y0, X0 + LW, Y0 + LH)).resize((W, H), Image.LANCZOS)).astype(float) / 255
luz = gaussian_filter(rec @ [.3, .59, .11], 2.2)
linha = gaussian_filter(rec @ [.3, .59, .11], 1.0) - gaussian_filter(rec @ [.3, .59, .11], 6)
yy, xx = np.mgrid[0:H, 0:W]; yp = Y0 + yy / K; xp = X0 + xx / K
fora = np.zeros((H, W)); val = np.zeros((H, W)); acc = np.zeros((H, W))
def cilindro(cx, r, y0, y1, topo, pe):
    u = np.clip((xp - cx) / r, -1, 1); v = np.clip((yp - y0) / (y1 - y0), 0, 1)
    return (.62 - .50 * (u + .28) ** 2) * (topo + (pe - topo) * v)       # a lua vem de cima, à esquerda
partes = [  # (mapa, luz própria, quanto confia na pintura)
    (mapa(base2), cilindro(372, 21, 446, 457, .95, .42), .0), (mapa(base1), cilindro(372, 15, 440, 448, 1.0, .45), .0),
    (mapa(haste), cilindro(372, 9.5, 411, 442, .52, .95), .35), (mapa(casa), cilindro(371.4, 9.6, 389, 405, .50, .95), .55),
    (mapa(prato), cilindro(371.6, 14, 404, 412, 1.25, .40), .60), (mapa(telhado, .8), cilindro(371.6, 20, 370, 390.5, 1.05, .66), .75)]
sombra = np.zeros((H, W))
for m, s, conf in partes:
    pint = np.clip((luz - .10) / .30, 0, 1.2)
    v = s * (1 - conf) + pint * .80 * conf
    # cada peça faz sombra na de baixo, e tem a quina de cima clara e a de baixo escura
    cai = gaussian_filter(np.roll(m, int(1.6 * K), 0), 4) * (1 - m)
    val *= 1 - .62 * cai
    dentro = distance_transform_edt(m > .5)
    topo = np.clip(m - np.roll(m, 4, 0), 0, 1); baixo = np.clip(m - np.roll(m, -5, 0), 0, 1)
    v = v + gaussian_filter(topo, 1.2) * .42 * (.55 + .45 * np.clip(-(xp - 371) / 14 + .5, 0, 1)) - gaussian_filter(baixo, 1.6) * .30
    v = v * (1 - .55 * np.exp(-(dentro / 3.2) ** 2))                      # contorno escuro de tinta, como no resto da arte
    val = val * (1 - m) + v * m; fora = np.maximum(fora, m)
# frisos do telhado, rachaduras e juntas
def risco(pts, larg, forca):
    global val
    im = Image.new("L", (W, H), 0); d = ImageDraw.Draw(im); d.line([((x - X0) * K, (y - Y0) * K) for x, y in pts], fill=255, width=larg)
    r = gaussian_filter(np.asarray(im) / 255., .8); val = val * (1 - forca * np.clip(r * 1.4, 0, 1)) + np.roll(r, (2, 1), (0, 1)) * .06
risco([(371.8, 377.5), (373.2, 383), (373.8, 389.6)], 3, .55); risco([(370.0, 377.8), (364.0, 383.0), (358.6, 387.4)], 2, .40); risco([(374.6, 378.2), (380.4, 383.6), (385.6, 387.8)], 2, .35)
risco([(377.4, 412), (376.4, 417), (377.6, 421), (375.4, 427), (376.2, 431)], 2, .65); risco([(376.4, 417), (373.8, 419.4)], 2, .5); risco([(359.6, 407.0), (384.0, 406.8)], 2, .4)
risco([(372, 446.5), (371.2, 450), (372.6, 456)], 3, .7); risco([(362, 441), (363, 447)], 2, .5); risco([(381, 449), (384, 453), (383, 456)], 2, .5)
val = val * (1 + .36 * miudo) + .045 * miudo + linha * .9 * (yp < 412)
val = np.clip(val, 0.02, 1.15)
# cor: do azul quase preto ao azul claro molhado, medidos no caminho
escuro, medio, claro = np.array([.062, .070, .098]), np.array([.245, .272, .335]), np.array([.62, .68, .80])
v = np.clip(val, 0, 1)[..., None]
cor = np.where(v < .5, escuro + (medio - escuro) * v * 2, medio + (claro - medio) * (v - .5) * 2) + (tom - tom.mean((0, 1))) * 1.5
# manchas pardas, como as do caminho
pardo = gaussian_filter(rs.randn(H, W), (3, 6)); pardo = np.clip(pardo / pardo.std() - .7, 0, 1)[..., None]
cor = cor * (1 - .38 * pardo) + (np.array([.33, .29, .27]) * (.35 + 1.2 * v)) * .38 * pardo
# musgo nos ombros que juntam água
g = gaussian_filter(rs.randn(H, W), 5); g /= g.std(); g2 = gaussian_filter(rs.randn(H, W), 1.3); g2 /= g2.std()
onde = np.exp(-((yp - 386.5) / 2.6) ** 2) * .9 + np.exp(-((yp - 405.6) / 1.7) ** 2) + np.exp(-((yp - 443) / 2.2) ** 2) * 1.1 + np.exp(-((yp - 450) / 4) ** 2) * 1.1 + .25 * (yp > 430)
musgo = np.clip((onde + g * .42 + g2 * .30 - .95) * 1.8, 0, .85)[..., None] * fora[..., None]
cor = cor * (1 - musgo) + (np.array([.20, .27, .22]) * (.45 + 1.1 * v) + g2[..., None] * .02) * musgo
# janela: funda e escura, para a chama aparecer
j = mapa(janela, .7); jm = gaussian_filter(np.roll(j, (3, 2), (0, 1)), 1.5)
cor = cor * (1 - j[..., None]) + np.array([.018, .022, .040]) * j[..., None] + (np.clip(j - jm, 0, 1) * .22)[..., None] * np.array([.7, .8, 1.])
lant = np.dstack([np.clip(cor, 0, 1), fora])

# ---- pé: a terra e o mato do caminho sobem na frente da base e a prendem no chão
PE = 26; tela = np.zeros((H + PE, W + 160, 4)); tela[:H, 80:80 + W] = lant
def poe(rect, x, y, esc, vira=False, apaga=0.):
    r = chao.crop(rect); r = r.resize((int(r.width * esc), int(r.height * esc)), Image.LANCZOS)
    if vira: r = r.transpose(Image.FLIP_LEFT_RIGHT)
    p = np.asarray(r).astype(float) / 255; hh, ww = p.shape[:2]
    bx = np.clip(np.minimum(np.arange(ww), np.arange(ww)[::-1]) / (ww * .16), 0, 1); by = np.clip((hh - np.arange(hh)) / (hh * .55), 0, 1)
    a = p[..., 3] * bx[None] * by[:, None]
    ys, xs = max(0, y), max(0, x); p = p[ys - y:, xs - x:]; a = a[ys - y:, xs - x:]
    hh, ww = min(p.shape[0], tela.shape[0] - ys), min(p.shape[1], tela.shape[1] - xs); p = p[:hh, :ww]; a = a[:hh, :ww, None]
    t = tela[ys:ys + hh, xs:xs + ww]; na = a + t[..., 3:] * (1 - a)
    t[..., :3] = np.where(na > 0, (p[..., :3] * a + t[..., :3] * t[..., 3:] * (1 - a)) / np.maximum(na, 1e-6), 0); t[..., 3:] = na
poe((0, 292, 84, 322), 6, H - 44, 2.5); poe((500, 272, 560, 300), 230, H - 50, 2.4); poe((430, 280, 500, 300), 236, H - 24, 2.3, True); poe((668, 352, 742, 378), 136, H - 22, 2.0, True); poe((62, 294, 120, 318), 112, H - 28, 2.1)
# hastes de capim soltas, na cor do mato do caminho
im = Image.new("RGBA", (tela.shape[1], tela.shape[0]), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
for n in range(150):
    x = rs.choice([rs.normal(98, 20), rs.normal(300, 22), rs.uniform(60, 350)]); y = H + rs.randint(-22, 4); h = rs.uniform(9, 30) * (.6 if 128 < x < 268 else 1); c = np.array([[52, 66, 62], [78, 92, 80], [40, 48, 56], [104, 112, 104], [88, 78, 66]][rs.randint(5)])
    inc = rs.uniform(-.5, .5); q = [(x, y), (x + inc * h * .4, y - h * .6), (x + inc * h * 1.1, y - h)]; d.line(q, fill=(*c, 235), width=2 if rs.rand() < .5 else 1)
g = np.asarray(im.filter(__import__("PIL.ImageFilter", fromlist=["x"]).GaussianBlur(.6))).astype(float) / 255; ga = g[..., 3:]; na = ga + tela[..., 3:] * (1 - ga)
tela[..., :3] = np.where(na > 0, (g[..., :3] * ga + tela[..., :3] * tela[..., 3:] * (1 - ga)) / np.maximum(na, 1e-6), 0); tela[..., 3:] = na
ys, xs = np.where(tela[..., 3] > .03); y1 = ys.max() + 1
fim = Image.fromarray((np.clip(tela[:y1], 0, 1) * 255 + .5).astype(np.uint8), "RGBA")
fim = fim.resize((round(fim.width * .62), round(fim.height * .62)), Image.LANCZOS)
fim.save(f"{A}/cena/lanterna_pedra.webp", quality=94, method=6)
print("lanterna_pedra", fim.size, "chama em x", round((80 + (371.6 - X0) * K) * .62), "y", round((401.6 - Y0) * K * .62), "chão em y", round((453 - Y0) * K * .62))

# ---- tufos de capim que ficam na frente dos pés: quatro, lado a lado, nas cores do mato do caminho
E = 3; TW, TH = 128, 56
im = Image.new("RGBA", (TW * 4 * E, TH * E), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
paleta = np.array([[44, 56, 58], [62, 78, 70], [34, 40, 50], [88, 98, 90], [74, 68, 60], [52, 70, 78]])
for q in range(4):
    cx = (q + .5) * TW; larg = [40, 28, 46, 34][q]; n = [120, 80, 150, 90][q]
    for k in range(n):
        x = cx + np.clip(rs.normal(0, .45), -1.05, 1.05) * larg; longe = abs(x - cx) / larg
        h = rs.uniform(10, 40) * (1 - .55 * longe) * (.45 if rs.rand() < .45 else 1); inc = rs.normal(.10, .28) + (x - cx) / larg * .25
        c = paleta[rs.randint(6)] * rs.uniform(.75, 1.12); esc = .55 + .45 * k / n            # os de trás mais escuros
        b = TH - 3 - rs.uniform(0, 5); ant = (x, b); w = rs.uniform(1.0, 2.2)
        for s in range(1, 7):
            t = s / 6; pt = (x + inc * h * t * t * 1.2, b - h * t); cor = tuple(int(v) for v in np.clip(c * esc * (.55 + .75 * t), 0, 255))
            d.line([(ant[0] * E, ant[1] * E), (pt[0] * E, pt[1] * E)], fill=(*cor, 255), width=max(1, int(round(w * (1 - .75 * t) * E)))); ant = pt
    for k in range(26):                                                               # terra e pedrinhas ao pé
        x = cx + rs.normal(0, .5) * larg; r = rs.uniform(1, 3.2); y = TH - 3 - rs.uniform(0, 2.5); c = paleta[rs.randint(6)] * rs.uniform(.5, .8)
        d.ellipse([(x - r * 1.6) * E, (y - r * .7) * E, (x + r * 1.6) * E, (y + r * .7) * E], fill=tuple(int(v) for v in c) + (230,))
im = im.resize((TW * 4, TH), Image.LANCZOS); a = np.asarray(im).astype(float)
a[..., 3] *= np.clip((TH - np.arange(TH)) / 6, 0, 1)[:, None]                          # some na terra, sem linha embaixo
Image.fromarray(a.astype(np.uint8), "RGBA").save(f"{A}/cena/capim.webp", quality=92, method=6); print("capim", im.size)
