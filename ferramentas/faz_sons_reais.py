"""Sons do jogo feitos de gravações de verdade, de domínio público (PDSounds, no Wikimedia Commons; lista em SONS.md), mais a espada e o poder gravados por JOHNNY.
Uso: python3 ferramentas/faz_sons_reais.py <pasta das gravações> <pasta dos sons de JOHNNY>"""
import subprocess,sys,os,wave,numpy as np
from scipy.signal import butter,sosfiltfilt,resample_poly
from fractions import Fraction
O=sys.argv[1]+'/';J=sys.argv[2]+'/';S=os.path.join(os.path.dirname(os.path.abspath(__file__)),'../app/src/main/assets/sons/');R=32000;C={}
def le(n):
    if n not in C:
        if n.endswith('.wav'):w=wave.open(S+n);C[n]=np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(float)/32768
        else:C[n]=np.frombuffer(subprocess.run(['ffmpeg','-v','error','-i',J+n if n.endswith('.mp3') else O+n+'.ogg','-ac','1','-ar',str(R),'-f','f32le','-'],capture_output=True).stdout,np.float32).astype(float)
    return C[n]
def f(x,lo=None,hi=None):
    if lo:x=sosfiltfilt(butter(3,lo,'hp',fs=R,output='sos'),x)
    if hi:x=sosfiltfilt(butter(3,hi,'lp',fs=R,output='sos'),x)
    return x
def seg(n,a,b,tom=1.,lo=60,hi=None,sobe=.002,cai=.05,ganho=1.):
    """Trecho da gravação, com outro tom (menor que 1 = maior e mais pesado), sem o ronco do microfone."""
    x=le(n)[int(a*R):int(b*R)].copy();x=f(x,lo,hi)
    if tom!=1:q=Fraction(1/tom).limit_denominator(24);x=resample_poly(x,q.numerator,q.denominator)
    k=int(sobe*R);x[:k]*=np.linspace(0,1,k)[:len(x)];k=min(int(cai*R),len(x));x[-k:]*=np.linspace(1,0,k)**1.6;return x/max(abs(x).max(),1e-6)*ganho
def junta(d,*p):
    y=np.zeros(int(d*R))
    for t,x in p:
        i=int(t*R);x=x[:max(0,len(y)-i)];y[i:i+len(x)]+=x
    return y
def morre(x,t):return x*np.exp(-np.arange(len(x))/R/t)
def peso(x,k):return np.tanh(x*k)/np.tanh(k)                      # adensa: o som grosso também aparece no alto-falante do celular
def grava(n,x,pico=-2.,rms=None):
    x=f(x,38);k=int(.12*R);x[-k:]*=np.linspace(1,0,k)**1.5;x=x/abs(x).max()
    if rms is not None:
        for _ in range(12):
            r=20*np.log10(np.sqrt((x**2).mean()))
            if r>=rms:break
            x=np.tanh(x*1.18)/np.tanh(1.18)
    x=x*10**(pico/20);w=wave.open(S+n+'.wav','wb');w.setnchannels(1);w.setsampwidth(2);w.setframerate(R);w.writeframes((x*32767).round().astype(np.int16).tobytes());w.close()
    b=np.abs(np.fft.rfft(x))**2;q=np.fft.rfftfreq(len(x),1/R);print(f'{n:14s}{len(x)/R:5.2f}s rms {20*np.log10(np.sqrt((x**2).mean())):6.1f}  <200Hz {b[q<200].sum()/b.sum():.2f}  200-2k {b[(q>=200)&(q<2000)].sum()/b.sum():.2f}  >2k {b[q>=2000].sum()/b.sum():.2f}')
