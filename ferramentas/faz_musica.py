"""Compõe e grava a música da fase 1. Composição própria do jogo; os instrumentos são gravações de uso livre (CC0) da Versilian
Studios: VCSL (https://github.com/sgossner/VCSL) e VSCO 2 CE (https://github.com/sgossner/VSCO-2-CE).
Escala miyako-bushi em ré: ré, mi bemol, sol, lá, si bemol. Aldeia e luta têm o mesmo tempo e tamanho e tocam juntas.
Uso: python3 ferramentas/faz_musica.py <VCSL> <VSCO-2-CE> <saida> [nome ...]"""
import glob, os, re, subprocess, sys
import numpy as np
from scipy.io import wavfile
from scipy.signal import fftconvolve, butter, sosfilt, resample_poly

V, O, SAI = sys.argv[1:4]; SO = sys.argv[4:]
SR = 44100
rs = np.random.RandomState(7)
NOTA = {n: i for i, n in enumerate("C C# D D# E F F# G G# A A# B".split())}


def midi(n):
    m = re.match(r"([A-Ga-g]#?)(-?\d)", n); return NOTA[m[1].upper()] + 12 * (int(m[2]) + 1)


def le(f):
    if f.endswith(".mp3"):
        p = subprocess.run(["ffmpeg", "-v", "error", "-i", f, "-f", "f32le", "-ac", "2", "-ar", str(SR), "-"], capture_output=True).stdout
        x = np.frombuffer(p, np.float32).reshape(-1, 2).astype(np.float64)
    else:
        p = subprocess.run(["ffmpeg", "-v", "error", "-i", f, "-f", "f32le", "-ac", "2", "-ar", str(SR), "-"], capture_output=True).stdout
        x = np.frombuffer(p, np.float32).reshape(-1, 2).astype(np.float64)
    e = np.abs(x).max(1); lim = max(e.max() * .02, 1e-4); i = np.argmax(e > lim); x = x[max(i - 90, 0):]
    return x / max(np.abs(x).max(), 1e-6)


def altura(x, perto):
    """Altura medida (em notas MIDI) perto da que o nome do arquivo diz: corrige corda desafinada e puxada."""
    y = x[int(.12 * SR):int(.12 * SR) + 48000].mean(1)
    if len(y) < 9000: return perto
    r = np.fft.irfft(np.abs(np.fft.rfft(y * np.hanning(len(y)), 1 << 18))); lags = SR / (440 * 2 ** ((np.arange(perto - 1.8, perto + 1.8, .02) - 69) / 12))
    return perto - 1.8 + .02 * int(np.argmax(np.interp(lags, np.arange(len(r)), r)))


class Voz:
    """Um instrumento: amostras por altura e força; toca a mais perto, mudando pouco a altura.
    oitava: nestas gravações o dó central se chama dó 3 (menos no violino solo), por isso o padrão é 1."""
    def __init__(s, pasta, padrao, oitava=1):
        s.a = {}; s.c = {}
        for f in glob.glob(glob.escape(pasta) + "/**/*.*", recursive=True):
            m = re.search(padrao, os.path.basename(f))
            if m: s.a.setdefault(m["f"] if "f" in m.groupdict() else "", {})[midi(m["n"]) + 12 * oitava] = f
        assert s.a, (pasta, padrao)

    def som(s, n, f=None):
        t = s.a[f] if f in s.a else s.a[sorted(s.a)[0]]; k = min(t, key=lambda q: abs(q - n)); a = t[k]
        if a not in s.c: y = le(a); s.c[a] = (y, altura(y, k))
        return s.c[a][0], 2 ** ((n - s.c[a][1]) / 12)


def estica(x, r):
    """Lê a amostra na velocidade r (número ou curva por amostra)."""
    if np.isscalar(r): p = np.arange(0, len(x) - 2, r)
    else: p = np.cumsum(r); p = p[p < len(x) - 2]
    i = p.astype(int); f = (p - i)[:, None]; return x[i] * (1 - f) + x[i + 1] * f


def corta(x, q, tipo):
    return sosfilt(butter(2, np.array(q) / (SR / 2), tipo, output="sos"), x, axis=0)


