const $ = id => document.getElementById(id);
const {width: W, height: H} = await (await fetch('/api/server')).json(); // what the network looks at
const FINE = 2, w = W * FINE, h = H * FINE; // one point for each dot of the finer picture
const canvas = $('stage'), gl = canvas.getContext('webgl2', {alpha: false, antialias: false, preserveDrawingBuffer: true});
const hint = text => { if (text) $('hint').textContent = text; $('hint').className = text ? '' : 'gone'; };

// every dot of the picture becomes a point in space: as far away as the network says
const shader = (type, source) => { const s = gl.createShader(type); gl.shaderSource(s, source); gl.compileShader(s); if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(s)); return s; };
const program = gl.createProgram();
gl.attachShader(program, shader(gl.VERTEX_SHADER, `#version 300 es
precision highp float; precision highp sampler2D;
uniform sampler2D colours, near; uniform ivec2 dots; uniform vec2 screen, turn; uniform float time, deep, zoom, cut, pivot; uniform int look;
out vec4 shade;
const float LENS = .55; // tangent of half the height that the camera sees
float away(float n) { return 1. / mix(1. / (1. + deep), 1., n); }
vec3 ramp(float t) { return clamp(vec3(1.5 - abs(4. * t - 3.), 1.5 - abs(4. * t - 2.), 1.5 - abs(4. * t - 1.)), 0., 1.); }
void main() {
  ivec2 dot_ = ivec2(gl_VertexID % dots.x, gl_VertexID / dots.x);
  vec2 at = (vec2(dot_) + .5) / vec2(dots), e = 1.2 / vec2(textureSize(near, 0));
  float n = texture(near, at).r;
  float a = texture(near, at + vec2(e.x, 0)).r, b = texture(near, at - vec2(e.x, 0)).r, c = texture(near, at + vec2(0, e.y)).r, d = texture(near, at - vec2(0, e.y)).r;
  float edge = max(abs(a - b), abs(c - d));
  float z = away(n), aspect = float(dots.x) / float(dots.y);
  vec3 p = vec3((at.x - .5) * 2. * aspect * LENS * z, (.5 - at.y) * 2. * LENS * z, pivot - z);
  float s = sin(turn.x), k = cos(turn.x); p = vec3(k * p.x + s * p.z, p.y, -s * p.x + k * p.z);
  s = sin(turn.y); k = cos(turn.y); p = vec3(p.x, k * p.y - s * p.z, s * p.y + k * p.z);
  float off = pivot / zoom - p.z;
  float fit = min(1., screen.x / screen.y / aspect);
  gl_Position = off < .05 ? vec4(2, 2, 2, 1) : vec4(p.x / LENS / (screen.x / screen.y) * fit, p.y / LENS * fit, (off - .05) * .1 * off, off);
  gl_Position.z = (off * 2. - 8.) / 8. * off * .99;
  gl_PointSize = max(1., screen.y * fit / float(dots.y) * z / off * (look == 1 ? 1.15 : 1.7));
  vec3 colour = texture(colours, at).rgb;
  float gone = smoothstep(.10, .22, edge); // points between two things belong to neither
  if (n < cut || gone > .95) { gl_Position = vec4(2, 2, 2, 1); }
  if (look == 1) {
    float light = dot(colour, vec3(.3, .59, .11));
    float lines = .55 + .45 * sin(float(dot_.y) * 1.5708 - time * 5.);
    float pulse = exp(-60. * pow(fract(time * .22) * 1.3 - .15 - (1. - n), 2.));
    vec3 tint = mix(vec3(.05, .42, .75), vec3(.55, 1., 1.), light);
    colour = tint * (.12 + 1.15 * light) * lines * (.45 + .75 * n) + vec3(.25, .9, 1.) * pulse * (.12 + .5 * light) + vec3(.1, .5, .7) * smoothstep(.02, .1, edge) * .5;
    colour *= .93 + .07 * sin(time * 37.) * sin(time * 11.);
  } else if (look == 2) colour = ramp(.1 + .8 * n) * (.45 + .55 * dot(colour, vec3(.33)));
  shade = vec4(colour, 1. - gone);
}`));
gl.attachShader(program, shader(gl.FRAGMENT_SHADER, `#version 300 es
precision highp float; precision highp int; in vec4 shade; uniform int look; out vec4 color;
void main() { vec2 p = gl_PointCoord - .5; if (dot(p, p) > .27) discard; color = vec4(shade.rgb * (look == 1 ? shade.a : 1.), 1.); }`));
gl.linkProgram(program); if (!gl.getProgramParameter(program, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(program)); gl.useProgram(program);
const uniform = Object.fromEntries(['colours', 'near', 'dots', 'screen', 'turn', 'time', 'deep', 'zoom', 'cut', 'pivot', 'look'].map(name => [name, gl.getUniformLocation(program, name)]));
const texture = unit => { gl.activeTexture(gl.TEXTURE0 + unit); gl.bindTexture(gl.TEXTURE_2D, gl.createTexture()); for (const [k, v] of [[gl.TEXTURE_MIN_FILTER, gl.LINEAR], [gl.TEXTURE_MAG_FILTER, gl.LINEAR], [gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE]]) gl.texParameteri(gl.TEXTURE_2D, k, v); };
texture(0); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, w, h, 0, gl.RGBA, gl.UNSIGNED_BYTE, null);
texture(1); gl.texImage2D(gl.TEXTURE_2D, 0, gl.R16F, W, H, 0, gl.RED, gl.HALF_FLOAT, null);
gl.uniform1i(uniform.colours, 0); gl.uniform1i(uniform.near, 1); gl.uniform2i(uniform.dots, w, h); gl.bindVertexArray(gl.createVertexArray());
new ResizeObserver(() => { const r = canvas.getBoundingClientRect(), d = Math.min(2, devicePixelRatio); canvas.width = r.width * d; canvas.height = r.height * d; }).observe(canvas);

