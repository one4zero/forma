"""Эталонный показ: те же body.vert / body.frag и те же файлы, что поедут в приложение, в безголовом Edge (WebGL2, MSAA 4x).
Свой временный профиль и локальный сервер; браузер пользователя не трогает."""
import http.server, threading, subprocess, os, tempfile, shutil, time, json
import numpy as np
from common import OUT

EXE = [p for p in ('C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe', 'C:/Program Files/Microsoft/Edge/Application/msedge.exe', 'C:/Program Files/Google/Chrome/Application/chrome.exe') if os.path.exists(p)][0]
PAGE = r'''<!doctype html><meta charset=utf-8><canvas id=c width=8 height=8></canvas><script>
(async()=>{const log=m=>fetch('/log',{method:'POST',body:String(m)});
try{
 const J=await(await fetch('/job')).json(),g=document.getElementById('c').getContext('webgl2',{alpha:true,antialias:false,premultipliedAlpha:true,preserveDrawingBuffer:true});
 if(!g)throw new Error('нет WebGL2');
 const get=async n=>await(await fetch('/f/'+n)).arrayBuffer(),unz=async b=>new Uint8Array(await new Response(new Blob([b]).stream().pipeThrough(new DecompressionStream('gzip'))).arrayBuffer());
 const text=async n=>new TextDecoder().decode(await get(n));
 const sh=(t,s)=>{const o=g.createShader(t);g.shaderSource(o,s);g.compileShader(o);if(!g.getShaderParameter(o,g.COMPILE_STATUS))throw new Error(g.getShaderInfoLog(o));return o};
 const prog=(v,f)=>{const P=g.createProgram();g.attachShader(P,sh(g.VERTEX_SHADER,v));g.attachShader(P,sh(g.FRAGMENT_SHADER,f));g.linkProgram(P);if(!g.getProgramParameter(P,g.LINK_STATUS))throw new Error(g.getProgramInfoLog(P));const U={};return{P,loc:n=>n in U?U[n]:U[n]=g.getUniformLocation(P,n)}};
 const vs=await text('body.vert'),T0=performance.now(),main=prog(vs,await text('body.frag')),dbg=J.debug?prog(vs,J.debug):null,T1=performance.now();
 const raw=await unz(await get('body.bin')),dv=new DataView(raw.buffer);if(dv.getInt32(0,true)!=0x44334246||dv.getInt32(4,true)!=1)throw new Error('заголовок');
 const nv=dv.getInt32(8,true),ni=dv.getInt32(12,true),sc=[0,1,2].map(i=>dv.getFloat32(16+i*4,true)),sf=[0,1,2].map(i=>dv.getFloat32(28+i*4,true));
 const va=g.createVertexArray();g.bindVertexArray(va);const vb=g.createBuffer();g.bindBuffer(g.ARRAY_BUFFER,vb);g.bufferData(g.ARRAY_BUFFER,raw.subarray(40,40+nv*16),g.STATIC_DRAW);
 g.vertexAttribPointer(0,3,g.SHORT,true,16,0);g.vertexAttribPointer(1,2,g.UNSIGNED_BYTE,true,16,6);g.vertexAttribPointer(2,3,g.BYTE,true,16,8);g.vertexAttribPointer(3,2,g.UNSIGNED_SHORT,true,16,12);for(let i=0;i<4;i++)g.enableVertexAttribArray(i);
 const ib=g.createBuffer();g.bindBuffer(g.ELEMENT_ARRAY_BUFFER,ib);g.bufferData(g.ELEMENT_ARRAY_BUFFER,raw.subarray(40+nv*16,40+nv*16+ni*2),g.STATIC_DRAW);
 const info=JSON.parse(await text('body.json')),W=info.atlas.width,H=info.atlas.height,lv=J.maxLevel??3;
 const tex=async(u,n)=>{const bmp=await createImageBitmap(new Blob([await get(n)]),{premultiplyAlpha:'none',colorSpaceConversion:'none'});g.activeTexture(g.TEXTURE0+u);g.bindTexture(g.TEXTURE_2D,g.createTexture());g.texImage2D(g.TEXTURE_2D,0,g.RGBA8,g.RGBA,g.UNSIGNED_BYTE,bmp);
  g.generateMipmap(g.TEXTURE_2D);for(const[k,v]of[[g.TEXTURE_MIN_FILTER,lv?g.LINEAR_MIPMAP_LINEAR:g.LINEAR],[g.TEXTURE_MAG_FILTER,g.LINEAR],[g.TEXTURE_WRAP_S,g.CLAMP_TO_EDGE],[g.TEXTURE_WRAP_T,g.CLAMP_TO_EDGE],[g.TEXTURE_MAX_LEVEL,lv]])g.texParameteri(g.TEXTURE_2D,k,v);return[bmp.width,bmp.height]};
 const S1=await tex(0,'body_n.webp');await tex(1,'body_d.webp');if(S1[0]!=W||S1[1]!=H)throw new Error('размер карт');
 const ids=await unz(await get('body.ids.gz'));g.activeTexture(g.TEXTURE2);g.bindTexture(g.TEXTURE_2D,g.createTexture());g.pixelStorei(g.UNPACK_ALIGNMENT,1);
 {let o=0,w=W,h=H,l=0;while(o+w*h<=ids.length&&w>0&&h>0){g.texImage2D(g.TEXTURE_2D,l,g.R8UI,w,h,0,g.RED_INTEGER,g.UNSIGNED_BYTE,ids.subarray(o,o+w*h));o+=w*h;w>>=1;h>>=1;l++}
  for(const[k,v]of[[g.TEXTURE_MIN_FILTER,l>1?g.NEAREST_MIPMAP_NEAREST:g.NEAREST],[g.TEXTURE_MAG_FILTER,g.NEAREST],[g.TEXTURE_WRAP_S,g.CLAMP_TO_EDGE],[g.TEXTURE_WRAP_T,g.CLAMP_TO_EDGE],[g.TEXTURE_MAX_LEVEL,l-1]])g.texParameteri(g.TEXTURE_2D,k,v)}
 const T2=performance.now();let gpu=0;
 for(let i=0;i<J.frames.length;i++){const f=J.frames[i],w=f.w,h=f.h,Q=f.debug?dbg:main,ms=f.samples??4;g.useProgram(Q.P);
  const mk=(s,fmt,at)=>{const r=g.createRenderbuffer();g.bindRenderbuffer(g.RENDERBUFFER,r);s?g.renderbufferStorageMultisample(g.RENDERBUFFER,s,fmt,w,h):g.renderbufferStorage(g.RENDERBUFFER,fmt,w,h);g.framebufferRenderbuffer(g.FRAMEBUFFER,at,g.RENDERBUFFER,r);return r};
  const A=g.createFramebuffer(),B=g.createFramebuffer();g.bindFramebuffer(g.FRAMEBUFFER,A);const ra=mk(ms,g.RGBA8,g.COLOR_ATTACHMENT0),rd=mk(ms,g.DEPTH_COMPONENT24,g.DEPTH_ATTACHMENT);g.bindFramebuffer(g.FRAMEBUFFER,B);const rb=mk(0,g.RGBA8,g.COLOR_ATTACHMENT0);
  g.bindFramebuffer(g.FRAMEBUFFER,A);if(g.checkFramebufferStatus(g.FRAMEBUFFER)!=g.FRAMEBUFFER_COMPLETE)throw new Error('буфер');g.viewport(0,0,w,h);g.clearColor(0,0,0,0);g.clearDepth(1);g.clear(g.COLOR_BUFFER_BIT|g.DEPTH_BUFFER_BIT);g.enable(g.DEPTH_TEST);g.depthFunc(g.LESS);g.disable(g.BLEND);
  if(f.cull===false)g.disable(g.CULL_FACE);else{g.enable(g.CULL_FACE);g.cullFace(g.BACK)}
  const L=Q.loc;g.uniform3fv(L('uPosScale'),sc);g.uniform3fv(L('uPosShift'),sf);g.uniform1f(L('uYaw'),f.yaw);g.uniform4fv(L('uCam'),f.cam);g.uniform4fv(L('uTone[0]'),new Float32Array(f.tone));g.uniform1f(L('uReveal'),f.reveal??-9);g.uniform1f(L('uRing'),f.ring??0);
  g.uniform1i(L('uNormalMap'),0);g.uniform1i(L('uDetail'),1);g.uniform1i(L('uIds'),2);if(f.mode!=null)g.uniform1i(L('uMode'),f.mode);
  const sides=Math.sin(f.yaw)>=0?[1,-1]:[-1,1];for(const m of(f.halves??sides)){g.frontFace(m>0?g.CCW:g.CW);g.uniform1f(L('uMirror'),m);g.drawElements(g.TRIANGLES,ni,g.UNSIGNED_SHORT,0)}
  g.bindFramebuffer(g.READ_FRAMEBUFFER,A);g.bindFramebuffer(g.DRAW_FRAMEBUFFER,B);g.blitFramebuffer(0,0,w,h,0,0,w,h,g.COLOR_BUFFER_BIT,g.NEAREST);g.bindFramebuffer(g.FRAMEBUFFER,B);
  const o=new Uint8Array(w*h*4);g.readPixels(0,0,w,h,g.RGBA,g.UNSIGNED_BYTE,o);const e=g.getError();if(e)throw new Error('GL '+e+' кадр '+i);await fetch('/out/'+i,{method:'POST',body:o});
  g.deleteFramebuffer(A);g.deleteFramebuffer(B);for(const r of[ra,rd,rb])g.deleteRenderbuffer(r)}
 await log('OK '+(g.getExtension('WEBGL_debug_renderer_info')?g.getParameter(0x9246):'')+'; шейдер '+Math.round(T1-T0)+' мс, загрузка '+Math.round(T2-T1)+' мс, кадры '+Math.round(performance.now()-T2)+' мс')
}catch(e){await log('ERR '+e.message)}})()</script>'''