def sala(seg, claro, semente):
    n = int(seg * SR); r = np.random.RandomState(semente).randn(n, 2); t = np.arange(n) / SR
    grave = corta(r, claro, "low") * np.exp(-t / (seg / 6.0))[:, None]; agudo = corta(r, [claro, 9000], "band") * np.exp(-t / (seg / 14))[:, None]
    h = grave + agudo * .8; h[:int(.012 * SR)] *= .15; h *= np.minimum(1, t / .02)[:, None]; return corta(h, 130, "high") / np.sqrt((h ** 2).sum(0))


TEMPLO = sala(4.2, 2300, 1); PATIO = sala(2.0, 3200, 2)


class Peca:
    def __init__(s, bpm, compassos, tempos=4, cauda=9):
        s.b = 60 / bpm; s.n = int(round(compassos * tempos * s.b * SR)); s.t = tempos; s.seco = np.zeros((s.n + cauda * SR, 2)); s.longe = np.zeros_like(s.seco); s.perto = np.zeros_like(s.seco)

    def poe(s, x, comp, tempo, vol, pan=0., eco=.35, sala="longe", solto=.006):
        """x na batida; pan de -1 a 1; solto em segundos de imprecisão humana."""
        i = int(((comp * s.t + tempo) * s.b + rs.randn() * solto) * SR); i = max(i, 0); x = x[:len(s.seco) - i]
        g = np.array([np.cos((pan + 1) * np.pi / 4), np.sin((pan + 1) * np.pi / 4)]) * 1.414 * vol
        y = x * g; s.seco[i:i + len(x)] += y * (1 - eco * .5); getattr(s, sala)[i:i + len(x)] += y * eco

    def fecha(s, volume=.0, laco=True, rms=-19.5):
        y = s.seco + sum(np.column_stack([fftconvolve(getattr(s, k)[:, c], h[:, c])[:len(s.seco)] for c in (0, 1)]) for k, h in (("longe", TEMPLO), ("perto", PATIO)))
        if laco:
            z = y[:s.n].copy(); resto = y[s.n:]; k = 0
            while k < len(resto): q = resto[k:k + s.n]; z[:len(q)] += q; k += s.n
            y = z
        y = corta(np.vstack([y[-SR:], y]) if laco else np.vstack([np.zeros((SR, 2)), y]), 34, "high")[SR:]
        alvo = 10 ** (rms / 20); y *= alvo / np.sqrt((y ** 2).mean()); return np.tanh(y * 1.05) / 1.05 if np.abs(y).max() > .8 else y


koto = Voz(V + "/Chordophones/Zithers/Dan Tranh", r"^(?P<n>[A-Ga-g]#?\d)_(?P<f>mf|f|ff)_1")
koto_v = Voz(V + "/Chordophones/Zithers/Dan Tranh", r"^(?P<n>[A-Ga-g]#?\d)_vib_(?P<f>mf|ff)_1")
koto_t = Voz(V + "/Chordophones/Zithers/Dan Tranh", r"^(?P<n>[A-Ga-g]#?\d)_Trem_1")
flauta = Voz(V + "/Aerophones/Edge-blown Aerophones/Baroque Tenor Recorder", r"Sus_(?P<n>[A-G]#?\d)_rr1")
flauta_g = Voz(V + "/Aerophones/Edge-blown Aerophones/Baroque Bass Recorder", r"SusVib_(?P<n>[A-G]#?\d)_rr1")
arco = Voz(V + "/Chordophones/Zithers/Psaltery, Bowed and Plucked", r"_(?P<n>[A-G]#?\d)_Main_LongBow")
cello = Voz(O + "/Strings/Cello Section", r"^susvib_(?P<n>[A-G]#?\d)_(?P<f>v1|v3)_1")
cello_t = Voz(O + "/Strings/Cello Section", r"^trem_(?P<n>[A-G]#?\d)_(?P<f>v1|v2)_1")
baixo = Voz(O + "/Strings/Solo Contrabass", r"SusVib_(?P<n>[A-G]#?\d)_(?P<f>v1|v3)")
violino = Voz(O + "/Strings/Solo Violin", r"ArcoVib_(?P<n>[A-G]#?\d)_(?P<f>p|f)", 0)
VM, VI = V + "/Membranophones/Struck Membranophones/", V + "/Idiophones/Struck Idiophones/"
bat = {}


