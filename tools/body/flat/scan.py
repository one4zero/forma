# Слои фигуры: python scan.py front back -> work/layers. Кожа — проход модели с добавкой толщины, сглаженный с сохранением краёв.
# Мышцы — нормали и глубина мышечного прохода.
import os; os.environ.setdefault('OPENBLAS_NUM_THREADS','1')
import numpy as np,cv2; cv2.setNumThreads(2)
import groups2 as Q
K=Q.WORK
from groups2 import W,H,CX,KEYS,IDX,RU,WIN,E,G,raw
unit=lambda n:n/np.maximum(np.sqrt((n*n).sum(-1,keepdims=True)),np.float32(1e-6))
def ss(a,b,x): t=np.clip((x-a)/(b-a),0,1); return t*t*(3-2*t)
def grad(z): return cv2.Sobel(z,cv2.CV_32F,1,0,ksize=3)/8,cv2.Sobel(z,cv2.CV_32F,0,1,ksize=3)/8
def nrm(z,b=1.): gx,gy=grad(z); return unit(np.dstack([-gx*b,gy*b,np.ones_like(z)])).astype('f4')
def close_z(z,m,r):
    k=E(r); mm=cv2.morphologyEx(m.astype('u1'),cv2.MORPH_CLOSE,k)>0; c=cv2.morphologyEx(np.where(m,z,-600).astype('f4'),cv2.MORPH_CLOSE,k); return np.where(mm,c,0).astype('f4'),mm
