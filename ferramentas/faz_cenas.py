"""Monta os quadros das cenas (abertura, Mei, fim) com as pinturas do projeto e os desenhos do Kage e da Nami.

Uso: python3 faz_cenas.py <pasta kage-f01> [nome ...]     Saída: app/src/main/assets/cenas/*.webp (1920x1080)
São provisórios: quando as cenas pintadas C01 e C02 chegarem, basta gravar por cima com o mesmo nome.
"""
import sys, os
import numpy as np
from PIL import Image, ImageFilter, ImageDraw, ImageChops

K = sys.argv[1]; SO = sys.argv[2:]
RAIZ = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
A = RAIZ + '/app/src/main/assets/'; SAI = A + 'cenas/'; os.makedirs(SAI, exist_ok=True)
W, H = 1920, 1080
rng = np.random.default_rng(7)


def abre(p): return Image.open(p).convert('RGBA')
def kage(pasta, n): return abre(f'{K}/kage-normal-completo/{pasta}/transparent/{n:03d}.png')
def nami(n): return abre(f'{K}/fase-1/arte/nami/{n}.webp')
def objeto(n): return abre(f'{K}/fase-1/arte/objetos/{n}.webp')
def sala(n): return abre(A + f'salas/{n}.webp')


def recorta(i): return i.crop(i.getchannel('A').point(lambda v: 255 if v > 8 else 0).getbbox())


def tinge(i, cor=(1, 1, 1), luz=1.0):
    a = np.asarray(i).astype(np.float32); a[..., :3] = np.clip(a[..., :3] * np.array(cor) * luz, 0, 255)
    return Image.fromarray(a.astype(np.uint8), 'RGBA')


def poe(q, i, alto, x, pe, cor=(1, 1, 1), luz=1.0, vira=False, borra=0.0, sombra=True, contorno=None, lado=1):
    """Põe um recorte com o pé em [pe] e o meio em [x]. contorno: cor da luz que raspa a borda pelo lado dado."""
    i = recorta(i)
    if vira: i = i.transpose(Image.FLIP_LEFT_RIGHT)
    i = i.resize((max(1, round(i.width * alto / i.height)), round(alto)), Image.LANCZOS)
    if alto > 500: i = i.filter(ImageFilter.UnsharpMask(2.2, 70, 2))
    al = i.getchannel('A'); i = tinge(i, cor, luz)
    if contorno:
        d = round(alto * .014) + 1
        borda = ImageChops.subtract(al, ImageChops.offset(al, -lado * d, d // 2)).filter(ImageFilter.GaussianBlur(d * .7))
        a = np.asarray(i).astype(np.float32); b = np.asarray(borda).astype(np.float32)[..., None] / 255
        a[..., :3] = np.clip(a[..., :3] + b * np.array(contorno, np.float32), 0, 255); i = Image.fromarray(a.astype(np.uint8), 'RGBA')
    if borra: i = i.filter(ImageFilter.GaussianBlur(borra))
    if sombra:
        s = Image.new('L', (W, H), 0); ImageDraw.Draw(s).ellipse([x - i.width * .46, pe - alto * .05, x + i.width * .46, pe + alto * .035], fill=190)
        q.paste((4, 6, 12), (0, 0), s.filter(ImageFilter.GaussianBlur(14)))
    q.alpha_composite(i, (round(x - i.width / 2), round(pe - i.height)))


def luz(q, x, y, rx, ry, cor, forca):
    """Soma um clarão redondo."""
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    d = np.clip(1 - np.sqrt(((xx - x) / rx) ** 2 + ((yy - y) / ry) ** 2), 0, 1) ** 1.8
    a = np.asarray(q.convert('RGB')).astype(np.float32) / 255; l = d[..., None] * np.array(cor, np.float32) / 255 * forca
    # clareia o que existe mais do que cobre
    a = a * (1 + l * 1.6) + l * .22
    return Image.fromarray((np.clip(a, 0, 1) * 255).astype(np.uint8)).convert('RGBA')


def raio(q, x0, x1, largura, cor, forca, ate=H):
    m = Image.new('L', (W, H), 0); ImageDraw.Draw(m).polygon([(x0 - largura * .4, -40), (x0 + largura * .4, -40), (x1 + largura, ate), (x1 - largura, ate)], fill=255)
    m = np.asarray(m.filter(ImageFilter.GaussianBlur(46))).astype(np.float32) / 255 * np.linspace(1, .35, H)[:, None]
    a = np.asarray(q.convert('RGB')).astype(np.float32); a += m[..., None] * np.array(cor, np.float32) * forca
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)).convert('RGBA')


