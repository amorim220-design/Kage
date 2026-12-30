"""Abre o app no emulador, joga uma luta curta pelas teclas e guarda fotos, vídeo e registro em saida/."""
import glob, re, subprocess, threading, time
from pathlib import Path

saida = Path("saida"); saida.mkdir(exist_ok=True)

def sh(cmd, **k):
    return subprocess.run(["adb", "shell", cmd], capture_output=True, text=True, **k).stdout.strip()

def foto(nome):
    (saida / f"{nome}.png").write_bytes(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)

def teclas(seq, espera):
    """manda tudo numa conexão só, para os toques saírem rápidos"""
    m = dict(L="J", H="H", D="L", P="SPACE", G="C", R="K")
    sh("; ".join(f"input keyevent KEYCODE_{m[c]}; sleep {espera}" if c != "_" else "sleep 0.3" for c in seq))

subprocess.run(["adb", "install", "-r", glob.glob("apk/*.apk")[0]], check=True)
pkg = re.search(r"package:(\S*kagethunder\S*)", sh("pm list packages")).group(1)
sh("settings put system accelerometer_rotation 0; settings put system user_rotation 1; settings put secure immersive_mode_confirmations confirmed; settings put global hide_error_dialogs 1; logcat -c")
print(sh(f"am start -W -n {pkg}/com.example.MainActivity"))
time.sleep(12)
foto("01-titulo")
sh("uiautomator dump /sdcard/ui.xml")
ui = sh("cat /sdcard/ui.xml"); (saida / "ui.xml").write_text(ui)
def toca(texto):
    sh("uiautomator dump /sdcard/ui.xml")
    ui = sh("cat /sdcard/ui.xml"); (saida / "ui.xml").write_text(ui)
    x0, y0, x1, y1 = map(int, re.search(r'text="' + re.escape(texto) + r'[^"]*"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', ui).groups())
    sh(f"input tap {(x0 + x1) // 2} {(y0 + y1) // 2}")

def tem(texto):
    sh("uiautomator dump /sdcard/ui.xml"); return f'text="{texto}' in sh("cat /sdcard/ui.xml")

def comeca(modo, nome=None, sala="Pátio"):
    """ESCOLHER TRECHO abre a lista de salas, a sala abre a escolha de dificuldade, e o cartão começa"""
    toca("ESCOLHER TRECHO"); time.sleep(1.5)
    for _ in range(9):
        if tem(sala): break
        sh("input swipe 1700 540 700 540 500"); time.sleep(0.8)
    toca(sala); time.sleep(1.2)
    if nome: foto(nome)
    toca(modo); time.sleep(2.5)

# as zonas abrem por cima da capa e a volta fecha
toca("ESCOLHER TRECHO"); time.sleep(1.5); foto("01b-trechos"); sh("input keyevent KEYCODE_BACK"); time.sleep(1)

# a fase do começo: a abertura, a cripta, sair e voltar pelo progresso salvo
video = threading.Thread(target=lambda: sh("screenrecord --size 1200x540 --time-limit 75 /sdcard/fase.mp4")); video.start(); time.sleep(1)
toca("JOGAR"); time.sleep(1.5); foto("f0-dificuldade"); toca("FÁCIL"); time.sleep(3); foto("f1-abertura-1")
sh("input tap 1200 500"); time.sleep(3); sh("input tap 1200 500"); time.sleep(3); foto("f1-abertura-2")
toca("PULAR CENA"); time.sleep(4); foto("f2-cripta")
sh("input keyevent --longpress KEYCODE_D; input swipe 420 880 640 880 2500"); foto("f3-cripta-andando")
video.join(); subprocess.run(["adb", "pull", "/sdcard/fase.mp4", str(saida / "fase.mp4")])
sh("input keyevent KEYCODE_BACK"); time.sleep(1.5); foto("f4-pausa"); toca("VOLTAR AO T"); time.sleep(2)
(saida / "memoria-cripta.txt").write_text(sh(f"dumpsys meminfo {pkg}"))
for k, sala in enumerate(("Rua dos", "Telhados", "As duas", "Riacho", "Subida", "Dentro", "Sob o", "Ponte", "Escadaria", "Santu", "Port")):
    try:
        comeca("DIFÍCIL" if k % 2 else "FÁCIL", sala=sala)
        for n in range(2): foto(f"s{k:02d}-{n}"); sh("input swipe 420 880 640 880 1200")
        if k in (5, 9): (saida / f"memoria-{k}.txt").write_text(sh(f"dumpsys meminfo {pkg}"))
        sh("input keyevent KEYCODE_BACK"); time.sleep(1); toca("VOLTAR AO T"); time.sleep(1.5)
    except Exception as erro:
        foto(f"s{k:02d}-erro"); print("sala", sala, repr(erro)); sh(f"am force-stop {pkg}"); sh(f"am start -W -n {pkg}/com.example.MainActivity"); time.sleep(9)

