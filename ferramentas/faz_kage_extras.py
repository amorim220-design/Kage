"""Desenhos do Kage que a fase 1 usa além da luta: escada, parede, beirada, alavanca, porta e pegar do chão.
Tira a pedra dos quadros de subir, limpa a borda e deixa tudo na escala dos outros desenhos (em pé = 243,6 px).
Uso: python3 ferramentas/faz_kage_extras.py <pasta kage-normal-completo>   e depois mede_poses.py --pasta=app/src/main/assets/kage/normal (só as linhas novas)"""
import os, subprocess, sys
import cv2
import numpy as np
from scipy import ndimage as nd

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../app/src/main/assets/kage/normal")
ORI = sys.argv[1]; S = 243.6; PE = 11
# nome: pasta, quadro, altura em pé nessa folha, tira pedra?
L = {"xe0": ("17", 4), "xe1": ("17", 5), "xb0": ("17", 6), "xp0": ("17", 8), "xp1": ("17", 9),
     "xa0": ("14", 5), "xa1": ("14", 6), "xa2": ("14", 7), "xa3": ("14", 8),
     "xd0": ("14", 1), "xd1": ("14", 2), "xd2": ("14", 3),
     "xg0": ("15", 1), "xg1": ("15", 2), "xg2": ("15", 3), "xg3": ("15", 4), "xg4": ("15", 6), "xg5": ("15", 7)}
PASTA = {"17": "17-escadas-beirada-parede", "14": "14-porta-alavanca", "15": "15-interacao-pegar"}
g = lambda q, r: cv2.GaussianBlur(q, (0, 0), r)
ler = lambda p, n: cv2.imread(f"{ORI}/{PASTA[p]}/transparent/{n:03d}.png", -1)


def altura(p, n):
    a = ler(p, n)
    esc = (a[..., :3].max(2) < 105) & (a[..., 3] > 200); esc = cv2.morphologyEx(esc.astype(np.uint8), cv2.MORPH_OPEN, np.ones((5, 5)))
    l, k = nd.label(esc); t = np.bincount(l.ravel()); t[0] = 0; ys = np.nonzero(l == t.argmax())[0]
    return ys.max() - ys.min()


ALT = {"17": 418., "14": 0, "15": 0}


# Contorno da mão, do braço e da bota onde passam na frente da pedra, em px do quadro. Fora deles, na zona da pedra, sai tudo
FICA = {
    "xe0": ((165, 80, 410, 156), [[(228, 160), (231, 112), (234, 98), (243, 93), (254, 94), (259, 100), (254, 119), (251, 126), (253, 160)], [(261, 160), (264, 108), (268, 95), (280, 89), (293, 91), (292, 104), (288, 117), (288, 160)]]),
    "xe1": ((160, 80, 410, 158), [[(222, 162), (221, 110), (225, 98), (236, 94), (248, 96), (247, 107), (241, 118), (239, 125), (241, 162)], [(252, 162), (254, 114), (257, 100), (264, 92), (284, 91), (283, 104), (277, 119), (274, 123), (277, 162)]]),
    "xb0": ((245, 170, 420, 242), [[(252, 246), (258, 222), (261, 200), (261, 190), (265, 183), (271, 178), (286, 179), (284, 188), (280, 200), (280, 246)], [(236, 184), (250, 183), (258, 187), (252, 197), (245, 201), (236, 202)], [(240, 226), (252, 236), (256, 246), (240, 246)]]),
    "xp0": ((262, 90, 420, 544), [[(200, 90), (284, 130), (293, 121), (304, 123), (301, 138), (298, 152), (291, 170), (287, 186), (288, 200), (282, 216), (280, 240), (276, 262), (276, 283), (290, 279), (306, 278), (315, 290), (321, 312), (318, 322), (317, 345), (313, 365), (318, 375), (331, 382), (343, 392), (335, 401), (300, 409), (289, 402), (284, 392), (272, 404), (271, 422), (267, 465), (271, 475), (290, 486), (299, 496), (291, 501), (200, 502)]]),
    "xp1": ((262, 50, 420, 544), [[(200, 50), (282, 90), (291, 80), (306, 81), (313, 86), (307, 102), (301, 120), (295, 140), (289, 151), (287, 165), (281, 180), (278, 200), (271, 215), (272, 252), (290, 249), (306, 249), (317, 260), (321, 280), (318, 292), (317, 310), (313, 330), (317, 342), (331, 346), (338, 354), (325, 363), (298, 375), (288, 369), (283, 352), (280, 372), (279, 400), (277, 438), (286, 451), (299, 465), (299, 475), (200, 478)]])}


