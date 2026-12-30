"""Faz os quadros do giro do machado do Kage de trovão. Uso: python3 -I ferramentas/faz_machado.py [--conferir=folha.png]

O Kage fica de frente, com os braços erguidos do desenho ux03, e o machado, separado desse mesmo desenho, roda inteiro na mão dele.
Nada é espremido nem espelhado: o machado só gira. No começo e no fim ele está exatamente onde o ux03 o tem, para emendar com o
levantar e com a pancada no chão. Grava uy00 a uyNN em assets/kage/trovao."""
import sys, os
import numpy as np, cv2

AQUI = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../app/src/main/assets/kage/trovao/")
S, POR_VOLTA, VOLTAS = 4, 20, 2
MAO = (79., 57.)                       # no ux03, a mão que segura
TORTO, CABO = 20.8, 71.7               # inclinação do cabo no ux03, e a altura dele com o machado deitado
def pts(*p): return (np.array(p, np.float32) * S * 16).astype(np.int32)
def pinta(forma, *p):
    m = np.zeros(forma, np.uint8); cv2.fillPoly(m, [pts(*p)], 255, cv2.LINE_AA, 4); return m.astype(np.float32) / 255

d = cv2.imread(AQUI + "ux03.webp", -1).astype(np.float32); d[..., :3] *= d[..., 3:] / 255
g = cv2.resize(d, None, fx=S, fy=S, interpolation=cv2.INTER_CUBIC); H, L = g.shape[:2]
deita = cv2.getRotationMatrix2D((MAO[0] * S, MAO[1] * S), TORTO, 1); deita[0, 2] += (100 - MAO[0]) * S; deita[1, 2] += (70 - MAO[1]) * S
q = cv2.warpAffine(g, deita, (200 * S, 130 * S), flags=cv2.INTER_CUBIC); F = q.shape[:2]

# O machado: lâminas, colar e cabo; onde as mãos o cobrem, o cabo continua com a sua própria textura
lam = pinta(F, (30.5, 47.3), (40, 41), (50, 37), (58, 35.6), (66, 36.6), (76, 40), (84, 44), (93, 50.2), (83, 52.6), (75, 56), (71, 61), (69.5, 67), (70, 78), (72, 85), (78, 90),
            (71, 95.5), (64, 98.8), (56, 100), (48, 98), (41, 93.4), (45.5, 88), (46.5, 78.5), (39.5, 78), (39.5, 69), (44.5, 67), (43.5, 58), (39, 52))
cabo = pinta(F, (68, 67.6), (88, 68), (186, 68), (190, 67), (192.5, 69), (192.5, 74), (190, 76), (186, 75.6), (88, 75.4), (68, 78))
eixo = q.copy(); faixa = slice(66 * S, 78 * S)
for a, b in ((93, 109), (145, 164)):    # trechos cobertos pelas mãos
    n = (b - a) * S; fonte = q[faixa, 112 * S:112 * S + 30 * S]; rep = np.concatenate([fonte, fonte[:, ::-1]], 1)[:, :n]
    eixo[faixa, a * S:b * S] = rep
machado = eixo * np.maximum(lam, cabo)[..., None]

# O Kage sem o machado: fora a luz que era dele e as pedras do cabo, dentro as duas mãos
solta = cv2.invertAffineTransform(deita)
def volta(m): return cv2.warpAffine(m, solta, (L, H), flags=cv2.INTER_LINEAR)
largo = cv2.dilate(np.maximum(lam, cabo), np.ones((S * 2 + 1,) * 2))
maos = np.maximum(pinta(F, (94, 64), (108, 64), (108.6, 80), (93.6, 80)), pinta(F, (146.5, 69), (149, 65), (158, 63.5), (163, 67), (162, 72), (166, 76), (170, 80), (146, 80)))
clarao = np.maximum.reduce([pinta(F, (0, 0), (199, 0), (199, 63), (0, 63)), pinta(F, (0, 0), (93, 0), (93, 80), (88, 104), (91, 119), (100, 129), (0, 129)), pinta(F, (108, 50), (145, 50), (145, 70), (108, 77))])
fora = np.clip(np.maximum(largo, clarao) - maos, 0, 1)
corpo = g * (1 - volta(fora))[..., None]

