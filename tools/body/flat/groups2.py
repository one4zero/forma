# Чистая карта групп: гладкие границы, без щелей пресса, рваного паха, «манжет» и дыры в колене.
# Работает в окне нужной половины вида (win), чтобы не держать в памяти весь кадр.
import os; os.environ.setdefault('OPENBLAS_NUM_THREADS','1')
import json,numpy as np,cv2; cv2.setNumThreads(2)
WORK=os.environ.get('BODY_WORK',os.path.dirname(os.path.abspath(__file__))+'/../work'); W,H=1500,2600; CX=W//2; BUF=WORK+'/buf'
import groups as Q
IDX=Q.IDX; KEYS=Q.KEYS; RU=Q.RU
WIN=dict(front=(200,CX+90),back=(CX-90,1300))               # рабочее окно с запасом за осью
E=lambda r:cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(2*r+1,2*r+1))
G=lambda a,s:cv2.GaussianBlur(a.astype('f4'),(0,0),s)
def raw(v,n,t,c=1):
    a,b=WIN[v]; q=np.memmap(f'{BUF}/{v}_{n}.bin',t,'r',shape=(H,W,c) if c>1 else (H,W)); return np.array(q[:,a:b])
def keep_big(m,share):                                      # оставить связные куски не мельче share от крупнейшего
    n,l,st,_=cv2.connectedComponentsWithStats(m.astype('u1'),connectivity=8)
    if n<2: return m
    a=st[1:,4]; ok=np.r_[False,a>=share*a.max()]; return ok[l]
def build(v,sig=4.5):
    names=[n[0] for n in json.load(open(BUF+'/names.json'))]; lut=np.array([0]+[Q.of(n) for n in names],'u1'); I=IDX
    lut[[i+1 for i,n in enumerate(names) if 'anconeus' in n]]=I['FOREARMS']
    i=raw(v,'id','u2'); g=lut[i]; yy=np.arange(H,dtype='f4')[:,None]; ax=np.abs(np.arange(*WIN[v],dtype='f4')-CX)[None]
    g[(g==I['FOREARMS'])&(yy>1325)]=0
    if v=='front':
        ab=cv2.morphologyEx((raw(v,'abs','u2')>0).astype('u1'),cv2.MORPH_CLOSE,E(14))>0; torso=(g==I['OBLIQUES'])|(g==0)|(g==I['ABS'])
        g[ab&torso&(yy>770)&(yy<1330)]=I['ABS']; g[(ax<70)&(yy>820)&(yy<1290)&torso]=I['ABS']
        for k in('GLUTES','HAMSTRINGS','REAR_DELTS','TRICEPS','LATS'): g[g==I[k]]=0
        g[(g==I['OBLIQUES'])&(yy<872+(ax-112)*.55)]=0                               # верх по рёберной дуге, без зубцов у подмышки
        g[(g==I['QUADS'])&(yy>1885-((ax-150)/70.)**2*18)]=0                         # квадрицепс кончается у надколенника
    else:
        f=raw(v,'fascia','u2')>0; g[f&(yy>930)&(ax<(yy-930)*.30+22)&((g==I['LATS'])|(g==0))]=I['LOWER_BACK']
        g[(g==I['LOWER_BACK'])&(ax>(yy-930)*.30+26)]=I['LATS']
        for k in('QUADS','BICEPS','ADDUCTORS','CHEST','ABS','OBLIQUES'): g[g==I[k]]=0
        g[(g==I['CALVES'])&(yy>2255)]=0; v3=(ax<(1296-yy)*.58)&(yy>1120); g[(g==I['LOWER_BACK'])&(yy>1160)&~v3]=0; g[v3&(yy<1290)&((g==0)|(g==I['LOWER_BACK']))]=I['LOWER_BACK']   # крестец сходит на клин
    body=cv2.morphologyEx((i>0).astype('u1'),cv2.MORPH_CLOSE,E(4))>0; d=np.maximum(G(body,sig),.02)
    best=np.zeros(g.shape,'f4'); tot=np.zeros(g.shape,'f4'); out=np.zeros(g.shape,'u1')
    for n in range(1,20):
        m=g==n
        if m.sum()<900: continue
        key=KEYS[n-1]; c=cv2.morphologyEx(m.astype('u1'),cv2.MORPH_CLOSE,E({'ABS':12,'UPPER_BACK':16,'LATS':14,'LOWER_BACK':12,'OBLIQUES':10,'CHEST':8,'CALVES':4,'GLUTES':10}.get(key,5)))
        o=cv2.morphologyEx(c,cv2.MORPH_OPEN,E({'ADDUCTORS':4,'SIDE_DELTS':4,'TRAPS':4,'GLUTES':46,'OBLIQUES':12,'CHEST':14}.get(key,7)))
        s=G(keep_big(o>0,.12),{'GLUTES':9.,'LOWER_BACK':9.,'OBLIQUES':8.,'CHEST':7.}.get(key,sig))/d; u=s>best; out[u]=n; best[u]=s[u]; tot+=s
    out[(best<1-tot)|~body]=0
    for n in range(1,20):
        m=out==n
        if m.any(): out[m&~keep_big(m,.10)]=0
    return out