tem=lambda n:os.path.exists(O+n+'.ogg')
SINO,BAQUE,PEDRAS,OSSOS='Gong_or_bell_vibrant','Dull_thud','Assorted_gravel_rock_and_stones','Bones_breaking_wood_fire_ice_crackling'
FOGO,ARCO,TERRA,SEIXOS,METAL,FOGUEIRA,RAIOS='Pressurized_fire','Deep_twang_of_loose_bow_string','Earthquake','Small_pebbles_on_concrete','Metal_drop_thump','Dry_grass_burning_in_open_fireplace','Storm_thunderbolts'
baque=lambda t,g=1.:seg(BAQUE,.02,.39,t,30,ganho=g)
# o sino rachado: a batida aberta, a mesma batida grave por baixo e uma lasca de pedra na hora do golpe
grava('sino',peso(junta(3.6,(0,seg(SINO,55.78,59.4,1.,60,cai=1.4)),(0,seg(SINO,46.70,49.9,1.33,150,cai=1.2,ganho=.55)),(0,seg(SINO,14.12,17.7,1.6,50,cai=1.4,ganho=.45)),(0,seg(PEDRAS,.52,.75,.8,300,ganho=.22))),1.6),-2,-17)
# a pedra que se parte no chão
grava('pedra',peso(junta(1.25,(0,baque(.80,.9)),(.005,seg(PEDRAS,16.50,17.45,.66,90,cai=.5)),(.10,seg(PEDRAS,41.9,43.0,.85,200,cai=.7,ganho=.42))),1.7),-2,-17)
grava('pedra1',peso(junta(1.25,(0,baque(.74,.9)),(.005,seg(PEDRAS,54.0,54.9,.62,90,cai=.5)),(.12,seg(PEDRAS,25.6,26.8,.85,200,cai=.7,ganho=.42))),1.7),-2,-17)
# o passo do Guardião
for k,(a,t) in enumerate(((.50,.86),(6.18,.80),(24.95,.84))):grava(f'passo{k}',peso(junta(.62,(0,f(baque(t),70)*.55),(.012,seg(PEDRAS,a,a+.40,.72,200,cai=.25,ganho=1.))),1.7),-4,-17)
# a pancada que abre o chão
grava('pancada',peso(junta(1.7,(0,baque(.62)),(0,baque(1.0,.6)),(.01,seg(PEDRAS,16.62,17.9,.58,80,cai=1.1,ganho=.85)),(.22,seg(PEDRAS,51.4,52.9,.9,250,cai=1.2,ganho=.30)),(0,seg(OSSOS,24.44,24.75,.6,100,ganho=.5))),2.),-1.5,-15)
# as mãos de pedra passando
vento=lambda t,g:seg('pesado_n.wav',0,.46,t,80,2600,ganho=g)
grava('garra',peso(junta(.78,(0,vento(.52,1.)),(.05,seg(PEDRAS,8.3,8.75,.7,150,cai=.3,ganho=.35)),(.12,baque(.8,.45))),1.6),-2,-15)
# a lâmina de quem ataca Kage: a espada de JOHNNY, mais grossa e enferrujada
grava('golpe_errante',junta(.42,(0,seg('corte_n1.wav',0,.24,.72,120,5200)),(0,seg('corte_n3.wav',0,.34,.80,200,3800,ganho=.4))),-3,-16)
# corpo que vira cinza
grava('cinza',junta(1.5,(0,seg(OSSOS,63.2,64.7,.9,500,cai=1.,ganho=.8)),(0,seg(OSSOS,17.2,18.2,1.2,700,cai=.8,ganho=.45)),(.04,baque(1.25,.12)),(.2,seg(PEDRAS,28.5,29.6,1.3,900,cai=.9,ganho=.18))),-5,-22)
# Kage atingido
grava('dano',peso(junta(.62,(0,f(baque(1.25),75)*.7),(0,seg(OSSOS,10.28,10.50,.85,200,ganho=.9)),(0,seg('acerto0.wav',0,.4,.8,150,4000,ganho=.35))),1.5),-1.5,-15)
# o brilho da arma antes do golpe
grava('aviso',morre(junta(.34,(0,seg(SINO,39.68,40.9,2.6,700,cai=.12)),(0,seg(SINO,46.72,48.0,3.4,1200,cai=.12,ganho=.5))),.10),-6,-20)
# a lâmina que acerta: osso que racha, corpo que leva o baque e o aço de JOHNNY por cima; nas outras versões entra o poder dele
aco=lambda t,d=.16,g=1.:seg('ataque1.mp3',A1,A1+d,t,700,6500,ganho=g,cai=d*.7)
raio=lambda i,d,t,g:seg('poder.mp3',P0+i,P0+i+d,t,900,7000,ganho=g,cai=d*.7)
def onde(n,lo):
    x=abs(f(le(n),lo));k=int(.005*R);e=np.convolve(x,np.ones(k)/k,'same');return max(np.argmax(e>.35*np.percentile(e,95))/R-.004,0)
A1,P0=onde('ataque1.mp3',300),onde('poder.mp3',900)
RACHA=((2.55,.22),(21.52,.20),(5.62,.24))
for i,(a,d) in enumerate(RACHA):
    base=lambda t:junta(.50,(0,f(baque(1.5*t),80)*.95),(.004,seg(OSSOS,a,a+d,.62*t,180,5200,ganho=.85,cai=.12)),(0,aco(1.0*t,.18,.42)),(.03,seg(PEDRAS,(7.0,9.6,13.0)[i],(7.0,9.6,13.0)[i]+.25,.9,500,ganho=.10,cai=.2)))
    grava(f'acerto{i}',peso(base(1.),1.5),-2,-17);grava(f'acerto_a{i}',peso(junta(.58,(0,base(.88)),(.01,raio(.12*i,.22,1.2,.34))),1.5),-2.5,-17);grava(f'acerto_t{i}',peso(junta(.66,(0,base(.78)),(.01,raio(.12*i,.30,1.,.55))),1.6),-2,-16)
