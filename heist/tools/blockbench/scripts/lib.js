/*
 lib.js - 部品(直方体)の組み立て、テクスチャの自動描き込み、ちらつき検査、アトラス詰め
 何をするか: Model に部品を足して build() すると、<名前>.spec.json を書き出す(loader.js が Blockbench に読み込む中間ファイル)。
   隠れた面を消す / 陰影・縁・ハイライト・汚れを1ドットずつ描く / 同じ平面に重なった面(ちらつき)を見つけて少し縮める / 32・64・128 のアトラスに詰める
 使い方: const {Model}=require('./lib.js'); ふつうは kit.js の run() 経由で使う
 出力先: 環境変数 BBTOOLS_OUT のフォルダ。なければ 実行した場所/bb-work
 座標: 1px=1/16ブロック、中心は x=8,z=8、底は y=0、正面は北(-z)

 new Model(名前)
  .group='名前'                 以後の部品が入るグループ
  .box(名前,[x0,y0,z0],[x1,y1,z1],素材,{r:[軸,角度,[原点x,y,z]], tex:[幅,高さ,奥行きドット]})  角度は ±22.5 / ±45 だけ
  .sym(名前,from,to,素材,r)     x=8 で左右対称に2個。+x 側を書く
  .disc(名前,直径,y0,y1,素材,{n:8|16,cx,cz})  縦向きの多角柱(丸い胴・台座)
  .ring(名前,軸,外半径,内半径,a0,a1,[中心],素材,{n,arc:角度=>真偽})  輪・アーチ・円盤(内半径0)
  .paint=c=>{}                  1ドットごとに呼ばれる。c.lv(0暗い-4明るい)・c.m(素材)・c.col(色を直接)を書き換える
      c に入るもの: e(部品) p(ワールド座標) N(向き) fn(面) i,j(面の中のドット) w,h r,r2(位置で決まる乱数0-1) edge(縁か)
  .lift={素材:+明るさ} .noise(ざらつき) .dirt(汚れの色) .dirtTop(汚れの高さ) .max=[幅,高さ,奥行き](超えると TOO BIG) .display
  .build()                      1行目に 要素数/回転数/アトラス、2行目に 実寸と 1px 未満の部品(thin) を表示
 素材を増やす: RAMPS に [最暗,暗,中,明,ハイライト] の5色を足す
*/
const fs=require('fs'),zlib=require('zlib');
const hex=h=>[1,3,5].map(i=>parseInt(h.substr(i,2),16));
const hash=(...a)=>{let h=2166136261;for(const v of a){h^=Math.round(v*4)+1013;h=Math.imul(h,16777619);h^=h>>>13;h=Math.imul(h,0x5bd1e995);}h^=h>>>15;return (h>>>0)/4294967296;};
const RAMPS={ // dark..highlight, 5 steps
 clay:['#5a2420','#84382a','#b0532f','#cf7443','#eda46c'],
 black:['#120d14','#1d1519','#2c2023','#40302e','#5d463e'],
 marble:['#77788a','#a3a5b1','#cbccd2','#e6e5e3','#fffdf6'],
 hair:['#6b6c80','#9294a4','#bcbdc7','#dcdbdc','#f7f5ef'],
 stone:['#5c5e6c','#83858f','#aaabb0','#c9c8c6','#e6e3db'],
 wood:['#2e1a17','#4b2c1e','#6d4327','#8c5c33','#b18046'],
 wood2:['#281613','#40251b','#5e3922','#7a4e2c','#9c6c3b'],
 iron:['#1f222c','#343945','#4f5661','#717a83','#a7b0b2'],
 gold:['#5b3014','#8f5a1b','#c98f28','#efc447','#fff0a0'],
 gem:['#2a1150','#4a1f86','#7434bd','#a35be0','#dba4ff'],
 canvas:['#3b2f28','#57473a','#76624e','#957f65','#b59f80'],
 bronze:['#2b1a12','#553219','#875526','#b98238','#ecc26a'],
 bone:['#5a4a3c','#8c7759','#bfa984','#e0d0aa','#f8efd2'],
 velvet:['#3a0a1a','#651226','#971d30','#c2383d','#e8705c'],
 ebony:['#170f14','#291a1e','#42292a','#614038','#8d6450'],
 steel:['#272d3d','#465067','#707e94','#a0afbd','#e3edf0'],
 leather:['#22140f','#3c2318','#5e3822','#805232','#a97a4e'],
 teal:['#0c3138','#125058','#1b7f7e','#39b3a2','#a0f0d4'],
 lapis:['#121a48','#1c2f78','#2a4cab','#4a78d2','#9cc0f2'],
 cloth:['#7b6a5c','#a89680','#d0c1a6','#e9dfc6','#fdf8e6'],
 robe:['#26345a','#3a5284','#5a7cb0','#8eacd0','#d2e2ee'],
 sea:['#122c50','#1b4a78','#2a6e9e','#4695b8','#92cfd8'],
 land:['#2c3d1c','#476028','#6b8637','#99a94c','#cdcf80'],
 paint:['#12211f','#1d3a35','#2c5449','#43725f','#719a80'],
 scale:['#0e2420','#173e2f','#256044','#419060','#94cf8a'],
 glow:['#a8321c','#dd5a1e','#ff9130','#ffc85a','#fff3b8'],
 suit:['#38200f','#623c17','#94611d','#c48c2c','#eec65c'],
 pale:['#a8782c','#d2a548','#f0d078','#fdeba6','#fffbe0'],
 ruby:['#3e0a16','#74121f','#b0202a','#dc4a3c','#ff9c80'],
 pearl:['#8f8a86','#bfbab2','#dedad0','#f3f0e8','#ffffff'],
 onyx:['#08070c','#0f0d15','#191622','#2e2a3c','#6d6788'],
 dark:['#0c0709','#130b0d','#1c1012','#261618','#33201f'],
};
for(const k in RAMPS)RAMPS[k]=RAMPS[k].map(hex);
const mix=(a,b,t)=>a.map((v,i)=>Math.round(v+(b[i]-v)*t));
const rotv=(p,ax,deg)=>{const a=deg*Math.PI/180,c=Math.cos(a),s=Math.sin(a),[x,y,z]=p;
 return ax==='x'?[x,y*c-z*s,y*s+z*c]:ax==='y'?[x*c+z*s,y,-x*s+z*c]:[x*c-y*s,x*s+y*c,z];};