def nevoa(q, y, alto, cor, forca, semente):
    r = np.random.default_rng(semente); n = np.zeros((H, W), np.float32)
    for f, p in ((4, .55), (9, .3), (20, .15)):
        n += np.asarray(Image.fromarray(r.random((max(2, f // 2), f)).astype(np.float32)).resize((W, H), Image.BICUBIC)) * p
    faixa = np.exp(-((np.arange(H) - y) / alto) ** 2)[:, None]; m = np.clip(n * 1.5 - .3, 0, 1) * faixa * forca
    a = np.asarray(q.convert('RGB')).astype(np.float32); a = a * (1 - m[..., None]) + np.array(cor, np.float32) * m[..., None]
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)).convert('RGBA')


def ciscos(q, n, cor, area, tam=(1, 3), semente=1):
    r = np.random.default_rng(semente); c = Image.new('RGB', (W, H)); d = ImageDraw.Draw(c)
    for _ in range(n):
        x, y, t = r.uniform(area[0], area[2]), r.uniform(area[1], area[3]), r.uniform(*tam); f = r.uniform(.3, 1)
        d.ellipse([x - t, y - t, x + t, y + t], fill=tuple(int(v * f) for v in cor))
    brilho = ImageChops.add(c.filter(ImageFilter.GaussianBlur(1)), c.filter(ImageFilter.GaussianBlur(7)))
    return ImageChops.add(q.convert('RGB'), brilho).convert('RGBA')


def acaba(q, nome, vinheta=.62):
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32); d = np.sqrt(((xx - W / 2) / (W * .62)) ** 2 + ((yy - H / 2) / (H * .66)) ** 2)
    v = 1 - vinheta * np.clip(d - .35, 0, 1) ** 1.3
    a = np.asarray(q.convert('RGB')).astype(np.float32) * v[..., None]
    a += rng.normal(0, 1.6, (H, W, 1))                       # tira as faixas do escuro
    i = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)); i.save(SAI + nome + '.webp', quality=88, method=6); print(nome, os.path.getsize(SAI + nome + '.webp') // 1024, 'KB')


def cripta(chao=800):
    """Parede de pedra ao fundo e chão de laje até a frente."""
    q = Image.new('RGBA', (W, H), (8, 10, 18, 255)); p = sala('parede_cripta').resize((W + 300, round(1314 * (W + 300) / 2048)), Image.LANCZOS)
    q.alpha_composite(tinge(p.filter(ImageFilter.GaussianBlur(2.0)), (.80, .92, 1.15), .85).crop((120, 160, 120 + W, 160 + chao)), (0, 0))
    # o chão: as lajes achatadas em perspectiva
    c = sala('miolo_pedra').convert('RGB'); c = c.resize((W, W * c.height // c.width), Image.LANCZOS)
    g = np.asarray(c).astype(np.float32); out = np.zeros((H - chao, W, 3), np.float32)
    for k in range(H - chao):
        t = (k + 8) / (H - chao + 8); esc = .42 + 1.0 * t; prof = int(520 * (1 - .32 / (.32 + t))) % g.shape[0]
        xs = ((np.arange(W) - W / 2) / esc + W / 2).astype(int) % W; out[k] = g[prof, xs] * (.75 + .55 * t)
    ch = Image.fromarray(np.clip(out * np.array([.85, .95, 1.15]), 0, 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(.8)); q.paste(ch, (0, chao))
    s = Image.new('L', (W, H), 0); ImageDraw.Draw(s).rectangle([0, chao - 26, W, chao + 20], fill=200); q.paste((3, 5, 10), (0, 0), s.filter(ImageFilter.GaussianBlur(18)))
    return q


AZUL = (92, 190, 255); LUA = (120, 160, 235); BRASA = (255, 150, 70)


def abertura_1():
    q = cripta(); poe(q, objeto('entulho'), 250, 1690, 850, (.7, .8, 1), .55, borra=2); poe(q, objeto('lanterna_apagada'), 330, 250, 835, (.7, .8, 1), .6, borra=1.5); poe(q, objeto('pedras'), 150, 1420, 830, luz=.5, borra=1.5)
    q = raio(q, 1150, 760, 250, LUA, .34)
    poe(q, kage('12-morte', 9), 300, 720, 965, (.86, .95, 1.12), .92, contorno=(90, 130, 190), lado=1)
    q = luz(q, 1240, 780, 760, 520, AZUL, .95); poe(q, nami('cabeca_baixa'), 400, 1240, 950, vira=True, sombra=False, luz=1.12); q = luz(q, 1240, 780, 420, 300, AZUL, .22)
    q = nevoa(q, 985, 90, (60, 86, 130), .5, 3); q = ciscos(q, 70, AZUL, (980, 380, 1520, 940), semente=4); acaba(q, 'abertura_1')


def abertura_2():
    q = cripta(840); poe(q, objeto('bandeiras'), 640, 260, 640, (.7, .8, 1), .5, sombra=False, borra=2); q = raio(q, 1500, 1120, 270, LUA, .30)
    poe(q, kage('12-morte', 3), 640, 690, 1010, (.88, .96, 1.12), .98, contorno=(80, 140, 200), lado=1)
    q = luz(q, 1320, 720, 860, 640, AZUL, .85); poe(q, nami('sentada'), 560, 1330, 985, vira=True, sombra=False, luz=1.12); q = luz(q, 1320, 720, 460, 380, AZUL, .22)
    q = nevoa(q, 1010, 80, (60, 86, 130), .45, 5); q = ciscos(q, 80, AZUL, (1000, 260, 1680, 960), semente=6); acaba(q, 'abertura_2')


def pintura(n, corta, desfoca=.6):
    i = Image.open(f'{K}/imagens/F01-Z0{n}_A.jpg').convert('RGB').crop(corta).resize((W, H), Image.LANCZOS).filter(ImageFilter.UnsharpMask(2, 60, 2))
    return (i.filter(ImageFilter.GaussianBlur(desfoca)) if desfoca else i).convert('RGBA')


def abertura_3():
    q = pintura(1, (210, 90, 1280, 692)); a = np.asarray(q.convert('RGB')).astype(np.float32); q = Image.fromarray(np.clip(a * 1.25, 0, 255).astype(np.uint8)).convert('RGBA')
    poe(q, kage('12-morte', 0), 300, 1180, 968, (.80, .90, 1.10), .85, vira=True, contorno=(80, 110, 170), lado=-1)
    q = luz(q, 930, 890, 420, 300, AZUL, .7); poe(q, nami('parada'), 165, 930, 975, vira=True, sombra=False, luz=1.15)
    q = nevoa(q, 1000, 120, (70, 92, 140), .5, 8); q = ciscos(q, 40, AZUL, (780, 760, 1080, 980), semente=9); acaba(q, 'abertura_3')


def mei_1():
    q = pintura(4, (400, 160, 1280, 655), .8); q = nevoa(q, 560, 130, (56, 76, 122), .5, 11)
    q = luz(q, 1330, 800, 720, 420, BRASA, .7); poe(q, objeto('abrigo'), 760, 1360, 1000, (1, .97, .95), 1.0); q = luz(q, 1300, 760, 560, 420, BRASA, .75)
    poe(q, kage('12-morte', 0), 500, 640, 985, (.95, .95, 1.05), .95, contorno=(230, 140, 70), lado=1)
    q = luz(q, 330, 850, 360, 280, AZUL, .6); poe(q, nami('sentada'), 240, 330, 975, sombra=False, luz=1.12)
    q = ciscos(q, 60, BRASA, (1080, 300, 1660, 900), semente=13); acaba(q, 'mei_1')


def mei_2():
    q = pintura(4, (560, 40, 1280, 445), 6); a = np.asarray(q.convert('RGB')).astype(np.float32) * .7; q = Image.fromarray(a.astype(np.uint8)).convert('RGBA')
    poe(q, objeto('forja'), 420, 1560, 1050, (1, .9, .85), .8, borra=5); q = luz(q, 1500, 860, 620, 420, BRASA, .7)
    poe(q, kage('15-interacao-pegar', 7), 860, 760, 1075, (.92, .96, 1.08), 1.0, contorno=(120, 200, 255), lado=1)
    poe(q, objeto('nucleo'), 150, 1235, 575, sombra=False, luz=1.1); q = luz(q, 1235, 505, 640, 560, AZUL, 1.0)
    d = Image.new('RGB', (W, H)); g = ImageDraw.Draw(d); r = np.random.default_rng(21)
    for _ in range(9):
        x, y = 1235., 505.; ang = r.uniform(0, 6.28); pts = [(x, y)]
        for _ in range(7): ang += r.normal(0, .55); x += np.cos(ang) * r.uniform(18, 40); y += np.sin(ang) * r.uniform(18, 40); pts.append((x, y))
        g.line(pts, fill=(150, 215, 255), width=3)
    q = ImageChops.add(q.convert('RGB'), ImageChops.add(d.filter(ImageFilter.GaussianBlur(1.2)), d.filter(ImageFilter.GaussianBlur(12)))).convert('RGBA')
    q = ciscos(q, 90, AZUL, (980, 260, 1500, 800), semente=22); acaba(q, 'mei_2')


def floresta():
    q = Image.open(f'{K}/imagens/F01-L00.jpg').convert('RGB').resize((W, H), Image.LANCZOS).convert('RGBA')
    for k, (n, x, alto, b, l) in enumerate((('a', 1500, 620, 5, .42), ('c', 1150, 560, 5, .40), ('b', 1780, 760, 3, .5), ('a', 180, 700, 3, .5), ('c', 480, 520, 5, .4), ('b', 1330, 820, 2, .6))):
        poe(q, sala('p_arvore_' + n), alto, x, 860, (.8, .9, 1.15), l, vira=k % 2 == 1, borra=b, sombra=False)
        if k in (1, 4): q = nevoa(q, 800, 170, (64, 88, 138), .7, 30 + k)
    poe(q, sala('p_torii'), 620, 1290, 900, (.95, .95, 1.05), .95, borra=.8); c = sala('pele_terra').resize((round(2340 * 1.1), round(404 * 1.1)), Image.LANCZOS)
    q = nevoa(q, 860, 90, (70, 96, 150), .6, 34); q.alpha_composite(tinge(c, (.9, 1, 1.12), .85).crop((200, 40, 200 + W, 444)), (0, 780))
    q = luz(q, 1290, 620, 520, 520, LUA, .7)
    poe(q, kage('12-morte', 0), 350, 700, 975, (.85, .93, 1.1), .9, contorno=(110, 150, 220), lado=1); q = luz(q, 1010, 880, 380, 300, AZUL, .7); poe(q, nami('olha_tras'), 200, 1010, 975, sombra=False, luz=1.12)
    f = Image.open(A + 'parallax/f01_l05.webp').convert('RGBA').resize((W, H), Image.LANCZOS); q.alpha_composite(tinge(f, luz=.6).filter(ImageFilter.GaussianBlur(3)))
    q = ciscos(q, 40, AZUL, (860, 760, 1180, 980), semente=35); acaba(q, 'floresta')


for f in (abertura_1, abertura_2, abertura_3, mei_1, mei_2, floresta):
    if not SO or f.__name__ in SO: f()
