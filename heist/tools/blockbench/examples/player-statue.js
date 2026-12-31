/*
 player-statue.js - マイクラのスキンから黄金像を作る例(立像と座像)
 使い方: SKIN=スキン.png node examples/player-statue.js [名前]
 スキンから読むのは頭の6面の明るさだけ。目・口・ヒレ・ネクタイなどの形は、このスキン専用に手で置いている
 別のスキンでは scripts/skin.js で中身を見てから sabaHead() の部品を書き換える
 頭は幅=高さ=奥行きにそろえる(前に高さだけ伸ばして「顔が細長い」と言われた)
*/
const{Model,RAMPS,hex,mix,hash,disp,side,wear,grain,pix,run}=require('../scripts/kit.js');
const SKIN=process.env.SKIN;if(!SKIN)throw new Error('環境変数 SKIN に 64x64 のスキンPNGのパスを入れてください');
const S=require('../scripts/skin.js')(require('fs').readFileSync(SKIN));
const sk=(x,y)=>S.px[y*64+x],lum=c=>(c[0]*.3+c[1]*.59+c[2]*.11);
const HF={west:[16,8],north:[8,8],east:[0,8],south:[24,8],up:[8,0],down:[16,0]}; // skin origin per face; character's right (+x here) = skin "right"
function sabaHead(m,cx,y,zf,W,H,D){const u=W/8,v=H/8,d=D/8,X=c=>cx+W/2-c*u,Y=r=>y+H-r*v; // col from viewer-left(+x), row from top
 const b=(n,c0,c1,r0,r1,z0,z1,mt,o)=>m.box(n,[X(c1),Y(r1),z0],[X(c0),Y(r0),z1],mt,o||{});
 m.group='head';m.box('skull',[cx-W/2,y,zf],[cx+W/2,y+H,zf+D],'gold',{tex:[8,8,8]});
 m.box('eye_r',[X(2),Y(5),zf-.7],[X(0)+.5,Y(2),zf+1.1],'pearl',{tex:[2,3,2]}).box('eye_l',[X(8)-.5,Y(5),zf-.7],[X(6),Y(2),zf+1.1],'pearl',{tex:[2,3,2]});
 b('pupil_r',0,1,2,3,zf-1.1,zf,'onyx');b('pupil_l',7,8,4,5,zf-1.1,zf,'onyx');
 b('mouth',2.5,5.5,3.5,5.5,zf-.4,zf+.8,'ruby',{tex:[3,2,1]});b('lip_t',2,6,2.8,4,zf-1,zf+.5,'gold');b('lip_b',2,6,5,6.2,zf-1.05,zf+.5,'gold');b('lip_a',2,3.1,3.6,5.4,zf-.95,zf+.5,'gold');b('lip_c',4.9,6,3.6,5.4,zf-.95,zf+.5,'gold');
 b('lip_corner_a',1.7,2.9,3.9,5.1,zf-.8,zf+.4,'gold',{r:['z',45,[X(2.3),Y(4.5),zf]]});b('lip_corner_b',5.1,6.3,3.9,5.1,zf-.8,zf+.4,'gold',{r:['z',45,[X(5.7),Y(4.5),zf]]});
 for(const s of[1,-1]){const e=cx+s*W/2,x=(a,q)=>s>0?[e+a,e+q]:[e-q,e-a];const f=(n,z0,z1,r0,r1,o,a)=>{const[x0,x1]=x(-.3,o);m.box(n+(s>0?'_r':'_l'),[x0,Y(r1),zf+D-z1*d],[x1,Y(r0),zf+D-z0*d],'gold',{r:['x',a,[8,Y(4.5),zf+D-2*d]]});};
  f('fin_a',-.2,2.2,2.6,3.9,.98,-22.5);f('fin_b',.2,3.2,3.9,5,.9,-22.5);f('fin_c',1.4,4.2,5,6.1,.8,-22.5);}
 m.group='dorsal';const z=zf+D*.25;m.box('dorsal_a',[cx-.6,y+H-.4,z],[cx+.6,y+H+1.1,z+2],'gold',{r:['x',-22.5,[cx,y+H,z+1]]}).box('dorsal_b',[cx-.65,y+H-.4,z+1.6],[cx+.65,y+H+1.35,z+3.6],'gold',{r:['x',-22.5,[cx,y+H,z+2.6]]}).box('dorsal_c',[cx-.55,y+H-.4,z+3.4],[cx+.55,y+H+.8,z+5],'gold',{r:['x',-22.5,[cx,y+H,z+4.2]]});
}
const sabaPaint=c=>{const{e,p,fn,i,j,w,h,N}=c;const n=e.name;
 if(n==='skull'){const o=HF[fn],q=sk(o[0]+Math.min(7,i),o[1]+Math.min(7,j)),l=lum(q);
  if(q[0]>200||q[0]>150&&q[1]<60){c.m='pale';c.lv=2;return;}c.lv=2.55+(l-118)/(fn==='north'?17:7)*.75+(N[1]>.5?.5:0)-(N[1]<-.5?1.2:0)-(j===7&&side(c)?.1:0)+(j===0&&side(c)?.5:0);if(c.r2>.975&&c.fn!=='north')c.lv-=1;return;}
 if(/^eye/.test(n)){c.lv=fn==='north'?3.2+(j===0?.7:j===2?-.6:0):2.2+(j===0?.8:0);return;}
 if(/^pupil/.test(n)){c.lv=fn==='north'?1.6:1;return;}
 if(n==='mouth'){c.lv=j===0?1:2.2;return;} if(/^lip/.test(n)){c.lv=(j===0?3.4:2.7)+(N[1]>.5?.6:0)-(N[1]<-.5?1.5:0)-(i%3===1&&w>2?.6:0);return;}
 if(/^fin_|^dorsal/.test(n)){const k=side(c)?(Math.abs(N[0])>.5?i:j):j;c.lv=k%2?3.2:1.7;if(N[1]<-.5)c.lv=1;return;}
 if(/^tie/.test(n)){c.lv=2+(j%3===0?.9:0)+(i===0&&w>1?.4:0)-(j===h-1?.6:0);return;}
 if(/shirt|cuff|collar/.test(n)){c.lv=2.5+(j===0?.8:0)-(i%2?.4:0);return;}
 if(/^hand|^finger/.test(n)){c.lv=(i+j)%3===0?3.4:2.4;if(N[1]<-.5)c.lv=1.4;return;}
 if(/shoe/.test(n)){c.lv+=.2;return;}
 if(c.m==='suit'){if(fn==='north'&&/jacket$/.test(n)&&j%3===1&&i===Math.floor(w/2)-1){c.m='pale';c.lv=2.4;return;}if(c.r2>.93&&c.edge)c.lv+=1.2;if(c.r2<.05)c.lv-=1;if(/leg|sleeve|thigh/.test(n)&&side(c)&&i===0)c.lv+=.5;return;}
 if(/^bowl/.test(n)){if(N[1]<-.5)c.lv=2;if(side(c)&&j===0){c.m='pale';c.lv=2.6;}return;}
 if(/^saba/.test(n)){c.lv=N[1]>.5?(i%2?1.2:3):2.4;return;}
 if(c.m==='gold'){if(c.r2>.975){c.col=hex('#4f8a6c');return;}wear(c);}};
