# -*- coding: utf-8 -*-
"""Эталонный рендер: тот же шейдер, что поедет в приложение, в безголовом Edge (WebGL 1).
render(frames, texs) -> список RGBA float (предумноженных). Браузер пользователя не трогает: свой временный профиль."""
import http.server, threading, subprocess, os, tempfile, shutil, time, json
import numpy as np, cv2
B = [p for p in ('C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe', 'C:/Program Files/Google/Chrome/Application/chrome.exe') if os.path.exists(p)][0]
HERE = os.path.dirname(os.path.abspath(__file__)); CORE = HERE + '/../shader/badge_core.glsl'

HEAD = '''#extension GL_EXT_shader_texture_lod : enable
precision highp float;
uniform sampler2D uA, uB, uC;
vec4 texA(vec2 uv){ return texture2DLodEXT(uA, uv, 0.0); }
vec4 texB(vec2 uv){ return texture2DLodEXT(uB, uv, 0.0); }
vec4 texC(vec2 uv){ return texture2DLodEXT(uC, uv, 0.0); }
'''
TAIL = '\nvoid main(){ gl_FragColor = badge(vec2(gl_FragCoord.x, uRes.y - gl_FragCoord.y)); }\n'

PAGE = r'''<!doctype html><meta charset=utf-8><canvas id=c></canvas><script>
(async()=>{ const log=m=>fetch('/log',{method:'POST',body:String(m)});
try{
 const J=await(await fetch('/job')).json(), cv=document.getElementById('c'), g=cv.getContext('webgl',{alpha:true,premultipliedAlpha:true,antialias:false,preserveDrawingBuffer:true});
 g.getExtension('OES_texture_float');g.getExtension('EXT_shader_texture_lod');const T0=performance.now();g.getExtension('OES_texture_float_linear');
 const sh=(t,s)=>{const o=g.createShader(t);g.shaderSource(o,s);g.compileShader(o);if(!g.getShaderParameter(o,g.COMPILE_STATUS))throw new Error(g.getShaderInfoLog(o));return o};
 const P=g.createProgram();g.attachShader(P,sh(g.VERTEX_SHADER,'attribute vec2 a;void main(){gl_Position=vec4(a,0.,1.);}'));g.attachShader(P,sh(g.FRAGMENT_SHADER,J.frag));g.linkProgram(P);
 if(!g.getProgramParameter(P,g.LINK_STATUS))throw new Error(g.getProgramInfoLog(P));g.useProgram(P);const T1=performance.now();
 const b=g.createBuffer();g.bindBuffer(g.ARRAY_BUFFER,b);g.bufferData(g.ARRAY_BUFFER,new Float32Array([-1,-1,3,-1,-1,3]),g.STATIC_DRAW);const al=g.getAttribLocation(P,'a');g.enableVertexAttribArray(al);g.vertexAttribPointer(al,2,g.FLOAT,false,0,0);
 const T={},tex=async n=>{ if(T[n])return T[n]; const r=await fetch('/tex/'+n), n0=+r.headers.get('x-n'), fl=r.headers.get('x-f')=='1', d=await r.arrayBuffer();
  const t=g.createTexture();g.bindTexture(g.TEXTURE_2D,t);g.pixelStorei(g.UNPACK_ALIGNMENT,1);g.texImage2D(g.TEXTURE_2D,0,g.RGB,n0,n0,0,g.RGB,fl?g.FLOAT:g.UNSIGNED_BYTE,fl?new Float32Array(d):new Uint8Array(d));
  for(const[k,v]of[[g.TEXTURE_MIN_FILTER,g.LINEAR],[g.TEXTURE_MAG_FILTER,g.LINEAR],[g.TEXTURE_WRAP_S,g.CLAMP_TO_EDGE],[g.TEXTURE_WRAP_T,g.CLAMP_TO_EDGE]])g.texParameteri(g.TEXTURE_2D,k,v); return T[n]=t};
 const U={},loc=n=>n in U?U[n]:U[n]=g.getUniformLocation(P,n);
 for(let i=0;i<J.frames.length;i++){ const f=J.frames[i]; cv.width=f.w;cv.height=f.h;g.viewport(0,0,f.w,f.h);g.clearColor(0,0,0,0);g.clear(g.COLOR_BUFFER_BIT);g.enable(g.BLEND);g.blendFunc(g.ONE,g.ONE_MINUS_SRC_ALPHA);
  for(const l of f.layers)for(const s of 'ABC')await tex(l.maps+'/'+s);
  for(const l of f.layers){ let u=0; for(const s of 'ABC'){const t=T[l.maps+'/'+s];g.activeTexture(g.TEXTURE0+u);g.bindTexture(g.TEXTURE_2D,t);g.uniform1i(loc('u'+s),u++)}
   g.uniform2f(loc('uRes'),f.w,f.h);
   for(const k in l.u){const v=l.u[k];[0,x=>g.uniform1f(x,v[0]),x=>g.uniform2fv(x,v),x=>g.uniform3fv(x,v),x=>g.uniform4fv(x,v)][v.length](loc(k))}
   const S=1024;g.enable(g.SCISSOR_TEST);for(let y=0;y<f.h;y+=S)for(let x=0;x<f.w;x+=S){g.scissor(x,y,S,S);g.drawArrays(g.TRIANGLES,0,3);g.flush()}g.disable(g.SCISSOR_TEST)}
  const o=new Uint8Array(f.w*f.h*4);g.readPixels(0,0,f.w,f.h,g.RGBA,g.UNSIGNED_BYTE,o);await fetch('/out/'+i,{method:'POST',body:o}) }
 await log('OK '+Math.round(T1-T0)+' мс шейдер, '+Math.round(performance.now()-T1)+' мс кадры')
}catch(e){await log('ERR '+e.message)}})()</script>'''


