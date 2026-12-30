"""Recorta as 12 poses da Nami (AN-H05), translúcida e acesa, e grava assets/nami/*.webp na mesma escala, pé na mesma linha.
Uso: python3 ferramentas/faz_nami.py AN-H05.png"""
import os, sys
import cv2
import numpy as np

SAI = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../app/src/main/assets/nami")
# nome e caixa em px da folha de 2048
P = {"parada": (0, 170, 372, 560), "sentada": (372, 170, 660, 575), "olha_cima": (660, 170, 1008, 560), "alerta": (1008, 170, 1364, 560),
     "cabeca_baixa": (1364, 170, 1712, 560), "olha_tras": (1712, 170, 2048, 580), "passo_0": (0, 660, 346, 985), "passo_1": (290, 690, 690, 985),
     "corre_0": (610, 690, 1000, 985), "corre_1": (945, 700, 1402, 985), "some": (1378, 680, 1742, 990), "deitada": (1680, 750, 2048, 1000)}
# pedaços da vizinha dentro da caixa (px da folha)
TIRA = {"passo_0": [(284, 735, 400, 1000)], "passo_1": [(612, 770, 700, 906)], "corre_0": [(600, 680, 692, 800), (934, 780, 1010, 884)]}
E, W, H, PE = .62, 320, 270, 262
g = lambda q, r: cv2.GaussianBlur(q, (0, 0), r)


def folha(arq):
    os.makedirs(SAI, exist_ok=True)
    im = cv2.imread(arq).astype(np.float32); F = np.median(im.reshape(-1, 3), 0)
    # o fundo é cáqui (pouco azul); tudo dela é mais azul que ele
    d = (im[..., 0] - im[..., 2]) - (F[0] - F[2]); d = np.maximum(d, 0) + np.abs(im - F).max(2) * .35
    a0 = np.clip((g(d, .8) - 14) / 60, 0, 1)
    for nome, (x0, y0, x1, y1) in P.items():
        c, a = im[y0:y1, x0:x1], a0[y0:y1, x0:x1].copy()
        for u0, v0, u1, v1 in TIRA.get(nome, []):
            z = np.zeros_like(a); z[max(v0 - y0, 0):max(v1 - y0, 0), max(u0 - x0, 0):max(u1 - x0, 0)] = 1; a *= 1 - g(z, 3)
        n, l, st, _ = cv2.connectedComponentsWithStats((a > .12).astype(np.uint8)); k = 1 + np.argmax(st[1:, 4]); perto = cv2.dilate((l == k).astype(np.uint8), np.ones((41, 41))) > 0
        fica = l == k
        for i in range(1, n):
            toca = st[i, 0] <= 1 or st[i, 0] + st[i, 2] >= a.shape[1] - 1
            if i != k and st[i, 4] > 6 and (perto & (l == i)).any() and not (toca and nome not in ("some",)): fica |= l == i
        a *= fica
        # entre uma pose e outra a cauda da vizinha é cortada em degradê
        lado = np.minimum(np.arange(a.shape[1]) + (99 if x0 == 0 else 0), np.arange(a.shape[1])[::-1] + (99 if x1 == 2048 else 0)); a *= np.clip(lado / 16, 0, 1)[None]
        cor = np.clip((c - F * (1 - a[..., None])) / np.maximum(a, .12)[..., None], 0, 255)
        L = cor.mean(2, keepdims=True); cor = L + (cor - L) * 1.35                     # mais azul
        cor = np.clip((np.maximum(cor, 0) / 255) ** 1.25 * 255 * np.array([1.12, 1.04, .82]), 0, 255)
        ys = np.nonzero((a > .5).sum(1) > 4)[0]; xs = np.nonzero(a > .4)[1]
        pm = np.dstack([cor * a[..., None], a * 255]); M = np.float32([[E, 0, W / 2 - E * (xs.min() + xs.max()) / 2], [0, E, PE - E * ys.max()]])
        r = cv2.warpAffine(g(pm, .5), M, (W, H), flags=cv2.INTER_LINEAR); al = r[..., 3:] / 255
        o = np.dstack([np.clip(r[..., :3] / np.maximum(al, 1e-2), 0, 255), al * 255 * .92]); o = np.nan_to_num(o); o[al[..., 0] < .02] = 0
        cv2.imwrite(f"{SAI}/{nome}.webp", o.astype(np.uint8), [cv2.IMWRITE_WEBP_QUALITY, 90])


folha(sys.argv[1])