def tambor(nome):
    if nome not in bat:
        f = {"o_f": VM + "Bass Drum 2/**/bassdrum_hit_f.wav", "o_ff": VM + "Bass Drum 2/**/bassdrum_hit_ff.wav", "o_m": VM + "Bass Drum 2/**/bassdrum_hit_mf1.wav", "o_p": VM + "Bass Drum 2/**/bassdrum_hit_mp1.wav",
             "rolo": VM + "Bass Drum 2/**/bassdrum_cresc_med.wav", "a": VM + "Frame Drum/**/HDrumL_Hit_v3_rr1_Sum.wav", "a2": VM + "Frame Drum/**/HDrumL_Hit_v2_rr1_Sum.wav", "s": VM + "Frame Drum/**/HDrumS_Hit_v3_rr1_Sum.wav",
             "s2": VM + "Frame Drum/**/HDrumS_Hit_v2_rr2_Sum.wav", "sm": VM + "Frame Drum/**/HDrumS_HitMuted_v3_rr1_Sum.wav", "pau": VI + "Woodblock/**/wood_click_f_rr1.wav", "pau2": VI + "Woodblock/**/wood_click_mp.wav", "pau3": VI + "Woodblock/**/wood_click3_vl2.wav",
             "gongo": VI + "Gong 2/**/hit_full1.mp3", "gongo_l": VI + "Gong 2/**/hit_light2.mp3", "gongo_g": VI + "Gong 1/**/gong_mf.wav", "gongo_f": VI + "Gong 1/**/gong_f.wav", "prato": VI + "Suspended Cymbal 1/**/susCymb1_cresc_4s.wav", "arco_p": VI + "Suspended Cymbal 1/**/susCymb1_bow_13.wav"}[nome]
        q = glob.glob(f, recursive=True) or glob.glob(f.replace("Gong 2", "Gong 1").replace("hit_full1.mp3", "gong_f.wav").replace("hit_light2.mp3", "gong_p.wav"), recursive=True) or glob.glob(V + "/**/" + os.path.basename(f), recursive=True)
        bat[nome] = le(q[0])
    return bat[nome]


def bate(p, nome, c, t, vol, pan=0., tom=1., eco=.4, solto=.005): p.poe(estica(tambor(nome), tom * (1 + rs.randn() * .006)), c, t, vol * (1 + rs.randn() * .05), pan, eco, "longe" if eco > .3 else "perto", solto)


def dedilha(p, n, c, t, vol=.5, pan=-.15, f="f", vib=False, eco=.42, dur=None, ped=0.):
    """Corda beliscada. ped: a corda é puxada depois do toque e sobe esses semitons, como no koto."""
    x, r = (koto_v if vib else koto).som(midi(n) if isinstance(n, str) else n, f if not vib else ("ff" if f != "mf" else "mf"))
    if ped:
        k = int(len(x) / r); u = np.clip((np.arange(k) / SR - .16) / .13, 0, 1); x = estica(x, r * 2 ** (ped * u * u * (3 - 2 * u) / 12))
    else: x = estica(x, r)
    if dur: m = int(dur * SR); x = x[:m].copy(); x[-2000:] *= np.linspace(1, 0, min(2000, len(x)))[:, None]
    p.poe(x, c, t, vol * (1 + rs.randn() * .06), pan, eco)


def corre(p, ns, c, t, passo, vol=.35, pan=-.2, sobe=.02):
    for i, n in enumerate(ns): dedilha(p, n, c, t + i * passo, vol + i * sobe, pan + i * .04, "f" if i % 3 else "ff", eco=.5)


