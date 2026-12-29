"""Mede cada desenho recortado: por onde passa o meio do corpo, dos pés à cabeça, e a largura em cada altura.
O app usa isso para o corpo sair da forma do desenho anterior e chegar na do novo sem salto.
Uso: python3 ferramentas/mede_poses.py [folha.png] [--pasta=app/src/main/assets/kage/<versão>]   -> medidas.txt na pasta (sem ela, em app/src/main/assets/sprites)"""
import sys, glob, os
import numpy as np
from PIL import Image, ImageDraw
from scipy.ndimage import binary_opening, label
pastas = [a[8:] for a in sys.argv if a.startswith("--pasta=")]; sys.argv = [a for a in sys.argv if not a.startswith("--pasta=")]
P = pastas[0] if pastas else os.path.join(os.path.dirname(__file__), "../app/src/main/assets/sprites")
N = 6                                   # faixas, dos pés (0) à cabeça (5)
linhas, quadros = [], []
for f in sorted(glob.glob(P + "/*.png") + glob.glob(P + "/*.webp")):
    n = os.path.splitext(os.path.basename(f))[0]
    im = Image.open(f).convert("RGBA"); a = np.asarray(im)[..., 3] > 96
    k = max(7, round(im.height / 26))    # apaga espada, lança e fiapos: só o corpo conta
    c = binary_opening(a, np.ones((k, k)))
    l, q = label(c)
    if q > 1:                            # solta só os pedacinhos; tronco e pernas podem vir separados pela faixa clara
        t = np.bincount(l.ravel()); t[0] = 0
        c = np.isin(l, np.nonzero(t > .06 * t.sum())[0])
    ys = np.nonzero(c.any(1))[0]
    topo, pe = ys[0], np.nonzero(a.any(1))[0][-1]
    cx, lw = [], []
    for i in range(N):
        y = pe - (pe - topo) * (i + .5) / N; d = (pe - topo) / N / 2
        faixa = c[int(max(y - d, 0)):int(y + d) + 1]
        xs = np.nonzero(faixa)[1]
        if len(xs) == 0: xs = np.array([cx[-1] if cx else im.width / 2])
        cx.append(float(xs.mean())); lw.append(float((np.percentile(xs, 94) - np.percentile(xs, 6)) / 2 + 3))
    linhas.append(" ".join([n, str(im.width), str(im.height), str(pe), str(topo)] + [f"{v:.1f}" for v in cx + lw]))
    if len(sys.argv) > 1:
        g = Image.new("RGBA", im.size, (90, 100, 120, 255)); g.alpha_composite(im); d = ImageDraw.Draw(g)
        for i in range(N):
            y = pe - (pe - topo) * (i + .5) / N
            d.line([cx[i] - lw[i], y, cx[i] + lw[i], y], fill=(255, 230, 0), width=2); d.ellipse([cx[i] - 3, y - 3, cx[i] + 3, y + 3], fill=(255, 0, 0))
        s = 200 / g.height; g = g.resize((int(g.width * s), 200)); ImageDraw.Draw(g).text((3, 3), n, fill="white"); quadros.append(g)
open(P + "/medidas.txt", "w").write("\n".join(linhas) + "\n")
if quadros:
    o = Image.new("RGB", (1500, 3000)); x = y = 0
    for g in quadros:
        if x + g.width > 1500: x = 0; y += 202
        o.paste(g.convert("RGB"), (x, y)); x += g.width + 2
    o.crop((0, 0, 1500, y + 202)).save(sys.argv[1])