def mblur(a,m,s): return G(a*m,s)/np.maximum(G(m,s),1e-3)
def build(v):
    z0=raw(v,'skin','f4'); m0=z0>-1e8; z0=np.where(m0,z0,0).astype('f4'); yy=np.arange(H,dtype='f4')[:,None]; ax=np.abs(np.arange(*WIN[v],dtype='f4')-CX)[None]
    mask=cv2.morphologyEx(m0.astype('u1'),cv2.MORPH_CLOSE,E(3))>0; zs=[]
    for r,s in((3,2.2),(9,4.),(15,6.5)):                                    # радиус смыкания: лицо и торс крупнее, кисти и стопы мельче
        c,mm=close_z(z0,m0,r); q=cv2.bilateralFilter(np.where(mm,c,-400).astype('f4'),0,26,s) if s<7 else c; zs.append(mblur(np.where(mm,q,0),mm,s))
    hand=ss(1275,1330,yy)*(yy<1700)*ss(235,275,ax); foot=ss(2360,2440,yy); face=ss(470,430,yy); fine=np.clip(hand+foot,0,1); leg=ss(1180,1420,yy)*(1-foot); z2=.5*(zs[1]+zs[2])
    zv=zs[0]*fine+((zs[1]*(1-leg)+z2*leg)*(1-face)+zs[2]*face)*(1-fine); zv=np.where(mask,zv,0).astype('f4')   # объём: рельеф мышц под кожей
    zk=zs[1]*fine+zs[2]*(1-fine); zk=np.where(mask,mblur(zk,mask,4.5),0).astype('f4')                          # для щелей между мышцами: ещё глаже
    if v=='front':                                                          # паховая складка не должна читаться как край шорт
        gr=ss(1180,1240,yy)*ss(1420,1330,yy)*ss(215,185,ax); zv=(zv*(1-.7*gr)+mblur(zv,mask,20.)*.7*gr).astype('f4'); zk=(zk*(1-.6*gr)+mblur(zk,mask,18.)*.6*gr).astype('f4')
        cl=ss(420,470,yy)*ss(600,540,yy)*ss(330,280,ax); zk=(zk*(1-cl)+mblur(zk,mask,20.)*cl).astype('f4'); zv=(zv*(1-.45*cl)+mblur(zv,mask,14.)*.45*cl).astype('f4')   # ямка над ключицей
    else:                                                                   # впадина крестца у линии разреза: мягче
        gr=ss(1130,1180,yy)*ss(1330,1280,yy)*ss(95,60,ax); zv=(zv*(1-gr)+mblur(zv,mask,16.)*gr).astype('f4'); zk=(zk*(1-gr)+mblur(zk,mask,16.)*gr).astype('f4')
    abd=(ss(800,860,yy)*ss(1240,1160,yy)*ss(190,120,ax)*(v=='front')).astype('f4'); ns=nrm(zv,1.25+.9*abd)
    g=Q.build(v); n=unit(raw(v,'n','f4',3)); mm=raw(v,'id','u2')>0; zm=np.where(mm,raw(v,'z','f4'),zk).astype('f4'); zm=cv2.medianBlur(zm,5); n=np.where(mm[...,None],n,ns).astype('f4')
    if v=='back': t=((g==IDX['LOWER_BACK'])*ss(1090,1150,yy))[...,None]; n=(n*(1-t)+ns*t).astype('f4')      # у крестца кости, берём гладкую кожу
    sm=n.copy(); wt=np.zeros(g.shape,'f4')                                   # мышцы: чуть приглажены грани сетки внутри каждой группы
    for k in range(1,20):
        b=g==k
        if not b.any(): continue
        ys,xs=np.where(b); y0,y1,x0,x1=max(ys.min()-20,0),ys.max()+20,max(xs.min()-20,0),xs.max()+20; bb=b[y0:y1,x0:x1]; s=({'GLUTES':8.,'LOWER_BACK':7.}).get(KEYS[k-1],3.2)
        d=np.maximum(G(bb,s),1e-3); q=np.dstack([G(n[y0:y1,x0:x1,c]*bb,s)/d for c in range(3)]); sm[y0:y1,x0:x1][bb]=q[bb]; wt[b]=({'GLUTES':.92,'LOWER_BACK':.8}).get(KEYS[k-1],.5)
    nm=unit(n*(1-wt)[...,None]+sm*wt[...,None]); nm[...,:2]*=(1+.7*abd)[...,None]; nm=unit(nm).astype('f4')
    ao=np.zeros(g.shape,'f4'); aos=ao.copy(); md=mm|mask
    for r in(4,12,34): ao+=np.clip((mblur(zm,md,r)-zm)/(r*1.05),0,1)
    for r in(14,40): aos+=np.clip((mblur(zv,mask,r)-zv)/(r*1.05),0,1)
    ao=np.where(g==IDX['LOWER_BACK'],np.minimum(ao,.35),np.clip(ao,0,1.55)).astype('f4')
    e=np.zeros(g.shape,'u1'); e[:,1:]|=g[:,1:]!=g[:,:-1]; e[1:]|=g[1:]!=g[:-1]; e=np.clip(G(e,1.5)*2.4,0,1)      # канавка на границе групп
    fade=np.where(g==IDX['FOREARMS'],1-ss(1205,1318,yy),1.)                  # мышца уходит в сухожилие, а не обрезается
    if v=='back':
        for k,f in dict(TRAPS=ss(318,400,yy),CALVES=1-ss(2165,2250,yy),HAMSTRINGS=1-ss(1835,1925,yy)).items(): fade=np.where(g==IDX[k],f,fade)
    li,la=light(nm,ao,e); q=(li*la)**1.18; h=np.zeros(20,'f4')                  # средняя освещённость каждой мышцы: чтобы равная нагрузка давала равный цвет
    for k in range(1,20):
        b=(g==k)&(fade>.7)
        if b.any(): h[k]=q[b].mean()
    np.save(f'{K}/exp_{v}.npy',h)
    import fibers; fib=fibers.build(v,g)
    os.makedirs(K+'/layers',exist_ok=True); u8=lambda q,m:(np.clip(q/m,0,1)*255).round().astype('u1')
    for n,q in dict(mask=mask,g=g,ns=ns.astype('f2'),nm=nm.astype('f2'),ao=u8(ao,2),aos=u8(aos,2),e=u8(e,1),fade=u8(fade,1),fib=fib.astype('f2')).items(): np.save(f'{K}/layers/{v}_{n}.npy',q)
KEY=(-.36,.54,.76)                              # ключевой свет сверху и чуть слева
def light(nm,ao,e): D=lambda x,y,z:np.clip(nm@(np.array([x,y,z],'f4')/np.float32(np.sqrt(x*x+y*y+z*z))),0,1); a=np.clip(1-.40*ao,.2,1)*(1-.40*e); return .16+.82*D(*KEY)**1.15+.13*D(.8,.05,.5),a
if __name__=='__main__':
    import sys,time
    for v in sys.argv[1:] or('front','back'): t=time.time(); build(v); print(v,round(time.time()-t,1),'с')
