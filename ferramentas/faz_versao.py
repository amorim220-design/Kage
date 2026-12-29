"""Faz uma versão do Kage para a arena a partir das folhas de sprites (sprites.json e um PNG por movimento).
Uso: python3 -I ferramentas/faz_versao.py <pasta com as folhas> <id> "<nome na tela>" [--saida=pasta] [--conferir=folha.png]

Lê os PNG de qualquer subpasta. Entre várias cópias do mesmo movimento usa a sem efeitos (a luz da espada é do jogo) e a menor que
baste. Também aceita quadros soltos em <movimento>/<movimento>_00.png. Nomes em português ou inglês (APELIDOS).
O que não veio é montado com os desenhos da própria versão, para o Kage não trocar de roupa no meio do golpe. No fim diz o que faltou."""
import sys, os, json, glob, re, subprocess
import numpy as np
from PIL import Image
from scipy.ndimage import binary_opening, label

ALTURA, PE, BASE = 174, 8, 210          # em pé, folga embaixo dos pés, altura mínima do desenho (KageLook.kt)
APELIDOS = {"idle": "idle parado respirando", "walk": "walk andar caminhada andando", "run": "run correr corrida correndo", "jump": "jump pular pulo salto pulando",
            "attack1": "attack1 golpe1 corte1 ataque1", "attack2": "attack2 golpe2 corte2 ataque2", "attack3": "attack3 attack3_thrust thrust estocada golpe3 ataque3",
            "dash": "dash esquiva investida", "parry": "parry block defesa defender guarda bloqueio", "hurt": "hurt hit dano ferido", "heal": "heal cura curar", "dead": "dead death morte queda"}
NOME = {a: k for k, v in APELIDOS.items() for a in v.split()}
PTS = dict(idle="parado", walk="andar", run="correr", jump="pular", attack1="golpe 1", attack2="golpe 2", attack3="estocada", dash="dash", parry="defesa", hurt="dano", heal="cura", dead="queda")

op = dict(a[2:].split("=", 1) for a in sys.argv[1:] if a.startswith("--")); arg = [a for a in sys.argv[1:] if not a.startswith("--")]
if len(arg) < 3: sys.exit(__doc__)
origem, ident, titulo = arg[:3]
if not re.fullmatch(r"[a-z0-9_]+", ident): sys.exit("o id leva só letras minúsculas, números e _")
aqui = os.path.dirname(os.path.abspath(__file__))
saida = op.get("saida") or os.path.join(aqui, "../app/src/main/assets/kage", ident)
if os.path.isdir(saida) and os.listdir(saida): sys.exit(f"{saida} já tem arquivos: use outro id ou esvazie a pasta")
js = sorted(glob.glob(origem + "/**/*.json", recursive=True), key=lambda f: (os.path.basename(f) != "sprites.json", len(f)))
if not js: sys.exit("falta o sprites.json junto das folhas")
info = json.load(open(js[0])); anims = info.get("animations", {})
if isinstance(anims, list): anims = {a.get("name", str(i)): a for i, a in enumerate(anims)}
celula = info.get("cell_hd") or info.get("cell") or info.get("cell_512"); pivo = info.get("pivot_hd") or info.get("pivot")
if not celula or not pivo: sys.exit("o sprites.json não diz o tamanho do quadro (cell_hd) e o chão (pivot_hd)")
colunas = int(info.get("columns", 4)); vira = info.get("facing", "right") == "left"

def ordem(f):
    larg = Image.open(f).size[0]
    return ("com_efeitos" in f or "with_fx" in f, larg)