def sopra(p, frase, c, vol=.30, pan=.22, voz=None, eco=.55, ar=.05):
    """Flauta como um shakuhachi: cada nota entra de baixo, o vibrato cresce e o sopro aparece. frase: (tempo, duração, nota, entra)."""
    v = voz or flauta
    for t, d, n, *q in frase:
        n = midi(n); x, r = v.som(n); m = int(d * p.b * SR); k = np.arange(m) / SR; T = m / SR
        ent = q[0] if q else -.7; u = np.clip(k / .16, 0, 1); cai = q[1] if len(q) > 1 else 0.
        curva = ent * (1 - u) ** 2 + .20 * np.clip((k - .45) / .8, 0, 1) * np.sin(2 * np.pi * (4.6 * k + .25 * np.sin(k * 1.7))) + cai * np.clip((k - T + .35) / .35, 0, 1) ** 2
        # sustenta além do tamanho da gravação voltando no miolo
        y = x
        need = int(m * r * 1.15) + 4000
        if len(y) < need:
            a, b = int(len(x) * .35), int(len(x) * .72); mi = x[a:b]; cx = 5000; w = np.linspace(0, 1, cx)[:, None]; y = x[:b]
            while len(y) < need: z = mi.copy(); y = np.vstack([y[:-cx], y[-cx:] * np.sqrt(1 - w) + z[:cx] * np.sqrt(w), z[cx:]])
        y = estica(y, r * 2 ** (curva / 12))[:m]; env = np.minimum(1, k[:len(y)] / .07) * np.minimum(1, (T - k[:len(y)]) / .28).clip(0) * (.72 + .28 * np.sin(np.pi * np.clip(k[:len(y)] / T, 0, 1)))
        h = corta(rs.randn(len(y), 2), [1100, 5200], "band") * (np.exp(-k[:len(y)] / .09) * .9 + .22)[:, None] * ar
        p.poe((y * (1 + .10 * np.sin(2 * np.pi * 4.6 * k[:len(y)]))[:, None] + h) * env[:, None], c, t, vol, pan, eco, solto=.015)