def frag(): return HEAD + open(CORE, encoding='utf-8').read() + TAIL


def render(frames, texs, limit=120, angle='d3d11'):
    """frames: [{w,h,ss,layers:[{maps,u:{имя:[..]}}]}]; texs: {'id/слой': (A,B,C)} numpy float32 0..1 или uint8."""
    fr = [dict(w=f['w'] * f.get('ss', 2), h=f['h'] * f.get('ss', 2), layers=f['layers']) for f in frames]
    job = json.dumps(dict(frag=frag(), frames=fr)).encode(); out = [None] * len(fr); st = {}

    class H(http.server.BaseHTTPRequestHandler):
        protocol_version = 'HTTP/1.1'
        def send(s, b, t='application/octet-stream', **h):
            s.send_response(200); s.send_header('content-type', t); s.send_header('content-length', str(len(b)))
            for k, v in h.items(): s.send_header(k.replace('_', '-'), v)
            s.end_headers(); s.wfile.write(b)
        def do_GET(s):
            if s.path == '/': return s.send(PAGE.encode(), 'text/html')
            if s.path == '/job': return s.send(job, 'application/json')
            if s.path.startswith('/tex/'):
                n, k = s.path[5:].rsplit('/', 1); a = texs[n]['ABC'.index(k)]
                return s.send(np.ascontiguousarray(a).tobytes(), x_n=str(a.shape[0]), x_f='1' if a.dtype == np.float32 else '0')
            s.send(b'')
        def do_POST(s):
            n = int(s.headers['content-length']); b = s.rfile.read(n)
            if s.path == '/log': st['log'] = b.decode()
            else:
                i = int(s.path.split('/')[-1]); f = fr[i]; k = frames[i].get('ss', 2)
                a = np.frombuffer(b, np.uint8).reshape(f['h'], f['w'], 4)[::-1].astype(np.float32) / 255
                out[i] = cv2.resize(a, (frames[i]['w'], frames[i]['h']), interpolation=cv2.INTER_AREA) if k > 1 else a
            s.send(b'')
        def log_message(s, *a): pass
    srv = http.server.ThreadingHTTPServer(('127.0.0.1', 0), H); srv.daemon_threads = True; srv.handle_error = lambda *a: None; threading.Thread(target=srv.serve_forever, daemon=True).start()
    d = tempfile.mkdtemp(prefix='badge_'); t = time.time()
    p = subprocess.Popen([B, '--headless=new', '--no-first-run', '--no-default-browser-check', '--disable-extensions', '--disable-sync', '--disable-background-networking', f'--use-angle={angle}', f'--user-data-dir={d}', f'http://127.0.0.1:{srv.server_port}/'], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, stdin=subprocess.DEVNULL)
    while 'log' not in st and time.time() - t < limit and p.poll() is None: time.sleep(.02)
    p.kill(); threading.Thread(target=_clean, args=(p, d, srv)).start()
    if not str(st.get('log')).startswith('OK'): raise SystemExit('шейдер: ' + str(st.get('log')))
    render.log = st['log']
    return out


def _clean(p, d, srv):
    try: p.wait(5)
    except Exception: pass
    srv.shutdown(); srv.server_close()
    for _ in range(12):
        shutil.rmtree(d, ignore_errors=True)
        if not os.path.exists(d): break
        time.sleep(.3)


def over(img, bg):
    """Предумноженная картинка на сплошном фоне #rrggbb -> uint8 BGR."""
    c = np.array([int(bg.lstrip('#')[i:i + 2], 16) / 255 for i in (0, 2, 4)], np.float32)
    o = img[..., :3] + c * (1 - img[..., 3:]); return (np.clip(o, 0, 1) * 255 + .5).astype(np.uint8)[..., ::-1]


def save_png(img, path):
    """Прямая (не предумноженная) альфа."""
    a = img[..., 3:]; rgb = np.where(a > 1e-4, img[..., :3] / np.maximum(a, 1e-4), 0)
    cv2.imwrite(path, (np.clip(np.concatenate([rgb[..., ::-1], a], -1), 0, 1) * 255 + .5).astype(np.uint8))
