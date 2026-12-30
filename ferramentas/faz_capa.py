"""Capa do menu e ícone do app, das artes de JOHNNY que vieram da cópia Muse do jogo (Kage-muse-importado), já ampliadas 3x.
Uso: python3 ferramentas/faz_capa.py <pasta com capa.png e icone.png>

Da capa saem só SELECIONAR ZONA e CONTROLES, que o menu escreve de verdade junto com a ARENA; título, nome e JOGAR são os da pintura."""
import cv2, numpy as np, sys
from PIL import Image, ImageDraw
G = sys.argv[1] + "/"; R = "app/src/main/"
c = cv2.resize(cv2.imread(G + "capa.png"), (2400, 1079), interpolation=cv2.INTER_AREA)
x0, x1, y0, y1 = 270, 790, 770, 945; p = c[y0:y1, x0:x1]
m = (p.max(2) > 52).astype(np.uint8); m = cv2.dilate(m, np.ones((13, 13), np.uint8)); cv2.imwrite("/tmp/b1/mascara.png", m * 255)
q = cv2.inpaint(p, m, 9, cv2.INPAINT_TELEA); k = cv2.GaussianBlur(m.astype(np.float32), (0, 0), 3)[..., None]
liso = cv2.GaussianBlur(q, (0, 0), 7) + np.random.RandomState(3).normal(0, 1.3, q.shape); c[y0:y1, x0:x1] = np.clip(p * (1 - np.minimum(k * 1.6, 1)) + liso * np.minimum(k * 1.6, 1), 0, 255)
Image.fromarray(c[..., ::-1]).save(R + "assets/menu/capa.webp", quality=90, method=6)
i = Image.open(G + "icone.png").convert("RGB"); n = i.width; F = n // 2
a = cv2.copyMakeBorder(np.array(i), F, F, F, F, cv2.BORDER_REFLECT_101); b = cv2.GaussianBlur(a, (0, 0), 24) * .55; w = np.zeros(a.shape[:2], np.float32); w[F + 10:-F - 10, F + 10:-F - 10] = 1; w = cv2.GaussianBlur(w, (0, 0), 6)[..., None]
o = Image.fromarray((a * w + b * (1 - w)).astype(np.uint8)); V, CX, CY = int(.735 * n), F + int(.545 * n), F + int(.455 * n)      # o que aparece no ícone, com o rosto no meio
def corte(l): return o.crop((CX - l // 2, CY - l // 2, CX - l // 2 + l, CY - l // 2 + l))
inteiro, visivel = corte(V * 108 // 72), corte(V)
for pasta, k in (("mdpi", 1), ("hdpi", 1.5), ("xhdpi", 2), ("xxhdpi", 3), ("xxxhdpi", 4)):
    d = f"{R}res/mipmap-{pasta}"; t = int(108 * k); inteiro.resize((t, t), Image.LANCZOS).save(f"{d}/ic_launcher_picture.webp", quality=93, method=6)
    t = int(48 * k); f = visivel.resize((t, t), Image.LANCZOS)
    for nome, raio in (("ic_launcher", .22), ("ic_launcher_round", .5)):
        m = Image.new("L", (t * 8, t * 8), 0); ImageDraw.Draw(m).rounded_rectangle((8, 8, t * 8 - 9, t * 8 - 9), t * 8 * raio, fill=255)
        j = f.convert("RGBA"); j.putalpha(m.resize((t, t), Image.LANCZOS)); j.save(f"{d}/{nome}.png", optimize=True)
