"""Recorta de novo o Errante e o Vigia das folhas originais, no dobro do tamanho, com os membros de trás inteiros."""
import cv2,numpy as np,sys
from scipy.ndimage import label,gaussian_filter,median_filter,binary_fill_holes
A='/home/claude/kage/app/src/main/assets/sprites/';I='/mnt/project-files/kage-f01/imagens/'
E=[('AN-E01',['e01_idle','e01_walk_0','e01_windup','e01_attack','e01_walk_1','e01_hit','e01_stagger','e01_dead']),('AN-E02',['e02_idle','e02_walk','e02_aim','e02_shoot','e02_reload','e02_hit','e02_stagger','e02_dead'])]
CEL={}
for folha,nomes in E:
    im=cv2.imread(I+folha+'.jpg').astype(np.float32);H,W=im.shape[:2]
    fundo=cv2.GaussianBlur(cv2.medianBlur(im.astype(np.uint8),5),(0,0),3).astype(np.float32)
    # o fundo é liso: interpola pelas bordas livres
    d0=np.abs(im-np.median(im.reshape(-1,3),0)).max(2);livre=(cv2.dilate((d0>14).astype(np.uint8),np.ones((9,9)))==0).astype(np.float32)
    B=cv2.GaussianBlur(im*livre[...,None],(0,0),40)/np.maximum(cv2.GaussianBlur(livre,(0,0),40),1e-3)[...,None]
    d=np.abs(im-B).max(2);np.save(f'/tmp/ini/{folha}_d.npy',d)
    m=d>16;l,n=label(cv2.dilate(m.astype(np.uint8),np.ones((5,5))));t=np.bincount(l.ravel());
    print(folha,n,[ (int(t[k]),) for k in range(1,n+1) if t[k]>3000])
    for k,nome in enumerate(nomes):
        g=cv2.imread(A+nome+'.png',-1);CEL[nome]=(folha,k)
    cv2.imwrite(f'/tmp/ini/{folha}_m.png',(np.clip(d/60,0,1)*255).astype(np.uint8))
