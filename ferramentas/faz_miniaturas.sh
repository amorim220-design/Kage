#!/bin/bash
# Uma foto pequena de cada sala, tirada do próprio jogo, para a tela ESCOLHER TRECHO. Uso: bash ferramentas/faz_miniaturas.sh
cd "$(dirname "$0")/../simulador" || exit 1
O=$(mktemp -d)
while read -r r x y; do
  ( build/install/simulador/bin/simulador --fase=$r --x=$x ${y:+--y=$y} --tempo=0.75 --fotos=0.7 --pasta="$O/$r" >/dev/null 2>&1 ) &
  [ "$(jobs -r | wc -l)" -ge 4 ] && wait -n
done <<'L'
cripta 27 1
patio 14
encosta 62
rua 20
deposito 24 9
telhados 24 6.4
beirais 45 7.6
forjas 12
cisterna 23 -2.8
riacho 12
varzea 44 2.6
subida 52
moinho 34
porao 24
margem 28 0.5
ponte 72
torre 24 21
salao 27
escadaria 5
arena 84
floresta 78
L
wait
python3 - "$O" <<'P'
import glob, os, sys
from PIL import Image
d = '../app/src/main/assets/salas/mini'; os.makedirs(d, exist_ok=True)
for f in glob.glob(sys.argv[1] + '/*/*.png'):
    i = Image.open(f).convert('RGB'); w, h = i.size; c = int(h * .92); l = int(c * 2); x = min(max(int(w * .32 - l * .36), 0), w - l) if l < w else 0
    i = i.crop((x, int(h * .04), min(x + l, w), int(h * .96))).resize((360, 180), Image.LANCZOS).point(lambda v: min(255, int(v * 1.35)))
    i.save(f"{d}/{os.path.basename(os.path.dirname(f))}.webp", quality=80, method=6)
print(len(os.listdir(d)), 'salas')
P
