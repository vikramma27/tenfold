// The moving air, the iris and the performing words: the same shapes and formulas as in the app (ui/Sky.kt, ui/Iris.kt, ui/Perform.kt).
const $ = (q, r = document) => [...r.querySelectorAll(q)], still = matchMedia('(prefers-reduced-motion: reduce)').matches, { sin, cos, exp, abs, min, max, PI, sqrt, atan2 } = Math
const clamp = (x, a = 0, b = 1) => min(b, max(a, x)), smooth = x => (x = clamp(x), x * x * (3 - 2 * x)), out3 = x => 1 - (1 - clamp(x)) ** 3, spring = (x, f = 9, d = 4.2) => x <= 0 ? 0 : 1 - exp(-d * x) * cos(f * x), rnd = (i, k = 0) => { const x = sin(i * 127.1 + k * 311.7 + 4.1) * 43758.547; return x - Math.floor(x) }
const grade = { '': ['17060D', '5E1426', 'FF6B3A', 'FFEEDD'], fall: ['0A1330', '23468F', 'FF6A3D', 'FFF1E4'], burn: ['2A0604', 'A6240E', 'FF9A2E', 'FFEBD5'], flow: ['03262A', '0D716D', '6BE5C6', 'EAFFF9'], fade: ['1E1B15', '6B5E45', 'E0CD9F', 'FBF5E5'], rush: ['2B0315', 'B01243', 'FFBE2E', 'FFF1E7'], grow: ['06200F', '28702F', 'C9EA55', 'F7FFE6'], glow: ['331700', 'B96A0C', 'FFE07A', 'FFFBEC'], spread: ['0A2318', '1D6354', 'F7AB63', 'FCF7EC'], freeze: ['05202B', '2A7086', 'B9F1FF', 'F1FCFF'], spin: ['0C1D38', '93306A', '5AE3D2', 'F6FBFF'], weave: ['270E13', '8E3342', 'F4C657', 'FFF5E5'] }
for (const k in grade) grade[k] = grade[k].map(h => [0, 2, 4].map(i => parseInt(h.slice(i, i + 2), 16)))
const air = { '': [.03, .03, .9, 1.3, 1.2, 2, .4, .5], fall: [0, -.55, 5, .7, .3, 2.2, .5, 0], burn: [.03, .5, 2.6, 1.3, 1.8, 1.6, 1, 0], flow: [.12, .02, .8, 4, 1.4, 2.4, 0, 0], fade: [.02, -.03, 1.4, 1, .8, 2, .3, 0], rush: [-1.2, .02, .5, 7, .3, 2.4, .4, 0], grow: [0, .06, 2, 1.2, 1.3, 2, .5, .2], glow: [.02, .02, 1, 1, .8, 1.5, .5, 1], spread: [.05, .05, .8, .8, 1, 2, .8, .3] }
const mix = (a, b, t) => a.map((x, i) => x + (b[i] - x) * t), css = (c, a = 1) => `rgb(${c.map(Math.round).join(' ')}/${a})`