def render(frames, src=OUT, debug=None, limit=150, max_level=3, angle='d3d11'):
    """frames: [{w,h,yaw,cam:[4],tone:[80 чисел],reveal,ring}] -> [RGBA float, предумноженные, строка 0 сверху]."""
    job = json.dumps(dict(frames=frames, debug=debug, maxLevel=max_level)).encode(); out = [None] * len(frames); st = {}

    class H(http.server.BaseHTTPRequestHandler):
        protocol_version = 'HTTP/1.1'
        def send(s, b, t='application/octet-stream'):
            s.send_response(200); s.send_header('content-type', t); s.send_header('content-length', str(len(b))); s.end_headers(); s.wfile.write(b)
        def do_GET(s):
            if s.path == '/': return s.send(PAGE.encode(), 'text/html')
            if s.path == '/job': return s.send(job, 'application/json')
            if s.path.startswith('/f/'): return s.send(open(f'{src}/{os.path.basename(s.path)}', 'rb').read())
            s.send(b'')
        def do_POST(s):
            b = s.rfile.read(int(s.headers['content-length']))
            if s.path == '/log': st['log'] = b.decode()
            else: i = int(s.path.split('/')[-1]); out[i] = np.frombuffer(b, 'u1').reshape(frames[i]['h'], frames[i]['w'], 4)[::-1].astype('f4') / 255
            s.send(b'')
        def log_message(s, *a): pass
    srv = http.server.ThreadingHTTPServer(('127.0.0.1', 0), H); srv.daemon_threads = True; srv.handle_error = lambda *a: None; threading.Thread(target=srv.serve_forever, daemon=True).start()
    d = tempfile.mkdtemp(prefix='body3d_'); t = time.time()
    p = subprocess.Popen([EXE, '--headless=new', '--no-first-run', '--no-default-browser-check', '--disable-extensions', '--disable-sync', '--disable-background-networking', '--disable-component-update', f'--use-angle={angle}', f'--user-data-dir={d}', f'http://127.0.0.1:{srv.server_port}/'], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, stdin=subprocess.DEVNULL)
    while 'log' not in st and time.time() - t < limit and p.poll() is None: time.sleep(.02)
    p.kill()
    try: p.wait(5)
    except Exception: pass
    srv.shutdown(); srv.server_close()
    for _ in range(12):
        shutil.rmtree(d, ignore_errors=True)
        if not os.path.exists(d): break
        time.sleep(.3)
    render.log = st.get('log')
    if not str(render.log).startswith('OK'): raise SystemExit('показ: ' + str(render.log))
    return out


