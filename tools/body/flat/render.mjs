// Растеризует модель спереди и сзади: node render.mjs <ecorche.glb> <куда> <cfg.json>. Настройки проходов пишет passes.py.
// На каждую точку: номер структуры, глубина, нормаль. inflate: толщина мышц; shape: [[y_м, масштаб_x, масштаб_z], ...] — плавная пластика тела по высоте; head: [y0, масштаб] — голова чуть меньше; drop: "regex" — не рисовать
import fs from 'fs';
const [,,src,out,cf]=process.argv; const cfg=JSON.parse(fs.readFileSync(cf,'utf8'));
const W=cfg.W||1500,H=cfg.H||2600,PX=cfg.ppm||2500/1.76,only=cfg.only&&new RegExp(cfg.only),drop=cfg.drop&&new RegExp(cfg.drop),inf=(cfg.inflate||[]).map(([r,v])=>[new RegExp(r),v]);
const b=fs.readFileSync(src),jl=b.readUInt32LE(12),j=JSON.parse(b.subarray(20,20+jl)),bin=b.subarray(20+jl+8);
const T={5120:1,5121:1,5122:2,5123:2,5125:4,5126:4},G={5120:'getInt8',5121:'getUint8',5122:'getInt16',5123:'getUint16',5125:'getUint32',5126:'getFloat32'},C={SCALAR:1,VEC2:2,VEC3:3,VEC4:4};
const dv=new DataView(bin.buffer,bin.byteOffset);
function acc(i){const a=j.accessors[i],v=j.bufferViews[a.bufferView],n=C[a.type],sz=T[a.componentType],st=v.byteStride||sz*n,o=(v.byteOffset||0)+(a.byteOffset||0),r=new Float64Array(a.count*n),g=G[a.componentType],nm=a.normalized?{5120:127,5121:255,5122:32767,5123:65535}[a.componentType]:1;
 for(let k=0;k<a.count;k++)for(let c=0;c<n;c++)r[k*n+c]=dv[g](o+k*st+c*sz,true)/nm;return r}
const names=[],items=[];
(function walk(l,s,t){for(const i of l){const x=j.nodes[i],s2=(x.scale||[1,1,1]).map((q,k)=>q*s[k]),t2=(x.translation||[0,0,0]).map((q,k)=>q*s[k]+t[k]);
 if(x.mesh!=null){names.push([x.name,x.extras?.layer,x.extras?.side]);for(const p of j.meshes[x.mesh].primitives)items.push({id:names.length,p,s:s2,t:t2})}
 if(x.children)walk(x.children,s2,t2)}})(j.scenes[0].nodes,[1,1,1],[0,0,0]);
// плавная кривая по узлам (Catmull-Rom по монотонной сетке y)
const SH=cfg.shape||[[0,1,1],[2,1,1]];
function curve(y,c){let i=0;while(i<SH.length-2&&y>SH[i+1][0])i++;const a=SH[i],d=SH[i+1],t=Math.min(1,Math.max(0,(y-a[0])/(d[0]-a[0]))),p=SH[Math.max(0,i-1)],q=SH[Math.min(SH.length-1,i+2)];
 const m0=i>0?(d[c]-p[c])/(d[0]-p[0])*(d[0]-a[0]):0,m1=i<SH.length-2?(q[c]-a[c])/(q[0]-a[0])*(d[0]-a[0]):0,t2=t*t,t3=t2*t;return (2*t3-3*t2+1)*a[c]+(t3-2*t2+t)*m0+(-2*t3+3*t2)*d[c]+(t3-t2)*m1}
const [HY,HS]=cfg.head||[9,1],ss=t=>{t=Math.min(1,Math.max(0,t));return t*t*(3-2*t)};
function warp(w,q){let [x,y,z]=w;const e=1e-3,a=curve(y,1),c=curve(y,2),da=(curve(y+e,1)-a)/e,dc=(curve(y+e,2)-c)/e;
 let n=[q[0]/a,q[1]-x*da/a*q[0]-z*dc/c*q[2],q[2]/c];x*=a;z*=c;
 if(y>HY){const s=1-(1-HS)*ss((y-HY)/.09);x*=s;z=.01+(z-.01)*s;y=HY+(y-HY)*s}
 return [[x,y,z],n]}
