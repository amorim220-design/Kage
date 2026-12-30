"""Faz os quadros do giro do machado do Kage de trovão a partir da folha de JOHNNY (8 desenhos, 4 por 2, fundo verde).
Uso: python3 ferramentas/faz_machado.py <folha.jpg> [conferencia.png]

Recorta, iguala a cor e o contraste aos da pancada no chão, põe todos de pé na mesma linha e com o cinto no meio, e devolve ao primeiro a
bainha que faltava. Entre um desenho e o outro o corpo gira como um cilindro (a face de cá anda, as beiras ficam), então não achata nem dobra;
onde o machado passa na frente e atrás do corpo, sem desenho no meio, ele passa borrado, com a luz das lâminas. Grava uy00 a uyNN."""
import cv2,numpy as np,sys,os,glob
from scipy.ndimage import label,gaussian_filter
A=os.path.join(os.path.dirname(os.path.abspath(__file__)),'../app/src/main/assets/kage/trovao/')
i=cv2.imread(sys.argv[1]).astype(np.float32);H,W=i.shape[:2]
b,g,r=cv2.split(i);ex=g-np.maximum(r,b);a=1-np.clip((ex-14)/150,0,1);a=np.clip((a-.10)/.80,0,1)
# tira o verde misturado: C = (I-(1-a)K)/a, e o verde nunca passa do azul ou do vermelho
K=np.array([3,251,15],np.float32);c=(i-(1-a[...,None])*K)/np.maximum(a,.15)[...,None];c=np.clip(c,0,255);lim=np.maximum(c[...,0],c[...,2]);c[...,1]=np.minimum(c[...,1],np.where(c[...,0]>c[...,2]+12,lim*.97,lim))
l,n=label(cv2.dilate((a>.35).astype(np.uint8),np.ones((9,9))));t=np.bincount(l.ravel());
q=[k for k in range(1,n+1) if t[k]>30000];print(len(q),[int(x) for x in sorted(t[1:])[::-1][:12]])
Q=[]
for k in q:
    m=l==k;ys,xs=np.nonzero(m);Q.append((ys.min()//(H//2)*0+(0 if ys.mean()<H/2 else 1),xs.mean(),k,ys.min(),ys.max(),xs.min(),xs.max()))
Q.sort()
F=[]
for _,_,k,y0,y1,x0,x1 in Q:
    al=a*(l==k);p=np.dstack([c*al[...,None],al*255])[max(0,y0-6):y1+7,max(0,x0-6):x1+7];F.append(p)
E=.344;Z=2           # trabalha no dobro
F=[p.astype(np.float32) for p in F]
u=cv2.imread(A+'ux02.webp',-1).astype(np.float32)
def reta(p):return np.where(p[...,3:]>8,p[...,:3]*255/np.maximum(p[...,3:],8),0)
# cor e contraste dos desenhos da pancada: a mesma distribuição de claros em três faixas de cor (vermelho, azul, resto)
def classes(c):
    b,g,r=c[...,0],c[...,1],c[...,2];v=(r>g*1.45)&(r>b*1.2);z=(b>r*1.18)&~v;return [v,z,~v&~z]
def casa(c,m,cr,mr):
    o=c.copy();M=classes(c);R=classes(cr)
    for q,w in zip(M,R):
        s=q&m;t=w&mr
        for ch in range(3):
            x=np.sort(c[...,ch][s]);y=np.sort(cr[...,ch][t]);qs=np.linspace(0,1,64);xs=np.quantile(x,qs)+np.arange(64)*1e-3;ys=np.quantile(y,qs)
            o[...,ch][s]=np.interp(c[...,ch][s],xs,ys)
    # transição macia entre as faixas
    d=o-c;w=m.astype(np.float32);d=cv2.GaussianBlur(d*w[...,None],(0,0),1.3)/np.maximum(cv2.GaussianBlur(w,(0,0),1.3),1e-3)[...,None];return c+d
cr=u[...,:3];mr=(u[...,3]>250)
# os raios em volta do corpo do ux não contam
bri=cr.max(2);mr&=cv2.dilate(((cr[...,0]>200)).astype(np.uint8),np.ones((5,5)))==0
Q=[];W,H=300*Z,300*Z;PE=286*Z
for k,p in enumerate(F):
    c=reta(p);m=p[...,3]>250;luz=(c[...,0]>185)&(c[...,0]>c[...,2]*1.12);lz=cv2.GaussianBlur(cv2.dilate(luz.astype(np.uint8),np.ones((7,7))).astype(np.float32),(0,0),3)[...,None]
    n=casa(c,m&(lz[...,0]<.05),cr,mr);n=n*.80+c*.20;n=n*(1-lz)+c*lz
    # um pouco mais de detalhe no metal
    f=cv2.GaussianBlur(n,(0,0),2.2);n=np.clip(n+.45*(n-f),0,255)
    a=p[...,3:];n=np.where(a>8,n,0);p2=np.dstack([n*a/255,a])
    h=p.shape[0];ys,xs=np.nonzero(m);pe=ys.max()
    v=(c[...,2]>c[...,1]*1.5)&(c[...,2]>70)&m;y0,y1=(int(pe-617*x) for x in(.60,.47));v[:y0]=0;v[y1:]=0;cx=np.median(np.nonzero(v)[1]);
    s=E*Z;M=np.float32([[s,0,W/2-s*cx],[0,s,PE-s*pe]]);Q.append(cv2.warpAffine(p2.astype(np.float32),M,(W,H),flags=cv2.INTER_AREA));print(k+1,'cinto',round(cx),'pe',pe)
yy,xx=np.mgrid[0:H,0:W].astype(np.float32);CX,CY,RX,RY=300.,348.,178.,40.
def poli(*p):
    m=np.zeros((H,W),np.uint8);cv2.fillPoly(m,[(np.array(p)*16).astype(np.int32)],255,cv2.LINE_AA,4);return m.astype(np.float32)[...,None]/255
def sobre(a,b):return a+b*(1-a[...,3:]/255)                    # a por cima de b, já multiplicados
def solto(p,M):return cv2.warpAffine(p,np.float32(M),(W,H),flags=cv2.INTER_LINEAR)
# a bainha que falta no primeiro desenho vem do segundo
bainha=Q[1]*poli((110,440),(116,418),(212,366),(232,392),(150,444));Q[0]=sobre(Q[0],solto(bainha,[[1,0,12],[0,1,3]]))
m3=poli((413,300),(599,240),(599,460),(398,460),(398,364),(413,356));mach_d=Q[2]*m3;corpo3=Q[2]*(1-m3)
m6=poli((0,240),(201,240),(201,400),(0,400));mach_e=Q[5]*m6;corpo6=Q[5]*(1-m6)
def eixo(p):
    a=(p[...,3]>128).astype(np.uint8);a=cv2.morphologyEx(a,cv2.MORPH_OPEN,np.ones((41,41)));a[:, :180]=0;a[:,430:]=0
    c=np.full(H,CX,np.float32);r=np.full(H,60,np.float32)
    for y in range(130,560):
        x=np.nonzero(a[y])[0]
        if len(x)>20:c[y]=x.mean();r[y]=np.clip((x[-1]-x[0])/2+6,30,86)
    return gaussian_filter(c,14)[:,None],gaussian_filter(r,14)[:,None]
def gira(p,graus,ref,dx=0,dy=0,lado=0):
    """O corpo é um cilindro: a face de cá anda para a direita, as beiras ficam. O machado anda com a volta."""
    c,r=eixo(ref);u=(xx-c)/r;forca=np.clip((452-yy)/40,.35,1)*np.clip((yy-130)/20,0,1)
    d=r*np.sin(np.radians(graus))*np.sqrt(np.clip(1-u*u,0,1))*forca
    k=np.clip((np.abs(xx-CX)-90)/50,0,1)*(np.sign(xx-CX)==lado)*np.clip((yy-235)/20,0,1)*np.clip((440-yy)/20,0,1) if lado else 0
    return cv2.remap(p,(xx-d-dx*k).astype(np.float32),(yy-dy*k).astype(np.float32),cv2.INTER_LINEAR)
def ponto(psi,R=1.):
    t=np.radians(psi);return CX+RX*R*np.cos(t),CY-RY*np.sin(t)+(CX-0)*0          # psi: 180 esquerda, 270 perto, 360 direita, 90 longe
def rastro(psi,cauda=150,forca=1.):
    """Luz por onde as lâminas passaram: as duas pontas riscam as linhas claras. Devolve o lado de cá e o de lá."""
    perto=np.zeros((H,W,4),np.float32);longe=perto.copy();N,Mv=80,12
    for j in range(N):
        s0,s1=j/N,(j+1)/N;a0,a1=psi-cauda*s0,psi-cauda*s1;h0,h1=(50*(1-s)**.75 for s in(s0,s1));al=(1-s0)**1.4*min(1,s0*9)
        x0,y0=ponto(a0,1.12);x1,y1=ponto(a1,1.12);alvo=perto if np.sin(np.radians(a0))<0 else longe
        for v in range(Mv):
            v0,v1=-1+2*v/Mv,-1+2*(v+1)/Mv;vm=(v0+v1)/2;b=np.exp(-((abs(vm)-.93)/.10)**2)+.30*np.exp(-((vm-.15)/.12)**2)+.16*(.6+.4*np.sin(v*2.4))
            q=np.array([[x0,y0+v0*h0],[x1,y1+v0*h1],[x1,y1+v1*h1],[x0,y0+v1*h0]]);A_=min(1,b*al*forca);cor=np.array([255,215,110])*(1-min(1,b*al))+np.array([255,250,225])*min(1,b*al)
            cv2.fillConvexPoly(alvo,(q*16).astype(np.int32),[float(z)*A_ for z in cor]+[255*A_],cv2.LINE_AA,4)
    return cv2.GaussianBlur(perto,(0,0),1.2),cv2.GaussianBlur(longe,(0,0),1.6)
def borrao(p,cx0,cy0,de,ate,n=9):
    o=np.zeros((H,W,4),np.float32);w=np.linspace(.35,1,n);w/=w.sum()
    for psi,z in zip(np.linspace(de,ate,n),w):
        x,y=ponto(psi);c=.35+.65*abs(np.cos(np.radians(psi)));e=1-.10*np.sin(np.radians(psi))
        o+=solto(p,[[c*e,0,x-c*e*cx0],[0,e,y-e*cy0]])*z*1.25
    o[...,3]=np.clip(o[...,3],0,255);return o
V=[]
def poe(corpo,psi,forca=1.,frente=None,atras=None,cauda=150):
    pe,lo=rastro(psi,cauda,forca*1.35) if forca>0 else (corpo*0,corpo*0)
    r=corpo
    if atras is not None:r=sobre(r,atras)
    r=sobre(r,lo)
    if frente is not None:r=sobre(frente,r)
    V.append(np.clip(sobre(pe*.92,r),0,255))
A1=11
poe(gira(Q[0],-A1,Q[0],-3,0,-1),182,.75);poe(gira(Q[0],A1,Q[0],5,-6,-1),202,.8)
poe(gira(Q[1],-A1,Q[1],-6,4,-1),216,.85);poe(gira(Q[1],A1,Q[1],12,3,-1),236,.9)
poe(gira(corpo3,-15,Q[2]),318,1,frente=borrao(mach_d,470,355,252,318))
poe(gira(Q[2],-8,Q[2],-8,4,1),334);poe(gira(Q[2],2,Q[2],0,0,1),350);poe(gira(Q[2],11,Q[2],4,-5,1),362)
poe(gira(Q[3],-A1,Q[3],5,0,1),370);poe(gira(Q[3],A1,Q[3],0,-6,1),384)
poe(gira(Q[4],-A1,Q[4],0,2,1),396);poe(gira(Q[4],A1,Q[4],-16,-6,1),412)
poe(gira(corpo6,-15,Q[5]),486,1,atras=borrao(mach_e,150,330,424,486))
poe(gira(Q[5],-6,Q[5],8,-4,-1),504);poe(gira(Q[5],10,Q[5],-4,2,-1),520)
poe(gira(Q[6],-A1,Q[6],2,-3,-1),532);poe(gira(Q[6],A1,Q[6],-2,4,-1),546)
poe(gira(Q[7],-A1,Q[7]),0,0);poe(gira(Q[7],3,Q[7]),0,0)
# do dobro para o tamanho do jogo: corpo no meio, pé a 11 do fundo
al=np.max([v[...,3] for v in V],0)>10;ys,xs=np.nonzero(al);meia=int(max(CX-xs.min(),xs.max()+1-CX))//2+3;topo=int(ys.min())//2-3
S=[]
for v in V:
    r=cv2.resize(v,(W//2,H//2),interpolation=cv2.INTER_AREA);r=np.dstack([reta(r),r[...,3]])[topo:286+11,W//4-meia:W//4+meia];S.append(np.clip(r,0,255).round().astype(np.uint8))
for f in glob.glob(A+'uy*.webp'):os.remove(f)
for k,r in enumerate(S):cv2.imwrite(A+f'uy{k:02d}.webp',r,[cv2.IMWRITE_WEBP_QUALITY,92])
print(len(S),S[0].shape,'pe',286-topo)
def f(p):p=p.astype(np.float32);a=p[...,3:]/255;return np.clip(p[...,:3]*a+np.array([80,60,50])*(1-a),0,255).astype(np.uint8)
S2=S+[S[0]*0]*(20-len(S));len(sys.argv)>2 and cv2.imwrite(sys.argv[2],np.vstack([np.hstack([f(t) for t in S2[j:j+5]]) for j in range(0,20,5)]))