# a arena de treino: a lista mostra um golpe, o polegar assume, as opções trocam o inimigo, e dá para voltar ao título
toca("ARENA DE TREINO"); time.sleep(2.5); foto("a1-arena")
video = threading.Thread(target=lambda: sh("screenrecord --size 1200x540 --time-limit 90 /sdcard/arena.mp4")); video.start(); time.sleep(1)
toca("GOLPES"); time.sleep(1); foto("a2-golpes")
toca("VENDAVAL"); time.sleep(1.2); foto("a3-mostrando"); time.sleep(3); foto("a4-depois")
sh("; ".join(["input tap 2228 918"] * 5)); foto("a5-combo-do-dedo")
# as outras versões do Kage: o botão troca entre as três e volta para a primeira
for nome in ("armadura", "trovao"):
    toca("KAGE"); time.sleep(3); foto(f"b-{nome}-1"); toca("DE NOVO"); time.sleep(1.3); foto(f"b-{nome}-2"); time.sleep(2.5)
    if nome == "trovao":
        # o machado, no botão do relâmpago
        sh("input tap 553 731")
        for k in range(3): foto(f"b-machado-{k}")
        time.sleep(2)
toca("KAGE"); time.sleep(2); foto("b-normal-de-volta")
toca("LENTO"); time.sleep(0.5); toca("DE NOVO"); time.sleep(4); foto("a6-lento"); time.sleep(5); toca("LENTO")
toca("TREINO"); time.sleep(1); foto("a7-opcoes")
toca("3"); toca("ATACA"); time.sleep(0.6); foto("a7b-opcoes-tres"); toca("VOLTAR"); time.sleep(3); foto("a8-tres-atacando")
toca("TREINO"); time.sleep(0.8); toca("DIFÍCIL"); time.sleep(0.6); foto("a8b-opcoes-dificil"); toca("VOLTAR"); time.sleep(3); foto("a8c-dificil-1"); time.sleep(2); foto("a8c-dificil-2")
toca("TREINO"); time.sleep(0.6); toca("GUARD"); time.sleep(0.6); foto("a9-opcoes-guardiao"); toca("VOLTAR"); time.sleep(2.5); foto("a10-guardiao")
for k in range(5): time.sleep(1.2); foto(f"c-etapa1-{k}")
toca("TREINO"); time.sleep(0.6); toca("2 EM BRASAS"); time.sleep(0.6); foto("c-opcoes-etapa2"); toca("VOLTAR"); time.sleep(1.5)
for k in range(6): foto(f"c-etapa2-{k}"); time.sleep(1.2)
(saida / "memoria.txt").write_text(sh(f"dumpsys meminfo {pkg}"))
video.join(); subprocess.run(["adb", "pull", "/sdcard/arena.mp4", str(saida / "arena.mp4")])
sh("input keyevent KEYCODE_BACK"); time.sleep(1); foto("a11-voltar-abre-opcoes")
toca("SAIR DA ARENA"); time.sleep(1.5); foto("a12-titulo")

# controles: escolhe o analógico pela tela de título
toca("CONTROLES")
time.sleep(2); foto("02-controles")
toca("ANAL")
time.sleep(1); foto("03-escolheu")
sh("input keyevent KEYCODE_BACK"); time.sleep(1)
if "JOGAR" not in (sh("uiautomator dump /sdcard/ui.xml"), sh("cat /sdcard/ui.xml"))[1]: sh(f"am start -W -n {pkg}/com.example.MainActivity"); time.sleep(10)
sh("input tap 2300 60"); time.sleep(1)
comeca("FÁCIL", "04-dificuldade"); foto("04-comecou")
time.sleep(3)
foto("04-inicio")
video = threading.Thread(target=lambda: sh("screenrecord --size 1200x540 --time-limit 40 /sdcard/luta.mp4"))
video.start()
# polegar esquerdo segura o analógico para a direita; depois toques na espada, com e sem deslizar
def dedo(cmd): return threading.Thread(target=lambda: sh(cmd))
d = dedo("input touchscreen swipe 420 880 640 880 5000"); d.start()
time.sleep(1.5); foto("05-analogico"); time.sleep(1.5); foto("06-analogico"); d.join()
# os botões da esquerda, acima do analógico: o toque tem de valer para eles e não para o analógico
d = dedo("input swipe 395 635 395 635 900"); d.start(); time.sleep(0.6); foto("07-escudo"); d.join()
sh("input tap 557 646"); foto("07-relampago")
ATACAR = "2228 918"
sh("; ".join([f"input tap {ATACAR}"] * 6)); foto("07-espada")
sh("input swipe 2228 918 2228 770 250; input swipe 2228 918 2228 770 250"); foto("08-corte-alto")
teclas("PLLLL", 0.08)
sh("input swipe 2228 918 2228 1050 250"); foto("09-corte-baixo")
def fotos():
    for k in range(6):
        foto(f"10-luta-{k}"); time.sleep(0.5)