for(const it of items){const nm=names[it.id-1][0];if((only&&!only.test(nm))||(drop&&drop.test(nm))){it.skip=1;continue}
 it.P=acc(it.p.attributes.POSITION);it.Q=acc(it.p.attributes.NORMAL);const cA=it.p.attributes.COLOR_0;it.V=cA!=null?acc(cA):null;it.cn=cA!=null?C[j.accessors[cA].type]:0;it.I=acc(it.p.indices);it.f=cfg.all||0;for(const [r,v] of inf)if(r.test(nm)){it.f=v+(cfg.plus||0);break}}
for(const v of cfg.views||['front','back']){const id=new Uint16Array(W*H),z=new Float32Array(W*H).fill(-1e9),N=new Float32Array(W*H*3),K=new Float32Array(W*H),f=v=='front'?1:-1;
 for(const it of items){if(it.skip)continue;const {P,Q,V,cn,I}=it,n=P.length/3,X=new Float64Array(n*3),M=new Float64Array(n*3);
  for(let k=0;k<n;k++){let q=[Q[k*3],Q[k*3+1],Q[k*3+2]];const L=Math.hypot(...q)||1;q=q.map(a=>a/L);let w=[0,1,2].map(c=>P[k*3+c]*it.s[c]+it.t[c]+q[c]*it.f);[w,q]=warp(w,q);
   X[k*3]=W/2+f*w[0]*PX;X[k*3+1]=H-50-w[1]*PX;X[k*3+2]=f*w[2]*PX;const nx=f*q[0],ny=q[1],nd=f*q[2],ll=Math.hypot(nx,ny,nd)||1;M[k*3]=nx/ll;M[k*3+1]=ny/ll;M[k*3+2]=nd/ll}
  for(let k=0;k<I.length;k+=3){const a=I[k]*3,d=I[k+1]*3,e=I[k+2]*3,x0=X[a],y0=X[a+1],x1=X[d],y1=X[d+1],x2=X[e],y2=X[e+1],A=(x1-x0)*(y2-y0)-(x2-x0)*(y1-y0);if(Math.abs(A)<1e-9)continue;
   const xa=Math.max(0,Math.ceil(Math.min(x0,x1,x2)-.5)),xb=Math.min(W-1,Math.floor(Math.max(x0,x1,x2)-.5)),ya=Math.max(0,Math.ceil(Math.min(y0,y1,y2)-.5)),yb=Math.min(H-1,Math.floor(Math.max(y0,y1,y2)-.5));
   for(let y=ya;y<=yb;y++)for(let x=xa;x<=xb;x++){const px=x+.5,py=y+.5,u=((px-x0)*(y2-y0)-(x2-x0)*(py-y0))/A,w=((x1-x0)*(py-y0)-(px-x0)*(y1-y0))/A,q=1-u-w;if(u<-1e-6||w<-1e-6||q<-1e-6)continue;
    const Z=q*X[a+2]+u*X[d+2]+w*X[e+2],o=y*W+x;if(Z<=z[o])continue;z[o]=Z;id[o]=it.id;
    for(let c=0;c<3;c++)N[o*3+c]=q*M[a+c]+u*M[d+c]+w*M[e+c];
    if(V){const g=k=>(V[k/3*cn]+V[k/3*cn+1]+V[k/3*cn+2])/3;K[o]=q*g(a)+u*g(d)+w*g(e)}else K[o]=1}}}
 if(cfg.tag){fs.writeFileSync(`${out}/${v}_${cfg.tag}.bin`,Buffer.from(cfg.tagz?z.buffer:id.buffer));continue}
 for(const [n,a] of [['id',id],['z',z],['n',N],['k',K]])fs.writeFileSync(`${out}/${v}_${n}.bin`,Buffer.from(a.buffer))}
if(!cfg.tag)fs.writeFileSync(out+'/names.json',JSON.stringify(names));
