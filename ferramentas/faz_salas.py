"""Prepara o cenário das salas da fase 1 a partir das pinturas e objetos do pacote: prédios recortados das quatro zonas, o chão que
acompanha qualquer relevo, as paredes de dentro e o fundo de cada lugar.
Uso: python3 ferramentas/faz_salas.py <pasta com os originais O*.png>"""
import sys, os, cv2, numpy as np
F = sys.argv[1]; A = 'app/src/main/assets/'; S = A + 'salas/'; os.makedirs(S, exist_ok=True)
rs = np.random.RandomState(3)


def grava(n, im, q=88):
    im = np.clip(im, 0, 255).astype(np.uint8); cv2.imwrite(S + n + '.webp', im, [cv2.IMWRITE_WEBP_QUALITY, q]); print(n, im.shape[1], im.shape[0], im.shape[2], os.path.getsize(S + n + '.webp') // 1024, 'KB')


def noite(im, f=(.98, .74, .56), g=1.12, k=.62):
    """Tinta dos objetos, pintados em luz neutra, para a noite azul da aldeia. im em BGR 0 a 255."""
    x = (im.astype(np.float32) / 255) ** g; l = x @ np.array([.11, .59, .30], np.float32); x = x * .7 + l[..., None] * .3
    return x * np.array(f, np.float32) * 255 * k * 1.55


def ruido(h, w, passos, semente, volta=True):
    r = np.random.RandomState(semente); o = np.zeros((h, w), np.float32); s = 0
    for p, a in passos:
        c = r.rand(max(2, int(h / p) + 1), max(2, int(round(w / p)))).astype(np.float32)
        if volta: c = np.hstack([c, c[:, :3]])
        m = cv2.resize(c, (int(w * c.shape[1] / (c.shape[1] - (3 if volta else 0))), h), interpolation=cv2.INTER_CUBIC)[:, :w]; o += m * a; s += a
    return o / s


# ------------------------------------------------------------------ prédios das pinturas
PECAS = {'templo': (1, (455, 40, 1280, 585), [(470, 560), (478, 262), (560, 170), (690, 60), (740, 60), (1090, 190), (1280, 250), (1280, 585), (900, 580), (470, 580)]),
         'forja_a': (2, (95, 100, 575, 575), [(110, 560), (140, 210), (230, 120), (420, 170), (520, 280), (560, 300), (560, 575), (110, 575)]),
         'forja_b': (2, (540, 130, 1090, 590), [(555, 560), (560, 260), (620, 215), (830, 150), (880, 250), (960, 300), (960, 440), (1085, 560), (1085, 588), (555, 585)]),
         'portao_vila': (2, (1040, 240, 1280, 560), [(1050, 300), (1165, 250), (1280, 290), (1280, 560), (1045, 545)]),
         'moinho': (3, (320, 25, 1280, 585), [(330, 560), (420, 480), (660, 360), (690, 190), (760, 40), (1260, 170), (1235, 560), (1230, 585), (340, 585)]),
         'torii': (4, (1095, 190, 1280, 570), [(1105, 240), (1280, 215), (1280, 560), (1100, 560)]),
         'cais': (4, (0, 370, 350, 560), [(0, 395), (110, 390), (240, 420), (340, 470), (330, 490), (140, 500), (130, 555), (0, 555)])}


def predios():
    for n, (z, (x0, y0, x1, y1), pol) in PECAS.items():
        im = cv2.imread(A + 'zones/f01_z0%d.jpg' % z)[y0:y1, x0:x1]; h, w = im.shape[:2]
        big = np.zeros((h, w), np.uint8); cv2.fillPoly(big, [np.array([(max(0, x - x0), max(0, y - y0)) for x, y in pol], np.int32)], 1)
        dil = cv2.dilate(big, np.ones((25, 25))); ero = cv2.erode(big, np.ones((61, 61)))
        g = cv2.cvtColor(im, cv2.COLOR_BGR2GRAY).astype(int); b = im[:, :, 0].astype(int) - im[:, :, 2]
        m = np.full((h, w), cv2.GC_BGD, np.uint8); m[dil > 0] = cv2.GC_PR_BGD; dark = (g < 46) | (b < 22)
        m[(dil > 0) & dark] = cv2.GC_PR_FGD; m[ero > 0] = cv2.GC_PR_FGD; m[(ero > 0) & dark] = cv2.GC_FGD; m[(dil > 0) & (g > 78) & (b > 38)] = cv2.GC_PR_BGD
        cv2.grabCut(cv2.convertScaleAbs(im, alpha=2.0, beta=5), m, None, np.zeros((1, 65)), np.zeros((1, 65)), 6, cv2.GC_INIT_WITH_MASK)
        a = ((m == 1) | (m == 3)).astype(np.uint8)
        k, l, st, _ = cv2.connectedComponentsWithStats(a, connectivity=8)
        for i in range(1, k):
            if st[i, 4] < 260: a[l == i] = 0
        k, l, st, _ = cv2.connectedComponentsWithStats(1 - a, connectivity=4)
        for i in range(1, k):
            if st[i, 4] < 60: a[l == i] = 1
        e = 1.7; W, H = int(w * e), int(h * e)
        big = cv2.resize(im.astype(np.float32), (W, H), interpolation=cv2.INTER_LANCZOS4); big += (big - cv2.GaussianBlur(big, (0, 0), 1.6)) * .75
        al = np.clip((cv2.GaussianBlur(cv2.resize(a.astype(np.float32), (W, H), interpolation=cv2.INTER_CUBIC), (0, 0), 1.3) - .28) / .5, 0, 1)
        y = np.linspace(0, 1, H)[:, None]; al *= np.clip((1 - y) / .05, 0, 1); x = np.linspace(0, 1, W)[None]
        if n == 'templo': al *= np.clip((1 - x) / .06, 0, 1)
        if n == 'portao_vila':      # o caminho atrás do arco se desfaz na névoa
            al *= np.where(y < .30, 1, np.clip(x / .10, 0, 1) * np.clip((1 - x) / .10, 0, 1)) * np.clip((1 - y) / .22, 0, 1); al *= np.clip(x / .03, 0, 1) * np.clip((1 - x) / .05, 0, 1)
        if n == 'torii':            # a pintura só mostra o lado esquerdo do arco: recorta a madeira e a corda e espelha
            q = lambda *p: [np.array([(a / 1.15, b / 1.15) for a, b in p], np.float32)]; m = np.zeros((H * 4, W * 4), np.uint8)
            for pol in (q((34, 84), (60, 86), (226, 94), (226, 138), (66, 134), (46, 116)), q((68, 170), (108, 166), (226, 162), (226, 188), (70, 192)), q((108, 130), (138, 130), (138, 452), (99, 452), (106, 190)), q((200, 128), (226, 128), (226, 170), (204, 170)),
                        q((118, 163), (150, 192), (185, 208), (226, 216), (226, 262), (215, 262), (213, 234), (180, 226), (145, 210), (116, 182))): cv2.fillPoly(m, [(pol[0] * 4).astype(np.int32)], 255)
            m = cv2.GaussianBlur(cv2.resize(m, (W, H), interpolation=cv2.INTER_AREA).astype(np.float32) / 255, (0, 0), .7); e = 196; al = np.minimum(al, m)[:, :e]; big = big[:, :e] * 1.15; al = np.hstack([al, al[:, ::-1]])[:398]; big = np.hstack([big, big[:, ::-1]])[:398]
        if n == 'cais': al *= np.clip(x / .04, 0, 1)
        grava('p_' + n, np.dstack([big * 1.12, al * 255]))


# ------------------------------------------------------------------ chão: uma pele que se dobra pelo relevo (160 px por unidade)
SUP = np.array([.4528, .4514, .4611, .4694, .4722, .4694, .4542, .4458, .4306, .4153, .4194, .4153, .4250, .4306, .4472, .4778, .4958, .5083, .5139, .5194, .5153, .5167, .5125, .4972, .4597, .4306, .4250, .4208, .4222, .4194, .4208, .4208])


def terra():
    """O caminho de hoje, esticado reto. Fica sem a ponte e os degraus, que só existem naquele lugar."""
    im = cv2.imread(A + 'parallax/f01_l04.webp', -1).astype(np.float32); H, W = im.shape[:2]     # linhas 3/8 a 3/8+1/3 da figura inteira (altura 1440)
    alto = 1440.; sup = np.interp(np.arange(W) / (W - 1) * 31, np.arange(32), SUP) * alto - alto * 3 / 8
    CIMA, BAIXO = 74, 330; out = np.zeros((CIMA + BAIXO, W, 4), np.float32)
    mx, my = np.meshgrid(np.arange(W, dtype=np.float32), np.arange(CIMA + BAIXO, dtype=np.float32)); my = my - CIMA + sup[None].astype(np.float32)
    r = cv2.remap(im, mx, my, cv2.INTER_LINEAR, borderMode=cv2.BORDER_CONSTANT)
    # trechos bons, sem degraus nem ponte, emendados com esfumado
    tr = [(0, 540), (860, 1430), (2230, 2560)]; ov = 90; q = [r[:, a:b] for a, b in tr]; peças = [q[0], q[2][:, ::-1], q[1], q[0][:, ::-1], q[2], q[1][:, ::-1]]
    o = peças[0]
    for p in peças[1:]:
        k = np.linspace(0, 1, ov)[None, :, None]; o = np.hstack([o[:, :-ov], o[:, -ov:] * (1 - k) + p[:, :ov] * k, p[:, ov:]])
    k = np.linspace(0, 1, ov)[None, :, None]; o = np.hstack([o[:, -ov:] * (1 - k) + o[:, :ov] * k, o[:, ov:-ov]])
    # por baixo, rocha escura sem buraco nenhum
    y = np.arange(o.shape[0])[:, None]; a = o[..., 3:] / 255; cheio = np.clip((y - CIMA - 20) / 30, 0, 1)[..., None]
    fundo = np.array([14, 10, 7], np.float32)[None, None]; o[..., :3] = o[..., :3] * a + fundo * (1 - a); o[..., 3:] = 255 * np.maximum(a, cheio)
    esc = np.clip((y - CIMA - 190) / 130, 0, 1)[..., None]; o[..., :3] = o[..., :3] * (1 - esc) + fundo * esc
    o[..., :3] *= (1 + .35 * np.clip((y - CIMA - 40) / 60, 0, 1) * np.clip(1 - (y - CIMA - 100) / 160, 0, 1))[..., None]
    grava('pele_terra', o)


def tira(nome, y0, y1, topo):
    """Uma laje dos objetos (vista de frente, com um pouco de cima): devolve o miolo que se repete e a linha onde se pisa."""
    im = cv2.imread(f'{F}/O38_A.png').astype(np.float32); p = im[y0:y1, 250:1170]; return p


def remenda(o, ov):
    k = np.linspace(0, 1, ov)[None, :, None]; return np.hstack([o[:, -ov:] * (1 - k) + o[:, :ov] * k, o[:, ov:-ov]])


def amostra(i, B=False):
    """Os seis quadrados de material: 0 pedra 1 madeira 2 areia 3 metal 4 pano 5 gelo."""
    im = cv2.imread(f'{F}/O40_{"B" if B else "A"}.png').astype(np.float32); x = (190, 736)[i % 2]; y = (90, 640, 1188)[i // 2]; return im[y:y + 490, x:x + 490]


def alvenaria(w, h, fl, sem, junta=5, claro=1.0):
    """Parede de blocos: cada bloco é um pedaço diferente da pedra pintada, com luz em cima, sombra embaixo, musgo e rachaduras."""
    r = np.random.RandomState(sem); ped = np.hstack([amostra(0), amostra(0, True)]); lum = np.zeros((h, w, 3), np.float32); y = 0; alt = np.zeros((h, w), np.float32)
    while y < h:
        fh = int(fl * r.uniform(.85, 1.2)); x = -int(r.rand() * fl * 1.5); x0 = x
        cortes = [x]
        while cortes[-1] < w: cortes.append(cortes[-1] + int(fl * r.uniform(1.2, 2.4)))
        for a, b in zip(cortes, cortes[1:]):
            bw, bh = b - a, fh; sx, sy = r.randint(0, max(1, ped.shape[1] - bw - 1)) if ped.shape[1] > bw + 1 else 0, r.randint(0, max(1, 490 - bh - 1))
            t = cv2.resize(ped[sy:sy + bh, sx:sx + bw], (bw, bh)); t = t[:, ::-1] if r.rand() < .5 else t; t = t * r.uniform(.72, 1.22) * np.array([1, r.uniform(.96, 1.03), r.uniform(.94, 1.05)])
            u, v = np.meshgrid(np.arange(bw), np.arange(bh)); d = np.minimum(np.minimum(u, bw - 1 - u), np.minimum(v, bh - 1 - v)).astype(np.float32) + (ruido(bh, bw, ((14, 1), (6, .6)), r.randint(1e6), False) - .5) * 9
            luz = 1 + .55 * np.clip(1 - v / 9., 0, 1) - .40 * np.clip(1 - (bh - 1 - v) / 12., 0, 1) + .12 * np.clip(1 - u / 8., 0, 1)
            m = np.clip((d - junta * .6) / 3, 0, 1); t = t * luz[..., None] * m[..., None] + 6 * (1 - m[..., None])
            A0, A1, B0, B1 = max(a, 0), min(b, w), y, min(y + bh, h)
            if A1 > A0: lum[B0:B1, A0:A1] = t[:B1 - B0, A0 - a:A1 - a]; alt[B0:B1, A0:A1] = m[:B1 - B0, A0 - a:A1 - a]
        y += fh
    n = ruido(h, w, ((220, 1), (90, .7), (30, .3)), sem + 1); lum *= (.55 + .9 * n)[..., None]
    mus = np.clip((ruido(h, w, ((160, 1), (40, .8), (9, .7)), sem + 2) - .56) * 6, 0, 1)[..., None] * .55
    lum = lum * (1 - mus) + lum * np.array([.75, 1.25, .85]) * mus + np.array([10, 22, 12]) * mus * .6
    return lum * claro


def musgo_topo(w, h, sem):
    """Tufos de capim na beira, os mesmos do caminho da aldeia. A raiz fica no meio da altura."""
    r = np.random.RandomState(sem); cap = cv2.imread(A + 'cena/capim.webp', -1).astype(np.float32); c = cap.shape[1] // 4; o = np.zeros((h, w, 4), np.float32); onda = ruido(4, w, ((190, 1), (60, .4)), sem)[0]; x = 0
    while x < w - 70:
        if r.rand() < np.clip((onda[x] - .47) * 6, 0, .95):
            t = cap[:, (k := r.randint(4)) * c:(k + 1) * c]; L = int(r.uniform(46, 84)); t = cv2.resize(t, (L, int(L * t.shape[0] / c)), interpolation=cv2.INTER_AREA); t = t[:, ::-1] if r.rand() < .5 else t; t[..., :3] *= r.uniform(.8, 1.3)
            alto = min(t.shape[0], h // 2 + 8); sobre(o, t[-alto:], x, h // 2 + 8 - alto)
        x += r.randint(22, 60)
    return o


def sobre(o, p, x, y):
    p = p[max(0, -y):]; y = max(y, 0); h, w = p.shape[:2]; a = p[..., 3:] / 255; q = o[y:y + h, x:x + w]; o[y:y + h, x:x + w, :3] = q[..., :3] * (1 - a) + p[..., :3] * a; o[y:y + h, x:x + w, 3:] = np.maximum(q[..., 3:], p[..., 3:])


def pedra():
    W, CIMA, BAIXO = 2048, 74, 330; o = np.zeros((CIMA + BAIXO, W, 4), np.float32); y = np.arange(CIMA + BAIXO)[:, None]
    par = noite(alvenaria(W, BAIXO + 30, 66, 11), g=1.0, k=.85)
    o[CIMA - 30 + 0:, :, :3] = par[:CIMA + BAIXO - (CIMA - 30)]
    # a face de cima, onde se pisa: lajes largas vistas de quina, molhadas
    topo = noite(remenda(np.hstack([tira('', 765, 880, 0)] * 3)[:, :W + 100], 100)[:, :W], g=1.0, k=.82); topo = cv2.resize(topo, (W, 60)); o[CIMA - 26:CIMA + 34, :, :3] = topo
    br = np.clip((ruido(60, W, ((300, 1), (70, .7)), 5) - .52) * 5, 0, 1)[..., None]; o[CIMA - 26:CIMA + 34, :, :3] += br * np.array([92, 62, 40])
    o[CIMA + 30:CIMA + 48, :, :3] *= np.linspace(.35, 1, 18)[:, None, None]
    o[..., 3:] = 255 * np.clip((y - (CIMA - 26) - (ruido(1, W, ((60, 1), (13, .6)), 8) - .5) * 7) / 2., 0, 1)[..., None]
    esc = np.clip((y - CIMA - 150) / 170, 0, 1)[..., None]; o[..., :3] = o[..., :3] * (1 - esc) + np.array([14, 10, 7]) * esc
    sobre(o, musgo_topo(W, 90, 21), 0, CIMA - 66); grava('pele_pedra', o)


def madeira():
    """Assoalho e pontes: fino, com vigas por baixo."""
    im = cv2.imread(f'{F}/O38_A.png').astype(np.float32); p = im; W = 1600
    topo = im[1310:1440, 150:1250]; frente = im[1476:1536, 150:1250]
    t = noite(cv2.resize(remenda(np.hstack([topo, topo[:, ::-1]])[:, :W + 90], 90)[:, :W], (W, 34)), (.90, .76, .66), g=.95, k=.80); f = noite(cv2.resize(remenda(np.hstack([frente, frente[:, ::-1]])[:, :W + 90], 90)[:, :W], (W, 30)), (.88, .74, .66), g=1.0, k=.60)
    o = np.zeros((110, W, 4), np.float32); C = 30; o[C - 20:C + 14, :, :3] = t; o[C - 20:C + 14, :, 3] = 255; o[C + 14:C + 44, :, :3] = f; o[C + 14:C + 44, :, 3] = 255
    r = np.random.RandomState(4); x = 0
    while x < W:      # juntas das tábuas e pontas desiguais
        w = r.randint(46, 84); cv2.line(o[..., :3].copy(), (x, 0), (x, 5), (0, 0, 0)); o[C - 20:C + 44, x:x + 2, :3] *= .25; o[C - 20:C + 44, x + 2:x + 4, :3] *= 1.35; k = r.uniform(.72, 1.18); o[C - 20:C + 44, x:x + w, :3] *= k; q = r.randint(0, 7); o[C + 44 - q:C + 44, x:x + w, 3] = 0; q = r.randint(0, 4); o[C - 20:C - 20 + q, x:x + w, 3] = 0; x += w
    o[C + 12:C + 20, :, :3] *= np.linspace(.4, 1, 8)[:, None, None]; br = np.clip((ruido(34, W, ((210, 1), (50, .7)), 15) - .55) * 5, 0, 1)[..., None]; o[C - 20:C + 14, :, :3] += br * np.array([44, 32, 22])
    # vigas de apoio
    v = noite(cv2.resize(frente[:, :300], (150, 26)), k=.55)
    for x in range(120, W, 400): o[C + 40:C + 66, x:x + 150, :3] = v; o[C + 40:C + 66, x:x + 150, 3] = 255
    sobre(o, musgo_topo(W, 60, 31), 0, C - 38); grava('pele_madeira', o)


def telha():
    """Telhado visto de lado: a cumeeira onde se corre e as fileiras de telhas que descem, com a chuva brilhando nelas."""
    W, C, B = 1920, 40, 230; o = np.zeros((C + B, W, 4), np.float32); r = np.random.RandomState(9); ped = noite(np.hstack([amostra(0)] * 4)[:, :W], g=.9, k=.9)
    fil = 44; lt = 40
    for j in range(5, -1, -1):
        y0 = C - 6 + j * fil
        for i in range(-1, W // lt + 2):
            x0 = i * lt; u = np.linspace(-1, 1, lt); perfil = np.sqrt(np.clip(1 - u * u, 0, 1)); hh = fil + 16; k = r.uniform(.62, 1.15); torto = r.randint(-2, 3); falta = r.rand() < .025 and j > 0
            for c in range(lt):
                x = (x0 + c) % W; yb = int(y0 + torto + hh - 12 * (1 - perfil[c])); yt = y0
                if yb <= yt: continue
                yt2 = min(yt, o.shape[0]); yb2 = min(yb, o.shape[0]); v = np.linspace(.55, 1.12, yb - yt)[:yb2 - yt2]
                cor = ped[(np.arange(yt2, yb2) * 3 + i * 37) % 490, (x * 2 + j * 91) % W] * (v * (.35 + .85 * perfil[c]) * k * (.25 if falta else 1))[:, None]
                cor += np.array([80, 56, 38]) * max(0, 1 - abs(u[c] + .35) / .22) * .55 * v[:, None] * (0 if falta else 1)
                o[yt2:yb2, x, :3] = cor; o[yt2:yb2, x, 3] = 255
                if yb2 - 3 > yt2: o[yb2 - 3:yb2, x, :3] *= .35
    # cumeeira
    y = np.linspace(-1, 1, 34)[:, None]; cor = ped[60:94] * (.55 + .9 * np.clip(1 - (y + .55) ** 2 * 1.2, 0, 1))[..., None]; o[C - 24:C + 10, :, :3] = cor * .95; o[C - 24:C + 10, :, 3] = 255; o[C - 22:C - 18, :, :3] += np.array([64, 44, 30])
    x = 0
    while x < W: o[C - 24:C + 10, x:x + 3, :3] *= .3; o[C - 24:C + 10, x + 3:x + 6, :3] *= 1.3; x += r.randint(84, 128)
    n = ruido(C + B, W, ((200, 1), (60, .6)), 12)[..., None]; o[..., :3] *= .55 + .9 * n; esc = np.clip((np.arange(C + B)[:, None, None] - C - 90) / 140., 0, 1); o[..., :3] *= 1 - .72 * esc
    sobre(o, musgo_topo(W, 60, 41), 0, C - 50); grava('pele_telha', o)


def face(nome, tex, sem):
    """A lateral de um barranco: a beira irregular pega a luz e o resto some no escuro. A borda de fora é a da esquerda."""
    h, w = 1024, 150; t = tex[:h, :w].copy(); x = np.arange(w)[None]; b = 12 + (ruido(w, h, ((120, 1), (34, .7), (9, .3)), sem)[0][:, None] - .5) * 26
    a = np.clip((x - b) / 2.5, 0, 1); luz = 1 + .55 * np.clip(1 - (x - b) / 20, 0, 1) - .55 * np.clip((x - b - 16) / 70, 0, 1); esc = np.clip((w - x) / 70, 0, 1)
    grava(nome, np.dstack([t * luz[..., None], a * esc * 255]))


def janela(w, h):
    """Treliça quebrada com a noite azul do outro lado."""
    y, x = np.mgrid[0:h, 0:w].astype(np.float32); ceu = np.array([150, 96, 58]) * (.45 + .75 * np.exp(-(((x - w * .6) / w / .45) ** 2 + ((y - h * .3) / h / .5) ** 2)))[..., None] * (.7 + .6 * ruido(h, w, ((120, 1), (40, .6)), 33, False))[..., None]
    mad = noite(cv2.resize(amostra(1), (w, h)), (.84, .76, .7), .95, .95); m = np.zeros((h, w), np.float32); r = np.random.RandomState(2)
    for k in range(1, 7): cv2.line(m, (int(w * k / 7) + r.randint(-3, 4), 0), (int(w * k / 7) + r.randint(-3, 4), h if k != 4 else int(h * .55)), 1, 9, cv2.LINE_AA)
    for k in range(1, 5): cv2.line(m, (0 if k != 3 else int(w * .3), int(h * k / 5)), (w, int(h * k / 5) + r.randint(-3, 4)), 1, 9, cv2.LINE_AA)
    cv2.line(m, (int(w * .2), h), (int(w * .75), int(h * .45)), 1, 16, cv2.LINE_AA); som = cv2.GaussianBlur(np.roll(m, (4, 3), (0, 1)), (0, 0), 3); return ceu * (1 - .6 * som[..., None]) * (1 - m[..., None]) + mad * m[..., None] * 1.1


def dentro():
    # cripta: alvenaria grande, colunas e arcos no escuro. 14 unidades de largura por 9 de altura, 146 px por unidade
    W, H = 2048, 1314; p = noite(alvenaria(W, H, 118, 51), g=1.05, k=.62); y = np.arange(H)[:, None] / H; x = np.arange(W)[None] / W
    for cx in (.25, .75):       # nichos em arco
        X = (np.arange(W)[None] - cx * W) / 210.; Y = (np.arange(H)[:, None] - 560) / 210.; d = np.where(Y < 0, np.sqrt(X * X + Y * Y * .8), np.abs(X)); den = np.clip((1 - d) * 30, 0, 1); den[int(H * .80):] = 0; aro = np.clip(1 - np.abs(d - 1.08) / .085, 0, 1); aro[int(H * .80):] = 0
        p = p * (1 - .86 * den[..., None]) + p * aro[..., None] * .9 + np.array([20, 14, 9]) * aro[..., None]
    for cx in (0., .5):          # colunas
        X = np.abs((np.arange(W)[None] - cx * W + W / 2) % W - W / 2) / 92.; m = np.clip((1 - X) * 40, 0, 1); som = np.clip(1 - np.abs(X - 1.25) / .45, 0, 1) * (X > 1); cil = np.sqrt(np.clip(1 - X * X, 0, 1)); col = noite(alvenaria(W, H, 150, 61, 4), g=.95, k=.72) * (.25 + 1.05 * cil)[..., None]; p = p * (1 - .6 * som[..., None]) * (1 - m[..., None]) + col * m[..., None]
    n = ruido(H, W, ((500, 1), (170, .6)), 71)[..., None]; p *= .5 + .95 * n; luz = np.exp(-((y - .55) / .38) ** 2); p *= (.35 + .85 * luz)[..., None]; grava('parede_cripta', p)
    # moinho: tábuas de pé, vigas e janelas de treliça com o azul da noite
    m0 = np.hstack([amostra(1), amostra(1, True)[:, ::-1]]); t = np.vstack([np.hstack([m0, m0[::-1, ::-1], m0])[:, :W]] * 3)[:H]; r = np.random.RandomState(5); q = np.zeros((H, W, 3), np.float32); X = 0
    while X < W:
        w = min(r.randint(58, 104), W - X); s = r.randint(0, W - w); q[:, X:X + w] = np.roll(t[:, s:s + w], r.randint(0, 400), 0) * r.uniform(.6, 1.35); q[:, X:X + 3] *= .2; q[:, X + 3:X + 6] *= 1.5; X += w
    q = noite(q, (.92, .76, .64), .95, .85); l03 = cv2.imread(A + 'parallax/f01_l03.webp').astype(np.float32); jan = janela(430, 360)
    for cx, cy in ((.27, .36), (.77, .36)):
        a0, b0 = int(cx * W) - 215, int(cy * H) - 180; q[b0:b0 + 360, a0:a0 + 430] = jan * 1.25
        for k in range(18): q[b0 - 18:b0, a0 - 18:a0 + 448] = noite(cv2.resize(amostra(1)[:60], (466, 18)), (.8, .74, .7), .9, 1.2); break
        q[b0 + 360:b0 + 384, a0 - 18:a0 + 448] = noite(cv2.resize(amostra(1)[100:170], (466, 24)), (.8, .74, .7), .9, 1.0)
    viga = noite(cv2.imread(f'{F}/O38_A.png').astype(np.float32)[1440:1500, 130:1290], (.92, .74, .62), 1.05, .52)
    for yy in (120, 900): v = cv2.resize(np.hstack([viga, viga[:, ::-1]]), (W, 74)); q[yy:yy + 74] = v; q[yy + 74:yy + 100] *= np.linspace(.3, 1, 26)[:, None, None]
    for cx in (0, W // 2): 
        v = cv2.resize(np.rot90(np.hstack([viga, viga[:, ::-1]])), (86, H)) * (.45 + .8 * np.sin(np.linspace(.3, 2.9, 86)))[None, :, None]; ix = (np.arange(86) + cx - 43) % W; q[:, ix] = v; ix = (np.arange(30) + cx + 43) % W; q[:, ix] *= np.linspace(.35, 1, 30)[None, :, None]
    n = ruido(H, W, ((420, 1), (120, .7)), 81)[..., None]; q *= .45 + 1.0 * n; q *= (.55 + .6 * np.exp(-((y - .45) / .4) ** 2))[..., None]; grava('parede_moinho', q)
    # rocha por baixo da terra, para os paredões
    r1 = noite(alvenaria(1024, 1024, 100, 91, 6), g=1.05, k=.60); grava('miolo_pedra', r1 * .55)
    l = cv2.imread(A + 'parallax/f01_l04.webp').astype(np.float32); ro = l[215:400, 1250:1560]; base = cv2.resize(ro, (1024, 612), interpolation=cv2.INTER_CUBIC); base = np.vstack([base, base[::-1]])[:1024]; k = np.linspace(0, 1, 160)[None, :, None]; base = np.hstack([base[:, -160:] * (1 - k) + base[:, :160] * k, base[:, 160:-160]]); base = cv2.resize(base, (1024, 1024)); base = np.clip(base * 2.2, 0, 255) * (.6 + .7 * ruido(1024, 1024, ((200, 1), (60, .6)), 5))[..., None]
    ex = noite(np.hstack([amostra(0, True)] * 3)[:, :1024].repeat(3, 0)[:1024], k=.35); base = base * .8 + ex * .35; grava('miolo_terra', base)
    face('face_terra', base * 1.5, 3); face('face_pedra', r1 * 1.25, 4)


def miudos():
    # viga: um bloco de madeira comprido, visto de frente
    im = cv2.imread(f'{F}/O38_A.png').astype(np.float32); f = im[1476:1536, 150:1250]; W = 1024; v = noite(cv2.resize(remenda(np.hstack([f, f[:, ::-1]])[:, :W + 90], 90)[:, :W], (W, 100)), g=1.0, k=.62)
    y = np.linspace(0, 1, 100)[:, None, None]; v *= .45 + .9 * np.clip(1 - y * 1.1, 0, 1) + .5 * (y < .10); a = np.full((100, W, 1), 255.); grava('viga', np.dstack([v, a]))
    # alavanca: a base sai do desenho do Kage puxando, completada pelo espelho; o cabo é o mesmo ferro
    k = cv2.imread(A + 'kage/normal/xa0.webp', -1).astype(np.float32); h, w = k.shape[:2]; b = k[185:246, 193:w - 5]; base = np.hstack([b, b[:, ::-1]]); bh, bw = base.shape[:2]
    for nome, ang in (('alavanca', 104), ('alavanca_b', 158)):
        o = np.zeros((210, 300, 4), np.float32); cx, cy = 150, 210 - 24; L = 138; c, s_ = np.cos(np.radians(ang)), -np.sin(np.radians(ang)); n = np.array([-s_, c])
        yy, xx = np.mgrid[0:210, 0:300].astype(np.float32); t = (xx - cx) * c + (yy - cy) * s_; d = (xx - cx) * n[0] + (yy - cy) * n[1]
        for t0, t1, r, cor in ((0, L * .74, 4.6, (92, 86, 80)), (L * .70, L, 7.0, (58, 74, 96)), (L * .70, L * .74, 8.2, (104, 98, 92)), (L * .97, L * 1.02, 8.0, (104, 98, 92))):
            m = np.clip(r - np.abs(d) + .5, 0, 1) * np.clip(t - t0 + .5, 0, 1) * np.clip(t1 - t + .5, 0, 1); l = .45 + .75 * np.clip(1 - (d / r + .35) ** 2, 0, 1); o[..., :3] = o[..., :3] * (1 - m[..., None]) + np.array(cor) * l[..., None] * m[..., None]; o[..., 3] = np.maximum(o[..., 3], m * 255)
        sobre(o, base, 150 - bw // 2, 210 - bh); grava(nome, o)
    o = np.zeros((210, 300, 4), np.float32); sobre(o, base, 150 - bw // 2, 210 - bh); grava('alavanca_base', o)
    # água do riacho: a superfície, para dar a volta
    W = 1024; H = 220; o = np.zeros((H, W, 4), np.float32); y = np.arange(H)[:, None]; n = ruido(H, W, ((160, 1), (60, .8), (22, .5)), 60); r = cv2.resize(n[:40], (W, H)); on = np.clip((cv2.resize(ruido(60, W, ((90, 1), (30, .8)), 61), (W, H)) - .55) * 5, 0, 1)
    cor = np.array([58, 40, 24]) * (.5 + .9 * r)[..., None] + np.array([190, 140, 96]) * (on * np.clip(1 - y / 90., 0, 1))[..., None] * .55; cor *= (1 - .75 * np.clip(y / 200., 0, 1))[..., None]; o[..., :3] = cor; o[..., 3] = 255 * (.80 + .2 * np.clip(y / 40., 0, 1)); o[:3, :, :3] += np.array([90, 70, 50]); grava('agua', o)



def quebra(H, W, semente):
    """Beiradas de tábuas quebradas, de tamanhos diferentes, em vez do corte reto da pintura. Devolve a transparência (0 a 1)."""
    r = np.random.default_rng(semente); al = np.ones((H, W)); xs = np.arange(W)[None]
    for lado in (0, 1):
        corte = np.zeros(H); k = 0
        while k < H:
            t = int(r.uniform(16, 62)); ini, inc = r.uniform(.01, .095) * W, r.uniform(-.5, .5); corte[k:k + t] = ini + inc * np.arange(len(corte[k:k + t])); k += t
            f = int(r.uniform(1, 5)); corte[k:k + f] = .11 * W; k += f
        d = (xs if lado == 0 else W - 1 - xs) - corte[:, None]; al *= np.clip(cv2.GaussianBlur(np.clip(d / 2 + .5, 0, 1).astype(np.float32), (0, 0), .8), 0, 1)
    topo = np.zeros(W); k = 0
    while k < W:
        t = int(r.uniform(10, 34)); topo[k:k + t] = r.uniform(0, .11) * H + r.uniform(-.8, .8) * np.arange(len(topo[k:k + t])); k += t
    return al * cv2.GaussianBlur(np.clip((np.arange(H)[:, None] - topo[None]) / 2 + .5, 0, 1).astype(np.float32), (0, 0), .8)


def mata():
    """Casas e árvores do meio, tiradas da camada das ruínas: cada uma sozinha, para nenhum lugar repetir a mesma fileira."""
    im = cv2.imread(A + 'parallax/f01_l03.webp', -1).astype(np.float32); H, W = im.shape[:2]
    def corta(n, x0, x1, y0, y1, esq, dir_, cima, baixo, e=1.0):
        p = im[y0:y1, x0:x1].copy(); h, w = p.shape[:2]; x = np.arange(w)[None]; y = np.arange(h)[:, None]; a = np.ones((h, w))
        if esq: a = a * np.clip(x / esq, 0, 1)
        if dir_: a = a * np.clip((w - x) / dir_, 0, 1)
        if cima: a = a * np.clip(y / cima, 0, 1)
        if baixo: a = a * np.clip((h - y) / baixo, 0, 1)
        if 'casa' in n: a = a * quebra(h, w, ord(n[-1]))
        p[..., 3] *= a; grava(n, cv2.resize(p, (int(w * e), int(h * e)), interpolation=cv2.INTER_AREA))
    corta('p_casa_c', 960, 1560, 620, 1235, 0, 0, 0, 26); corta('p_casa_d', 1640, 2235, 560, 1235, 0, 0, 0, 26); corta('p_casa_e', 40, 640, 560, 1235, 0, 0, 0, 26)
    corta('p_arvore_a', 130, 620, 0, 560, 0, 60, 170, 150); corta('p_arvore_b', 640, 1190, 0, 560, 50, 0, 170, 150); corta('p_arvore_c', 1790, 2480, 0, 560, 0, 60, 170, 150)


for f in sys.argv[2:] or ['predios', 'terra', 'pedra', 'madeira', 'telha', 'dentro', 'miudos', 'mata']: globals()[f]()