# Tela do quadro: o pé onde o ux03 o tem, o corpo no meio
W, ALTO = 300, 372; ox, oy = (W - L / S) / 2, ALTO - H / S
yy, xx = np.mgrid[0:ALTO * S, 0:W * S].astype(np.float32) / S
def quadro(k):
    n = POR_VOLTA * VOLTAS; giro = 360. * VOLTAS * k / n; a = np.radians(giro)
    # Escorrega a mão até o meio do cabo na primeira meia volta e devolve na última
    s = np.clip(min(k, n - k) / (POR_VOLTA * .5), 0, 1); s = s * s * (3 - 2 * s); pega = 101 + 24 * s
    forca = np.clip(min(k, n - k) / 5., 0, 1)
    # O corpo faz contrapeso: o tronco vai para o lado contrário da lâmina, o pé não sai do lugar
    dx, dy = 5 * forca * np.cos(a), 2.2 * forca * np.sin(a)
    alt = np.clip((oy + 268 - yy) / 215., 0, 1.1) ** 1.5
    pano = np.clip((62 - (xx - ox)) / 45., 0, 1) * np.clip((yy - oy - 104) / 14., 0, 1) * np.clip((166 - yy + oy) / 14., 0, 1)
    mx, my = xx - ox - dx * alt, yy - oy - dy * alt - 3.2 * forca * pano * np.sin(a * 2 + (xx - ox) * .11)
    c = cv2.remap(corpo, (mx * S).astype(np.float32), (my * S).astype(np.float32), cv2.INTER_LINEAR, borderValue=0)
    m = np.zeros_like(c); passo = 360. / POR_VOLTA * .5 * forca; amostras = 7 if forca > 0 else 1; peso = np.array([5., 2.2, 1.5, 1, .7, .4, .2][:amostras]); peso /= peso.sum()
    ma = np.clip((oy + 268 - (oy + MAO[1])) / 215., 0, 1.1) ** 1.5; px, py = ox + MAO[0] + dx * ma, oy + MAO[1] + dy * ma
    for j in range(amostras):
        r = np.radians(TORTO + giro - passo * j / max(1, amostras - 1)); co, se = np.cos(r), np.sin(r)
        A = np.float32([[co, -se, px * S - (co * pega - se * CABO) * S], [se, co, py * S - (se * pega + co * CABO) * S]])
        m += cv2.warpAffine(machado, A, (W * S, ALTO * S), flags=cv2.INTER_LINEAR) * peso[j]
    r = c + m * (1 - c[..., 3:] / 255)
    r = cv2.resize(r, (W, ALTO), interpolation=cv2.INTER_AREA); al = np.clip(r[..., 3:], 0, 255)
    r = np.dstack([np.where(al > .5, r[..., :3] * 255 / np.maximum(al, .5), 0), al])
    return np.clip(r, 0, 255).round().astype(np.uint8)

op = dict(a[2:].split("=", 1) for a in sys.argv[1:] if a.startswith("--"))
T = [quadro(k) for k in range(POR_VOLTA * VOLTAS)]
# Todos com o mesmo recorte, com o corpo no meio
al = np.max([t[..., 3] for t in T], 0) > 8; ys, xs = np.nonzero(al); meia = int(max(W / 2 - xs.min(), xs.max() + 1 - W / 2)) + 3; topo = max(0, ys.min() - 3)
T = [t[topo:, W // 2 - meia:W // 2 + meia] for t in T]
for k, t in enumerate(T): cv2.imwrite(AQUI + f"uy{k:02d}.webp", t, [cv2.IMWRITE_WEBP_QUALITY, 88])
print(len(T), "quadros de", T[0].shape[1], "x", T[0].shape[0], sum(os.path.getsize(AQUI + f"uy{k:02d}.webp") for k in range(len(T))) // 1024, "KB")
if "conferir" in op:
    o = [np.clip(t[..., :3] * (t[..., 3:] / 255.) + np.array([150, 170, 150]) * (1 - t[..., 3:] / 255.), 0, 255).astype(np.uint8) for t in T]
    cv2.imwrite(op["conferir"], np.vstack([np.hstack(o[j:j + 8]) for j in range(0, len(o), 8)]))
