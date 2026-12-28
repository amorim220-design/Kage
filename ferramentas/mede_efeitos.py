"""Mede onde há desenho em cada quadro das folhas de efeito, para o celular não pagar pela parte vazia.
Uso: python3 ferramentas/mede_efeitos.py   (reescreve app/.../render/SheetBoxes.kt)"""
from PIL import Image
import numpy as np
FOLHAS = dict(THRUST=("estocada", 4), BURST=("estouro", 5), EMBER_BURST=("brasa", 5), SLAM=("pancada", 5), EMBER_SLAM=("pancada_brasa", 5))
linhas = []
for nome, (arq, n) in FOLHAS.items():
    a = np.asarray(Image.open(f"app/src/main/assets/vfx/{arq}.webp").convert("RGBA"))[..., 3] > 3
    fw = a.shape[1] // n; q = []
    for i in range(n):
        y, x = np.where(a[:, i * fw:(i + 1) * fw])
        q.append(", ".join(str(int(v)) for v in (max(x.min() - 2, 0), max(y.min() - 2, 0), min(x.max() + 3, fw), min(y.max() + 3, a.shape[0]))))
    linhas.append(f"        FxSheet.{nome} -> {nome}")
    linhas.append((nome, "    private val %s = intArrayOf(\n        %s\n    )" % (nome, ",\n        ".join(q))))
open("app/src/main/java/com/example/game/render/SheetBoxes.kt", "w").write('''package com.example.game.render

import com.example.game.engine.FxSheet

/** The part of each effect frame that has something in it: left, top, right, bottom. Written by ferramentas/mede_efeitos.py. */
internal object SheetBoxes {
    fun of(sheet: FxSheet): IntArray? = when (sheet) {
%s
        else -> null
    }

%s
}
''' % ("\n".join(l for l in linhas if isinstance(l, str)), "\n".join(l[1] for l in linhas if not isinstance(l, str))))