// turning: by hand, and a little by itself
let turn = [0, 0], goal = [0, 0], zoom = 1, touched = -1e9, look = 1, shown = false;
let from = null;
canvas.onpointerdown = e => { canvas.setPointerCapture(e.pointerId); from = [e.clientX, e.clientY, ...goal]; hint(''); };
canvas.onpointermove = e => { if (!from) return; touched = performance.now(); goal = [from[2] + (e.clientX - from[0]) * .004, Math.min(1.2, Math.max(-1.2, from[3] + (e.clientY - from[1]) * .004))]; };
canvas.onpointerup = canvas.onpointercancel = () => { from = null; touched = performance.now(); };
canvas.ondblclick = () => { goal = [0, 0]; zoom = 1; touched = -1e9; };
canvas.addEventListener('wheel', e => { e.preventDefault(); zoom = Math.min(4, Math.max(.4, zoom * Math.exp(-e.deltaY * .001))); }, {passive: false});
function frame(now) {
  if (!from && now - touched > 4000) goal = [.27 * Math.sin(now / 1700), .07 * Math.sin(now / 2700)];
  turn = turn.map((t, i) => t + (goal[i] - t) * .09);
  const deep = 8 * ($('depth').value / 100) ** 2;
  gl.viewport(0, 0, canvas.width, canvas.height); gl.clearColor(.008, .02, .04, 1); gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
  if (look === 1) { gl.disable(gl.DEPTH_TEST); gl.enable(gl.BLEND); gl.blendFunc(gl.ONE, gl.ONE); } else { gl.disable(gl.BLEND); gl.enable(gl.DEPTH_TEST); }
  gl.uniform2f(uniform.screen, canvas.width, canvas.height); gl.uniform2f(uniform.turn, ...turn); gl.uniform1f(uniform.time, now / 1000 % 1000); gl.uniform1f(uniform.deep, deep);
  gl.uniform1f(uniform.zoom, zoom); gl.uniform1f(uniform.cut, $('cut').value / 100); gl.uniform1f(uniform.pivot, 1 + deep * .22); gl.uniform1i(uniform.look, look);
  if (shown) gl.drawArrays(gl.POINTS, 0, w * h);
  requestAnimationFrame(frame);
}
requestAnimationFrame(frame);