import os
os.makedirs('/tmp/ini/novo',exist_ok=True)
CAIXA=[(60,0,330,384),(330,0,610,384),(610,0,868,384),(868,0,1280,384),(60,384,340,720),(340,384,610,720),(610,384,860,720),(860,384,1280,720)]
for folha,nomes in E:
    im=cv2.imread(I+folha+'.jpg').astype(np.float32)
    d0=np.abs(im-np.median(im.reshape(-1,3),0)).max(2);livre=(cv2.dilate((d0>14).astype(np.uint8),np.ones((9,9)))==0).astype(np.float32)
    B=cv2.GaussianBlur(im*livre[...,None],(0,0),40)/np.maximum(cv2.GaussianBlur(livre,(0,0),40),1e-3)[...,None]
    d=np.abs(im-B).max(2)
    for nome,(x0,y0,x1,y1) in zip(nomes,CAIXA):
        c=im[y0:y1,x0:x1];b=B[y0:y1,x0:x1];e=d[y0:y1,x0:x1];v=cv2.imread(A+nome+'.png',-1);va=v[...,3]>110
        m=e>20;l,n=label(m,np.ones((3,3)));t=np.bincount(l.ravel());t[0]=0;kk=t.argmax()
        perto=cv2.dilate((l==kk).astype(np.uint8),np.ones((13,13)))>0;ok=np.zeros_like(m)
        for k in range(1,n+1):
            if k==kk or (t[k]>4 and (perto&(l==k)).any()):ok|=l==k
        ys,xs=np.nonzero(ok);pe=ys.max()
        # sombra no chão da folha do Vigia
        if folha=='AN-E02':
            Lb=b.mean(2);sat=np.abs((c/np.maximum(b,1)).max(2)-(c/np.maximum(b,1)).min(2));s=(np.arange(c.shape[0])[:,None]>pe-26)&(e<62)&(sat<.10);s=cv2.morphologyEx(s.astype(np.uint8),cv2.MORPH_OPEN,np.ones((2,5)))>0;ok&=~s
        a=np.clip((e-9)/38,0,1)*cv2.dilate(ok.astype(np.uint8),np.ones((3,3)))
        a=np.where(binary_fill_holes(a>.6)&(e>12)&(cv2.erode(cv2.morphologyEx((a>.6).astype(np.uint8),cv2.MORPH_CLOSE,np.ones((5,5))),np.ones((3,3)))>0),1,a)
        # a máscara de papel tem quase a cor da folha: buraco cercado de claro é papel
        lb,nb=label(a<=.6)
        for z in range(1,nb+1):
            z_=lb==z
            if z_.sum()<260:
                an=cv2.dilate(z_.astype(np.uint8),np.ones((5,5)))>0;an&=~z_
                if c.mean(2)[an].mean()>112 and folha=='AN-E02':a[z_]=1
        # membros de trás: pintados desbotados, na cor do fundo. Tira o fundo de dentro deles
        L_=c.mean(2);quente=c[...,2]-c[...,0];med=median_filter(L_,11);q=median_filter(quente,11)
        lim=74 if folha=='AN-E01' else 999
        des=np.clip((med-lim)/22,0,1)*np.clip((q-7)/7,0,1)*(cv2.erode((a>.9).astype(np.uint8),np.ones((3,3)))>0);des=np.clip(gaussian_filter(des,2.2)*1.5,0,1)
        k=(1-.68*des)[...,None];lim2=np.clip((c-b*(1-k))/k,4,255);lim2=np.where(des[...,None]>.02,lim2*np.array([1.02,.98,.94]),lim2)
        # as brasas nas rachaduras acendem
        br=np.clip((lim2[...,2]-lim2[...,1]*1.35-14)/40,0,1)*np.clip((lim2[...,2]-70)/50,0,1)*(folha=='AN-E01');br=np.maximum(br,cv2.GaussianBlur(br.astype(np.float32),(0,0),1.6))
        lim2=np.clip(lim2*(1+br[...,None]*np.array([.1,.55,.95])),0,255)
        # borda sem a cor da folha
        aa=np.maximum(a,.08)[...,None];cor=np.where(a[...,None]>.98,lim2,np.clip((c-b*(1-aa))/aa,0,255))
        dentro=(a>.98).astype(np.float32);sp=cv2.GaussianBlur(cor*dentro[...,None],(0,0),2)/np.maximum(cv2.GaussianBlur(dentro,(0,0),2),1e-3)[...,None]
        cor=np.where(a[...,None]>.98,cor,np.where((cv2.GaussianBlur(dentro,(0,0),2)>.02)[...,None],cor*.35+sp*.65,cor))
        # mesma posição e tamanho do desenho de hoje, no dobro
        ma=a>.45;Y,X=np.nonzero(ma);yv,xv=np.nonzero(va)
        lo=lambda z:np.percentile(z,.4);hi=lambda z:np.percentile(z,99.6)
        s=((hi(yv)-lo(yv))+(hi(xv)-lo(xv)))/((hi(Y)-lo(Y))+(hi(X)-lo(X)))
        s=.537 if folha=='AN-E01' else .549
        cx=(np.mean(xv)-s*np.mean(X));cy=(hi(yv)-s*hi(Y))
        M=np.float32([[2*s,0,2*cx+s-.5],[0,2*s,2*cy+s-.5]])
        p=np.dstack([cor*a[...,None],a*255]).astype(np.float32);r=cv2.warpAffine(p,M,(500,420),flags=cv2.INTER_LANCZOS4 if 2*s>=1 else cv2.INTER_AREA)
        al=np.clip(r[...,3:],0,255);r=np.dstack([np.where(al>1,np.clip(r[...,:3],0,None)*255/np.maximum(al,1),0),al]).clip(0,255)
        cv2.imwrite(f'/tmp/ini/novo/{nome}.png',r.round().astype(np.uint8));iou=((r[::2,::2,3]>110)&va).sum()/((r[::2,::2,3]>110)|va).sum();print(nome,round(s,3),'iou',round(float(iou),2))
def f(i,sc=1):
    i=cv2.resize(i.astype(np.float32),None,fx=sc,fy=sc,interpolation=cv2.INTER_CUBIC);a=i[...,3:]/255;return np.clip(i[...,:3]*a+np.array([120,95,80])*(1-a),0,255).astype(np.uint8)
N=[n for _,q in E for n in q]
cv2.imwrite('/tmp/b1/ini.png',np.vstack([np.hstack([f(cv2.imread(P+n+'.png',-1),z) for n in N[g:g+4]]) for g in(0,4,8,12) for P,z in((A,2),('/tmp/ini/novo/',1))]))
