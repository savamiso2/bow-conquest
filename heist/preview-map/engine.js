// ブロックのメッシュ化・光の計算・描画。Three.js（THREE）を使う。
(function (root) {
'use strict';
const M = root.BowMap, A = root.BowArt;
const { W, D, H, ids, meta, idx, get, blocks, B } = M;
const FD = [[1, 0, 0], [0, 0, 1], [-1, 0, 0], [0, 0, -1], [0, 1, 0], [0, -1, 0]]; // 東 南 西 北 上 下
const SUN = new THREE.Vector3(.16, 1, .09).normalize();
let warm, cool, sky;

/** 光の広がり。暖かい灯り・冷たい灯り・空の光を別々に持ち、色はシェーダーで付ける。 */
function light() {
  const n = W * D * H; warm = new Uint8Array(n); cool = new Uint8Array(n); sky = new Uint8Array(n);
  const spread = (f, q, dec) => { const nb = [1, -1, W, -W, W * D, -W * D]; for (let h = 0; h < q.length; h++) { const i = q[h], v = f[i] - dec; if (v <= 0) continue; const x = i % W, z = (i / W | 0) % D, y = i / (W * D) | 0;
    for (let k = 0; k < 6; k++) { if ((k === 0 && x === W - 1) || (k === 1 && x === 0) || (k === 2 && z === D - 1) || (k === 3 && z === 0) || (k === 4 && y === H - 1) || (k === 5 && y === 0)) continue; const j = i + nb[k]; if (f[j] < v && !blocks[ids[j]].opaque) { f[j] = v; q.push(j); } } } };
  const qw = [], qc = [], qs = [];
  for (let i = 0; i < n; i++) { const l = blocks[ids[i]].light; if (l) { (l[0] ? cool : warm)[i] = l[1]; (l[0] ? qc : qw).push(i); } }
  for (let z = 0; z < D; z++) for (let x = 0; x < W; x++) for (let y = H - 1; y >= 0; y--) { const i = idx(x, y, z); if (blocks[ids[i]].opaque) break; sky[i] = 30; qs.push(i); }
  spread(warm, qw, 1); spread(cool, qc, 1); spread(sky, qs, 1);
}
function sunAt(x, y, z) { // 太陽の筋に入っているか（角ごとにたどる）
  for (let t = .3; t < 44; t += .8) { const Y = y + SUN.y * t; if (Y >= H) return 1; if (blocks[get(Math.floor(x + SUN.x * t), Math.floor(Y), Math.floor(z + SUN.z * t))].opaque) return 0; } return 1;
}
class Buf {
  constructor(n) { this.n = 0; this.alloc(n); }
  alloc(n) { const o = this.pos ? this : null; const c = (T, k, old) => { const a = new T(n * k); if (old) a.set(old); return a; }; this.pos = c(Float32Array, 3, o && o.pos); this.uv = c(Uint8Array, 4, o && o.uv); this.li = c(Uint8Array, 4, o && o.li); this.inf = c(Uint8Array, 4, o && o.inf); this.cap = n; }
  v(x, y, z, u, v, layer, ao, w, c, s, sun, nor, shine, emi, flag) { if (this.n === this.cap) this.alloc(this.cap * 2); const i = this.n++; this.pos[i * 3] = x; this.pos[i * 3 + 1] = y; this.pos[i * 3 + 2] = z; const j = i * 4; this.uv[j] = u; this.uv[j + 1] = v; this.uv[j + 2] = layer; this.uv[j + 3] = ao; this.li[j] = w; this.li[j + 1] = c; this.li[j + 2] = s; this.li[j + 3] = sun; this.inf[j] = nor; this.inf[j + 1] = shine; this.inf[j + 2] = emi; this.inf[j + 3] = flag; }
  geo() { const g = new THREE.BufferGeometry(), n = this.n, q = n / 4, ix = new Uint32Array(q * 6);
    for (let i = 0; i < q; i++) { const a = i * 4, L = k => this.uv[(a + k) * 4 + 3] * 2 + this.li[(a + k) * 4] + this.li[(a + k) * 4 + 1] + this.li[(a + k) * 4 + 2]; const f = L(0) + L(2) < L(1) + L(3); ix.set(f ? [a + 1, a + 2, a + 3, a + 1, a + 3, a] : [a, a + 1, a + 2, a, a + 2, a + 3], i * 6); }
    g.setAttribute('position', new THREE.BufferAttribute(this.pos.slice(0, n * 3), 3)); g.setAttribute('aUv', new THREE.BufferAttribute(this.uv.slice(0, n * 4), 4)); g.setAttribute('aLi', new THREE.BufferAttribute(this.li.slice(0, n * 4), 4, true)); g.setAttribute('aInf', new THREE.BufferAttribute(this.inf.slice(0, n * 4), 4)); g.setIndex(new THREE.BufferAttribute(ix, 1)); g.computeBoundingSphere(); return g; }
}
// 面の4隅（外から見て反時計回り）。値は 0/1 の角
const CO = [
  [[1, 0, 1], [1, 0, 0], [1, 1, 0], [1, 1, 1]], [[0, 0, 1], [1, 0, 1], [1, 1, 1], [0, 1, 1]],
  [[0, 0, 0], [0, 0, 1], [0, 1, 1], [0, 1, 0]], [[1, 0, 0], [0, 0, 0], [0, 1, 0], [1, 1, 0]],
  [[0, 1, 1], [1, 1, 1], [1, 1, 0], [0, 1, 0]], [[0, 0, 0], [1, 0, 0], [1, 0, 1], [0, 0, 1]]];
const tmp = [0, 0, 0, 0];
function corner(X, Y, Z, d) { // 角のまわりの明るさ（面の外側4マス、dが-1なら8マス）
  let w = 0, c = 0, s = 0, n = 0, op = 0;
  const f = d >= 0 ? FD[d] : null;
  for (let a = -1; a <= 0; a++) for (let b = -1; b <= 0; b++) for (let e = -1; e <= 0; e++) {
    if (f) { if (f[0] && a !== (f[0] > 0 ? 0 : -1)) continue; if (f[1] && b !== (f[1] > 0 ? 0 : -1)) continue; if (f[2] && e !== (f[2] > 0 ? 0 : -1)) continue; }
    const x = X + a, y = Y + b, z = Z + e; if (!M.inside(x, y, z)) { if (y < H) op++; continue; }
    const i = idx(x, y, z); if (blocks[ids[i]].opaque) { op++; continue; } w += warm[i]; c += cool[i]; s += sky[i]; n++; }
  if (!n) n = 1; tmp[0] = w / n * 17; tmp[1] = c / n * 17; tmp[2] = s / n * 8.5; tmp[3] = op; return tmp;
}
const AO = [255, 205, 150, 105, 105];
const SHINE = { gold: 3, coins: 3, trim: 2, iron: 1, mosaic: 1, padA: 1, padB: 1 };
function chunk(cx, cz, S) {
  const g = new Buf(9000), wt = new Buf(64);
  for (let y = 0; y < H; y++) for (let z = cz; z < Math.min(D, cz + S); z++) for (let x = cx; x < Math.min(W, cx + S); x++) {
    const i = idx(x, y, z), id = ids[i]; if (!id) continue; const b = blocks[id];
    if (b.shape === 'liquid') { if (get(x, y + 1, z) === 0 || (!blocks[get(x, y + 1, z)].opaque && get(x, y + 1, z) !== id)) for (const c of CO[4]) { const l = corner(x + c[0], y + 1, z + c[2], 4); wt.v(x + c[0], y + .875, z + c[2], 0, 0, 0, 255, l[0], l[1], l[2], sunAt(x + c[0], y + 1, z + c[2]) * 255, 4, 0, 0, 0); } continue; }
    const natural = id === B.rock || id === B.deep || id === B.moss, roof = y > 25 && (natural || (y > 25 && (id === B.vine || id === B.chain || id === B.capA || id === B.capB || id === B.lampA || id === B.lampB) && Math.hypot(x - M.CX, z - M.CZ) > 20)) ? 1 : 0;
    const shine = SHINE[b.name] || 0, emi = b.light ? (b.shape === 'plant' ? 90 : /cap/.test(b.name) ? 90 : 255) : 0;
    if (b.shape === 'plant' || b.shape === 'vine' || b.shape === 'banner') {
      const ly = A.layer[b.tex[1]], li = i, ls = [warm[li] * 17, cool[li] * 17, sky[li] * 8.5], su = b.shape === 'plant' ? sunAt(x + .5, y + .6, z + .5) * 255 : 0;
      const quad = (p, flag) => { for (const q of [p, [p[1], p[0], p[3], p[2]]]) q.forEach((c, k) => { const u = q === p ? (k === 0 || k === 3 ? 0 : 16) : (k === 0 || k === 3 ? 16 : 0); g.v(c[0], c[1], c[2], u, c[1] > y + .5 ? 0 : 16, ly, 255, ls[0], ls[1], ls[2], su, 4, 0, emi, roof | flag); }); };
      if (b.shape === 'plant') { const o = (M.hash(x, 4, z) - .5) * .3, a = .12 + o, c = .88 + o; quad([[x + a, y, z + a], [x + c, y, z + c], [x + c, y + 1, z + c], [x + a, y + 1, z + a]], 2); quad([[x + a, y, z + c], [x + c, y, z + a], [x + c, y + 1, z + a], [x + a, y + 1, z + c]], 2); }
      else { const f = meta[i] & 3, e = .06; const at = b.shape === 'banner' ? (f + 2) % 4 : f; // つたは付いている壁の向き、旗は表の向き
        const q = at === 0 ? [[x + 1 - e, y, z + 1], [x + 1 - e, y, z], [x + 1 - e, y + 1, z], [x + 1 - e, y + 1, z + 1]] : at === 2 ? [[x + e, y, z], [x + e, y, z + 1], [x + e, y + 1, z + 1], [x + e, y + 1, z]] : at === 1 ? [[x, y, z + 1 - e], [x + 1, y, z + 1 - e], [x + 1, y + 1, z + 1 - e], [x, y + 1, z + 1 - e]] : [[x + 1, y, z + e], [x, y, z + e], [x, y + 1, z + e], [x + 1, y + 1, z + e]]; quad(q, 0); }
      continue;
    }
    if (b.opaque) {
      for (let d = 0; d < 6; d++) { const nx = x + FD[d][0], ny = y + FD[d][1], nz = z + FD[d][2]; if (ny >= H || ny < 0) continue; const nb = blocks[get(nx, ny, nz)]; if (nb.opaque) continue;
        if (roof && d === 4 && y > 30) continue;
        const ly = A.layer[b.tex[d === 4 ? 0 : d === 5 ? 2 : 1]], lit = sky[idx(nx, ny, nz)] > 8 && d !== 5;
        CO[d].forEach((c, k) => { const X = x + c[0], Y = y + c[1], Z = z + c[2], l = corner(X, Y, Z, d); g.v(X, Y, Z, k === 0 || k === 3 ? 0 : 16, k < 2 ? 16 : 0, ly, AO[l[3]], l[0], l[1], l[2], lit ? sunAt(X + FD[d][0] * .1 + (.5 - c[0]) * .1, Y + FD[d][1] * .1, Z + FD[d][2] * .1 + (.5 - c[2]) * .1) * 255 : 0, d, shine, emi, roof); }); }
      continue;
    }
    const lit = sky[i] > 8 ? sunAt(x + .5, y + 1, z + .5) * 255 : 0;
    for (const q of b.id === B.leaf ? [[0, 0, 0, 16, 16, 16]] : M.shapeBoxes(id, meta[i], x, y, z)) for (let d = 0; d < 6; d++) {
      const [x0, y0, z0, x1, y1, z1] = q, flush = [x1 === 16, z1 === 16, x0 === 0, z0 === 0, y1 === 16, y0 === 0][d];
      if (flush && blocks[get(x + FD[d][0], y + FD[d][1], z + FD[d][2])].opaque) continue;
      const ly = A.layer[b.tex[d === 4 ? 0 : d === 5 ? 2 : 1]];
      CO[d].forEach(c => { const px = c[0] ? x1 : x0, py = c[1] ? y1 : y0, pz = c[2] ? z1 : z0, l = corner(x + Math.round(px / 16), y + Math.round(py / 16), z + Math.round(pz / 16), -1);
        const u = d === 0 ? 16 - pz : d === 2 ? pz : d === 1 ? px : d === 3 ? 16 - px : px, v = d > 3 ? pz : 16 - py; g.v(x + px / 16, y + py / 16, z + pz / 16, u, v, ly, l[3] > 4 ? 190 : 245, l[0], l[1], l[2], d === 5 ? 0 : lit, d, shine, emi, roof); }); }
  }
  return [g, wt];
}

// ---- シェーダー
const common = `
uniform float uTime,uDio,uFogK;uniform vec3 uFog,uCam,uShaft;
const vec3 WARM=vec3(1.95,.98,.38),COOL=vec3(.40,1.02,1.18),SKY=vec3(.50,.62,.60),SUNC=vec3(2.3,1.75,1.02);
vec3 lit(vec4 l,vec3 n,float flick){float h=n.y*.5+.5;vec3 c=mix(vec3(.034,.062,.075),vec3(.085,.135,.145),h);
 c+=pow(l.x,1.9)*WARM*flick+pow(l.y,1.9)*COOL+pow(l.z,1.7)*SKY*(.55+.45*h);c+=l.w*SUNC*max(dot(n,vec3(.157,.983,.089)),.0);c+=uDio*vec3(.10,.105,.10)*(.6+.7*h);return c;}
vec3 fog(vec3 c,vec3 p){float d=distance(p,uCam);vec3 v=(p-uCam)/max(d,.01);float f=1.-exp(-d*uFogK);vec3 s=normalize(uShaft-uCam);float g=pow(max(dot(v,s),0.),6.);return mix(c,uFog+vec3(.13,.095,.045)*g*smoothstep(10.,70.,d),f);}`;
const NOR = `const vec3 NN[6]=vec3[6](vec3(1,0,0),vec3(0,0,1),vec3(-1,0,0),vec3(0,0,-1),vec3(0,1,0),vec3(0,-1,0));`;
const U = { uTime: { value: 0 }, uDio: { value: 0 }, uFogK: { value: .0125 }, uFog: { value: new THREE.Color(.018, .043, .052) }, uCam: { value: new THREE.Vector3() }, uShaft: { value: new THREE.Vector3(87.5, 26, 55.5) }, uTex: { value: null }, uPad: { value: [new THREE.Vector4(), new THREE.Vector4()] } };
const mat = (o) => new THREE.ShaderMaterial(Object.assign({ glslVersion: THREE.GLSL3, uniforms: U }, o));
const blockMat = () => mat({
  vertexShader: common + NOR + `in vec4 aUv,aLi,aInf;out vec3 vP,vUv;out vec4 vL;out float vAo;flat out vec3 vN;flat out vec2 vS;
void main(){vP=position;vN=NN[int(aInf.x+.5)];vUv=vec3(aUv.xy/16.,aUv.z);vAo=aUv.w/255.;vL=aLi;vS=vec2(aInf.y,aInf.z/255.);vec3 p=position;int fl=int(aInf.w+.5);
if(fl>=2){float t=(1.-vUv.y);p.xz+=t*vec2(sin(uTime*1.3+p.x*.7+p.z*.3),cos(uTime*1.1+p.z*.6))*.06;}
gl_Position=projectionMatrix*viewMatrix*vec4(p,1.);if(uDio>.5&&(fl&1)==1)gl_Position=vec4(2.,2.,2.,1.);}`,
  fragmentShader: `uniform mediump sampler2DArray uTex;` + common + `in vec3 vP,vUv;in vec4 vL;in float vAo;flat in vec3 vN;flat in vec2 vS;out vec4 o;
void main(){vec4 t=texture(uTex,vec3(vUv.xy,floor(vUv.z+.5)));if(t.a<.5)discard;vec3 a=pow(t.rgb,vec3(2.2));
vec3 q=floor(vP*.25);float fl=.93+.07*sin(uTime*7.+q.x*3.1+q.z*5.3)*sin(uTime*4.3+q.z*2.7);
float side=vN.y>.5?1.:vN.y<-.5?.62:abs(vN.x)>.5?.80:.88;vec3 L=lit(vL,vN,fl)*vAo*side;vec3 c=a*L;
if(vS.x>.5){vec3 v=normalize(uCam-vP);float f=pow(1.-max(dot(v,vN),0.),3.);vec3 h=normalize(v+vec3(.157,.983,.089));float s=pow(max(dot(h,vN),0.),40.)*vL.w*6.;float gl=step(.93,fract(sin(dot(floor(vP*16.)+floor(uTime*1.5+vP.x),vec3(12.9,78.2,37.7)))*43758.5));c+=a*(f*1.4*L+s+gl*vS.x*.55*(L+.15)*step(1.5,vS.x));}
c+=a*vS.y*(vS.y>.9?2.6:1.5)*fl*step(.18,dot(a,vec3(.4,.4,.2)));
o=vec4(fog(c,vP),1.);}`, side: THREE.FrontSide });
const waterMat = () => mat({ transparent: true, depthWrite: false,
  vertexShader: common + `in vec4 aLi;out vec3 vP;out vec4 vL;void main(){vL=aLi;vP=position;vP.y+=sin(uTime*1.2+position.x*.5+position.z*.35)*.035-.02;gl_Position=projectionMatrix*viewMatrix*vec4(vP,1.);}`,
  fragmentShader: common + `in vec3 vP;in vec4 vL;out vec4 o;float h(vec2 p){return fract(sin(dot(p,vec2(41.3,289.1)))*43758.5);}
float n(vec2 p){vec2 i=floor(p),f=fract(p);f=f*f*(3.-2.*f);return mix(mix(h(i),h(i+vec2(1,0)),f.x),mix(h(i+vec2(0,1)),h(i+vec2(1,1)),f.x),f.y);}
void main(){vec2 p=floor(vP.xz*16.)/16.;float a=n(p*.9+uTime*vec2(.25,.18)),b=n(p*1.7-uTime*vec2(.2,.31)),r=abs(a-b);float line=smoothstep(.10,.0,r);
vec3 v=normalize(uCam-vP);float fr=.06+.94*pow(1.-max(v.y,0.),4.);vec3 L=lit(vL,vec3(0,1,0),1.);
vec3 deep=vec3(.012,.085,.10),sh=vec3(.10,.42,.42);vec3 c=mix(deep,sh,.25+.5*a)*L*1.3;c+=line*vec3(.35,.75,.68)*L*.55;
float sp=step(.955,n(p*5.+uTime*.8))*line;c+=sp*(L*1.6);c=mix(c,L*.35*vec3(.7,1.,1.)+uFog,fr*.55);
o=vec4(fog(c,vP),mix(.74,.94,fr));}` });
const beamMat = () => mat({ transparent: true, depthWrite: false, side: THREE.DoubleSide, blending: THREE.AdditiveBlending,
  vertexShader: `out vec3 vN,vV;out vec2 vU;out vec3 vP;uniform vec3 uCam;void main(){vec4 w=modelMatrix*vec4(position,1.);vP=w.xyz;vN=normalize(mat3(modelMatrix)*normal);vV=normalize(uCam-w.xyz);vU=uv;gl_Position=projectionMatrix*viewMatrix*w;}`,
  fragmentShader: `uniform float uTime,uDio;in vec3 vN,vV,vP;in vec2 vU;out vec4 o;void main(){float f=pow(abs(dot(vN,vV)),1.8);float a=vU.x*6.2832;float s=.62+.2*sin(a*7.+uTime*.13)+.18*sin(a*17.-uTime*.21)*sin(a*3.);float e=smoothstep(0.,.35,vU.y)*smoothstep(1.,.93,vU.y);o=vec4(vec3(1.,.80,.47)*f*s*e*mix(.15,.10*smoothstep(40.,24.,vP.y),uDio),1.);}` });
const padMat = () => mat({ transparent: true, depthWrite: false, side: THREE.DoubleSide, blending: THREE.AdditiveBlending, uniforms: Object.assign({ uCol: { value: new THREE.Color() }, uOn: { value: 1 } }, U),
  vertexShader: `out vec2 vU;void main(){vU=uv;gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.);}`,
  fragmentShader: `uniform float uTime,uOn;uniform vec3 uCol;in vec2 vU;out vec4 o;void main(){float s=step(.55,fract(vU.x*16.))*.35+.4;float r=smoothstep(.06,.0,abs(fract(vU.y*2.5-uTime*.35)-.5)-.02);o=vec4(uCol*(pow(1.-vU.y,2.2)*(s+r*.9))*uOn*.55,1.);}` });
const fallMat = () => mat({ transparent: true, depthWrite: false, side: THREE.DoubleSide,
  vertexShader: common + `out vec2 vU;out vec3 vP;void main(){vU=uv;vec4 w=modelMatrix*vec4(position,1.);vP=w.xyz;gl_Position=projectionMatrix*viewMatrix*w;}`,
  fragmentShader: common + `in vec2 vU;in vec3 vP;out vec4 o;float h(vec2 p){return fract(sin(dot(p,vec2(41.3,289.1)))*43758.5);}void main(){vec2 p=floor(vU*vec2(144.,384.));float c=h(vec2(p.x,1.));float y=p.y/384.+uTime*(.35+.25*c);float a=h(vec2(floor(p.x/3.),floor(y*26.+c*9.)));float e=smoothstep(.0,.1,vU.x)*smoothstep(1.,.9,vU.x);float foam=smoothstep(.16,.0,vU.y);vec3 k=mix(vec3(.06,.22,.24),vec3(.42,.66,.64),a*a)+foam*.4;o=vec4(fog(k*.8,vP),e*(.45+.5*a+foam));}` });
const modelMat = tex => mat({ uniforms: Object.assign({ uMap: { value: tex }, uL: { value: new THREE.Vector4(0, 0, .3, 0) }, uHi: { value: 0 }, uHurt: { value: 0 } }, U), 
  vertexShader: `out vec3 vP,vN;out vec2 vU;void main(){vU=uv;vec4 w=modelMatrix*vec4(position,1.);vP=w.xyz;vN=normalize(mat3(modelMatrix)*normal);gl_Position=projectionMatrix*viewMatrix*w;}`,
  fragmentShader: common + `uniform sampler2D uMap;uniform vec4 uL;uniform float uHi,uHurt;in vec3 vP,vN;in vec2 vU;out vec4 o;void main(){vec4 t=texture(uMap,vU);if(t.a<.4)discard;vec3 a=pow(t.rgb,vec3(2.2)),n=normalize(vN);float s=n.y>.5?1.:n.y<-.5?.6:mix(.78,.92,abs(n.z));vec3 L=lit(uL,n,1.)*s+.05;vec3 v=normalize(uCam-vP);float f=pow(1.-max(dot(v,n),0.),3.);vec3 c=a*L*(1.+f*.8)+uHi*(f*.8+.05)*vec3(1.,.72,.3)+uHurt*vec3(.9,.12,.05);o=vec4(fog(c,vP),1.);}` });
const glowMat = () => mat({ transparent: true, depthWrite: false, blending: THREE.AdditiveBlending,
  vertexShader: `uniform float uTime,uDio;uniform vec3 uCam;in vec4 aCol;out vec3 vC;void main(){float d=distance(position,uCam);vC=aCol.rgb*(.9+.1*sin(uTime*6.+position.x*5.+position.z))*mix(smoothstep(110.,30.,d),1.,uDio);gl_Position=projectionMatrix*viewMatrix*vec4(position,1.);gl_PointSize=min(aCol.a*projectionMatrix[1][1]*900./max(gl_Position.w,.5),420.);if(uDio>.5&&position.y>25.)gl_Position=vec4(2.,2.,2.,1.);}`,
  fragmentShader: `in vec3 vC;out vec4 o;void main(){float d=length(gl_PointCoord-.5)*2.;float a=pow(max(1.-d,0.),2.6);o=vec4(vC*a*.42,1.);}` });
const dustMat = () => mat({ transparent: true, depthWrite: false, blending: THREE.AdditiveBlending,
  vertexShader: `uniform float uTime,uDio;uniform vec3 uCam;out float vA;void main(){vec3 p=position;p+=vec3(sin(uTime*.2+p.y),uTime*.14,cos(uTime*.17+p.x))*1.;p=mod(p-uCam+20.,40.)-20.+uCam;float d=distance(p,uCam);float sh=smoothstep(11.,6.,length(p.xz-vec2(87.5,55.5)-(p.y-26.)*vec2(.16,.09)));vA=smoothstep(20.,9.,d)*smoothstep(.5,2.5,d)*(.16+sh*1.5)*(1.-uDio);gl_Position=projectionMatrix*viewMatrix*vec4(p,1.);gl_PointSize=clamp(34./gl_Position.w,1.5,9.);}`,
  fragmentShader: `in float vA;out vec4 o;void main(){float d=length(gl_PointCoord-.5)*2.;o=vec4(vec3(1.,.82,.52)*max(1.-d,0.)*vA*.55,1.);}` });

/** Blockbench のモデルを1つの形にまとめる。 */
function modelGeo(t) {
  const P = [], N = [], T = [], I = [], key = ['e', 's', 'w', 'n', 'u', 'd'], v = new THREE.Vector3(), nn = new THREE.Vector3();
  let mn = [99, 99, 99], mx = [-99, -99, -99];
  for (const [f, to, faces, rot] of t.el) for (let d = 0; d < 6; d++) { const uv = faces[key[d]]; if (!uv) continue; const b0 = P.length / 3, turn = (uv[4] || 0) / 90;
    CO[d].forEach((c, k) => { v.set(c[0] ? to[0] : f[0], c[1] ? to[1] : f[1], c[2] ? to[2] : f[2]); nn.set(...FD[d]); if (rot) { const ax = new THREE.Vector3(rot[1] === 'x' ? 1 : 0, rot[1] === 'y' ? 1 : 0, rot[1] === 'z' ? 1 : 0), o = new THREE.Vector3(...rot[2]), an = rot[0] * Math.PI / 180; v.sub(o).applyAxisAngle(ax, an).add(o); nn.applyAxisAngle(ax, an); }
      v.divideScalar(16); [v.x, v.y, v.z].forEach((q, i) => { mn[i] = Math.min(mn[i], q); mx[i] = Math.max(mx[i], q); }); P.push(v.x, v.y, v.z); N.push(nn.x, nn.y, nn.z); const kk = (k + turn) % 4; T.push((kk === 0 || kk === 3 ? uv[0] : uv[2]) / 16, 1 - (kk < 2 ? uv[3] : uv[1]) / 16); });
    I.push(b0, b0 + 1, b0 + 2, b0, b0 + 2, b0 + 3); }
  for (let i = 0; i < P.length; i += 3) for (let k = 0; k < 3; k++) P[i + k] -= (mn[k] + mx[k]) / 2;
  const g = new THREE.BufferGeometry(); g.setAttribute('position', new THREE.Float32BufferAttribute(P, 3)); g.setAttribute('normal', new THREE.Float32BufferAttribute(N, 3)); g.setAttribute('uv', new THREE.Float32BufferAttribute(T, 2)); g.setIndex(I); return g;
}
function lightAt(x, y, z, out) { x = Math.floor(x); y = Math.floor(y); z = Math.floor(z); if (!M.inside(x, y, z)) return out.set(0, 0, 0, 0); let i = idx(x, y, z); if (blocks[ids[i]].opaque && y + 1 < H) i += W * D; return out.set(warm[i] / 15, cool[i] / 15, sky[i] / 30, sky[i] > 8 ? sunAt(x + .5, y + .5, z + .5) : 0); }

/** 仕上げ: 明るい所のにじみ、階調、周辺減光。 */
class Post {
  constructor(r) { this.r = r; this.cam = new THREE.OrthographicCamera(-1, 1, 1, -1, 0, 1); this.sc = new THREE.Scene(); this.q = new THREE.Mesh(new THREE.PlaneGeometry(2, 2), null); this.q.frustumCulled = false; this.sc.add(this.q);
    const vs = `out vec2 u;void main(){u=uv;gl_Position=vec4(position.xy,0.,1.);}`, mk = (fs, un) => new THREE.ShaderMaterial({ glslVersion: THREE.GLSL3, vertexShader: vs, fragmentShader: `in vec2 u;out vec4 o;` + fs, uniforms: un, depthTest: false, depthWrite: false });
    this.down = mk(`uniform sampler2D t;uniform vec2 p;uniform float k;void main(){vec3 c=texture(t,u+p*vec2(-1,-1)).rgb+texture(t,u+p*vec2(1,-1)).rgb+texture(t,u+p*vec2(-1,1)).rgb+texture(t,u+p*vec2(1,1)).rgb;c=min(c*.25,vec3(12.));float l=max(c.r,max(c.g,c.b));o=vec4(c*mix(1.,smoothstep(.9,2.6,l),k),1.);}`, { t: { value: null }, p: { value: new THREE.Vector2() }, k: { value: 1 } });
    this.blur = mk(`uniform sampler2D t;uniform vec2 p;void main(){vec3 c=texture(t,u).rgb*.227;c+=(texture(t,u+p*1.385).rgb+texture(t,u-p*1.385).rgb)*.316+(texture(t,u+p*3.231).rgb+texture(t,u-p*3.231).rgb)*.0703;o=vec4(c,1.);}`, { t: { value: null }, p: { value: new THREE.Vector2() } });
    this.fin = mk(`uniform sampler2D t,b1,b2;uniform float bloom,time,wet,dead,flash;vec3 aces(vec3 x){return clamp((x*(2.51*x+.03))/(x*(2.43*x+.59)+.14),0.,1.);}
void main(){vec2 q=u;if(wet>.5)q+=vec2(sin(u.y*22.+time*2.),cos(u.x*18.+time*1.7))*.0035;vec3 c=texture(t,q).rgb;c+=(texture(b1,q).rgb*.30+texture(b2,q).rgb*.42)*bloom;if(wet>.5)c=mix(c*vec3(.35,.85,.95),vec3(.01,.09,.10),.35);c*=1.32;c=aces(c);c=pow(c,vec3(1./2.2));
float l=dot(c,vec3(.3,.59,.11));c=mix(vec3(l),c,1.12);c=mix(c,vec3(l)*vec3(.62,.74,.80),dead);vec2 v=u-.5;c*=1.-dot(v,v)*(.62+dead*.9);c+=flash;c+=(fract(sin(dot(gl_FragCoord.xy,vec2(12.9,78.2)))*43758.5)-.5)/255.*1.5;o=vec4(c,1.);}`, { t: { value: null }, b1: { value: null }, b2: { value: null }, bloom: { value: 1 }, time: { value: 0 }, wet: { value: 0 }, dead: { value: 0 }, flash: { value: 0 } });
  }
  size(w, h, aa) { [this.main, ...(this.rt || [])].forEach(r => r && r.dispose()); const o = { type: THREE.HalfFloatType, minFilter: THREE.LinearFilter, magFilter: THREE.LinearFilter }; this.main = new THREE.WebGLRenderTarget(w, h, Object.assign({ samples: aa }, o)); const s = (k) => new THREE.WebGLRenderTarget(Math.max(1, w / k | 0), Math.max(1, h / k | 0), Object.assign({ depthBuffer: false }, o)); this.rt = [s(4), s(4), s(16), s(16)]; }
  pass(m, to) { this.q.material = m; this.r.setRenderTarget(to); this.r.render(this.sc, this.cam); }
  finish(bloom) { const [a, b, c, d] = this.rt, un = this.down.uniforms, bu = this.blur.uniforms, f = this.fin.uniforms;
    if (bloom) { un.t.value = this.main.texture; un.p.value.set(1 / this.main.width, 1 / this.main.height); un.k.value = 1; this.pass(this.down, a); const bl = (x, y) => { bu.t.value = x.texture; bu.p.value.set(1 / x.width, 0); this.pass(this.blur, y); bu.t.value = y.texture; bu.p.value.set(0, 1 / x.height); this.pass(this.blur, x); }; bl(a, b); un.t.value = a.texture; un.p.value.set(1 / a.width, 1 / a.height); un.k.value = 0; this.pass(this.down, c); bl(c, d); bl(c, d); }
    f.t.value = this.main.texture; f.b1.value = a.texture; f.b2.value = c.texture; f.bloom.value = bloom ? 1 : 0; f.time.value = U.uTime.value; this.pass(this.fin, null); }
}
async function world(scene, onProgress) {
  const pause = () => new Promise(r => setTimeout(r));
  light(); onProgress(.62); await pause();
  const art = A.buildAll(), tx = new THREE.DataArrayTexture(art.data, 16, 16, art.count); tx.format = THREE.RGBAFormat; tx.magFilter = THREE.NearestFilter; tx.minFilter = THREE.NearestMipmapLinearFilter; tx.generateMipmaps = true; tx.wrapS = tx.wrapT = THREE.ClampToEdgeWrapping; tx.needsUpdate = true; U.uTex.value = tx;
  const bm = blockMat(), wm = waterMat(), S = 16; let faces = 0, k = 0; const total = Math.ceil(W / S) * Math.ceil(D / S);
  for (let cz = 0; cz < D; cz += S) for (let cx = 0; cx < W; cx += S) { const [g, wt] = chunk(cx, cz, S); if (g.n) { scene.add(new THREE.Mesh(g.geo(), bm)); faces += g.n / 4; } if (wt.n) { const m = new THREE.Mesh(wt.geo(), wm); m.renderOrder = 1; scene.add(m); } if (++k % 6 === 0) { onProgress(.62 + .36 * k / total); await pause(); } }
  const gp = [], gc = []; for (let y = 0; y < H; y++) for (let z = 0; z < D; z++) for (let x = 0; x < W; x++) { const b = blocks[get(x, y, z)]; if (!b.light || b.shape === 'plant' || (/cap/.test(b.name) && (x + z + y) % 3)) continue; const lamp = b.shape === 'lantern'; gp.push(x + .5, y + (lamp ? .3 : .5), z + .5); const c = b.light[0] ? [.25, .95, 1] : [1, .52, .18], s = lamp ? 2.2 : /fire/.test(b.name) ? 3 : 1.6; gc.push(c[0], c[1], c[2], s); }
  const gg = new THREE.BufferGeometry(); gg.setAttribute('position', new THREE.Float32BufferAttribute(gp, 3)); gg.setAttribute('aCol', new THREE.Float32BufferAttribute(gc, 4)); const glow = new THREE.Points(gg, glowMat()); glow.frustumCulled = false; glow.renderOrder = 3; scene.add(glow);
  const dg = new THREE.BufferGeometry(), dp = []; for (let i = 0; i < 700; i++) dp.push(M.hash(i, 1, 1) * 40, M.hash(i, 2, 1) * 40, M.hash(i, 3, 1) * 40); dg.setAttribute('position', new THREE.Float32BufferAttribute(dp, 3)); const dust = new THREE.Points(dg, dustMat()); dust.frustumCulled = false; dust.renderOrder = 4; scene.add(dust);
  const bmM = beamMat(); for (const [x, z, r, y0] of M.shafts) for (const s of [1, .6]) { const y1 = 47, h = y1 - y0, g = new THREE.CylinderGeometry(r * s, r * s * 1.12, h, 40, 1, true); g.translate(0, h / 2, 0); const m = new THREE.Mesh(g, bmM), mx = new THREE.Matrix4().makeShear(0, 0, SUN.x, SUN.z, 0, 0); m.matrixAutoUpdate = false; m.matrix.set(1, SUN.x / SUN.y, 0, x - SUN.x / SUN.y * (y1 - y0) , 0, 1, 0, y0, 0, SUN.z / SUN.y, 1, z - SUN.z / SUN.y * (y1 - y0), 0, 0, 0, 1); m.renderOrder = 2; scene.add(m); }
  const fm = fallMat(); for (const f of M.falls) for (const o of [0, .5]) { const m = new THREE.Mesh(new THREE.PlaneGeometry(f.w, f.y1 - f.y0), fm); m.position.set(f.x, (f.y0 + f.y1) / 2, f.z + (f.z < 50 ? o : -o)); m.renderOrder = 2; scene.add(m); }
  return { faces, art };
}
root.BowEngine = { U, SUN, world, Post, modelGeo, modelMat, padMat, lightAt, sunAt, mat, common };
})(window);