def sem_pedra(a, nome):
    (x0, y0, x1, y1), pol = FICA[nome]; E = 8
    m = np.zeros((a.shape[0] * E // 2, a.shape[1] * E // 2), np.uint8)
    for q in pol: cv2.fillPoly(m, [np.array(q) * (E // 2)], 255)
    m = cv2.resize(m, a.shape[1::-1], interpolation=cv2.INTER_AREA).astype(np.float32) / 255
    fora = np.zeros(a.shape[:2], np.float32); fora[y0:y1, x0:x1] = 1
    b = a.copy(); b[..., 3] = (a[..., 3] * np.where(fora > 0, g(m, .8), 1)).astype(np.uint8); return b


def limpa(a):
    """Tira o branco que sobrou da folha na beira."""
    al = a[..., 3].astype(np.float32) / 255; c = a[..., :3].astype(np.float32)
    d = cv2.distanceTransform((al > .5).astype(np.uint8), cv2.DIST_L2, 5)
    mn, sat = c.min(2), np.ptp(c, 2); claro = (mn > 118) & (sat < 46) & (d < 5)
    lam = nd.binary_opening((mn > 150) & (sat < 40), np.ones((5, 5)))            # a lâmina é clara de verdade e fica
    claro &= ~nd.binary_dilation(lam, iterations=6)
    al = np.where(claro & (d < 2.6), 0, al)
    base = (d > 2.2) & ~claro; _, ix = nd.distance_transform_edt(~base, return_indices=True); f = c[ix[0], ix[1]]
    k = np.where(claro, 1, np.clip((2.2 - d) / 2.2, 0, 1) * .75)[..., None]; k[nd.binary_dilation(lam, iterations=3)] *= .1
    l, n = nd.label(al > .3); t = np.bincount(l.ravel()); t[0] = 0; bom = np.isin(l, np.nonzero(t > max(60, t.max() * .002))[0]); al *= nd.binary_dilation(bom, iterations=2)
    return np.dstack([c * (1 - k) + f * k, g(al, .5) * 255])


def faz():
    ALT["14"] = 357; ALT["15"] = 590; ALT["17"] = 392; print(ALT)
    for nome, (p, n) in L.items():
        a = ler(p, n)
        if p == "17": a = sem_pedra(a, nome)
        if nome == "xa0": a[:, :90, 3] = 0
        a = limpa(a); al = a[..., 3] / 255; z = S / ALT[p]
        esc = (a[..., :3].max(2) < 105) & (al > .8); esc = cv2.morphologyEx(esc.astype(np.uint8), cv2.MORPH_OPEN, np.ones((9, 9))) > 0
        if nome[1] == "a": a[:, int(a.shape[1] * .72):, 3] = a[:, int(a.shape[1] * .72):, 3]
        if p == "14": esc[:, int(a.shape[1] * .66):] = False
        ys, xs = np.nonzero(esc); cx, fo = xs.mean(), ys.max() + 1; ya, xa = np.nonzero(al > .08); fo = max(fo, ya.max() if p == "17" else fo)
        mw = int(np.ceil(max(cx - xa.min(), xa.max() + 1 - cx) * z)) + 3; h = max(int(np.ceil((fo - ya.min()) * z)) + 3 + PE, int(S * .6) + PE)
        q = np.dstack([a[..., :3] * al[..., None], a[..., 3]]).astype(np.float32)
        if z < .75: q = g(q, .36 / z)
        o = cv2.warpAffine(q, np.float32([[z, 0, mw - z * (cx + .5)], [0, z, h - PE - z * fo]]), (2 * mw, h), flags=cv2.INTER_CUBIC)
        k = np.clip(o[..., 3], 0, 255); c = np.clip(o[..., :3] / np.maximum(k, 1)[..., None] * 255, 0, 255)
        cv2.imwrite(f"{A}/{nome}.webp", np.dstack([c, k]).round().astype(np.uint8), [cv2.IMWRITE_WEBP_QUALITY, 92]); print(nome, 2 * mw, h)


faz()
