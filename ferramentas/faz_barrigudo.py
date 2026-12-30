"""Recorta as 8 poses do Barrigudo de Carvão (AN-E03) e grava assets/sprites/e03_*.png, todas na mesma escala e com o pé na mesma linha.
Uso: python3 ferramentas/faz_barrigudo.py AN-E03.png   e depois python3 ferramentas/mede_poses.py"""
import os, sys
import cv2
import numpy as np
from scipy.ndimage import label, percentile_filter, binary_fill_holes

SAI = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../app/src/main/assets/sprites")
NOMES = ["idle", "walk", "windup", "attack", "recover", "hit", "stagger", "dead"]
W, H, PE = 800, 680, 660
g = lambda q, r: cv2.GaussianBlur(q, (0, 0), r)


def folha(arq):
    im = cv2.imread(arq).astype(np.float32)
    d0 = np.abs(im - np.median(im.reshape(-1, 3), 0)).max(2)
    livre = (cv2.dilate((d0 > 16).astype(np.uint8), np.ones((15, 15))) == 0).astype(np.float32)
    B = g(im * livre[..., None], 60) / np.maximum(g(livre, 60), 1e-4)[..., None]
    d = np.abs(im - B).max(2)
    m = d > 16
    l, n = label(cv2.dilate(m.astype(np.uint8), np.ones((5, 5)))); t = np.bincount(l.ravel()); t[0] = 0
    figs = sorted(np.argsort(t)[::-1][:8], key=lambda k: ((np.nonzero(l == k)[0].mean() > im.shape[0] / 2), np.nonzero(l == k)[1].mean()))
    for nome, k in zip(NOMES, figs):
        r = l == k; ys, xs = np.nonzero(r); y0, y1, x0, x1 = ys.min() - 8, ys.max() + 9, xs.min() - 8, xs.max() + 9
        y0 = max(y0, 0)
        c, b, e, r = im[y0:y1, x0:x1], B[y0:y1, x0:x1], d[y0:y1, x0:x1], r[y0:y1, x0:x1]
        a = np.clip((e - 8) / 34, 0, 1) * r
        cheio = binary_fill_holes(cv2.morphologyEx((a > .5).astype(np.uint8), cv2.MORPH_CLOSE, np.ones((3, 3))) > 0) & (e > 11) & r
        a = np.where(cv2.erode(cheio.astype(np.uint8), np.ones((3, 3))) > 0, 1, a)
        # membros de trás, pintados desbotados: o mais escuro ali perto ainda é claro. Tira a cor da folha de dentro deles
        L = c.mean(2); fundo = b.mean(2)
        esc = percentile_filter(np.where(a > .9, L, 255), 12, 13); esc = g(esc.astype(np.float32), 3)
        z = (np.clip((esc - 34) / 22, 0, 1) * (a > .9)).astype(np.float32); z = cv2.morphologyEx(z, cv2.MORPH_OPEN, np.ones((9, 9)))
        lz, nz = label(z > .4); tz = np.bincount(lz.ravel()); tz[0] = 0
        z *= cv2.dilate(np.isin(lz, np.nonzero(tz > 500)[0]).astype(np.uint8), np.ones((9, 9))); z = g(z, 2)
        q = np.clip(1 - (esc - 14) / fundo, .30, 1); q = 1 - (1 - q) * z
        c = np.clip((c - b * (1 - q[..., None])) / q[..., None], 3, 255); c *= (1 - .32 * z)[..., None]
        dentro = (cv2.erode((a > .98).astype(np.uint8), np.ones((3, 3))) > 0).astype(np.float32)
        sp = g(c * dentro[..., None], 2) / np.maximum(g(dentro, 2), 1e-3)[..., None]
        c = np.where((dentro > 0)[..., None] | (g(dentro, 2) < .02)[..., None], c, sp)
        # contraste da vila à noite: sombra funda, brasa acesa
        l_ = (c * [.11, .59, .30]).sum(-1) / 255; brasa = np.clip((c[..., 2] - c[..., 0] - 62) / 60, 0, 1); brasa *= c[..., 2] > 120
        madeira = np.clip((c[..., 2] - c[..., 0] - 14) / 26, 0, 1) * (1 - brasa)
        n_ = np.clip(l_ * 1.05, 0, 1) ** 1.18 * .92; f = (n_ / np.maximum(l_, .02))[..., None]
        fr = c * f * np.array([1.07, 1.0, .93]) * (1 - .22 * madeira)[..., None]
        fo = np.clip(c * np.array([.95, 1.12, 1.18]), 0, 255); br = np.maximum(brasa, g(brasa.astype(np.float32), 1.2))[..., None]
        c = np.clip(fr * (1 - br) + fo * br, 0, 255)
        ys, xs = np.nonzero(a > .5); corpo = cv2.morphologyEx((a > .5).astype(np.uint8), cv2.MORPH_OPEN, np.ones((41, 41))) > 0
        meio = np.nonzero(corpo)[1].mean()
        o = np.zeros((H, W, 4), np.float32); px, py = round(W / 2 - meio), PE - ys.max()
        h, w = a.shape; yy0, xx0 = max(py, 0), max(px, 0); s = np.dstack([c, a * 255])[yy0 - py:H - py, xx0 - px:W - px]
        o[yy0:yy0 + s.shape[0], xx0:xx0 + s.shape[1]] = s
        o[o[..., 3] < 3] = 0
        cv2.imwrite(f"{SAI}/e03_{nome}.png", o.round().astype(np.uint8), [cv2.IMWRITE_PNG_COMPRESSION, 9]); print(nome, w, h, "corta" if s.shape[0] < h or s.shape[1] < w else "")


folha(sys.argv[1])
