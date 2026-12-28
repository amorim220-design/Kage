"""Tira o contorno azulado que sobrou do recorte das camadas.

A cor do fundo da arte original ficou misturada na beirada. Aqui a mistura é desfeita: perto do vazio,
cada ponto volta a ter a transparência e a cor que teria sem o fundo."""
import numpy as np
from scipy.ndimage import distance_transform_edt, gaussian_filter


def limpa(rgb, a, arte, faixa=3.2, perto=.055, longe=.26):
    """rgb, a: o recorte de hoje (cor sem multiplicar); arte: a imagem original, com o fundo liso. Tudo de 0 a 1."""
    vazio = a < .02
    m = np.median(arte[vazio], 0)
    soma = gaussian_filter(vazio.astype(float), 60) + 1e-4
    fundo = np.dstack([gaussian_filter(np.where(vazio, arte[..., c], 0), 60) / soma for c in range(3)])
    fundo = np.where((soma > .02)[..., None], fundo, m)
    d = distance_transform_edt(~vazio)
    beira = (d <= faixa) & ~vazio
    dif = np.sqrt(((arte - fundo) ** 2).sum(2))
    novo = np.clip((dif - perto) / (longe - perto), 0, 1)
    k = np.clip((faixa - d) / 1.2, 0, 1) * beira                 # some aos poucos para dentro
    a2 = a * (1 - k) + np.minimum(a, novo) * k
    puro = np.clip((arte - fundo * (1 - novo[..., None])) / np.maximum(novo[..., None], .12), 0, 1)
    cor = rgb * (1 - k[..., None]) + np.minimum(puro, rgb) * k[..., None]
    return cor, a2
