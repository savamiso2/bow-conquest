/*
 kit.js - モデル定義を書くときの共通部品と、まとめて組み立てる run()
 使い方: const {run,disp,side,wear,grain,pix,hex}=require('../scripts/kit.js'); run({名前(m){ ... }});
   node 自分のファイル.js [名前 ...]   名前を付けるとその分だけ組み立てる
 disp(幅,高さ,奥行き,{guiR,tpY,fpY})  gui/ground/fixed/head/三人称/一人称 の表示設定を大きさから計算
 side(c) 横向きの面か / wear(c) 縁のこすれと傷 / grain(c) 木目+wear
 pix(c,['.K.','MMM'],{K:'#201010',M:'gold'})  面にドット絵を置く。値は色コードか素材名
 m.turn=true 定義を90度回して長辺を東西から南北へ / m.shift=[x,y,z] 全体をずらす
 RANGE と出たら座標が -16..32 の外
*/
const{Model,RAMPS,hex,mix,hash}=require('./lib.js');
const disp=(W,H,D,o={})=>{const mx=Math.max(W,H,D),g=Math.min(1,15/Math.max(H,Math.hypot(W,D)*.85)),cy=H/2,h=Math.min(.5,9/mx),fp=Math.min(.5,9/mx);
 const v=(r,t,s)=>({rotation:r,translation:t.map(x=>Math.round(x*100)/100),scale:[s,s,s].map(x=>Math.round(x*1000)/1000)});
 return{gui:v(o.guiR||[20,215,0],[0,(8-cy)*g,0],g),ground:v([0,0,0],[0,8*h-2,0],h),fixed:v([0,0,0],[0,0,0],1),head:v([0,0,0],[0,14,0],1),
 thirdperson_righthand:v([75,o.tpY||225,0],[0,2.5,1],h),firstperson_righthand:v([0,o.fpY||205,0],[1,2+(8-cy)*fp*.4,0],fp)};};
const side=c=>Math.abs(c.N[1])<.5,wear=c=>{if(c.edge&&c.r2>.86)c.lv+=1;else if(c.r2<.04)c.lv-=1.2;};
const grain=c=>{if(side(c)){const g=hash(Math.floor(c.p[0]*1.1),Math.floor(c.p[2]*1.1),Math.floor(c.p[1]*.3));if(g<.28)c.lv-=.8;else if(g>.8)c.lv+=.7;}else{const g=hash(Math.floor(c.p[0]*1.1),Math.floor(c.p[2]*.3),3);if(g<.3)c.lv-=.8;}wear(c);};
const pix=(c,rows,map)=>{const ch=rows[Math.min(rows.length-1,c.j)]?.[Math.min(rows[0].length-1,c.i)];if(ch&&map[ch]){if(map[ch][0]==='#')c.col=hex(map[ch]);else{c.m=map[ch];c.lv=Math.max(1.4,c.lv);}return true;}return false;};
function run(defs,only=process.argv.slice(2)){
for(const n in defs){if(only.length&&!only.includes(n))continue;const m=new Model(n);m.noise=.45;defs[n](m);
 if(m.turn)for(const e of m.els){const R=v=>[v[2],v[1],16-v[0]];const A=R(e.f),B=R(e.t);e.f=A.map((v,i)=>Math.min(v,B[i]));e.t=A.map((v,i)=>Math.max(v,B[i]));if(e.r)e.r=[e.r[0]==='x'?'z':e.r[0]==='z'?'x':'y',e.r[0]==='x'?-e.r[1]:e.r[1],R(e.r[2])];}
 if(m.turn){const P=m.paint;m.paint=c=>{const q=c.p,n=c.N;c.p=[16-q[2],q[1],q[0]];c.N=[-n[2],n[1],n[0]];if(c.fn==='up'||c.fn==='down'){const{i,j,w,h}=c;c.i=h-1-j;c.j=i;c.w=h;c.h=w;}P(c);};}
 if(m.shift)for(const e of m.els){e.f=e.f.map((v,i)=>v+m.shift[i]);e.t=e.t.map((v,i)=>v+m.shift[i]);if(e.r)e.r=[e.r[0],e.r[1],e.r[2].map((v,i)=>v+m.shift[i])];}
 for(const e of m.els)if([0,1,2].some(i=>e.f[i]<-16||e.t[i]>32))console.log('RANGE',e.name);
 m.build();}
}
module.exports={Model,RAMPS,hex,mix,hash,disp,side,wear,grain,pix,run};
