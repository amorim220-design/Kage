"""Prepara o Guardião de Cinzas (B01) a partir das 13 folhas de 6 por 2 desenhadas para ele.

  python3 ferramentas/faz_guardiao.py <pasta com etapa_1 e etapa_2>

Separa os quadros sem restos dos vizinhos, iguala altura, pés e cor, abre o rombo do sino em toda a etapa 2
(só a folha do soco duplo o trazia), solta a pedra da mão e grava assets/guardiao/<movimento>_<quadro>.webp e medidas.txt.
"""
import cv2,glob,os,sys
import numpy as np
from scipy import ndimage as nd
C=sys.argv[1].rstrip('/')+'/'
P=70  # margem em volta da celula
def folha(f):
    i=cv2.imread(f,-1)
    h,w=i.shape[:2];cw,ch=w//6,h//2
    a=i[...,3];m=(a>100).astype(np.uint8)
    n,l,st,c=cv2.connectedComponentsWithStats(m,connectivity=8)
    dono=np.zeros(n,int)
    grandes={}
    for k in range(1,n):
        if st[k][4]>6000:
            q=int(c[k][1]//ch)*6+int(c[k][0]//cw)+1;assert q not in grandes,(f,q);grandes[q]=k;dono[k]=q
    for k in range(1,n):
        if not dono[k]:dono[k]=int(c[k][1]//ch)*6+int(c[k][0]//cw)+1
    L=dono[l]
    # o que e fraco vai para o dono do ponto forte mais perto, sem passar da linha entre as fileiras
    ds,ix=nd.distance_transform_edt(L==0,return_indices=True)
    T=L[ix[0],ix[1]];yy,xx=np.mgrid[:h,:w]
    cel=(yy//ch)*6+xx//cw+1
    T=np.where((T-1)//6==yy//ch,T,cel)
    out=[]
    for q in range(1,13):
        r,s=divmod(q-1,6);b=np.zeros((h+2*P,w+2*P,4),np.uint8);b[P:-P,P:-P]=np.where((T==q)[...,None],i,0)
        out.append(b[r*ch:r*ch+ch+2*P,s*cw:s*cw+cw+2*P])
    return out,cw,ch
F=sorted(glob.glob(C+'etapa_*/*.png'))
o12=folha(F[11])[0];o10=folha(F[9])[0];o9=folha(F[8])[0];o11=folha(F[10])[0];o13=folha(F[12])[0]
def rgb(b):
    a=b[...,3:]/255.;return (b[...,:3]*a+30*(1-a)).astype(np.uint8)
# molde: sino inteiro da 12, quadro 12
x0,y0,x1,y1=66,139,107,185
T=rgb(o12[11])[y0+P:y1+P,x0+P:x1+P]
pol=np.array([(14,1),(24,1),(31,8),(36,30),(38,36),(37,42),(20,44),(2,36),(1,32),(8,20),(10,8)],np.int32)
M=np.zeros(T.shape[:2],np.uint8);cv2.fillPoly(M,[pol],255)
def acha(img,ang=range(-60,61,4),esc=(0.92,1,1.08),area=None,T=T,M=M):
    best=None;I=rgb(img)
    if area:ax0,ay0,ax1,ay1=[v+P for v in area];I=I[ay0:ay1,ax0:ax1]
    D=70;h,w=T.shape[:2]
    for s in esc:
        for a in ang:
            A=cv2.getRotationMatrix2D((w/2,h/2),a,s);A[0,2]+=D/2-w/2;A[1,2]+=D/2-h/2
            t=cv2.warpAffine(T,A,(D,D));m=cv2.warpAffine(M,A,(D,D),flags=cv2.INTER_NEAREST)
            r=cv2.matchTemplate(I,t,cv2.TM_CCOEFF_NORMED,mask=m);r[~np.isfinite(r)]=-1
            _,v,_,p=cv2.minMaxLoc(r)
            if best is None or v>best[0]:
                B=A.copy();B[0,2]+=p[0]+(ax0 if area else 0);B[1,2]+=p[1]+(ay0 if area else 0);best=(v,a,s,B)
    return best
# contorno do rombo, medido no sino partido da folha 10, em fracoes do sino
H=np.array([(170,155),(192,165),(196,200),(188,235),(215,265),(205,290),(200,325),(192,352),(139,340),(142,300),(142,240),(133,205),(145,180)],float)
# leva para o molde: o sino do molde tem o alto em (19,1), a boca de (2,33) a (37,38)
u=(H[:,0]-82)/245;v=(H[:,1]-135)/230
def noMolde(u,v):
    topo=np.array([19.5,2.]);e=np.array([3.,33.]);d=np.array([37.,37.])
    base=e[None]+(d-e)[None]*u[:,None];top=np.array([11.,2.])[None]+np.array([17.,0])[None]*u[:,None]
    return top+(base-top)*np.clip(v/0.86,0,1.06)[:,None]
R=noMolde(u,v)
Z=8
def rombo(b,B,luz=1.,p=None):
    """abre o rombo do sino e mostra a brasa do peito dentro dele"""
    if p is None:p=(np.c_[R,np.ones(len(R))]@np.array(B).T)
    x0,y0=np.floor(p.min(0)-6).astype(int);x1,y1=np.ceil(p.max(0)+6).astype(int)
    m=np.zeros(((y1-y0)*Z,(x1-x0)*Z),np.uint8)
    rng=np.random.default_rng(3);q=[]
    for i in range(len(p)):
        a,c=p[i],p[(i+1)%len(p)]
        for t in(0,.33,.66):q.append(a+(c-a)*t+rng.normal(0,.28 if t else 0,2))
    cv2.fillPoly(m,[np.round((np.array(q)-[x0,y0])*Z).astype(np.int32)],255)
    d=cv2.distanceTransform(m,cv2.DIST_L2,5)/Z
    mk=cv2.resize(m,None,fx=1/Z,fy=1/Z,interpolation=cv2.INTER_AREA)[...,None]/255.
    d=cv2.resize(d,None,fx=1/Z,fy=1/Z,interpolation=cv2.INTER_AREA)
    k=np.clip((d-1.0)/3.2,0,1)[...,None]*luz
    esc=np.array([14,14,20.]);bra=np.array([18,96,235.]);cl=np.array([120,215,255.])
    cor=esc*(1-np.clip(k*1.6,0,1))+bra*np.clip(k*1.6,0,1);cor=cor+(cl-cor)*np.clip(k*1.5-.75,0,1)
    r=b[y0:y1,x0:x1].astype(float)
    r[...,:3]=r[...,:3]*(1-mk)+cor*mk;r[...,3:]=np.maximum(r[...,3:],mk*255)
    b=b.copy();b[y0:y1,x0:x1]=r.round().astype(np.uint8);return b
# sino partido inteiro, da folha 10, para os quadros da transformacao em que ele some
bx=(70,172,120,220)
pb=np.array([(88,177),(95,179),(103,186),(108,197),(114,211),(108,214),(97,212),(92,218),(84,217),(74,213),(77,203),(79,190),(83,181)],float)
rb=np.c_[H[:,0]/6+60,H[:,1]/6+155]   # o rombo como a folha 10 o traz
def pendura(b,nx,ny):
    s=o10[11];m=np.zeros((60*Z,60*Z),np.uint8);cv2.fillPoly(m,[np.round((pb-[bx[0]-5,bx[1]-5])*Z).astype(np.int32)],255)
    m=cv2.resize(m,(60,60),interpolation=cv2.INTER_AREA)[...,None]/255.
    r=s[bx[1]-5+P:bx[1]+55+P,bx[0]-5+P:bx[0]+55+P].astype(float)
    b=b.copy();X=int(round(nx-(88-bx[0]+5)))+P;Y=int(round(ny-5-(0)))+P
    t=b[Y:Y+60,X:X+60].astype(float);t[...,:3]=r[...,:3]*m+t[...,:3]*(1-m);t[...,3:]=np.maximum(t[...,3:],m*255);b[Y:Y+60,X:X+60]=t.round().astype(np.uint8)
    return rombo(b,None,p=np.array([(x-88+nx+P,y-177+ny+P) for x,y in rb]))

E=1.6                                        # quanto cresce: fica na mesma definicao do Kage
CORPO=290                                    # altura do corpo em pe, igual em todas as folhas
NOMES=['parado','andar','soco','varredura','salto','sino','pedra','apanha','vira','duplo','investida','brasas','morte']
CHAO=[[339]*2,[343]*2,[348]*2,[343]*2,[358]*2,[345]*2,[345]*2,[348,343],[343]*2,[358]*2,[332,307],[352]*2,[343,344]]
ALTO=[1,1,1.05,1.02,1.08,1,1,1,1.03,1.12,1,1.02,1.02]
USA=[range(1,13),range(1,13),range(2,12),range(2,11),range(2,11),range(2,11),range(2,12),range(1,12),range(1,13),range(1,13),range(1,13),range(1,13),range(1,13)]
SAIDA=os.path.join(os.path.dirname(os.path.abspath(__file__)),'../app/src/main/assets/guardiao')
PX_CORPO=E*CORPO

def fogo(b):
    h=cv2.cvtColor(b[...,:3],cv2.COLOR_BGR2HSV).astype(float)
    return np.clip((h[...,2]-110)/50,0,1)*np.clip((h[...,1]-85)/45,0,1)*((h[...,0]<30)|(h[...,0]>170))
def tons(b):
    k=(b[...,3]>240)&(fogo(b)<.05);k[:,:]&=True
    return cv2.cvtColor(b[...,:3],cv2.COLOR_BGR2LAB)[k].astype(float)
# a folha 10 veio com a cinza bem mais clara que as outras da etapa 2
A,B_=tons(o10[11]),tons(o12[11]);qs=np.linspace(0,100,64)
def escurece(b):
    l=cv2.cvtColor(b[...,:3],cv2.COLOR_BGR2LAB).astype(float);f=fogo(b)[...,None];o=l.copy()
    for c in range(3):o[...,c]=np.interp(l[...,c],np.maximum.accumulate(np.percentile(A[:,c],qs)+np.arange(64)*1e-4),np.percentile(B_[:,c],qs))
    s=b.copy();s[...,:3]=cv2.cvtColor(np.clip(o*(1-f)+l*f,0,255).astype(np.uint8),cv2.COLOR_LAB2BGR);return s

def cresce(b,ey):
    """aumenta com a cor ja multiplicada pela transparencia, para a borda nao puxar cor de fora, e devolve um pouco de nitidez"""
    a=b[...,3:]/255.;p=np.dstack([b[...,:3]/255.*a,a]).astype(np.float32)
    g=cv2.resize(p,None,fx=E,fy=E*ey,interpolation=cv2.INTER_LANCZOS4)
    g=g+.45*(g-cv2.GaussianBlur(g,(0,0),1.5));al=np.clip(g[...,3:],0,1);al[al<.012]=0
    return np.dstack([np.clip(g[...,:3]/np.maximum(al,.02),0,1)*255,al*255]).round().astype(np.uint8)

def perna(b):
    """a perna de tras veio meio transparente em alguns quadros: volta a ser corpo, um pouco mais escura"""
    a=b[...,3];v=b[...,:3].max(-1);m=((a>70)&(a<246)&(v<120)&(fogo(b)<.05)).astype(np.uint8)
    m=cv2.morphologyEx(m,cv2.MORPH_OPEN,cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(7,7)))
    _,l,st,_=cv2.connectedComponentsWithStats(m);g=np.isin(l,[j for j in range(1,len(st)) if st[j][4]>350])
    if not g.any():return b
    g=cv2.morphologyEx(g.astype(np.uint8),cv2.MORPH_CLOSE,np.ones((9,9)));g=cv2.dilate(g,np.ones((3,3)))
    w=cv2.GaussianBlur(g.astype(np.float32),(0,0),.8)*np.clip((a.astype(float)-40)/50,0,1);s=b.astype(float)
    s[...,:3]*=(1-.22*w)[...,None];s[...,3]=s[...,3]*(1-w)+255*w;return s.round().astype(np.uint8)

def mede(nome,b,pe):
    """o mesmo de mede_poses.py, com o pe no chao e sem contar fogo e poeira"""
    from scipy.ndimage import binary_opening,label
    c=binary_opening((b[...,3]>235)&(fogo(b)<.3),np.ones((13,13)));l,q=label(c)
    if q>1:
        t=np.bincount(l.ravel());t[0]=0;c=np.isin(l,np.nonzero(t>.06*t.sum())[0])
    c[pe+2:]=False;topo=np.nonzero(c.any(1))[0][0];cx,lw=[],[]
    for i in range(6):
        y=pe-(pe-topo)*(i+.5)/6;d=(pe-topo)/12;x=np.nonzero(c[int(max(y-d,0)):int(y+d)+1])[1]
        if len(x)==0:x=np.array([cx[-1] if cx else b.shape[1]/2])
        cx.append(float(x.mean()));lw.append(float((np.percentile(x,94)-np.percentile(x,6))/2+3))
    return ' '.join([nome,str(b.shape[1]),str(b.shape[0]),str(pe),str(topo)]+[f'{v:.1f}' for v in cx+lw])

T10=rgb(o10[11])[P+172:P+222,P+70:P+118];M10=np.zeros(T10.shape[:2],np.uint8);cv2.fillPoly(M10,[(pb-[70,172]).astype(np.int32)],255)

if __name__=='__main__':
    os.makedirs(SAIDA,exist_ok=True)
    for f in glob.glob(SAIDA+'/*'):os.remove(f)
    sinos={}
    for n,o,q in((11,o11,range(1,13)),(12,o12,(1,2,3,7,8,9,10,11,12)),(13,o13,(1,2,3))):
        for k in q:
            onde={(13,1):((60,100,130,185),range(-50,10,3)),(13,3):((60,255,130,325),range(0,64,4))}.get((n,k),((20,20,150,290),range(-60,61,4)))
            sinos[n,k]=acha(o[k-1],ang=onde[1],area=onde[0])[3]
    nos={5:(94,124),6:(92,121),7:(89,137),8:(87,138),9:(93,121),10:(92,115),11:(90,117),12:(91,113)}
    linhas=[]
    # nao ha andar desenhado para a etapa 2: o andar da etapa 1 recebe as brasas do corpo parado da etapa 2 e o sino partido
    p2=o12[11];f2=(fogo(p2)*(p2[...,3]/255.))[...,None]*p2[...,:3];f2[P+300:]=0
    a2=[]
    for b in folha(F[1])[0]:
        b=perna(b);B=acha(b,area=(40,20,150,200))[3];c0=B@np.array([20,22,1]);d=c0-P-np.array([86,161])
        g=cv2.warpAffine(f2.astype(np.float32),np.float32([[1,0,d[0]],[0,1,d[1]]]),(b.shape[1],b.shape[0]))
        m=np.zeros(b.shape[:2],np.uint8);cv2.fillPoly(m,[np.round(np.c_[pol,np.ones(len(pol))]@B.T).astype(np.int32)],255);m=cv2.GaussianBlur(m,(0,0),.7)/255.
        g*=(1-m)[...,None]*(b[...,3:]/255.);x=b[...,:3].astype(float);b=b.copy();b[...,:3]=np.clip(255-(255-x)*(1-g/255),0,255).round().astype(np.uint8)
        a2.append(rombo(b,B))
    for s,nome,q in [(s,n,folha(f)[0]) for s,(n,f) in enumerate(zip(NOMES,F))]+[(1,'andar2',a2)]:
        for k in USA[s]:
            b=q[k-1];n=s+1
            if n in(2,5,11) and nome!='andar2':b=perna(b)
            if n==9 and k in nos:b=pendura(b,*nos[k])
            if (n,k) in sinos:b=rombo(b,sinos[n,k])
            if n==10:
                b=escurece(b)
                if k not in(7,8,9):             # a brasa do peito aparece no rombo, como nas outras folhas
                    B=acha(q[k-1],area=(45,135,150,250),T=T10,M=M10,esc=(1,),ang=range(-32,33,4))[3];b=rombo(b,None,luz=.62,p=np.c_[rb[:,0]-70,rb[:,1]-172,np.ones(len(rb))]@B.T)
            if (n,k) in((3,8),(3,9),(3,10),(5,10),(10,7),(10,8),(10,9),(2,2),(2,7)):   # fogo e poeira que encostam no limite da celula somem aos poucos
                x=np.arange(b.shape[1])-P;b=b.copy();b[...,3]=(b[...,3]*np.clip(np.minimum(x+1,225-x)/18,0,1)).astype(np.uint8)
            if (n,k) in((6,7),(7,8),(7,9)):     # farelos do quadro vizinho
                _,l,st,c=cv2.connectedComponentsWithStats((b[...,3]>4).astype(np.uint8));b=b.copy()
                for j in range(1,len(st)):
                    if st[j][0]>P+190 and st[j][4]<3000:b[l==j]=0
            if n==7 and k==10:                  # a pedra ja saiu da mao: vira um objeto do jogo
                pd=b[P+112:P+178,P-45:P+40].copy();m=(pd[...,3]>200).astype(np.uint8);_,l,st,_=cv2.connectedComponentsWithStats(m);g=l==1+st[1:,4].argmax()
                g=cv2.dilate(g.astype(np.uint8),np.ones((3,3)));pd[g==0]=0;ys,xs=np.nonzero(g);pd=pd[ys.min():ys.max()+1,xs.min():xs.max()+1]
                cv2.imwrite(SAIDA+'/pedra_solta.webp',cresce(cv2.copyMakeBorder(pd[:,::-1],4,4,4,4,cv2.BORDER_CONSTANT),1),[cv2.IMWRITE_WEBP_QUALITY,92])
                b=b.copy();b[:P+165,:P+70]=0;b[:P+181,:P+36]=0
            if n==12:                           # a chuva comeca no alto da celula: entra aos poucos
                b=b.copy();r=np.clip((np.arange(b.shape[0])-P)/45,0,1);w=fogo(b)>.02;b[...,3]=(b[...,3]*r[:,None]).astype(np.uint8)
            cx=P+(118.5 if n==1 else 113.5);pe=P+CHAO[s][(k-1)//6]
            if n==5 and k in(4,5,6,7,8):pe=P+{4:343,5:333,6:335,7:321,8:347}[k]
            ys=np.nonzero((b[...,3]>6).any(1))[0];xs=np.nonzero((b[...,3]>6).any(0))[0]
            meio=int(np.ceil(max(cx-xs[0],xs[-1]-cx)))+3;y0=max(ys[0]-3,0);y1=min(max(ys[-1],pe)+4,b.shape[0]);x0=int(round(cx))-meio
            b=cv2.copyMakeBorder(b,0,0,200,200,cv2.BORDER_CONSTANT)[y0:y1,x0+200:x0+200+2*meio]
            g=cresce(b[:,::-1],ALTO[s]);pp=int(round((pe-y0)*E*ALTO[s]));z=f'{nome}_{k:02d}'
            cv2.imwrite(f'{SAIDA}/{z}.webp',g,[cv2.IMWRITE_WEBP_QUALITY,90]);linhas.append(mede(z,g,pp))
    open(SAIDA+'/medidas.txt','w').write('\n'.join(linhas)+'\n')
    # o anel de som do sino, que segue sozinho: elipse em pe, com fios de luz, 3 quadros
    rs=np.random.default_rng(5);H,W=420,190;yy,xx=np.mgrid[:H,:W].astype(float);fs=[]
    from scipy.ndimage import gaussian_filter
    for q in range(3):
        u,v=(xx-W/2)/(W*.33),(yy-H/2)/(H*.42);r=np.hypot(u,v);an=np.arctan2(v,u);z=np.zeros((H,W))
        for j in range(22):
            c=1+rs.normal(0,.05);l=.006+.012*rs.random();am=.35+.65*rs.random();f0=rs.integers(1,5);ph=rs.random()*6.3
            z+=am*np.exp(-((r-c)/l)**2)*(.35+.65*(.5+.5*np.sin(f0*an+ph))**2)
        z+=.30*np.exp(-((r-1)/.030)**2);g=z+gaussian_filter(z,4)*.9+gaussian_filter(z,14)*1.2;g=np.clip(g/2.1,0,1.5)
        k=np.clip(g,0,1)[...,None];cor=np.array([18,92,225.])*(1-k)+np.array([110,195,255.])*k;cor=cor+(np.array([225,245,255.])-cor)*np.clip(g[...,None]-.75,0,1)
        fs.append(np.dstack([cor,np.clip(g*1.25,0,1)*255]).round().astype(np.uint8))
    cv2.imwrite(SAIDA+'/anel.webp',np.hstack(fs),[cv2.IMWRITE_WEBP_QUALITY,92])