const FACES={north:[0,0,-1],south:[0,0,1],west:[-1,0,0],east:[1,0,0],up:[0,1,0],down:[0,-1,0]};
class Model{
 constructor(name){this.name=name;this.els=[];this.paint=null;this.dirt=hex('#4a3b2c');this.dirtTop=3;this.group='main';}
 box(name,f,t,m,o={}){this.els.push({name,f,t,m,g:this.group,r:o.r||null,o});return this;}
 sym(n,f,t,m,r){this.box(n+'_l',f,t,m,{r});return this.box(n+'_r',[16-t[0],f[1],f[2]],[16-f[0],t[1],t[2]],m,{r:r?[r[0],r[0]==='x'?r[1]:-r[1],[16-r[2][0],r[2][1],r[2][2]]]:null});}
 // segments of a loop / solid polygon in the plane normal to ax. in=inner radius (0 = solid)
 ring(n,ax,R,inn,a0,a1,c,m,o={}){const N=o.n||16,s=R*Math.tan(Math.PI/N),I={z:[0,1,2],x:[1,2,0],y:[2,0,1]}[ax];let i=0;
  for(let k=0;k<N;k++){const th=k*360/N;if(o.arc&&!o.arc(th))continue;const q=Math.round((th-.01)/90),rot=th-q*90,e=(o.e??.012)*(i%8);i++;
   let b=[[inn,-s],[R,s]];for(let z=0;z<q%4;z++){b=b.map(([u,v])=>[-v,u]);}
   const f=[],t=[],or=[];const put=(ax2,lo,hi,cc)=>{f[ax2]=cc+Math.min(lo,hi);t[ax2]=cc+Math.max(lo,hi);or[ax2]=cc;};
   put(I[0],b[0][0],b[1][0],c[I[0]]);put(I[1],b[0][1],b[1][1],c[I[1]]);f[I[2]]=a0+e;t[I[2]]=a1-e;or[I[2]]=(a0+a1)/2;
   this.box(n+i,f,t,m,{r:Math.abs(rot)>1?[ax,rot,or]:null});}
  return this;}
 // regular polygon prism around y: n=8 or 16
 disc(name,D,y0,y1,m,o={}){const n=o.n||8,s=D*Math.tan(Math.PI/n),cx=o.cx??8,cz=o.cz??8,e=o.e??0.012;let i=0;
  const A=n===8?[0,45]:[0,22.5,45,-22.5];
  for(const a of A)for(const sw of[0,1]){const dx=(sw?D:s)/2,dz=(sw?s:D)/2,k=e*i++;
   this.box(name+i,[cx-dx,y0+k,cz-dz],[cx+dx,y1-k,cz+dz],m,{...o,r:a?['y',a,[cx,y0,cz]]:null,disc:1});}
  return this;}
 toWorld(e,p){if(!e.r)return p;const[ax,a,o]=e.r;const q=rotv(p.map((v,i)=>v-o[i]),ax,a);return q.map((v,i)=>v+o[i]);}
 inside(p,skip){for(const e of this.els){if(e===skip)continue;let q=p;if(e.r){const[ax,a,o]=e.r;q=rotv(p.map((v,i)=>v-o[i]),ax,-a).map((v,i)=>v+o[i]);}
  if(q.every((v,i)=>v>e.f[i]+1e-4&&v<e.t[i]-1e-4))return true;}return false;}
 build(){
  const tiles=new Map();const out=[];let culled=0;
  for(const e of this.els){
   const faces={};
   for(const fn in FACES){
    const[f,t]=[e.f,e.t],n=FACES[fn];
    const sz=fn==='up'||fn==='down'?[t[0]-f[0],t[2]-f[2]]:fn==='north'||fn==='south'?[t[0]-f[0],t[1]-f[1]]:[t[2]-f[2],t[1]-f[1]];
    let w=Math.max(1,Math.round(sz[0]-.05)),h=Math.max(1,Math.round(sz[1]-.05));if(e.o.tex){const[a,b,q]=e.o.tex;[w,h]=fn==='up'||fn==='down'?[a,q]:fn==='north'||fn==='south'?[a,b]:[q,b];}
    const N=e.r?rotv(n,e.r[0],e.r[1]):n;
    const L=(i,j)=>{const a=(i+.5)/w,b=(j+.5)/h,l=(k,q)=>f[k]+(t[k]-f[k])*q;
     return fn==='north'?[l(0,1-a),l(1,1-b),f[2]]:fn==='south'?[l(0,a),l(1,1-b),t[2]]:fn==='west'?[f[0],l(1,1-b),l(2,a)]:fn==='east'?[t[0],l(1,1-b),l(2,1-a)]:fn==='up'?[l(0,a),t[1],l(2,b)]:[l(0,a),f[1],l(2,1-b)];};
    let vis=0;const px=[];
    // visibility on a finer grid so slivers are kept
    for(let j=0;j<h*3;j++)for(let i=0;i<w*3;i++){const p=this.toWorld(e,L((i+.5)/3-.5,(j+.5)/3-.5));if(!this.inside(p.map((v,k)=>v+N[k]*.07),e))vis++;}
    if(vis<=(w*h*9)*0.02){culled++;continue;}
    const tanU=[0,1,2].map(k=>L(1,0)[k]-L(0,0)[k]),nU=Math.hypot(...tanU)||1,tanV=[0,1,2].map(k=>L(0,1)[k]-L(0,0)[k]),nV=Math.hypot(...tanV)||1;
    const rt=v=>e.r?rotv(v,e.r[0],e.r[1]):v;const U=rt(tanU.map(v=>v/nU)),V=rt(tanV.map(v=>v/nV));
    const open=(p,d)=>!this.inside(p.map((v,k)=>v-N[k]*.15+d[k]),e); // is there air past this edge?
    for(let j=0;j<h;j++)for(let i=0;i<w;i++){
     const p=this.toWorld(e,L(i,j));
     let lv=2+(N[1]>.5?.7:N[1]<-.5?-1.2:0)+(N[0]*.35-N[2]*.15)*.6;
     const eu=sz[0]/w*.75,ev=sz[1]/h*.75;
     const top=j===0&&fn!=='down'&&open(p,V.map(v=>-v*ev)),bot=j===h-1&&open(p,V.map(v=>v*ev));
     const lf=i===0&&open(p,U.map(v=>-v*eu)),rg=i===w-1&&open(p,U.map(v=>v*eu));
     if(top)lv+=1.1; if(fn==='up'){if(lf||rg||bot)lv+=.5;}
     else{if(bot&&h>1)lv-=h>2?1.2:.6; if((lf||rg)&&w>2&&!top)lv-=1;}
     let ao=0;for(const d of[[0,0],[1,0],[-1,0],[0,1],[0,-1]]){const q=p.map((v,k)=>v+N[k]*.8+U[k]*d[0]*.9+V[k]*d[1]*.9);if(this.inside(q,e))ao++;}
     lv-=Math.min(1.6,ao*.45);
     const r=hash(...p),r2=hash(p[2]*3,p[0]*7,p[1]*5);
     lv+=(r-.5)*(this.noise??.4)+((this.lift||{})[e.m]||0); 
     let ctx={p,N,fn,i,j,w,h,e,lv,r,r2,m:e.m,edge:top||bot||lf||rg,col:null,dirt:1};
     if(this.paint)this.paint(ctx);
     let c=ctx.col;
     if(!c){const R=RAMPS[ctx.m];c=R[Math.max(0,Math.min(4,Math.round(ctx.lv)))];
      const dt=this.dirtTop;if(ctx.dirt&&p[1]<dt&&N[1]<.5){const k=(1-p[1]/dt);if(r2<k*.85)c=mix(c,this.dirt,.28+.3*k*r2);}}
     px.push(c);
    }
    const key=w+'x'+h+':'+px.map(c=>c.join()).join(';');
    if(!tiles.has(key))tiles.set(key,{w,h,px});
    faces[fn]=tiles.get(key);
   }
   if(Object.keys(faces).length)out.push({e,faces});
  }
  // z-fighting: coplanar, same-facing, overlapping, visible
  const zf=new Set(),zs=new Set();const F=[];for(const{e,faces}of out)for(const fn in faces){const N=e.r?rotv(FACES[fn],e.r[0],e.r[1]):FACES[fn];const pts=[];
   for(let a=.5;a<8;a++)for(let b=.5;b<8;b++){const u=a/8,v=b/8,l=(k,q)=>e.f[k]+(e.t[k]-e.f[k])*q;const k=FACES[fn].findIndex(x=>x);const s=FACES[fn][k]>0?e.t[k]:e.f[k];const q=k===0?[s,l(1,u),l(2,v)]:k===1?[l(0,u),s,l(2,v)]:[l(0,u),l(1,v),s];pts.push(this.toWorld(e,q));}F.push({e,N,pts,d:pts[0].reduce((s,v,i)=>s+v*N[i],0)});}
  for(let a=0;a<F.length;a++)for(let b=0;b<F.length;b++){const A=F[a],B=F[b];if(A.e===B.e||Math.abs(A.d-B.d)>.006||A.N.some((v,i)=>Math.abs(v-B.N[i])>.001))continue;
   for(const p of A.pts){let q=p.map((v,i)=>v-A.N[i]*.03);if(B.e.r){const[ax,g,o]=B.e.r;q=rotv(q.map((v,i)=>v-o[i]),ax,-g).map((v,i)=>v+o[i]);}
    if(q.every((v,i)=>v>B.e.f[i]&&v<B.e.t[i])&&!this.inside(p.map((v,i)=>v+A.N[i]*.02),A.e)){zf.add([A.e.name,B.e.name].sort().join('~'));if(!zs.has(A.e))zs.add(B.e);break;}}}
  if(zf.size&&(this.it=(this.it||0)+1)<12){let k=0;for(const e of zs){const d=.011+.004*(k++%3);e.f=e.f.map(v=>v+d);e.t=e.t.map(v=>v-d);}return this.build();}
  if(zf.size)console.log('  zfight',[...zf].join(' '));
  // pack (skyline-free: shelves by height)
  let S=0,ok=false;const list=[...tiles.values()].sort((a,b)=>b.h-a.h||b.w-a.w);
  const area=list.reduce((s,q)=>s+q.w*q.h,0);
  for(S of[32,64,128]){const occ=new Uint8Array(S*S);ok=true;
   for(const q of list){let done=false;for(let y=0;y+q.h<=S&&!done;y++)for(let x=0;x+q.w<=S&&!done;x++){let fr=true;for(let b=0;b<q.h&&fr;b++)for(let a=0;a<q.w;a++)if(occ[(y+b)*S+x+a]){fr=false;break;}
     if(fr){for(let b=0;b<q.h;b++)occ.fill(1,(y+b)*S+x,(y+b)*S+x+q.w);q.x=x;q.y=y;done=true;}}
    if(!done){ok=false;break;}}
   if(ok)break;}
  console.log(this.name,'elements',out.length,'rotated',out.filter(o=>o.e.r).length,'faces culled',culled,'tiles',list.length,'area',area,'atlas',S,ok?'OK':'OVERFLOW');
  const buf=Buffer.alloc(S*S*4);if(ok)for(const q of list)for(let b=0;b<q.h;b++)for(let a=0;a<q.w;a++){const c=q.px[b*q.w+a],k=((q.y+b)*S+q.x+a)*4;buf[k]=c[0];buf[k+1]=c[1];buf[k+2]=c[2];buf[k+3]=255;}
  let lo=[99,99,99],hi=[-99,-99,-99];
  for(const e of this.els)for(let k=0;k<8;k++){const p=this.toWorld(e,[k&1?e.t[0]:e.f[0],k&2?e.t[1]:e.f[1],k&4?e.t[2]:e.f[2]]);p.forEach((v,i)=>{lo[i]=Math.min(lo[i],v);hi[i]=Math.max(hi[i],v);});
   if([0,1,2].some(i=>e.t[i]-e.f[i]<.9&&!e.o.thin))e.o.thinWarn=1;}
  if(this.max){const S=hi.map((v,i)=>v-lo[i]);if(S.some((v,i)=>v>this.max[i]+.02))console.log('  TOO BIG',S.map(v=>v.toFixed(2)).join(' x '),'max',this.max.join(' x '));}
  this.size=hi.map((v,i)=>+(v-lo[i]).toFixed(1));
  console.log('  bounds',lo.map(v=>v.toFixed(2)).join(),'->',hi.map(v=>v.toFixed(2)).join(),'thin:',this.els.filter(e=>e.o.thinWarn).map(e=>e.name).join(' '));
  const R=v=>Math.round(v*1000)/1000;
  const spec={name:this.name,size:S,display:this.display,texture:'data:image/png;base64,'+png(buf,S).toString('base64'),
   elements:out.map(({e,faces})=>({name:e.name,group:e.g,from:e.f.map(R),to:e.t.map(R),axis:e.r?e.r[0]:null,angle:e.r?e.r[1]:0,origin:e.r?e.r[2].map(R):[8,0,8],
    faces:Object.fromEntries(Object.entries(faces).map(([k,q])=>[k,[q.x,q.y,q.x+q.w,q.y+q.h]]))}))};
  const dir=process.env.BBTOOLS_OUT||require('path').join(process.cwd(),'bb-work');fs.mkdirSync(dir,{recursive:true});fs.writeFileSync(require('path').join(dir,this.name+'.spec.json'),JSON.stringify(spec));
 }
}
function png(rgba,S){const crcT=[...Array(256)].map((_,n)=>{let c=n;for(let k=0;k<8;k++)c=c&1?0xedb88320^(c>>>1):c>>>1;return c>>>0;});
 const crc=b=>{let c=~0>>>0;for(const x of b)c=crcT[(c^x)&255]^(c>>>8);return(~c)>>>0;};
 const ch=(t,d)=>{const l=Buffer.alloc(4);l.writeUInt32BE(d.length);const td=Buffer.concat([Buffer.from(t),d]);const c=Buffer.alloc(4);c.writeUInt32BE(crc(td));return Buffer.concat([l,td,c]);};
 const ih=Buffer.alloc(13);ih.writeUInt32BE(S,0);ih.writeUInt32BE(S,4);ih[8]=8;ih[9]=6;const raw=Buffer.alloc((S*4+1)*S);for(let y=0;y<S;y++)rgba.copy(raw,y*(S*4+1)+1,y*S*4,(y+1)*S*4);
 return Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]),ch('IHDR',ih),ch('IDAT',zlib.deflateSync(raw)),ch('IEND',Buffer.alloc(0))]);}
module.exports={Model,RAMPS,hex,mix,hash};
