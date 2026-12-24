"""Наложения на карте: точки, попавшие сразу в две грани."""
from common import *
import cv2
from numba import njit
@njit(cache=False)
def cover(U,F,W,H,C,A,B):
    for t in range(len(F)):
        x0,y0,x1,y1,x2,y2=U[F[t,0],0],U[F[t,0],1],U[F[t,1],0],U[F[t,1],1],U[F[t,2],0],U[F[t,2],1]; D=(x1-x0)*(y2-y0)-(x2-x0)*(y1-y0)
        if abs(D)<1e-12: continue
        for y in range(max(0,int(min(y0,y1,y2)-.5)),min(H-1,int(max(y0,y1,y2)+.5))+1):
            for x in range(max(0,int(min(x0,x1,x2)-.5)),min(W-1,int(max(x0,x1,x2)+.5))+1):
                px,py=x+.5,y+.5; u=((px-x0)*(y2-y0)-(x2-x0)*(py-y0))/D; v=((x1-x0)*(py-y0)-(px-x0)*(y1-y0))/D
                if u>1e-6 and v>1e-6 and u+v<1-1e-6: 
                    if C[y,x]==0: A[y,x]=t
                    B[y,x]=t; C[y,x]+=1
if __name__=='__main__':
    u=np.load(CACHE+'/uv.npz'); F=u['F'][:len(u['F'])-int(u['nnull'])]; W,H=int(u['W']),int(u['H']); C=np.zeros((H,W),'i4'); A=C.copy(); B=C.copy(); cover(u['UV'].astype('f8'),F,W,H,C,A,B); m=C>1; print('точек с наложением',m.sum(),'из',(C>0).sum())
    ch=u['chart']; print(np.unique(np.stack([ch[A[m]],ch[B[m]]]),axis=1,return_counts=True)); c=u['V'][F].mean(1)
    n,l,st,_=cv2.connectedComponentsWithStats(m.astype('u1'),connectivity=8)
    for i in np.argsort(-st[1:,4])[:14]+1: q=l==i; print(st[i,4],c[A[q]].mean(0).round(3),c[B[q]].mean(0).round(3))
    im=np.dstack([(C==1)*90,(C==1)*90,np.minimum(C*90,255)]).astype('u1'); im[m]=(0,0,255); cv2.imwrite(LOOK+'/over.png',im)