// ---- the air
const cv = document.getElementById('air'), gl = cv.getContext('webgl', { antialias: false, alpha: false, powerPreference: 'low-power' }); let u
if (gl) {
  const sh = (t, s) => { const x = gl.createShader(t); gl.shaderSource(x, s); gl.compileShader(x); return x }, p = gl.createProgram()
  gl.attachShader(p, sh(gl.VERTEX_SHADER, 'attribute vec2 p;void main(){gl_Position=vec4(p,0.,1.);}')); gl.attachShader(p, sh(gl.FRAGMENT_SHADER, `precision highp float;uniform vec2 r;uniform vec4 a,b;uniform vec2 go;uniform float t;uniform vec3 c0,c1,c2;
float hash(vec2 p){p=fract(p*vec2(123.34,456.21));p+=dot(p,p+45.32);return fract(p.x*p.y);}
float noise(vec2 p){vec2 i=floor(p),f=fract(p);f=f*f*(3.-2.*f);return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),mix(hash(i+vec2(0,1)),hash(i+vec2(1,1)),f.x),f.y);}
float fbm(vec2 p){float v=noise(p)*.55;p=p*2.03+7.1;v+=noise(p)*.28;p=p*2.01+3.7;return v+noise(p)*.17;}
void main(){vec2 xy=vec2(gl_FragCoord.x,r.y-gl_FragCoord.y);float m=min(r.x,r.y*.9);vec2 v=(xy-.5*r)/m;vec2 q=v*a.zw*2.2+go+20.;float w=fbm(q*1.3+4.+t*.03),n=fbm(q+b.x*(w-.5));float d=length((v-vec2(0.,-.2))*vec2(.8,1.1));float pool=smoothstep(1.15,0.,d);
vec3 c=mix(c0,c1,smoothstep(.22,.95,n*.75+pool*.55));c+=c2*pow(clamp(n*1.35-.25,0.,1.),b.y*2.)*pool*.5;
if(b.w>.01){vec2 s=v-vec2(0.,-.5*r.y/m-.12);float g=atan(s.x,s.y);c+=c2*noise(vec2(g*9.+t*.05,t*.12))*noise(vec2(g*23.-t*.08,3.))*b.w*smoothstep(1.7,.1,length(s))*.5;}
if(b.z>.01)for(int k=0;k<2;k++){float f=float(k);vec2 g=v*(9.+7.*f)+go*(3.+2.*f)+f*9.;vec2 i=floor(g);vec2 o=vec2(hash(i),hash(i+7.3))*.7+.15;float s=hash(i+3.1);c+=c2*smoothstep(.07,0.,length(fract(g)-o))*step(.72,s)*(.5+.5*sin(t*3.*s+s*40.))*b.z;}
c*=1.-.5*smoothstep(.5,1.5,length((xy-.5*r)/r)*2.);c+=(hash(xy+fract(t)*61.)-.5)*.035;gl_FragColor=vec4(clamp(c,0.,1.),1.);}`))
  gl.linkProgram(p); gl.useProgram(p); gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer()); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW); const l = gl.getAttribLocation(p, 'p'); gl.enableVertexAttribArray(l); gl.vertexAttribPointer(l, 2, gl.FLOAT, false, 0, 0); u = Object.fromEntries(['r', 'a', 'b', 'go', 't', 'c0', 'c1', 'c2'].map(n => [n, gl.getUniformLocation(p, n)]))
}
const size = () => { const k = min(1, 900 / max(innerWidth, innerHeight)); cv.width = innerWidth * k; cv.height = cv.clientHeight * k; gl && gl.viewport(0, 0, cv.width, cv.height); $('.act').forEach(fit); $('canvas:not(#air)').forEach(c => { const d = min(2, devicePixelRatio); c.width = c.clientWidth * d; c.height = c.clientHeight * d }) }
let now = grade.glow.map(c => [...c]), breeze = [...air.glow], go = [0, 0]
function sky(t, dt, act) { const g = grade[act] || grade[''], a = air[act] || air[''], k = still ? 1 : 1 - exp(-dt * 3.4); now = now.map((c, i) => mix(c, g[i], k)); breeze = mix(breeze, a, k); go[0] = (go[0] + breeze[0] * dt) % 400; go[1] = (go[1] + breeze[1] * dt) % 400
  const s = document.documentElement.style;['deep', 'body', 'high', 'ink'].forEach((n, i) => { const v = css(now[i]); if (s.getPropertyValue('--' + n) !== v) s.setProperty('--' + n, v) })
  if (!gl) { cv.style.background = `radial-gradient(circle at 50% 20%,${css(now[1])},${css(now[0])} 75%)`; return }
  gl.uniform2f(u.r, cv.width, cv.height); gl.uniform4f(u.a, ...breeze.slice(0, 4)); gl.uniform4f(u.b, ...breeze.slice(4)); gl.uniform2f(u.go, ...go); gl.uniform1f(u.t, t); for (let i = 0; i < 3; i++) gl.uniform3f(u['c' + i], ...now[i].map(x => x / 255)); gl.drawArrays(gl.TRIANGLES, 0, 3) }

// ---- the iris
const cast = ['fall', 'grow', 'burn', 'flow', 'glow', 'rush', 'freeze', 'spread', 'spin', 'weave'].map(k => grade[k])
function iris(c, cx, cy, R, open, turn, glow = 1) { const x = c.getContext('2d'), hole = R * (.07 + .6 * open), tw = turn + open * 1.15, v = i => [cx + hole * cos(i * PI / 5 + tw), cy + hole * sin(i * PI / 5 + tw)], n = (p, q) => { const d = Math.hypot(q[0] - p[0], q[1] - p[1]); return [(q[0] - p[0]) / d, (q[1] - p[1]) / d] }, out = (p, d) => { const a = p[0] - cx, b = p[1] - cy, m = a * d[0] + b * d[1], t = -m + sqrt(m * m - a * a - b * b + R * R); return [p[0] + d[0] * t, p[1] + d[1] * t] }
  x.clearRect(0, 0, c.width, c.height); const h = x.createRadialGradient(cx, cy, 0, cx, cy, R * 1.5); h.addColorStop(0, `rgb(255 214 130/${.5 * glow})`); h.addColorStop(1, 'rgb(255 120 40/0)'); x.fillStyle = h; x.fillRect(0, 0, c.width, c.height)
  for (let i = 0; i < 10; i++) { const a = v(i), b = v(i + 1), p1 = out(b, n(a, b)), p0 = out(a, n(v(i - 1), a)), a1 = atan2(p1[1] - cy, p1[0] - cx), a0 = atan2(p0[1] - cy, p0[0] - cx), m = atan2(p0[1] + p1[1] - 2 * cy, p0[0] + p1[0] - 2 * cx), g = x.createLinearGradient(cx + R * cos(m), cy + R * sin(m), ...a); g.addColorStop(0, css(mix(cast[i][1], cast[i][2], .85))); g.addColorStop(1, css(cast[i][1])); x.beginPath(); x.moveTo(...a); x.lineTo(...b); x.lineTo(...p1); x.arc(cx, cy, R, a1, a0, true); x.closePath(); x.fillStyle = g; x.fill(); x.strokeStyle = 'rgb(0 0 0/.35)'; x.lineWidth = R * .012; x.stroke(); x.beginPath(); x.moveTo(...a); x.lineTo(...p0); x.strokeStyle = css(cast[i][2], .85); x.stroke() } }

