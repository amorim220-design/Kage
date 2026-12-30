"""Dá volume aos inimigos já recortados: sombra funda e luz só nas quinas. Rodar uma vez, depois de recorta_inimigos.py.
Uso: python3 ferramentas/contraste_inimigos.py"""
import cv2,numpy as np,glob
for f in glob.glob('app/src/main/assets/sprites/e0[12]_*.png'):
    i=cv2.imread(f,-1).astype(np.float32)/255;c=i[...,:3];a=i[...,3]
    l=(c*[.11,.59,.30]).sum(-1);m=a>.9;p5,p97=np.percentile(l[m],[5,97])
    t=np.clip((l-p5*.8)/(p97-p5*.8),0,1.3);n=(t**1.3)*min(p97*1.32,.70)+.012
    c=np.clip(c*(n/np.maximum(l,.02))[...,None],0,1);fogo=(i[...,2]-i[...,0]>.30);c=np.where(fogo[...,None],np.maximum(c,i[...,:3]),c)
    cv2.imwrite(f,(np.dstack([c,a])*255).round().astype(np.uint8),[cv2.IMWRITE_PNG_COMPRESSION,9])