f = threading.Thread(target=fotos); f.start()
teclas("D_LLLLLHLLLLHDHLLHLLLLHHH", 0.08)
f.join(); video.join()
subprocess.run(["adb", "pull", "/sdcard/luta.mp4", str(saida / "luta.mp4")])
sh("input keyevent KEYCODE_BACK"); time.sleep(3); foto("11-pausa")
# mover e redimensionar os botões: SALTAR e APARAR mudam de lugar, ATACAR em cima de PESADO tem de voltar
toca("MOVER"); time.sleep(2); foto("11b-mover-0")
sh("input swipe 2245 663 1700 600 900"); time.sleep(1); foto("11b-mover-1")
sh("input tap 1700 600"); toca("+"); time.sleep(0.6); toca("+"); time.sleep(1); foto("11b-mover-2")
sh("input swipe 395 635 900 520 900"); sh("input swipe 2228 918 1972 918 900"); time.sleep(1); foto("11b-mover-3")
toca("PRONTO"); time.sleep(1); toca("CONTINUAR"); time.sleep(1); foto("11c-jogo-arrumado")
sh("input tap 1700 600"); foto("11c-salto-no-lugar-novo")
# a escolha tem de continuar depois de fechar o app
sh(f"am force-stop {pkg}"); time.sleep(1); sh(f"am start -W -n {pkg}/com.example.MainActivity"); time.sleep(10)
comeca("FÁCIL"); time.sleep(3); foto("12-botoes-lembrados")
sh(f"am force-stop {pkg}"); time.sleep(1); sh(f"am start -W -n {pkg}/com.example.MainActivity"); time.sleep(10)
toca("CONTROLES"); time.sleep(2); foto("12-lembrou")
# os botões com as setas, na tela normal e numa tela pequena e menos comprida
def abre_com_setas(nome):
    toca("SETAS"); sh("input keyevent KEYCODE_BACK"); time.sleep(1)
    if "JOGAR" not in (sh("uiautomator dump /sdcard/ui.xml"), sh("cat /sdcard/ui.xml"))[1]:
        sh(f"am start -W -n {pkg}/com.example.MainActivity"); time.sleep(10)
    comeca("FÁCIL", nome + "-escolha"); time.sleep(4); foto(nome)
abre_com_setas("13-setas")
# o ícone na lista de apps e na tela inicial
sh("input keyevent KEYCODE_HOME; settings put system user_rotation 0"); time.sleep(3)
sh("input swipe 540 1900 540 500 300"); time.sleep(3)
for _ in range(6):
    sh("uiautomator dump /sdcard/ui.xml"); ui = sh("cat /sdcard/ui.xml")
    m = re.search(r'text="KAGE[^"]*"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', ui)
    if m: break
    sh("input swipe 540 1700 540 900 400"); time.sleep(1.5)
foto("16-lista-de-apps")
if m:
    x0, y0, x1, y1 = map(int, m.groups()); sh(f"input draganddrop {(x0 + x1) // 2} {(y0 + y1) // 2} 540 1000 2500"); time.sleep(2)
sh("input keyevent KEYCODE_HOME"); time.sleep(2); foto("17-tela-inicial")
sh("settings put system user_rotation 1"); time.sleep(2)
sh(f"am force-stop {pkg}; wm size 1080x1920; wm density 480"); time.sleep(4)
sh(f"am start -W -n {pkg}/com.example.MainActivity"); time.sleep(10)
foto("a13-titulo-pequeno"); toca("ARENA DE TREINO"); time.sleep(3); foto("a14-arena-pequena")
toca("GOLPES"); time.sleep(1); foto("a15-golpes-pequena"); toca("VOLTAR"); time.sleep(0.6); toca("TREINO"); time.sleep(1); foto("a16-opcoes-pequena")
toca("SAIR DA ARENA"); time.sleep(1.5)
comeca("DIFÍCIL", "14-tela-pequena-escolha"); time.sleep(4); foto("14-tela-pequena")
sh("input tap 1734 906; input tap 1734 906; input tap 1734 906"); foto("15-tela-pequena-ataque")
(saida / "gfxinfo.txt").write_text(sh(f"dumpsys gfxinfo {pkg}"))
(saida / "pid.txt").write_text(sh(f"pidof {pkg}"))
log = sh("logcat -d")
(saida / "logcat.txt").write_text("\n".join(l for l in log.splitlines() if re.search(r"FATAL|AndroidRuntime|SoundPool|kagethunder", l))[-200000:])
assert (saida / "pid.txt").read_text(), "o app fechou"
assert "FATAL EXCEPTION" not in log or pkg not in log.split("FATAL EXCEPTION")[1][:400], "o app quebrou"