KEYS = "CHEST FRONT_DELTS SIDE_DELTS REAR_DELTS BICEPS TRICEPS FOREARMS ABS OBLIQUES TRAPS UPPER_BACK LATS LOWER_BACK GLUTES ABDUCTORS QUADS ADDUCTORS HAMSTRINGS CALVES".split()
lin = lambda h: np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], 'f8') / 255


def tones(rel, weak=.60, stops=('F4C3BA', 'DB5A4F', 'A3191C')):
    """Нагрузка 0..1 по мышцам -> uTone[20], как tone()/paint() в paint_app.py."""
    a, b, c = (lin(s) ** 2.2 for s in stops); t = np.zeros((20, 4)); t[:, 3] = -1
    for k, r in rel.items():
        if r > 0: f = min(1., r); t[KEYS.index(k) + 1] = [*((a * (1 - 2 * f) + b * 2 * f) if f < .5 else (b * (2 - 2 * f) + c * (2 * f - 1))) * (weak + (1 - weak) * min(1, f / .6)), f]
    return t.ravel().tolist()


def cam(w, h, y0=-.03, y1=1.735, dist=6.):
    """Весь рост в кадре: масштаб и центр по высоте."""
    return [dist, 2 / (y1 - y0), (y0 + y1) / 2, w / h]


def on(img, bg='1B1814'):
    c = lin(bg); return (np.clip(img[..., :3] + c * (1 - img[..., 3:]), 0, 1) * 255 + .5).astype('u1')[..., ::-1]
