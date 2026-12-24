# Волокна: очень тихая исчерченность вдоль настоящего хода мышцы. Веерные мышцы (дельта, грудная, широчайшая, трапеция) расходятся
# от места прикрепления, ягодичная идёт косо, остальные вдоль своей длинной оси.
import re,json,numpy as np,cv2
from groups2 import raw,BUF,G,H,WIN,CX,IDX
FAN=[('deltoid','low'),('pectoralis major','out'),('latissimus','top_out'),('trapezius','out'),('gluteus medius|gluteus minimus|tensor','low'),('external oblique','top_out')]
def anchor(xs,ys,how):
    if how=='low': k=ys>=np.percentile(ys,99.4)
    elif how=='out': k=xs>=np.percentile(xs,99.4)
    else: k=(xs-ys)>=np.percentile(xs-ys,99.6)
    return xs[k].mean(),ys[k].mean()
def build(v,g):
    names=[n[0] for n in json.load(open(BUF+'/names.json'))]; i=raw(v,'id','u2'); out=np.zeros(g.shape,'f4'); sgn=-1 if v=='front' else 1; ax0=CX-WIN[v][0]
    # у этих групп ход волокон задан прямо: сетка здесь показывает апоневроз, а не саму мышцу (вдоль оси: наружу, вниз)
    FIX={IDX['ABS']:(.03,1.),IDX['OBLIQUES']:(-.55,.83),IDX['LOWER_BACK']:(.16,.98)}; fixed=np.isin(g,list(FIX))
    groups={}                                                        # части веерной мышцы расходятся от одной точки
    for u in np.unique(i[(g>0)&~fixed]):
        n=names[u-1] if u else ''; f=next((f for f in FAN if re.search(f[0],n)),None); groups.setdefault(f[0] if f else f'#{u}',(f[1] if f else None,n,[]))[2].append(u)
    groups.update({f'={k}':(d,'',[k]) for k,d in FIX.items()}); rng=np.random.default_rng(7)
    for key,(how,n,us) in groups.items():
        m=(g==us[0]) if key[0]=='=' else np.isin(i,us)&(g>0)&~fixed; own=m&((np.arange(m.shape[1])[None]-ax0)*sgn>-20)
        if own.sum()<500: continue
        ys,xs=np.where(own); y0,y1,x0,x1=max(ys.min()-4,0),min(ys.max()+5,H),max(xs.min()-4,0),min(xs.max()+5,m.shape[1]); h,w=y1-y0,x1-x0; Y,X=np.mgrid[:h,:w].astype('f4'); ou=(xs-ax0)*sgn
        if isinstance(how,tuple): dx,dy=np.full((h,w),how[0]*sgn,'f4'),np.full((h,w),how[1],'f4')
        elif 'gluteus maximus' in n: dx,dy=np.full((h,w),.70*sgn,'f4'),np.full((h,w),.71,'f4')
        elif how: a,b=anchor(ou,ys,how); ox=ax0+a*sgn-x0+(18*sgn if how!='low' else 0); oy=b-y0+(30 if how=='low' else -20 if how=='top_out' else 0); dx,dy=X-ox,Y-oy; r=np.maximum(np.hypot(dx,dy),1e-3); dx,dy=(dx/r).astype('f4'),(dy/r).astype('f4')
        else:
            q=np.stack([xs-xs.mean(),ys-ys.mean()]).astype('f4'); _,V=np.linalg.eigh(q@q.T/q.shape[1]); d=V[:,1]; dx,dy=np.full((h,w),d[0],'f4'),np.full((h,w),d[1],'f4')
        pad=70; noise=cv2.GaussianBlur(rng.standard_normal((h+2*pad,w+2*pad)).astype('f4'),(0,0),1.5); s=np.zeros((h,w),'f4')
        for t in range(-60,61,4): s+=cv2.remap(noise,X+pad+dx*t,Y+pad+dy*t,cv2.INTER_LINEAR)*np.float32(np.exp(-(t/38)**2))
        s-=G(s,9.); mm=m[y0:y1,x0:x1]; s/=max(float(s[mm].std()),1e-6); q=out[y0:y1,x0:x1]; q[mm]=np.clip(s,-2.2,2.2)[mm]
    return out
