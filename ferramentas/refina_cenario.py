"""Refaz as camadas do cenário a partir das artes originais de JOHNNY, com o dobro do detalhe e a luz da pintura.
Uso: python3 ferramentas/refina_cenario.py <pasta com as artes ampliadas 3x> <pasta com as camadas de antes>

As artes ampliadas (o_l00, o_l02 a o_l05, z04, patio .png) são as F01-L0x e F01-Z04_A passadas por uma rede de ampliação (ESRGAN).
Das camadas de antes vem só o recorte e o lugar de cada coisa; cor, luz e textura são as da arte. Grava em assets/parallax e assets/zones."""
import cv2,numpy as np,sys,os
from scipy.ndimage import gaussian_filter,gaussian_filter1d
G,V=sys.argv[1]+'/',sys.argv[2]+'/';S=os.path.join(os.path.dirname(os.path.abspath(__file__)),'../app/src/main/assets/')
rng=np.random.RandomState(4)
def le(n):return cv2.imread(G+n+'.png',-1).astype(np.float32)/255
def antes(n):return cv2.imread(V+n,-1).astype(np.float32)/255
def menor(a,w,h):return cv2.resize(a,(w,h),interpolation=cv2.INTER_AREA)
def suave(x,a,b):t=np.clip((x-a)/(b-a),0,1);return t*t*(3-2*t)
def grava(p,n,q=93):
    """p: cor já multiplicada pela transparência. A cor continua um pouco por baixo da borda, para não nascer contorno."""
    a=np.clip(p[...,3],0,1);c=np.where(a[...,None]>.004,p[...,:3]/np.maximum(a[...,None],.004),0);w=(a>.3).astype(np.float32);b=cv2.GaussianBlur(c*w[...,None],(0,0),2.5);k=cv2.GaussianBlur(w,(0,0),2.5)[...,None]
    c=np.where((a[...,None]<.3)&(k>.01),b/np.maximum(k,.01),c);o=(np.dstack([np.clip(c,0,1),a])*255).round().astype(np.uint8);cv2.imwrite(S+n,o,[cv2.IMWRITE_WEBP_QUALITY,q]);print(n,o.shape,os.path.getsize(S+n)//1024,'KB')
def filme(c,contraste=.18,frio=1.):
    """Curva de cinema: pretos firmes, meios abertos, sombra puxada para o azul petróleo e luz limpa."""
    l=(c*np.array([.11,.59,.30])).sum(-1,keepdims=True);m=l+contraste*l*(1-l)*(l-.22)*2.2;c=c*np.maximum(m,0)/np.maximum(l,1e-4)
    s=np.clip(1-l*2.6,0,1)*frio;return np.clip(c*(1+s*np.array([.05,.045,-.10])),0,1)
def fundo(im,alfa):
    livre=(cv2.dilate((alfa>.02).astype(np.uint8),np.ones((25,25)))==0).astype(np.float32);p=cv2.resize(im*livre[...,None],None,fx=.125,fy=.125,interpolation=cv2.INTER_AREA);w=cv2.resize(livre,None,fx=.125,fy=.125,interpolation=cv2.INTER_AREA)
    B=cv2.GaussianBlur(p,(0,0),30)/np.maximum(cv2.GaussianBlur(w,(0,0),30),1e-4)[...,None];return cv2.resize(B,(im.shape[1],im.shape[0]),interpolation=cv2.INTER_CUBIC)
def recorta(im,jogo,lim=(.05,.16),frestas=True):
    """Tira o céu liso da arte: quanto cada ponto se afasta dele. Onde o recorte de antes já era cheio, continua cheio."""
    B=fundo(im,jogo);d=np.abs(im-B).max(2);a=np.clip((d-lim[0])/(lim[1]-lim[0]),0,1);miolo=cv2.erode((jogo>.97).astype(np.uint8),np.ones((9,9)));miolo=cv2.GaussianBlur(miolo.astype(np.float32),(0,0),1.5)
    escuro=suave(B.mean(2)-im.mean(2),.02,.07) if frestas else 1.                                             # o céu que se vê pelas frestas fica aberto
    a=np.maximum(a,miolo*escuro)*(cv2.dilate((jogo>.02).astype(np.uint8),np.ones((13,13)))>0);a=np.clip((a-.30)/.62,0,1)
    # na borda a cor vem de dentro do traço, que é mais escuro que o céu: nada de fio claro em volta
    dentro=cv2.GaussianBlur(cv2.erode(im,np.ones((7,7))),(0,0),1.2);w=suave(cv2.erode(cv2.GaussianBlur(a,(0,0),.6),np.ones((5,5))),.80,.99)[...,None]
    c=im*w+np.minimum(dentro,im)*(1-w);return np.dstack([c*a[...,None],a])
def amplia(a,h,w):
    p=a.copy()
    if p.ndim==3:p[...,:3]*=p[...,3:]
    return np.clip(cv2.resize(p,(w,h),interpolation=cv2.INTER_CUBIC),0,1)

# ---- o chão
T=antes('parallax/f01_l04.png');o=menor(le('o_l04'),2560,1440);jg=amplia(T[...,3],1440,2560);c=recorta(o,jg,frestas=False);n=26
c[:,:n]=c[:,n:2*n][:,::-1];c[:,-n:]=c[:,-2*n:-n][:,::-1]
a=c[...,3];topo=np.array([np.argmax(a[:,x]>.6) for x in range(2560)],np.float32);topo=gaussian_filter1d(topo,9);y=np.arange(1440)[:,None];prof=y-topo[None]
def ilumina(p,prof,emx=None):
    """A luz da lua molha o caminho; a terra some no escuro embaixo."""
    k=p[...,3:];q=p[...,:3]/np.maximum(k,1e-3);pd=prof[...,None]/2
    if emx is not None:q=q*(1-.55*emx[None,:,None]*suave(pd,48,90))      # na emenda dos ladrilhos a terra fica na sombra
    q=filme(q,.30);q=q*(1.42-.20*suave(pd,0,60)-.62*suave(pd,56,120)-.36*suave(pd,115,215));q=np.clip(q,0,1);return np.dstack([q*k,k])
# o reverso do ladrilho: o caminho espelhado, mas com outra terra por baixo, para a pedra não formar desenhos iguais dos dois lados
b=c[:,::-1].copy();tb=topo[::-1].copy();xs=np.arange(2560,dtype=np.float32);src=np.where(xs<660,xs+130,np.clip(xs-960,20,1520));dx=src-xs
sy=(y+np.interp(src,xs,topo)[None]-tb[None]).astype(np.float32);sx=np.repeat(src[None].astype(np.float32),1440,0);outra=cv2.remap(c,sx,sy,cv2.INTER_LINEAR)
m=suave(prof[:,::-1],104,168)*(suave(xs,30,190)*(1-suave(xs,560,650))+suave(xs,1010,1110)*(1-suave(xs,2370,2530)))[None]*np.minimum(outra[...,3],1);b=b*(1-m[...,None])+outra*m[...,None]
R0,R1=540,1020
for p,pf,nome in((c,prof,'parallax/f01_l04.webp'),(b,prof[:,::-1],'parallax/f01_l04b.webp')):
    q=ilumina(p,pf,1-suave(np.minimum(xs,2559-xs),40,230));esc=np.array([.055,.040,.028]);cheio=suave(pf,150,190)[...,None]*(q[...,3:]<1);q=q+np.dstack([np.ones_like(q[...,:3])*esc,np.ones_like(q[...,3:])])*cheio*(1-q[...,3:]);grava(q[R0:R1],nome)

# ---- as casas
J=antes('parallax/f01_l03.png');F=antes('parallax/f01_l03_fim.png');o=menor(le('o_l03'),2560,1440)
jg=amplia(J[...,3],1260,2560);o2=np.concatenate([np.repeat(o[:1],140,0),o[:1120]],0);jogo=jg.copy();corte=2*(169+70);yy=np.arange(1260)[:,None]
c=recorta(o2,jogo*(yy>corte-6));n=68;k=(.5*(1-np.arange(n)/n)**1.5)[None,:,None];e,d=c[:,:n].copy(),c[:,-n:][:,::-1].copy();c[:,:n]=e*(1-k)+d*k;c[:,-n:]=(d*(1-k)+e*k)[:,::-1]
r=cv2.resize(rng.rand(130,260).astype(np.float32),(2560,1260),interpolation=cv2.INTER_CUBIC);k=suave(yy+16*r,corte+6,corte+34)[...,None]
# os galhos das árvores do fundo, da própria arte, que afinam até a ponta em vez de acabar cortados
o=menor(le('o_l02'),2560,1440)[:480,:500];jv=amplia(antes('parallax/f01_l02.png')[...,3],1096,2560)[:480,:500];gl=recorta(o,jv,(.10,.24));h,w=gl.shape[:2];yg,xg=np.mgrid[0:h,0:w].astype(np.float32)
dt=cv2.distanceTransform((gl[...,3]>.5).astype(np.uint8),cv2.DIST_L2,5);dt=cv2.dilate(dt,np.ones((9,9)));nat=np.maximum(1-xg/110,0)*20+np.maximum(1-(w-1-xg)/110,0)*14;gl*=np.clip((dt-nat)/2+ (nat<=0),0,1)[...,None]
gl*=np.clip((88+np.clip(450-yg,0,None)*1.5-np.abs(xg-128))/32,0,1)[...,None]*np.clip((h-1-yg)/20+.2,0,1)[...,None]
atras=np.zeros((1260,2560,4),np.float32);H0=239*2
def ramo(cx,pe,esc,vira,giro=0.):
    global atras
    px=128.;im=gl
    if vira:im=im[:,::-1];px=w-1-px
    M=cv2.getRotationMatrix2D((px,h-1),giro,esc);M[0,2]+=cx-px;M[1,2]+=pe-(h-1)
    for d in(-2560,0,2560):
        N=M.copy();N[0,2]+=d;r_=cv2.warpAffine(im,N,(2560,1260),flags=cv2.INTER_AREA if esc<1 else cv2.INTER_CUBIC);r_=np.clip(r_,0,1);atras=r_+atras*(1-r_[...,3:])
ramo(2384,H0+60,1.75,True,4);ramo(184,H0+52,1.35,False,-14);ramo(782,H0+44,1.32,False,5)
def casas(jg4,c):
    v=amplia(jg4,1260,2560 if jg4.shape[1]==1280 else 2400);w=v.shape[1];q=c[:,:w]*np.minimum(1,(v[...,3:]+.25*(v[...,3:]>.5)))
    galho=atras[:,:w].copy()
    if w<2560:galho[:,1280:]=0
    galho[...,:3]*=.80;q=q*k[:,:w];q=q+galho*(1-q[...,3:])
    # a sombra de contato que já existia embaixo das casas
    s=np.clip(v[...,3:]-q[...,3:],0,1)*(yy[...,None]>1000);q=q+np.dstack([np.ones_like(q[...,:3])*np.array([.05,.03,.02]),np.ones_like(s)])*s*(1-q[...,3:])
    kk=q[...,3:];cor=q[...,:3]/np.maximum(kk,1e-3);cor=filme(np.clip(cor,0,1)**.79,.34);cor*=1.10-.30*suave(yy,900,1240)[...,None];return np.dstack([np.clip(cor,0,1)*kk,kk])
grava(casas(J,c),'parallax/f01_l03.webp');grava(casas(F,c),'parallax/f01_l03_fim.webp')

# ---- a vila ao longe: a névoa da pintura fica
J=antes('parallax/f01_l02.png');jg=amplia(J[...,3],822,1920);o=menor(le('o_l02'),1920,1080)[:822];c=recorta(o,np.pad(jg,((0,0),(0,0))),(.06,.20));a=np.maximum(c[...,3],jg*(jg<.97)*.9*(np.arange(822)[:,None]>560));cor=np.where(c[...,3:]>.5,c[...,:3]/np.maximum(c[...,3:],1e-3),o)
c=np.dstack([cor*a[...,None],a]);n=39;k=(.5*(1-np.arange(n)/n)**1.5)[None,:,None];e,d=c[:,:n].copy(),c[:,-n:][:,::-1].copy();c[:,:n]=e*(1-k)+d*k;c[:,-n:]=(d*(1-k)+e*k)[:,::-1]
kk=c[...,3:];cor=filme(np.clip(c[...,:3]/np.maximum(kk,1e-3),0,1)**.90,.22)
br=(.20+.34*suave(np.arange(822),180,640))[:,None,None];cor=cor*(1-br)+np.array([.50,.375,.285])*br;grava(np.dstack([cor*kk,kk]),'parallax/f01_l02.webp')      # a névoa entre a vila e as casas

# ---- as árvores da frente: escuras e fora de foco, como numa lente. As duas bordas ganham o contorno de um tronco, então a arte se repete sem
# espelhar: o tronco da esquerda nasce ao lado dos esteios da direita, e nada fica igual dos dois lados
J=antes('parallax/f01_l05.png');o=menor(le('o_l05'),1280,720);c=recorta(o,J[...,3]);kk=c[...,3:];cor=filme(c[...,:3]/np.maximum(kk,1e-3),.2,1.4)*np.array([.66,.60,.56]);c=np.dstack([cor*kk,kk]);yy,xx=np.mgrid[0:720,0:1280].astype(np.float32)
onda=gaussian_filter1d(rng.randn(720),26)*60+gaussian_filter1d(rng.randn(720),7)*9;e=16+np.clip(onda,-13,22)+18*np.exp(-((yy[:,0]-250)/90)**2);d=10+np.clip(gaussian_filter1d(rng.randn(720),12)*24,-9,14)
c*=np.clip((xx-e[:,None])/2.5,0,1)[...,None]*np.clip((1279-d[:,None]-xx)/2.5,0,1)[...,None];p=cv2.GaussianBlur(np.pad(c,((0,0),(12,12),(0,0))),(0,0),1.9)[:,12:-12];grava(np.clip(p,0,1),'parallax/f01_l05.webp',88)

# ---- o céu, o santuário e o pátio
o=filme(menor(le('o_l00'),1920,1080)**.88,.30)*1.22;cv2.imwrite(S+'parallax/f01_l00.jpg',(np.clip(o,0,1)*255).round().astype(np.uint8),[cv2.IMWRITE_JPEG_QUALITY,92])
z=le('z04');o=menor(z,2560,1440)[:952];o=filme(np.clip(o,0,1)**.86,.24);cv2.imwrite(S+'parallax/f01_santuario.jpg',(np.clip(o,0,1)*255).round().astype(np.uint8),[cv2.IMWRITE_JPEG_QUALITY,92])
P=le('patio');P=cv2.resize(np.dstack([P[...,:3]*P[...,3:],P[...,3]]),(4096,240),interpolation=cv2.INTER_AREA);kk=P[...,3:];cor=filme(np.clip(P[...,:3]/np.maximum(kk,1e-3),0,1),.45)*.92;grava(np.dstack([cor*kk,kk]),'parallax/f01_patio.webp')