def quadros(nome, dados):
    """Os quadros de um movimento, com o tanto que cada um foi reduzido em relação ao tamanho do json."""
    n = int(dados.get("frames", dados.get("count", 0)) if not isinstance(dados.get("frames"), list) else len(dados["frames"]))
    folhas = sorted((f for f in glob.glob(f"{origem}/**/{glob.escape(nome)}.png", recursive=True)), key=ordem)
    if folhas:
        f = folhas[0]; im = Image.open(f).convert("RGBA"); w = im.width // colunas; h = round(w * celula[1] / celula[0])
        cabem = colunas * round(im.height / h); n = min(n or cabem, cabem)
        return f, w / celula[0], [im.crop((i % colunas * w, i // colunas * h, i % colunas * w + w, i // colunas * h + h)) for i in range(n)]
    soltos = sorted(glob.glob(f"{origem}/**/{glob.escape(nome)}/*.png", recursive=True), key=lambda f: ("com_efeitos" in f, f))
    soltos = [f for f in soltos if os.path.dirname(f) == os.path.dirname(soltos[0])] if soltos else []
    ims = [Image.open(f).convert("RGBA") for f in soltos]
    return (os.path.dirname(soltos[0]), ims[0].width / celula[0], ims) if ims else (None, 1, [])

def corpo(im):
    """Topo e pé do corpo, sem contar espada e fiapos."""
    a = np.asarray(im)[..., 3] > 96; k = max(5, round(np.ptp(np.nonzero(a.any(1))[0]) / 26))
    l, q = label(binary_opening(a, np.ones((k, k)))); t = np.bincount(l.ravel()); t[0] = 0
    ys = np.nonzero(np.isin(l, np.nonzero(t > .06 * t.sum())[0]).any(1))[0]
    return ys[0], ys[-1] + 1

mov, marcas, fora = {}, {}, []
for nome in list(anims) or sorted({os.path.basename(f)[:-4] for f in glob.glob(origem + "/**/*.png", recursive=True)}):
    k = NOME.get(nome.lower())
    if not k: fora.append(nome); continue
    f, red, qs = quadros(nome, anims.get(nome, {}))
    if not qs: print(f"  {nome}: está no json, mas o PNG não veio"); continue
    mov[k] = (red, qs); marcas[k] = [i for i in anims.get(nome, {}).get("hit_frames", []) if i < len(qs)]
    print(f"  {PTS[k]}: {len(qs)} quadros de {os.path.relpath(f, origem)}")
if fora: print("  não sei usar:", ", ".join(fora))
base = next((k for k in ("idle", "walk", "attack1") if k in mov), None)
if not base: sys.exit("preciso pelo menos do Kage parado, andando ou do golpe 1")
red, qs = mov[base]; topo, pe = corpo(qs[0]); escala = ALTURA * red / (pe - topo)       # do json para o jogo
if escala / red > 1: print(f"  aviso: as folhas são menores que o jogo mostra ({escala / red:.2f}x)")

os.makedirs(saida, exist_ok=True); arquivos = {}
for k, (red, qs) in mov.items():
    arquivos[k] = []
    for i, q in enumerate(qs):
        z = escala / red; px, py = pivo[0] * red, pivo[1] * red
        if vira: q = q.transpose(Image.FLIP_LEFT_RIGHT); px = q.width - px
        if q.getchannel("A").getbbox() is None: continue
        if k == "jump": py = corpo(q)[1]                    # quem sobe é o jogo: no desenho os pés ficam no chão
        x0, y0, x1, y1 = q.getchannel("A").getbbox(); q = q.convert("RGBa")
        meia = max(int(np.ceil(max(px - x0, x1 - px) * z)) + 2, 60); alto = max(int(np.ceil((py - y0) * z)) + 2 + PE, BASE)
        # O recorte sai com o eixo do corpo no meio e os pés a PE do fundo; o que passa do chão além disso some
        g = Image.new("RGBa", (int(np.ceil(meia * 2 / z)), int(np.ceil(alto / z))))
        g.paste(q, (round(meia / z - px), round((alto - PE) / z - py)))
        g = g.resize((meia * 2, alto), Image.LANCZOS, box=(0, 0, meia * 2 / z, alto / z))
        n = f"{k}_{i:02d}"; g.convert("RGBA").save(f"{saida}/{n}.webp", quality=93, method=6); arquivos[k].append(n)

def golpe(k):
    """Um golpe em quatro desenhos: espada armada, a batida, o fim do corte e a volta."""
    a, m = arquivos[k], marcas[k] or [len(arquivos[k]) // 2]
    return [a[max(m[0] - 1, 0)], a[m[len(m) // 2]], a[min(m[-1] + 1, len(a) - 1)], a[min(m[-1] + (len(a) - m[-1]) * 2 // 3, len(a) - 1)]]

def inteiro(k):
    a, m = arquivos[k], marcas[k] or [len(arquivos[k]) // 2]
    return [n + ("*" if i == m[0] else "") for i, n in enumerate(a)]

def pega(k, *onde): a = arquivos[k]; return [a[round(o * (len(a) - 1))] for o in onde]

def um(*nomes): return next((k for k in nomes if k in arquivos), None)

p, tapado = {}, []
def falta(k, com): tapado.append(f"{PTS[k]} (usa {PTS[com]})")
parado = um("idle", "walk", "attack1"); p["idle"] = arquivos[parado] if parado == "idle" else arquivos[parado][:1]; p["stance"] = p["idle"][:1]
if parado != "idle": falta("idle", parado)
corre = um("run", "walk")
if corre: p["run"] = arquivos[corre]
if corre != "run": falta("run", "walk") if corre else tapado.append("correr (usa o Kage atual)")
ataques = [k for k in ("attack1", "attack2", "attack3") if k in arquivos]
if ataques:
    corte, reves, ponta = um("attack1", "attack2", "attack3"), um("attack2", "attack1", "attack3"), um("attack3", "attack1", "attack2")
    p["atk1"], p["atk2"], p["atk3"] = golpe(ponta), golpe(reves), golpe(corte)          # reto, de lado e de cima
    p["attack_1"], p["attack_2"] = inteiro(corte), inteiro(reves)
    if "attack3" in arquivos: p["thunder_thrust"] = p["dash_strike"] = p["counter_riposte"] = inteiro("attack3")
    for k in ("attack1", "attack2", "attack3"):
        if k not in arquivos: falta(k, {"attack1": corte, "attack2": reves, "attack3": ponta}[k])
if "dash" in arquivos: p["dash"] = pega("dash", .25, .5)
elif ataques: p["dash"] = [p["atk1"][2], (pega("run", 0) if "run" in arquivos else p["atk1"][1:2])[0]]; falta("dash", "run" if "run" in arquivos else ponta)
if "jump" in arquivos: p["jump"] = pega("jump", .15, .28, .36, .45, .57, .73)
elif corre: a, b = pega(corre, 0, .5); c = p.get("dash", [a])[0]; p["jump"] = [c, a, a, b, b, c]; falta("jump", corre)
if "parry" in arquivos: p["parry"] = pega("parry", 0, .5, 1)
elif ataques: p["parry"] = [p["atk1"][0], p["atk3"][0], p["atk2"][1]]; falta("parry", corte)
for k in ("hurt", "heal", "dead"):
    if k in arquivos: p[k] = arquivos[k]
open(saida + "/poses.txt", "w").write("".join(f"{k}: {' '.join(v)}\n" for k, v in p.items()))
open(saida + "/nome.txt", "w").write(titulo + "\n")
usados = {n.rstrip("*") for v in p.values() for n in v}
for k in arquivos:
    for n in arquivos[k]:
        if n not in usados: os.remove(f"{saida}/{n}.webp")
subprocess.run([sys.executable, "-I", os.path.join(aqui, "mede_poses.py")] + ([op["conferir"]] if "conferir" in op else []) + ["--pasta=" + saida], check=True)
# O pé é o do json, não a ponta da espada que passa do chão
linhas = [l.split(" ") for l in open(saida + "/medidas.txt").read().splitlines()]
for l in linhas: l[3] = str(int(l[2]) - PE)
open(saida + "/medidas.txt", "w").write("".join(" ".join(l) + "\n" for l in linhas))
print(f"{len(usados)} desenhos, {sum(os.path.getsize(f) for f in glob.glob(saida + '/*')) // 1024} KB em {os.path.relpath(saida)}")
print("não veio:", "; ".join(tapado) if tapado else "nada")