// ---- the words
$('.act').forEach(e => { const w = e.textContent; e.setAttribute('aria-label', w); e.innerHTML = [...w].map(c => `<span aria-hidden="true">${c}</span>`).join(''); e.from = 1e9; e.addEventListener('pointerdown', () => { e.from = performance.now() / 1000 }) })
/** Short words grow wide, long ones narrow, until the line is full. */
function fit(e) { if (!e.classList.contains('big')) { e.style.fontStretch = '125%'; return } const room = min(e.parentElement.clientWidth - parseFloat(getComputedStyle(e.parentElement).paddingLeft) * 2, 1500), high = min(innerHeight * .34, 360); e.style.width = 'max-content'; e.style.fontSize = high + 'px'; let w = 150; for (; w > 50; w -= 5) { e.style.fontStretch = w + '%'; if (e.offsetWidth <= room) break } if (e.offsetWidth > room) e.style.fontSize = high * room / e.offsetWidth + 'px' }
const bounce = x => x <= 0 ? 0 : x < .5 ? 4 * x * x : x < .8 ? 1 - max(0, .09 - (x - .65) ** 2 * 4) * 1.6 : x < .96 ? 1 - max(0, (.0064 - (x - .88) ** 2) * 6) : 1
const pose = {
  fall(i, n, t, o) { const r = rnd(i), b = bounce((t - .35 - .5 * r) * 1.15), l = i === n - 1; o.y = -4.2 * (1 - b) + (l ? .1 * smooth((t - 1.6) * 2) : 0); o.r = (r > .5 ? 1 : -1) * 26 * (1 - b) + (l ? 9 * spring(t - 1.6, 7, 1.6) : 0) },
  burn(i, n, t, o) { const e = smooth((t - .06 * i) * 1.6); o.a = e; o.sy = 1 + .07 * sin(t * 13 + i * 2.1) * e + .25 * (1 - e); o.k = 3 * sin(t * 7 + i); o.fire = e },
  flow(i, n, t, o) { const a = .07 + .26 * exp(-t * .55); o.y = a * sin(t * 2.2 - i * .75); o.r = a * 46 * cos(t * 2.2 - i * .75); o.a = smooth(t / 1.1 - .05 * i) },
  fade(i, n, t, o) { const e = smooth((t - .7 - .1 * i) / 2.6), q = n > 1 ? i / (n - 1) : 0; o.a = smooth(t * 3) * (1 - .38 * e); o.w = 880 - 760 * e; o.sy = 1 - .2 * e * q; o.y = .1 * e * q },
  rush(i, n, t, o) { const e = spring(t - .035 * (n - i), 6, 5); o.x = -9 * (1 - e); o.k = -13 * smooth(t * 2) - 26 * clamp(1 - e, -1, 1); o.trail = min(1, .35 + abs(1 - e)) },
  spread(i, n, t, o) { const e = spring(t - .15, 4.2, 2.6), c = (n > 1 ? i / (n - 1) : .5) - .5; o.x = -c * n * .62 * (1 - e); o.y = .18 * sin(i * 2.4) * exp(-t * 1.1); o.a = smooth(t * 3); o.sx = .6 + .4 * min(1.1, e) } }
