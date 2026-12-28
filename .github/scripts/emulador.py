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
sh("settings put system accelerometer_rotation 0; settings put system user_rotation 1; settings put secure immersive_mode_confirmations confirmed; logcat -c")
print(sh(f"am start -W -n {pkg}/com.example.MainActivity"))
time.sleep(12)
foto("01-titulo")
sh("uiautomator dump /sdcard/ui.xml")
ui = sh("cat /sdcard/ui.xml"); (saida / "ui.xml").write_text(ui)
b = re.search(r'text="JOGAR[^"]*"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', ui)
x0, y0, x1, y1 = map(int, b.groups())
sh(f"input tap {(x0 + x1) // 2} {(y0 + y1) // 2}")
time.sleep(4)
foto("02-inicio")
sh(f"dumpsys gfxinfo {pkg} reset")
video = threading.Thread(target=lambda: sh("screenrecord --size 1200x540 --time-limit 30 /sdcard/luta.mp4"))
video.start()
time.sleep(1)
teclas("D__D", 0.1)
def fotos():
    for k in range(9):
        foto(f"03-luta-{k}"); time.sleep(0.5)
f = threading.Thread(target=fotos); f.start()
teclas("LLLLLLLLLLHLLLLHDLLHLLLLHHHDH_LLLLL", 0.08)
f.join()
teclas("D_DLLLHHLLLLLHR", 0.08)
video.join()
subprocess.run(["adb", "pull", "/sdcard/luta.mp4", str(saida / "luta.mp4")])
foto("04-fim")
(saida / "gfxinfo.txt").write_text(sh(f"dumpsys gfxinfo {pkg}"))
(saida / "pid.txt").write_text(sh(f"pidof {pkg}"))
log = sh("logcat -d")
(saida / "logcat.txt").write_text("\n".join(l for l in log.splitlines() if re.search(r"FATAL|AndroidRuntime|SoundPool|kagethunder| E ", l))[-200000:])
assert (saida / "pid.txt").read_text(), "o app fechou"
