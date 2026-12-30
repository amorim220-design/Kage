"""Põe no arquivo da fase as casas e árvores do meio de cada sala aberta, entre a aldeia ao longe e o caminho.
Pode rodar de novo: troca só o que ele mesmo pôs (campo "meio": true). Uso: python3 ferramentas/povoa_fundo.py"""
import json, random, re
P = 'app/src/main/assets/fases/fase-1.json'; txt = open(P).read(); d = json.loads(txt)
TIPOS = {'patio': 'aAbcAeaA', 'encosta': 'aAcAaAc', 'telhados': 'dcefgdce', 'forjas': 'dcegde', 'beirais': 'edcgdef', 'varzea': 'AacAaA', 'margem': 'acAaAdA', 'torre': 'AcaAaA', 'riacho': 'aAdcAaA', 'subida': 'aAcAaA', 'ponte': 'aAdAca', 'escadaria': 'aAcAaAc', 'floresta': 'aAcAaAcAa'}
NOME = {'a': ('p_arvore_a', 8.6), 'A': ('p_arvore_b', 8.8), 'c': ('p_arvore_c', 8.4), 'b': ('p_casa_c', 4.6), 'd': ('p_casa_d', 5.4), 'e': ('p_casa_e', 5.4), 'f': ('p_forja_a', 6.2), 'g': ('p_forja_b', 5.8)}
for s in d['salas']:
    t = TIPOS.get(s['id'])
    if not t: continue
    r = random.Random(s['id']); novos = []; x = s['x'][0] - 3; k = r.randrange(len(t)); ocup = [c['x'] for c in s['coisas'] if c['t'].startswith('p_') and not c.get('meio')]
    while x < s['x'][1] + 4:
        n, alto = NOME[t[k % len(t)]]; k += 1; f = r.choice([.56, .60, .64, .70, .74]); arv = 'arvore' in n; alto = alto * (1.0 if arv else .95) * r.uniform(.94, 1.1)
        if min([abs(x - o) for o in ocup] or [99]) > 7:
            c = {'t': n, 'x': round(x, 1), 'alto': round(alto, 1), 'fundo': f, 'luz': round((.50 if arv else .62) + (f - .56) * .8, 2), 'meio': True}
            if r.random() < .5: c['virado'] = True
            novos.append(c)
        x += r.uniform(6.0, 10.5) if arv else r.uniform(5.2, 7.5)
    novos.sort(key=lambda c: c['fundo'])
    linhas = '    ' + ', '.join(json.dumps(c, ensure_ascii=False) for c in novos)
    a = txt.index('"id": "%s"' % s['id']); b = txt.index('"coisas": [', a) + len('"coisas": ['); resto = txt[b:]
    resto = re.sub(r'^\n    \{"t": "p_[^\n]*"meio": true[^\n]*,(?=\n)', '', resto); txt = txt[:b] + '\n' + linhas + ',' + resto
open(P, 'w').write(txt); json.loads(txt)