function perform(e, t) { const act = e.dataset.act, n = e.children.length; for (let i = 0; i < n; i++) { const o = { x: 0, y: 0, r: 0, k: 0, sx: 1, sy: 1, a: 1, w: 800 }; pose[act](i, n, t, o); const s = e.children[i].style; s.transform = `translate(${o.x * .72}em,${o.y * .72}em) rotate(${o.r}deg) skewX(${o.k}deg) scale(${o.sx},${o.sy})`; s.opacity = o.a; if (act === 'fade') s.fontWeight = Math.round(o.w / 20) * 20; if (o.fire !== undefined) { const f = sin(t * 9 + i * 2); s.textShadow = `0 0 ${.09 + .03 * f}em rgb(255 154 46/${.6 * o.fire}),0 -.05em ${.28 + .08 * f}em rgb(255 90 20/${.55 * o.fire})` } if (o.trail) s.textShadow = [1, 2, 3, 4].map(j => `${-.06 * j}em 0 0 rgb(255 190 46/${.26 * o.trail * (1 - j / 5)})`).join() } }

// ---- the film
const parts = $('main>section'), hero = parts[0], c1 = document.getElementById('iris'), c2 = document.getElementById('iris2'); let last = 0, t = 0, seen = null, open = .02, open2 = .05
function frame(ms) { const dt = min(.05, ms / 1000 - last); last = ms / 1000; t += dt; const vh = innerHeight; let act = '', best = -1
  for (const s of parts) { const b = s.getBoundingClientRect(), v = min(b.bottom, vh) - max(b.top, 0); if (v > best) { best = v; act = s.dataset.act; if (seen !== s && v > vh * .5) { seen = s; $('.act', s).forEach(e => e.from = last) } } if (s.classList.contains('word') && v > 0) { const p = clamp((vh * .55 - b.top) / (vh * .75)), q = clamp((b.bottom - vh * .35) / (vh * .5)); $('.say,.en,.ta,.line', s).forEach((e, i) => e.style.setProperty('--o', still ? 1 : (smooth(p * 2.6 - i * .42) * smooth(q * 1.4)).toFixed(3))) } }
  sky(t, dt, act); document.body.classList.toggle('past', scrollY > vh * 1.1)
  const hb = hero.getBoundingClientRect(); if (hb.bottom > 0) { const p = still ? 0 : clamp(-hb.top / (hb.height - vh)); open += ((t > .4 ? .55 : .02) - open) * (1 - exp(-dt * 2.2)); const d = c1.width / c1.clientWidth || 1, R = min(c1.width * .44, c1.height * .33) * (1 + p * p * 5.5); iris(c1, c1.width / 2, c1.height * (.40 + .08 * p), R, min(1, open + p * .75), -1.3 + .08 * sin(t * .35) + p * .8); c1.style.opacity = 1 - smooth((p - .72) / .28); hero.querySelector('.lead').style.cssText = `opacity:${1 - smooth(p * 2.4)};transform:translateY(${-p * 90}px)` }
  if (c2.getBoundingClientRect().top < vh) { open2 += (.78 - open2) * (1 - exp(-dt * 1.3)); iris(c2, c2.width / 2, c2.height / 2, c2.width * .46, open2, -1.3 + .08 * sin(t * .35), .7) } else open2 = .05
  $('.act').forEach(e => { const b = e.getBoundingClientRect(); if (b.bottom > -vh * .3 && b.top < vh * 1.3) perform(e, still ? 60 : e.from > last ? 0 : last - e.from) })
  if (!still || ms < 3000) requestAnimationFrame(frame) }
if (still) { addEventListener('scroll', () => requestAnimationFrame(m => frame(max(m, 3000))), { passive: true }) }

// ---- the sorted words, the pictures, the size of the download
const sorts = document.getElementById('sorts'); sorts.innerHTML = 'water candid market ephemeral garden brittle quarrel window meticulous evening lenient wistful letter havoc ripen'.split(' ').map(w => `<span>${w}</span>`).join(' ')
new IntersectionObserver(e => { if (e[0].isIntersecting) [...sorts.children].forEach((s, i) => setTimeout(() => s.className = 'k n k n k h h k n k n n k h h'.split(' ')[i], still ? 0 : 300 + i * 130)) }, { threshold: .4 }).observe(sorts)
fetch('assets/shots.json').then(r => r.json()).then(l => { document.getElementById('shots').innerHTML = l.map(s => `<img src="assets/${s.file}" alt="${s.alt}" width="540" height="1200" loading="lazy" decoding="async">`).join('') }).catch(() => document.getElementById('shots').remove())
fetch('https://api.github.com/repos/vikramma27/tenfold/releases/latest').then(r => r.ok ? r.json() : 0).then(r => { const a = r && r.assets.find(a => a.name === 'tenfold.apk'); if (a) document.getElementById('size').textContent = `Version ${r.tag_name.slice(1)}, ${Math.round(a.size / 1e6)} MB.` }).catch(() => {})
document.fonts.ready.then(() => { size(); requestAnimationFrame(frame) }); let w = innerWidth; addEventListener('resize', () => { if (innerWidth !== w || !/Mobi/.test(navigator.userAgent)) { w = innerWidth; size() } })
