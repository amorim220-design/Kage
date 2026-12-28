"""Ícone do app a partir da imagem do JOHNNY, sem redesenhar nada: só o recorte centrado no rosto, em cada tamanho.
Uso: python3 ferramentas/faz_icone.py <imagem original>"""
import sys
from PIL import Image, ImageDraw
o = Image.open(sys.argv[1]).convert("RGB"); R = "app/src/main/res"
S, CX, CY = 1150, 1024, 920                       # o que aparece no ícone; os olhos ficam perto do meio
def corte(l): return o.crop((CX - l // 2, CY - l // 2, CX - l // 2 + l, CY - l // 2 + l))
inteiro, visivel = corte(S * 108 // 72), corte(S)  # o Android recorta a camada de 108 e mostra os 72 do meio
for pasta, k in (("mdpi", 1), ("hdpi", 1.5), ("xhdpi", 2), ("xxhdpi", 3), ("xxxhdpi", 4)):
    p = f"{R}/mipmap-{pasta}"
    n = int(108 * k); inteiro.resize((n, n), Image.LANCZOS).save(f"{p}/ic_launcher_picture.webp", quality=92, method=6)
    n = int(48 * k); f = visivel.resize((n, n), Image.LANCZOS)
    for nome, raio in (("ic_launcher", .22), ("ic_launcher_round", .5)):
        m = Image.new("L", (n * 8, n * 8), 0); ImageDraw.Draw(m).rounded_rectangle((8, 8, n * 8 - 9, n * 8 - 9), n * 8 * raio, fill=255)
        i = f.convert("RGBA"); i.putalpha(m.resize((n, n), Image.LANCZOS)); i.save(f"{p}/{nome}.png", optimize=True)
print("ícone pronto")