for i,(a,d) in enumerate(((8.05,.40),(24.42,.36))):
    base=lambda t:junta(.95,(0,baque(.85*t,.75)),(.004,seg(OSSOS,a,a+d,.62*t,160,5200,ganho=.9,cai=.2)),(0,aco(.85*t,.30,.42)),(.05,seg(PEDRAS,(16.7,52.6)[i],(16.7,52.6)[i]+.7,.85,300,ganho=.22,cai=.6)))
    grava(f'forte{i}',peso(base(1.),1.7),-1.5,-16);grava(f'forte_a{i}',peso(junta(1.05,(0,base(.90)),(.01,raio(.1*i,.40,1.,.36))),1.7),-2,-16);grava(f'forte_t{i}',peso(junta(1.2,(0,base(.80)),(.01,raio(.1*i,.60,.85,.60))),1.8),-1.5,-15)
# aço contra aço: o golpe seco e o fio que fica cantando
canta=lambda t,q,g:morre(seg(SINO,55.80,58.2,t,350,ganho=g,cai=.3),q)
seco=lambda t,g:seg(METAL,.0,.6,t,250,ganho=g,cai=.4) if tem(METAL) else seg(OSSOS,24.44,24.62,1.4*t,900,ganho=g*.6)
grava('aparo',peso(junta(1.5,(0,seco(1.25,.7)),(0,aco(1.3,.22,.9)),(.002,canta(2.0,.42,.75)),(.002,canta(3.0,.30,.34)),(0,f(baque(1.3,.45),90))),1.6),-1.5,-16)
grava('bloqueio',peso(junta(.62,(0,seco(.85,.9)),(0,aco(.85,.16,.6)),(.002,canta(1.9,.09,.40)),(0,f(baque(1.05),70)*.55)),1.7),-2,-17)
# o golpe que encerra: o chão, o sino e o poder juntos
grava('final',peso(junta(2.4,(0,baque(.58)),(0,aco(.7,.4,.55)),(.01,seg(PEDRAS,16.62,17.9,.6,90,cai=1.1,ganho=.55)),(.03,raio(0,1.0,.62,.62)),(.02,seg(SINO,14.12,16.6,1.9,90,cai=1.6,ganho=.45))),1.8),-1,-15)
if tem(FOGO):
    b=le(FOGO);d=len(b)/R
    grava('acende',junta(1.7,(0,seg(FOGO,0,d,1.0,260,cai=.9)),(0,seg(FOGO,0,d,.85,90,cai=.9,ganho=.30)),(.15,seg(FOGUEIRA if tem(FOGUEIRA) else OSSOS,*((3,4.4) if tem(FOGUEIRA) else (65,66.4)),1,600,cai=.8,ganho=.45))),-2.5,-16)
    grava('coluna',peso(junta(1.05,(0,seg(FOGO,0,d,1.25,260,cai=.6)),(0,baque(.9,.45)),(.02,seg(PEDRAS,16.6,17.2,.8,250,cai=.4,ganho=.60))),1.7),-1.5,-14)

if tem(ARCO):
    # a corda que solta e a flecha que passa
    y=np.abs(f(le(ARCO),100));k=int(.01*R);e=np.convolve(y,np.ones(k)/k,'same');t0=np.argmax(e>.4*e.max())/R
    grava('flecha',peso(junta(.42,(0,seg(ARCO,max(t0-.004,0),t0+.35,1.25,140,cai=.25)),(.03,seg('corte_n1.wav',0,.24,1.35,900,ganho=.55))),1.4),-3,-17)
if tem(RAIOS):
    y=np.abs(f(le(RAIOS),60));k=R//2;e=np.add.reduceat(y[:len(y)//k*k]**2,np.arange(0,len(y)//k*k,k));o=[]
    for i in np.argsort(-e):
        if all(abs(i-j)>16 for j in o) and 1<i<len(e)-10:o.append(i)
        if len(o)==2:break
    for j,i in enumerate(o):print('raio longe em',i/2);grava(f'trovoada{j}',peso(seg(RAIOS,i/2-.3,i/2+4.3,.95,70,2600,sobe=.25,cai=2.6),1.8),-2.6,-15)