const bowl=(m,x,y,z,D)=>{m.group='bowl';m.disc('bowl',D,y,y+1.4,'ruby',{cx:x,cz:z}).box('saba',[x-D*.32,y+1,z-D*.24],[x+D*.32,y+2,z+D*.24],'steel',{r:['y',22.5,[x,y,z]]});};
const defs={
sabamisoni_statue(m){m.lift={gold:.6,bronze:.5,suit:.5,ruby:.2,steel:.3};m.max=[10,26,10];m.noise=.35;m.dirtTop=2;const B=7.5;
 m.group='pedestal';m.disc('ped',8.6,0,2.2,'stone').disc('ped_ring',7.4,2.2,3.5,'gold').box('plate',[5.6,.5,3.05],[10.4,1.8,4.4],'gold');
 m.group='legs';for(const s of[1,-1]){const x=(a,b)=>s>0?[B+a,B+b]:[B-b,B-a],z=s>0?0:.6;let q=x(.1,2.9);m.box('shoe',[q[0],3.5,4.7+z],[q[1],4.8,9.1+z],'bronze');q=x(.2,2.7);m.box('leg',[q[0],4.7,6.2+z],[q[1],8.6,9+z],'suit');q=x(.15,2.8);m.box('leg_cuff',[q[0],4.7,6.05+z],[q[1],5.8,9.15+z],'suit');}
 m.group='torso';m.box('jacket',[B-3.1,8.2,5.8],[B+3.1,16,10],'suit').box('hem',[B-3.35,7.6,5.6],[B+3.35,9.2,10.2],'suit').box('shirt',[B-1.6,11.6,5.2],[B+1.6,16.1,6.4],'pale').box('tie_knot',[B-.7,14.6,4.5],[B+.7,16,5.6],'ruby').box('tie',[B-.6,10.2,4.75],[B+.6,14.8,5.9],'ruby').box('tie_tip',[B-.55,9.7,4.8],[B+.55,10.8,5.85],'ruby',{r:['z',45,[B,10.25,5.3]]}).box('tie_clip',[B-1.1,12.2,4.4],[B+.5,13.2,5.4],'pale')
  .box('lapel_r',[B+.9,11,4.95],[B+2.3,16.2,6.3],'suit',{r:['z',-22.5,[B+1.6,13.4,5.6]]}).box('lapel_l',[B-2.3,11,4.95],[B-.9,16.2,6.3],'suit',{r:['z',22.5,[B-1.6,13.4,5.6]]}).box('pocket_shirt',[B+1.7,13,5],[B+2.8,14,6],'pale').box('vent',[B-.5,7.7,9.5],[B+.5,11,10.6],'suit').box('back_yoke',[B-2.6,13,9.4],[B+2.6,16,10.6],'suit');
 m.group='arm_up';m.box('shoulder_up',[10.4,13.2,6.3],[13,16,9.5],'suit').box('sleeve_up',[11.25,15.4,6.7],[13,20.2,9],'suit').box('cuff_up',[11.15,20,6.5],[13,21.2,9.2],'pale').box('hand_up',[11.2,21,6.6],[12.95,23.4,9],'gold').box('finger_up',[11.3,22.6,5.8],[12.4,24.3,7],'gold').box('finger_up2',[11.35,22.7,8.6],[12.4,24.35,9.7],'gold');
 bowl(m,11.55,24,7.8,2.85);
 m.group='arm_hip';m.box('shoulder_dn',[3,13.2,6.3],[5,15.9,9.5],'suit').box('sleeve_dn',[3,11.2,6.6],[4.8,14,9.2],'suit').box('sleeve_fore',[3.05,9.8,4.4],[4.75,11.8,8.6],'suit',{r:['x',22.5,[4,11.2,8]]}).box('cuff_dn',[3,8.6,3.9],[4.8,10.6,5],'pale',{r:['x',22.5,[4,9.6,4.6]]}).box('hand_dn',[3.3,8,3.3],[5.6,10,4.9],'gold',{r:['y',22.5,[4.4,9,4.2]]});
 sabaHead(m,7.69,16,4.2,7.4,7.4,7.4);
 for(const e of m.els)if(e.g!=='pedestal'&&e.g!=='legs'){e.f[1]-=.8;e.t[1]-=.8;if(e.r)e.r=[e.r[0],e.r[1],[e.r[2][0],e.r[2][1]-.8,e.r[2][2]]];}
 m.paint=c=>{if(c.e.name==='plate'&&c.fn==='north'){c.lv=c.i%2?1:3;return;}sabaPaint(c);};m.display=disp(10,26,10);},
sabamisoni_seated(m){m.lift={gold:.6,bronze:.5,suit:.5,ruby:.2,steel:.3};m.max=[13,24,11];m.noise=.35;m.dirtTop=2;const B=8;
 m.group='lotus';m.disc('ped',10,0,1.2,'stone').box('ped_ring',[4.4,1.2,4.4],[11.6,2.4,11.6],'gold');for(let k=0;k<8;k++){const a=k%2?45:0,b=[[-1.4,-5,1.4,-3.8],[3.8,-1.4,5,1.4],[-1.4,3.8,1.4,5],[-5,-1.4,-3.8,1.4]][k>>1];m.box('petal',[8+b[0],1.6,8+b[1]],[8+b[2],3.3,8+b[3]],'gold',{r:a?['y',a,[8,2,8]]:null});}m.box('seat',[4.6,2.2,4.6],[11.4,3.6,11.4],'gold');
 m.group='legs';m.sym('thigh',[8.2,3.4,5],[13.4,6,9.8],'suit').sym('knee',[11.2,3.42,4],[13.9,5.8,6.8],'suit',['y',22.5,[12.6,4.6,5.6]]).box('shin_a',[7.4,3.45,3.5],[12.6,5,5.4],'suit',{r:['y',-22.5,[10,4,4.6]]}).box('shin_b',[3.4,3.4,3.5],[8.6,5.02,5.4],'suit',{r:['y',22.5,[6,4,4.6]]}).box('shoe_a',[4.2,4.6,3.7],[6.6,6,6],'bronze').box('shoe_b',[9.4,4.6,3.7],[11.8,6,6],'bronze');
 m.group='torso';m.box('jacket',[B-3.3,5.6,6.2],[B+3.3,13,10.2],'suit').box('hem',[B-3.7,5.4,6],[B+3.7,7,10.4],'suit').box('shirt',[B-1.6,8.6,5.6],[B+1.6,13.1,6.8],'pale').box('tie_knot',[B-.7,11.6,4.9],[B+.7,13,6],'ruby').box('tie',[B-.6,8.2,5.15],[B+.6,11.8,6.3],'ruby').box('tie_clip',[B-1.1,9.4,4.8],[B+.5,10.4,5.8],'pale')
  .box('lapel_r',[B+.9,8.2,5.35],[B+2.3,13.2,6.7],'suit',{r:['z',-22.5,[B+1.6,10.6,6]]}).box('lapel_l',[B-2.3,8.2,5.35],[B-.9,13.2,6.7],'suit',{r:['z',22.5,[B-1.6,10.6,6]]});
 m.group='arms';m.sym('shoulder',[10.9,10.2,6.6],[13.3,13,9.8],'suit').sym('sleeve',[11.4,7.6,6.4],[13.4,11,9],'suit').sym('sleeve_fore',[9.8,6.4,4.6],[13.5,8.4,6.8],'suit',['y',22.5,[13,7.4,6.6]]).sym('cuff',[9.2,6.3,3.9],[10.3,8.4,6],'pale',['y',22.5,[9.8,7.4,5]]).sym('hand',[8.05,6.1,3.1],[9.8,7.7,5],'gold');
 bowl(m,8,7.5,4.1,2.9);
 sabaHead(m,B,13.05,4.1,8,8,7);
 m.group='halo';m.ring('halo','z',6.1,4.9,11.2,12.3,[8,16.9,11.6],'gold',{arc:t=>t<225||t>315});for(const[a,y]of[[0,24],[45,23.8],[-45,23.8]])m.box('flame',[7.4,22.6,11.15],[8.6,y,12.35],'ruby',{r:a?['z',a,[8,16.9,11.7]]:null});
 m.paint=c=>{const{e,fn,i,j,N}=c;if(e.name==='petal'){if(side(c))c.lv=j===0?3.6:1.8-(i===0||i===c.w-1?.6:0);else if(N[1]>.5)c.lv=3.6;return;}if(/^halo/.test(e.name)){c.lv+=(i+j)%2?.7:-.4;return;}sabaPaint(c);};m.display=disp(12,24,10);},
};
run(defs);