def segura(p, v, n, c, t, d, vol, pan=0., f=None, eco=.4, at=.6, so=1.2):
    x, r = v.som(midi(n), f); m = int(d * p.b * SR); need = int(m * r) + 6000; y = x
    if len(y) < need:
        a, b = int(len(x) * .30), int(len(x) * .70); mi = x[a:b]; cx = min(12000, len(mi) // 3); w = np.linspace(0, 1, cx)[:, None]; y = x[:b]
        while len(y) < need: y = np.vstack([y[:-cx], y[-cx:] * np.sqrt(1 - w) + mi[:cx] * np.sqrt(w), mi[cx:]])
    y = estica(y, r)[:m]; k = np.arange(len(y)) / SR; T = len(y) / SR
    p.poe(y * (np.minimum(1, k / at) * np.clip((T - k) / so, 0, 1))[:, None], c, t, vol, pan, eco, solto=.02)


def aldeia():
    """Aldeia vazia. 24 compassos a 75: uma pergunta do koto, a flauta responde, e o silêncio entre as duas faz parte."""
    p = Peca(75, 24)
    for c, n in ((0, "D2"), (4, "D2"), (8, "G1"), (12, "D2"), (16, "D#2"), (20, "D2")): segura(p, baixo, n, c, 0, 16.5, .13, 0, "v1", .5, 2.2, 3)
    for c, n in ((2, "A2"), (8, "D3"), (12, "A2"), (16, "A#2"), (20, "A2")): segura(p, cello, n, c, 0, 14, .085, -.35, "v1", .6, 2.6, 3)
    dedilha(p, "D2", 0, 0, .50, vib=True); dedilha(p, "A3", 0, 2, .40, ped=1.); dedilha(p, "G3", 0, 3.5, .30, f="mf")
    dedilha(p, "D#3", 1, 1, .36, vib=True); dedilha(p, "D3", 1, 2.5, .40, vib=True)
    dedilha(p, "D2", 3, 0, .42); corre(p, ["G3", "A3", "A#3", "D4"], 3, 2, .125, .22); dedilha(p, "D#4", 3, 2.75, .36, vib=True)
    sopra(p, [(0, 3.4, "A4"), (3.5, .5, "A#4", 0), (4, 3.6, "A4", 0), (8, 1.4, "G4"), (9.5, .5, "A4", 0), (10, 1.5, "D#4", .8), (11.5, 4, "D4", .9, -.6)], 4, .27)
    dedilha(p, "D2", 5, 2, .30, f="mf"); dedilha(p, "D3", 6, 3, .28, f="mf"); dedilha(p, "G2", 8, 0, .46); dedilha(p, "D3", 8, .5, .32); dedilha(p, "G3", 8, 1, .34)
    dedilha(p, "A#3", 8, 2.5, .40, ped=-1.); dedilha(p, "G3", 9, 1, .34, vib=True); dedilha(p, "D#3", 9, 3, .32); dedilha(p, "D3", 10, 0, .44, vib=True); corre(p, ["D4", "A#3", "A3", "G3", "D#3", "D3"], 10, 2.5, .16, .30, .2, -.015)
    dedilha(p, "D2", 12, 0, .42); dedilha(p, "D4", 12, 1.5, .34, ped=1.); dedilha(p, "A3", 13, 0, .36, vib=True)
    sopra(p, [(0, 2.4, "D5"), (2.5, 1, "D#5", 0), (3.5, 3, "D5", .9), (7, 1, "A#4", .6), (8, 4.6, "A4", .7, -.5)], 13, .24, .28)
    dedilha(p, "D#2", 16, 0, .48); dedilha(p, "A#2", 16, 1, .32); dedilha(p, "G3", 16, 2, .36, ped=1.); dedilha(p, "D#3", 17, .5, .34, vib=True); dedilha(p, "A#3", 17, 2, .32); dedilha(p, "A3", 17, 3, .38, vib=True)
    dedilha(p, "G3", 18, 2, .30, f="mf"); dedilha(p, "D#3", 19, 0, .32, f="mf"); dedilha(p, "D3", 19, 2, .40, vib=True)
    sopra(p, [(0, 3, "G3"), (3, 1, "A3", 0), (4, 2, "A#3", .5), (6, 4, "A3", .9), (10.5, 3.6, "D3", .6, -.4)], 20, .20, -.1, flauta_g, .65)
    dedilha(p, "D2", 20, 0, .36, vib=True); dedilha(p, "A2", 22, 0, .30, f="mf"); dedilha(p, "D#4", 22, 2, .22, f="mf"); dedilha(p, "D4", 22, 3, .28, vib=True, f="mf"); dedilha(p, "D2", 23, 0, .26, f="mf")
    bate(p, "gongo_g", 0, 0, .16, .1, .62, .8); bate(p, "gongo_l", 12, 0, .13, -.2, .70, .8); bate(p, "gongo_g", 16, 0, .12, .2, .58, .8)
    for c, t, k in ((3, 3, .10), (7, 3, .08), (11, 0, .10), (15, 2, .09), (19, 3.5, .10), (23, 2, .08)): bate(p, "o_p", c, t, k * 2.4, 0, .82, .6)
    for c, t in ((6, 1), (6, 1.75), (14, 3), (21, 1), (21, 1.5), (21, 1.875)): bate(p, "pau2", c, t, .10, .5, .72, .75)
    return p.fecha(rms=-24)


def luta():
    """Camada de luta: entra por cima da aldeia ou do moinho. Tambores graves, corda repetida e cordas em tremor."""
    p = Peca(75, 24)
    for c in range(24):
        parte = c // 8; forte = c % 4 == 0
        bate(p, "o_ff" if forte else "o_f", c, 0, .62, 0, .86, .28); bate(p, "o_m", c, 1.5, .42, .05, .90, .28); bate(p, "o_f", c, 2.5, .50, -.05, .88, .28)
        if c % 2: bate(p, "o_m", c, 3.5, .44, .1, .92, .3)
        for k in range(8):
            v = [.30, .12, .20, .14, .26, .12, .24, .18][k] * (1 if parte else .85); bate(p, ["a", "s2", "s", "a2"][(k + c) % 4], c, k * .5 + (.25 if k in (3, 7) and parte else 0), v, .35 if k % 2 else -.35, 1.05, .25)
        if parte > 0:
            for t in (1.75, 3.75): bate(p, "sm", c, t, .20, .4, 1.1, .2)
        if c % 8 == 7:
            for k in range(8): bate(p, "a" if k % 2 else "o_m", c, 2 + k * .25, .20 + .045 * k, -.4 + .1 * k, 1 + .02 * k, .3)
        r = [["D2", "D2", "D3", "D2", "D#3", "D2", "D3", "A2"], ["D2", "D2", "G2", "D2", "A2", "D2", "A#2", "A2"], ["D#2", "D#2", "A#2", "D#2", "G2", "D#2", "A#2", "G2"]][(0, 1, 0, 2, 1, 2)[(c // 4)]]
        for k, n in enumerate(r): dedilha(p, n, c, k * .5, (.34 if k % 4 == 0 else .22), -.3, "ff" if k % 4 == 0 else "f", eco=.18, dur=.42)
        if c % 4 == 0: segura(p, cello_t, ("D2", "D2", "D2", "D#2", "D2", "D#2")[c // 4], c, 0, 16, .20, .2, "v2", .35, .8, .6); segura(p, cello_t, ("A2", "A#2", "A2", "A#2", "A2", "G2")[c // 4], c, 0, 16, .13, -.25, "v1", .35, 1.5, .6)
    for c, ns in ((3, "D4 D#4 G4 A4 A#4 D5"), (11, "A4 A#4 D5 D#5 D5 A#4"), (19, "D5 A#4 A4 G4 D#4 D4")): corre(p, ns.split(), c, 2, .25, .30, .3, .02)
    for c in (0, 8, 16): bate(p, "gongo_f", c, 0, .22, 0, .72, .7)
    return p.fecha(rms=-19)


def moinho():
    """Moinho e ponte: a roda de madeira marca o tempo e o violoncelo leva a melodia."""
    p = Peca(75, 24)
    for c in range(24):
        for t, k, tom in ((0, .13, .55), (1.5, .07, .62), (2, .10, .58), (3.25, .06, .66)):
            if not (c % 8 == 7 and t > 1): bate(p, "pau3" if t in (0, 2) else "pau2", c, t, k, -.45 + .3 * t / 3, tom, .55, .012)
        if c % 2 == 0: bate(p, "o_p", c, 0, .20, 0, .78, .5)
    for c, n in ((0, "G1"), (4, "D2"), (8, "G1"), (12, "D#2"), (16, "D2"), (20, "D2")): segura(p, baixo, n, c, 0, 16.5, .13, .1, "v1", .5, 2, 3)
    mel = [(0, 0, 5, "D3"), (1, 1, 2, "D#3"), (1, 3, 5, "D3"), (3, 0, 3, "A#2"), (3, 3, 5, "A2"), (8, 0, 5, "G3"), (9, 1, 1.4, "A3"), (9, 2.4, 5, "A#3"), (10, 3, 2, "A3"), (11, 1, 7, "G3"), (16, 0, 4, "A3"), (17, 0, 2, "A#3"), (17, 2, 2, "A3"), (18, 0, 3, "G3"), (18, 3, 1.4, "D#3"), (19, 0, 8, "D3")]
    for c, t, d, n in mel: segura(p, cello, n, c, t, d + .6, .23, -.12, "v3", .5, .28, .7)
    for c in (5, 6, 13, 14, 21, 22):
        for t, n in ((0, "D3"), (.5, "A3"), (1, "D4"), (1.5, "D#4"), (2, "D4"), (2.5, "A3"), (3, "A#3"), (3.5, "A3")) if c % 2 else ((0, "G2"), (.5, "D3"), (1, "G3"), (1.5, "A#3"), (2, "A3"), (3, "G3")): dedilha(p, n, c, t, .24 + .05 * (t == 0), .3, "mf", eco=.5)
    sopra(p, [(0, 3, "D5"), (3, 1, "A#4", .5), (4, 3.6, "A4", .8, -.5)], 6, .17, .4); sopra(p, [(0, 2, "A4"), (2, 2, "A#4", 0), (4, 4, "D5", -.6, -.4)], 14, .17, .4)
    segura(p, arco, "D5", 12, 0, 14, .035, .5, None, .8, 3, 3); bate(p, "gongo_l", 0, 0, .10, .2, .8, .8); bate(p, "arco_p", 15, 0, .05, -.5, .6, .9)
    return p.fecha(rms=-24)


def chefe(etapa):
    """Guardião de Cinzas, 108. O sino grave abre cada volta; na segunda etapa tudo dobra e o violino entra."""
    p = Peca(108, 32); q = etapa == 2
    if q: pass
    for c in range(32):
        a = c % 8
        bate(p, "o_ff", c, 0, .66, 0, .80, .3); bate(p, "o_f", c, .75, .40, 0, .84, .25); bate(p, "o_f", c, 1.5, .48, .06, .86, .25); bate(p, "o_ff" if q else "o_f", c, 2.5, .54, -.06, .82, .28)
        if a % 2: bate(p, "o_m", c, 3.25, .40, .1, .9, .25); bate(p, "o_f", c, 3.5, .44, .1, .88, .25)
        for k in range(16 if q else 8):
            t = k * (.25 if q else .5); v = (.30 if t in (0, 2) else .20 if t % 1 == .5 else .12); bate(p, ["a", "s", "a2", "s2"][(k * 3 + c) % 4], c, t, v, .4 * (-1) ** k, 1.08 if q else 1., .22)
        if a in (3, 7): [bate(p, "pau", c, 3 + .25 * k, .16 + .05 * k, .5, .7 + .04 * k, .5) for k in range(4)]
        if a == 7: [bate(p, "a" if k % 2 else "o_f", c, 2 + k * .25, .24 + .05 * k, -.5 + .14 * k, 1 + .02 * k, .3) for k in range(8)]
        if a == 0: bate(p, "gongo_f", c, 0, .34, 0, .52, .7); bate(p, "gongo", c, 0, .20, .1, .66, .8)
        raiz = ("D", "D", "D#", "D", "G", "G", "D#", "D")[a]; ob = {"D": ["D2", "D3", "D#3", "D3", "A2", "D3", "A#2", "A2"], "D#": ["D#2", "D#3", "G3", "D#3", "A#2", "D#3", "G2", "A#2"], "G": ["G1", "G2", "A#2", "G2", "D3", "A#2", "G2", "D3"]}[raiz]
        for k, n in enumerate(ob): dedilha(p, n, c, k * .5, .34 if k % 4 == 0 else .24, -.3, "ff", eco=.15, dur=.36)
        n = {"D": ("D2", "A2"), "D#": ("D#2", "A#2"), "G": ("G1", "D3")}[raiz]; segura(p, cello_t, n[0], c, 0, 4.2, .24, .2, "v2", .3, .1, .3); segura(p, cello_t, n[1], c, 0, 4.2, .15, -.2, "v2", .3, .1, .3); segura(p, baixo, n[0] if raiz != "G" else "G1", c, 0, 4.1, .18, 0, "v3", .25, .05, .25)
    tema = [(0, 3, "D4"), (3, 1, "D#4"), (4, 3, "G4"), (7, 1, "D#4"), (8, 2, "D4"), (10, 2, "A#3"), (12, 4, "A3"), (16, 3, "G4"), (19, 1, "A4"), (20, 3, "A#4"), (23, 1, "A4"), (24, 2, "G4"), (26, 2, "D#4"), (28, 4, "D4")]
    for v0 in (8, 24):
        for t, d, n in tema:
            segura(p, cello, "%s%d" % (n[:-1], int(n[-1]) - 1), v0, t, d + .3, .30, -.1, "v3", .35, .08, .3)
            if q or v0 == 24: segura(p, violino, n, v0, t, d + .3, .15, .3, "f", .45, .08, .3)
    for c, ns in ((7, "D4 D#4 G4 A4 A#4 D5 D#5 G5"), (15, "D5 A#4 A4 G4 A#4 A4 G4 D#4"), (23, "A3 A#3 D4 D#4 G4 A4 A#4 D5")): corre(p, ns.split(), c, 2, .25, .34, .25, .015)
    if q:
        for c in (0, 4, 16, 20): sopra(p, [(0, 1.5, "D5", -1.5), (1.5, .5, "D#5", 0), (2, 1, "D5", 0), (3, 1, "A#4", 0), (4, 3.6, "A4", 0, -1.5)], c, .20, .4, None, .5, .16)
    return p.fecha(rms=-16.5 if q else -17.5)


def mei():
    """Reencontro com Mei e o caminho da floresta: a mesma escala, mais quente, com o si bemol virando lá."""
    p = Peca(66, 16)
    for c, n, m in ((0, "D2", "A2"), (2, "G1", "D3"), (4, "A#1", "D3"), (6, "A1", "A2"), (8, "D2", "D3"), (10, "G1", "D3"), (12, "A#1", "F3"), (14, "D2", "A2")): segura(p, baixo, n, c, 0, 8.4, .12, .05, "v1", .5, 1, 1.5); segura(p, cello, m, c, 0, 8.4, .11, -.25, "v1", .5, 1.2, 1.6)
    ac = ["D3 A3 D4 F4 A3 D4", "G2 D3 A3 A#3 D4 A3", "A#2 F3 A#3 D4 F4 D4", "A2 E3 A3 C4 E4 C4"]
    for c in range(16):
        ns = ac[(c // 2) % 4].split() if c < 14 else ac[0].split()
        for k, n in enumerate(ns): dedilha(p, n, c, k * .5 + (1 if c % 2 and k > 3 else 0), .30 - .02 * k, -.25 + .08 * k, "mf", eco=.5)
    sopra(p, [(0, 3, "A4"), (3, 1, "D5", 0), (4, 3, "C5", 0), (7, 1, "A4", 0), (8, 2.5, "A#4", 0), (10.5, 1.5, "A4", 0), (12, 3.6, "G4", 0), (16, 3, "F4"), (19, 1, "G4", 0), (20, 2, "A4", 0), (22, 2, "E4", 0), (24, 6, "D4", 0, -.2)], 6, .22, .15)
    return p.fecha(rms=-22)


def abertura():
    """Kage acorda. Quase nada: vidro, arco no prato, uma flauta de longe. Cabe em 65 segundos e pode dar a volta."""
    p = Peca(60, 17)
    for c, n, v in ((0, "D5", .05), (4, "A5", .03), (8, "D#5", .045), (12, "D5", .05)): segura(p, arco, n, c, 0, 17, v, .3 * (-1) ** c, None, .8, 4, 4)
    for c, n in ((0, "D1"), (6, "D#1"), (10, "D1")): segura(p, baixo, n, c, 0, 22, .20, 0, "v1", .5, 3, 4)
    segura(p, cello, "D2", 5, 0, 20, .09, -.3, "v1", .6, 4, 4); segura(p, cello, "A2", 9, 0, 24, .08, .3, "v1", .6, 4, 5)
    bate(p, "gongo_f", 1, 0, .34, 0, .45, .85); bate(p, "arco_p", 3, 0, .06, .4, .5, .9); bate(p, "gongo_g", 15, 2, .22, 0, .5, .9)
    sopra(p, [(0, 5, "A4", -1.2), (5, 1, "A#4", 0), (6, 4, "A4", .8), (11, 2, "G4", .6), (13, 6, "D4", 1.2, -.6)], 5, .22, .1, None, .75)
    sopra(p, [(0, 3, "D5", -1), (3, 1, "D#5", 0), (4, 6, "D5", .9, -.5)], 11, .16, .35, None, .8)
    for c, t, n in ((2, 0, "D2"), (4, 2, "A2"), (7, 0, "D#3"), (7, 2, "D3"), (10, 1, "A3"), (12, 0, "G3"), (13, 0, "D#3"), (14, 0, "D2")): dedilha(p, n, c, t, .30, -.2, "mf", True, .7)
    return p.fecha(rms=-24)


TUDO = {"abertura": abertura, "aldeia": aldeia, "luta": luta, "moinho": moinho, "chefe1": lambda: chefe(1), "chefe2": lambda: chefe(2), "mei": mei}
os.makedirs(SAI, exist_ok=True)
for n in SO or TUDO:
    rs.seed(sum(map(ord, n))); y = TUDO[n]()
    wavfile.write(f"/tmp/mus/{n}.wav", SR, (np.clip(y, -1, 1) * 32767).astype(np.int16))
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", f"/tmp/mus/{n}.wav", "-c:a", "libvorbis", "-q:a", "4", f"{SAI}/{n}.ogg"], check=True)
    print(n, "%.3f s" % (len(y) / SR), "rms %.1f pico %.1f dB" % (20 * np.log10(np.sqrt((y ** 2).mean())), 20 * np.log10(np.abs(y).max())), os.path.getsize(f"{SAI}/{n}.ogg") // 1024, "KB", flush=True)
