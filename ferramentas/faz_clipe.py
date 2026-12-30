"""Vídeo curto da fase: cada trecho é jogado pelo robô no simulador, e o som é montado com os mesmos arquivos e volumes do app.
Refaz só os trechos que faltam na pasta de trabalho. Uso: python3 ferramentas/faz_clipe.py <saida.mp4> <pasta de trabalho>"""
import os, re, subprocess, sys
import numpy as np
from concurrent.futures import ThreadPoolExecutor
R = os.path.dirname(os.path.dirname(os.path.abspath(__file__))); A = R + '/app/src/main/assets/'; SAI, W = os.path.abspath(sys.argv[1]), os.path.abspath(sys.argv[2]); os.makedirs(W, exist_ok=True)
SR = 44100
# sala, x, y, segundos de jogo, começo e fim do que aparece, música, modo, extra
T = [('cena', 'abertura_1', (.30, .52, 1.35), (.42, .50, 1.12), 4.0, 'abertura'), ('cena', 'abertura_2', (.62, .55, 1.10), (.52, .55, 1.32), 3.6, 'abertura'),
     ('cripta', 36, -4, 7.4, 1.4, 7.2, 'abertura', 0), ('deposito', 11, .2, 9, 1.6, 8.0, 'moinho', 1), ('beirais', 24, 6.3, 9, .6, 7.6, 'aldeia', 0), ('cisterna', 19, -2.8, 9, .8, 6.4, 'abertura', 0),
     ('subida', 31, 1, 9, 1.0, 7.6, 'aldeia', 0), ('torre', 25.6, 21, 9, 1.2, 7.2, 'aldeia', 2), ('salao', 21, .2, 12, 4.6, 11.0, 'moinho', 1), ('arena', 82, .5, 12, 3.4, 10.8, 'chefe1', 0), ('cena', 'mei_1', (.62, .52, 1.08), (.50, .52, 1.28), 3.8, 'mei'), ('cena', 'mei_2', (.45, .55, 1.08), (.58, .50, 1.32), 3.4, 'mei')]


def roda(c): subprocess.run(c, check=True, cwd=R + '/simulador', stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


def trecho(k):
    t = T[k]; v = f'{W}/{k:02d}.mp4'
    if os.path.exists(v) and os.path.getsize(v) > 9999: return      # já feito: apague o arquivo para refazer
    if t[0] == 'cena':
        from PIL import Image
        _, nome, a, b, s, _ = t; i = Image.open(A + f'cenas/{nome}.webp').convert('RGB'); n = round(s * 60)
        p = subprocess.Popen(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', '1600x720', '-r', '60', '-i', '-', '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '19', '-pix_fmt', 'yuv420p', v], stdin=subprocess.PIPE)
        for q in range(n):
            f = q / (n - 1); f = f * f * (3 - 2 * f); x, y, z = (a[j] + (b[j] - a[j]) * f for j in range(3)); e = max(1600 / i.width, 720 / i.height) * z; w, h = 1600 / e, 720 / e
            x0 = min(max(x * i.width - w / 2, 0), i.width - w); y0 = min(max(y * i.height - h / 2, 0), i.height - h)
            p.stdin.write(i.resize((1600, 720), Image.BILINEAR, box=(x0, y0, x0 + w, y0 + h)).tobytes())
        p.stdin.close(); p.wait(); return
    sala, x, y, s, a, b, _, modo = t
    if os.path.exists(f'{W}/{k:02d}b.mp4'): os.remove(f'{W}/{k:02d}b.mp4')
    roda([R + '/simulador/build/install/simulador/bin/simulador', f'--fase={sala}', f'--x={x}', f'--y={y}', '--anda=1', f'--modo={modo}', f'--tempo={s}', f'--video={W}/{k:02d}b.mp4', f'--sons={W}/{k:02d}.txt'])
    roda(['ffmpeg', '-y', '-ss', str(a), '-to', str(b), '-i', f'{W}/{k:02d}b.mp4', '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '19', '-pix_fmt', 'yuv420p', v])


with ThreadPoolExecutor(3) as ex: list(ex.map(trecho, range(len(T))))


def le(f):
    x = subprocess.run(['ffmpeg', '-v', 'error', '-i', f, '-f', 'f32le', '-ac', '2', '-ar', str(SR), '-'], capture_output=True).stdout; return np.frombuffer(x, np.float32).reshape(-1, 2).astype(np.float64)


CUES = {m[1]: (re.findall(r'"([^"]+)"', m[2]), float(m[3]), float(m[4]) / 1000) for m in re.finditer(r'"(\w+)" to Cue\(listOf\(([^)]*)\), ([\d.]+)f, (\d+)', open(R + '/app/src/main/java/com/example/game/audio/CombatSounds.kt').read())}
dur = [t[4] if t[0] == 'cena' else t[5] - t[4] for t in T]; ini = np.concatenate([[0], np.cumsum(dur)]); N = int((ini[-1] + .1) * SR); mix = np.zeros((N, 2)); c = {}; r = np.random.default_rng(3)


def poe(x, em, g):
    i = int(em * SR); n = min(len(x), N - i)
    if n > 0 and i >= 0: mix[i:i + n] += x[:n] * g


ch = le(A + 'sons/chuva.wav'); cobre = np.tile(ch, (N // len(ch) + 1, 1))[:N]; mix += cobre * .42 * .8
for k, t in enumerate(T):
    if t[0] == 'cena': continue
    ult = {}
    for l in open(f'{W}/{k:02d}.txt'):
        em, nome = l.split(); em = float(em) - t[4]
        if nome not in CUES or em < 0 or em > dur[k] or em - ult.get(nome, -9) < CUES[nome][2]: continue
        ult[nome] = em; f = CUES[nome][0]; f = f[r.integers(len(f))]
        if f not in c: c[f] = le(A + f'sons/{f}.wav')
        poe(c[f], ini[k] + em, CUES[nome][1])
# a música muda quando muda de peça; os tambores entram nos trechos de luta
k = 0
while k < len(T):
    peca = T[k][5] if T[k][0] == 'cena' else T[k][6]; j = k
    while j < len(T) and (T[j][5] if T[j][0] == 'cena' else T[j][6]) == peca: j += 1
    a, b = ini[k], ini[j]; n = int((b - a + 1.0) * SR); m = le(A + f'musica/{peca}.ogg')[int(3 * SR):][:n].copy()
    if peca in ('aldeia', 'moinho'): m += le(A + 'musica/luta.ogg')[int(3 * SR):][:len(m)]
    e = np.minimum(1, np.minimum(np.arange(len(m)) / (.5 * SR), (len(m) - np.arange(len(m))) / (1.0 * SR)))[:, None]; poe(m * e, a, .55); k = j
mix *= np.minimum(1, (N - np.arange(N)) / (1.5 * SR))[:, None]; mix = np.tanh(mix * .9); (mix * 32000).astype('<i2').tofile(W + '/som.raw')
open(W + '/l.txt', 'w').write(''.join(f"file '{W}/{k:02d}.mp4'\n" for k in range(len(T))))
roda(['ffmpeg', '-y', '-f', 'concat', '-safe', '0', '-i', W + '/l.txt', '-f', 's16le', '-ar', str(SR), '-ac', '2', '-i', W + '/som.raw', '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '23', '-pix_fmt', 'yuv420p', '-c:a', 'aac', '-b:a', '160k', '-movflags', '+faststart', '-shortest', SAI])
print(SAI, round(ini[-1], 1), 's', os.path.getsize(SAI) // 1024, 'KB')