// where pictures come from: a picture, a video or the camera
let source = null, fresh = true, film = null, mirror = false, changed = true;
const size = s => s.videoWidth ? [s.videoWidth, s.videoHeight] : [s.naturalWidth, s.naturalHeight];
const stopFilm = () => { film?.getTracks().forEach(t => t.stop()); film = null; $('camera').ariaPressed = 'false'; if (source?.pause) source.pause(); };
const show = (next, flip) => { source = next; mirror = flip; fresh = changed = true; };
async function play(url, isVideo) {
  stopFilm();
  if (isVideo) { const video = document.createElement('video'); Object.assign(video, {src: url, muted: true, loop: true, playsInline: true}); await video.play(); show(video, false); }
  else { const image = new Image(); image.src = url; await image.decode(); show(image, false); }
}
const mark = button => document.querySelectorAll('#pictures button').forEach(b => { b.ariaPressed = String(b === button); });
for (const [name, title, kind] of [['llama', 'Caminandes 3: a llama on the ice', 'mp4'], ['wave', 'Hokusai, The Great Wave', 'jpg'], ['night', 'Van Gogh, The Starry Night', 'jpg']]) {
  const b = document.createElement('button'), image = new Image(); image.src = `pictures/${name}.jpg`; image.alt = b.title = title; b.append(image);
  b.onclick = () => { mark(b); play(`pictures/${name}.${kind}`, kind === 'mp4'); }; $('pictures').append(b);
}
const file = async f => { if (!f || !/^(image|video)\//.test(f.type)) return; mark(null); try { await play(URL.createObjectURL(f), f.type.startsWith('video/')); } catch { hint('This browser cannot show that file'); } };
$('open').onclick = () => $('file').click(); $('file').onchange = () => { file($('file').files[0]); $('file').value = ''; };
document.ondragover = e => { e.preventDefault(); $('main').classList.add('drop'); }; document.ondragleave = () => $('main').classList.remove('drop');
document.ondrop = e => { e.preventDefault(); $('main').classList.remove('drop'); file(e.dataTransfer.files[0]); };
$('camera').onclick = async () => {
  if (film) { stopFilm(); return; }
  let next; try { next = await navigator.mediaDevices.getUserMedia({video: {width: {ideal: 1280}, height: {ideal: 720}}}); } catch (e) { hint(`No camera: ${e.message}`); return; }
  stopFilm(); mark(null); film = next; $('camera').ariaPressed = 'true';
  const video = document.createElement('video'); video.muted = true; video.srcObject = film; await video.play(); show(video, true);
};

// one picture at a time goes to the server; the next one leaves when its depth is back
let socket, number = 0, waiting = false, ready = false, rate = 0, last = 0;
const pad = (width, height) => new OffscreenCanvas(width, height).getContext('2d', {willReadFrequently: true});
const fine = pad(w, h), coarse = pad(W, H), flat = $('flat').getContext('2d'), grey = $('grey').getContext('2d'), greys = new ImageData(W, H); greys.data.fill(255);
let colours = null;
function send() {
  if (!ready || waiting || !source || socket?.readyState !== WebSocket.OPEN) return;
  if (!source.videoWidth && !changed) return; // a picture that stays needs no second look
  const [width, height] = size(source); if (!width) return;
  const scale = Math.max(w / width, h / height), a = w / scale, b = h / scale;
  fine.save(); if (mirror) { fine.translate(w, 0); fine.scale(-1, 1); } fine.imageSmoothingQuality = 'high'; fine.drawImage(source, (width - a) / 2, (height - b) / 2, a, b, 0, 0, w, h); fine.restore();
  coarse.imageSmoothingQuality = 'high'; coarse.drawImage(fine.canvas, 0, 0, W, H);
  colours = fine.getImageData(0, 0, w, h);
  const data = coarse.getImageData(0, 0, W, H).data, message = new Uint8Array(8 + 3 * W * H), head = new DataView(message.buffer);
  head.setInt32(0, ++number, true); head.setInt32(4, fresh ? 1 : 0, true);
  for (let i = 0, k = 8; i < data.length; i += 4) { message[k++] = data[i]; message[k++] = data[i + 1]; message[k++] = data[i + 2]; }
  waiting = true; fresh = changed = false; socket.send(message);
}
setInterval(send, 8);
const half = v => { const e = v >> 10 & 31, m = v & 1023; return e ? 2 ** (e - 15) * (1 + m / 1024) : m * 2 ** -24; };
function receive(data) {
  waiting = false; if (new DataView(data).getInt32(0, true) !== number) return;
  const near = new Uint16Array(data.slice(4));
  gl.activeTexture(gl.TEXTURE0); gl.texSubImage2D(gl.TEXTURE_2D, 0, 0, 0, w, h, gl.RGBA, gl.UNSIGNED_BYTE, colours);
  gl.activeTexture(gl.TEXTURE1); gl.pixelStorei(gl.UNPACK_ALIGNMENT, 2); gl.texSubImage2D(gl.TEXTURE_2D, 0, 0, 0, W, H, gl.RED, gl.HALF_FLOAT, near);
  for (let i = 0; i < near.length; i++) greys.data[4 * i] = greys.data[4 * i + 1] = greys.data[4 * i + 2] = 255 * half(near[i]);
  flat.drawImage(coarse.canvas, 0, 0); grey.putImageData(greys, 0, 0); shown = true;
  const now = performance.now(); if (last) rate += .05 * (1000 / (now - last) - rate); last = now; send();
}

let started = false;
async function facts() {
  const server = await (await fetch('/api/server')).json(), s = ms => (ms / 1000).toFixed(2);
  started = server.gpuMillis > 0;
  $('server-facts').textContent = `Java ${server.java}, page after ${s(server.startMillis)} s, ${started ? `GPU after ${s(server.gpuMillis)} s` : 'GPU starting'}, ${server.aotCache ? 'with' : 'without'} Leyden AOT cache`;
  return server;
}
function connect() {
  socket = new WebSocket(`${location.protocol === 'https:' ? 'wss' : 'ws'}://${location.host}/depth`); socket.binaryType = 'arraybuffer';
  socket.onopen = async () => { waiting = false; fresh = changed = true; const {version} = await facts(); $('server').className = 'server'; $('server-name').textContent = `Quarkus ${version} is running`; };
  socket.onmessage = ({data}) => receive(data);
  socket.onclose = () => { ready = started = false; $('server').className = 'server down'; $('server-name').textContent = 'Quarkus has stopped'; $('server-facts').textContent = 'waiting for it to come back'; $('speed').textContent = ''; setTimeout(connect, 1500); };
}
connect();
setInterval(async () => {
  if (socket.readyState !== WebSocket.OPEN) return;
  try {
    if (!started) await facts();
    const s = await (await fetch('/api/status')).json();
    if (s.ready && !ready) { ready = true; hint('Drag to turn it, scroll to come closer'); setTimeout(() => hint(''), 6000); }
    if (s.problem) hint(`It cannot run here: ${s.problem}`); else if (!s.ready) hint(s.downloaded < 1 ? `Downloading the network, once: ${Math.round(100 * s.downloaded)} of 100` : 'Loading the network');
    $('speed').textContent = s.ready && s.millis ? `${(w * h).toLocaleString('en')} points, depth in ${s.millis.toFixed(1)} ms on the ${s.device}${source?.videoWidth ? `, ${Math.round(rate)} pictures a second` : ''}` : '';
  } catch { /* the socket tells when the server is gone */ }
}, 500);
document.querySelector('#pictures button').click();

document.querySelectorAll('[data-look]').forEach(b => { b.onclick = () => { look = +b.dataset.look; document.querySelectorAll('[data-look]').forEach(o => { o.ariaPressed = String(o === b); }); }; });
const escape = s => s.replace(/[&<>]/g, c => ({'&': '&amp;', '<': '&lt;', '>': '&gt;'})[c]);
const highlight = text => escape(text).replace(
  /(\/\*[\s\S]*?\*\/|\/\/.*)|("[^"\n]*")|(@\w+)|\b(static|final|void|float|double|int|long|for|while|if|else|return|new|var|private|char|byte|boolean|class|extends)\b|\b(\d[\w.]*)/g,
  (all, comment, string, annotation, keyword) => `<span class="${comment ? 'c' : string || annotation ? 'a' : keyword ? 'k' : 'n'}">${all}</span>`);
let code;
const select = tab => { document.querySelectorAll('[data-tab]').forEach(b => { b.ariaSelected = String(b.dataset.tab === tab); }); $('code').innerHTML = highlight(code[tab]); $('code').scrollTop = 0; };
document.querySelectorAll('[data-tab]').forEach(b => { b.onclick = () => select(b.dataset.tab); });
$('show').onclick = async () => { const on = $('show').ariaPressed !== 'true'; $('show').ariaPressed = String(on); if (on) { code = await (await fetch('/api/code')).json(); select('depth'); } $('panel').hidden = !on; };
