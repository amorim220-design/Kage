"""Recorta os objetos do pacote do JOHNNY (fundo claro e liso) para a fase, com borda limpa e a luz fria da vila.
Uso: python3 ferramentas/faz_objetos.py <pasta com O01_A.png ...>   grava em app/src/main/assets/objetos/"""
import os, sys
import cv2
import numpy as np
from scipy.ndimage import label, gaussian_filter

SAI = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../app/src/main/assets/objetos")

# nome: arquivo, caixa (x0,y0,x1,y1 em partes da imagem), altura final em px, escurece, quanto da cor da vila
PECAS = {
    "escada": ("O01_A", (0, 0, 1, 1), 900, .78, .25),
    "barricada": ("O13_A", (0, 0, 1, 1), 330, .72, .25),
    "barricada_rota": ("O13_B", (0, 0, 1, 1), 330, .72, .25),
    "caixa": ("O14_A", (0, 0, 1, 1), 240, .70, .20),
    "caixa_rota": ("O14_B", (0, 0, 1, 1), 240, .70, .20),
    "lanterna_apagada": ("O15_A", (0, 0, 1, 1), 260, .60, .10),
    "sino": ("O16_B", (0, 0, 1, 1), 420, .75, .20),
    "contrapeso": ("O18_A", (0, 0, 1, 1), 560, .75, .20),
    "nucleo": ("O23_B", (0, 0, 1, 1), 200, 1, 0),
    "frasco": ("O24_A", (0, 0, 1, 1), 170, 1, 0),
    "pedras": ("O30_A", (0, 0, 1, 1), 300, .50, .45),
    "mato": ("O31_A", (0, 0, 1, 1), 420, .72, .20),
    "portao": ("O32_A", (0, 0, 1, 1), 620, .80, .10),
    "degraus_madeira": ("O33_A", (0, 0, .46, 1), 330, .80, .15),
    "abrigo": ("O34_B", (0, 0, 1, 1), 420, .80, .15),
    "forja": ("O34_A", (0, .38, .55, .64), 170, .80, .10),
    "banco": ("O34_A", (0, .66, .60, 1), 150, .72, .20),
    "bandeiras": ("O36_B", (0, 0, 1, 1), 520, .75, .15),
    "rede": ("O37_B", (0, 0, 1, 1), 420, .75, .15),
    "laje_terra": ("O38_A", (0, 0, 1, .32), 110, .75, .30),
    "laje_pedra": ("O38_A", (0, .34, 1, .63), 110, .85, .20),
    "tabuas": ("O38_A", (0, .66, 1, 1), 110, .52, .35),
    "entulho": ("O39_A", (0, 0, 1, 1), 260, .80, .10),
}
VILA = np.array([1.12, 1.0, .82])  # azul, verde, vermelho


def recorta(im):
    """Alfa pela distância do fundo, que é medido na borda e varia devagar."""
    h, w = im.shape[:2]
    m = np.zeros((h, w), bool); b = max(6, min(h, w) // 40); m[:b] = m[-b:] = True; m[:, :b] = m[:, -b:] = True
    y, x = np.mgrid[0:h, 0:w] / max(h, w); A = np.dstack([np.ones_like(x), x, y, x * x, y * y, x * y])
    F = np.empty_like(im)
    for c in range(3):
        v = im[..., c]; ok = m & (np.abs(v - np.median(v[m])) < 14)
        k = np.linalg.lstsq(A[ok], v[ok], rcond=None)[0]; F[..., c] = A @ k
    d = np.abs(im - F).max(2); d = cv2.GaussianBlur(d, (0, 0), .7)
    a = np.clip((d - 9) / 46, 0, 1)
    l, n = label(a > .25); t = np.bincount(l.ravel()); t[0] = 0
    a *= np.isin(l, np.nonzero(t > max(60, t.max() * .0006))[0]) | (cv2.dilate((a > .25).astype(np.uint8), np.ones((3, 3))) > 0)
    # sombra do chão: cinza, clara e sem detalhe
    sat = im.max(2) - im.min(2); claro = im.mean(2) / np.maximum(F.mean(2), 1)
    borda = np.hypot(cv2.Sobel(im.mean(2), cv2.CV_32F, 1, 0), cv2.Sobel(im.mean(2), cv2.CV_32F, 0, 1))
    s = (sat < 16) & (claro > .62) & (gaussian_filter(borda, 3) < 26)
    s = cv2.morphologyEx(s.astype(np.uint8), cv2.MORPH_OPEN, np.ones((7, 7))) > 0
    ls, ns = label(s); fora = np.zeros_like(s)
    livre = cv2.dilate((a < .2).astype(np.uint8), np.ones((9, 9))) > 0
    for k in np.unique(ls[livre & s]):
        if k: fora |= ls == k
    a = np.where(cv2.GaussianBlur(fora.astype(np.float32), (0, 0), 1.2) > .4, 0, a)
    # cor de dentro na borda, sem o claro da folha
    dentro = (cv2.erode((a > .97).astype(np.uint8), np.ones((3, 3))) > 0).astype(np.float32)
    g = lambda q, r: cv2.GaussianBlur(q, (0, 0), r)
    sp = g(im * dentro[..., None], 3) / np.maximum(g(dentro, 3), 1e-3)[..., None]
    k = (dentro > 0)[..., None] | (g(dentro, 3) < .02)[..., None]
    return np.where(k, im, sp), a


def faz(pasta):
    os.makedirs(SAI, exist_ok=True)
    for nome, (arq, cx, alt, esc, azul) in PECAS.items():
        im = cv2.imread(f"{pasta}/{arq}.png").astype(np.float32); h, w = im.shape[:2]
        im = im[int(cx[1] * h):int(cx[3] * h), int(cx[0] * w):int(cx[2] * w)]
        cor, a = recorta(im)
        ys, xs = np.nonzero(a > .5); y0, y1, x0, x1 = max(ys.min() - 3, 0), ys.max() + 4, max(xs.min() - 3, 0), xs.max() + 4
        cor, a = cor[y0:y1, x0:x1], a[y0:y1, x0:x1]
        e = alt / a.shape[0]; tam = (round(a.shape[1] * e), alt)
        pm = cv2.resize(np.dstack([cor * a[..., None], a * 255]), tam, interpolation=cv2.INTER_AREA)
        al = pm[..., 3:] / 255; cor = pm[..., :3] / np.maximum(al, 1e-3)
        cinza = cor.mean(2, keepdims=True); cor = (cor * (1 - azul * .5) + cinza * azul * .5) * (1 + (VILA - 1) * azul * 2) * esc
        o = np.dstack([np.clip(cor, 0, 255), al * 255]).astype(np.uint8)
        cv2.imwrite(f"{SAI}/{nome}.webp", o, [cv2.IMWRITE_WEBP_QUALITY, 90]); print(nome, o.shape[1], o.shape[0], os.path.getsize(f"{SAI}/{nome}.webp") // 1024, "KB")


if __name__ == "__main__":
    faz(sys.argv[1])
