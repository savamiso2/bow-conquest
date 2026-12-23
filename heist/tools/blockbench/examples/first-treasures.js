/*
 first-treasures.js - 最初の5種(壺 胸像 宝箱 絵画 宝玉)。lib.js を直接使う書き方の例。引数なしで5種とも組み立てる
 見どころ: 壺=丸い胴と帯模様 / 胸像=斜めの肩と顔 / 絵画=面へのドット絵 / 宝玉=球の光らせ方
 使い方: node examples/first-treasures.js
*/
const{Model,RAMPS,hex,mix,hash}=require('../scripts/lib.js');
const disp=(o={})=>({
 gui:{rotation:o.guiR||[20,215,0],translation:o.guiT||[0,0,0],scale:o.guiS||[1,1,1]},
 ground:{rotation:[0,0,0],translation:[0,2,0],scale:[.5,.5,.5]},
 fixed:{rotation:[0,0,0],translation:o.fixT||[0,0,0],scale:o.fixS||[1,1,1]},
 head:{rotation:[0,0,0],translation:o.headT||[0,14,0],scale:[1,1,1]},
 thirdperson_righthand:{rotation:o.tpR||[75,225,0],translation:[0,2.5,1],scale:[.5,.5,.5]},
 firstperson_righthand:{rotation:o.fpR||[0,205,0],translation:o.fpT||[1,1.5,0],scale:o.fpS||[.55,.55,.55]}});
const L=(p,a,b)=>p>=a&&p<b;
// ---------- POT
{const m=new Model('pot');m.dirtTop=4;
 m.group='foot';m.disc('foot',5.4,0,1,'clay').disc('stem',3.6,1,2,'clay');
 m.group='body';m.disc('belly_low',6.4,2,3,'clay').disc('belly_mid',8.4,3,4.5,'clay').disc('belly',10,4.5,8.5,'clay').disc('shoulder',8.6,8.5,9.5,'clay').disc('collar',6.2,9.5,10.5,'clay');
 m.group='neck';m.disc('neck',4,10.5,13.2,'clay');
 m.group='rim';{const D=6.6,s=D*Math.tan(Math.PI/8);let i=0;for(const a of[0,45])for(const k of[0,1,2,3]){const d=.012*i++;
   const b=[[8-s/2,8-D/2,8+s/2,8-D/2+1.3],[8-s/2,8+D/2-1.3,8+s/2,8+D/2],[8-D/2,8-s/2,8-D/2+1.3,8+s/2],[8+D/2-1.3,8-s/2,8+D/2,8+s/2]][k];
   m.box('rim'+i,[b[0],13+d,b[1]],[b[2],15-d,b[3]],'clay',{r:a?['y',a,[8,13,8]]:null});}}
 m.group='handles';let hk=0;for(const s of[1,-1]){const X=(a,b)=>s>0?[8+a,8+b]:[8-b,8-a];const h=(n,a,b,y0,y1,r)=>{const[x0,x1]=X(a,b),z=.015*(hk++%4);m.box(n+(s>0?'_l':'_r'),[x0,y0,7.25+z],[x1,y1,8.75-z],'clay',{r});};
  h('handle_top',1.8,3.5,11.9,13.0);h('handle_bend',2.9,4.7,11.25,12.35,['z',-45*s,[8+3.8*s,11.8,8]]);h('handle_side',3.9,5,8.9,11.7);
  h('handle_foot',3.2,5,8.3,9.4,['z',22.5*s,[8+4.1*s,8.8,8]]);}
 m.paint=c=>{const{e,p,fn,i,j,w,h,N}=c,side=Math.abs(N[1])<.5;
  if(e.name.startsWith('neck')&&fn==='up'){c.m='dark';c.lv=1;}
  if(e.name.startsWith('rim')&&side&&Math.hypot(p[0]-8,p[2]-8)<2.4){c.m='dark';c.lv=j===0?4:2;}
  if(!side)return;
  if(/^belly\d/.test(e.name)){const k=i%4;const pat=[[1,1,1,1],[1,0,0,0],[1,0,1,1],[1,1,1,1]];// key pattern
   if(pat[j]&&pat[j][k]&&c.r2>.07){c.m='black';c.lv=2+(j===0?.8:0)-(j===3?.8:0)+(c.r-.5);}else c.lv=j===1?2.7:2.1;}
  if(e.name.startsWith('shoulder')&&w>1&&i%2===0&&c.r2>.1){c.m='black';c.lv=2;}
  if(e.name.startsWith('neck')&&j===1&&c.r2>.12){c.m='black';c.lv=2.3;}
  if(e.name.startsWith('foot')&&c.r2>.2){c.m='black';c.lv=j===0?2.6:1.6;}
  if(e.name.startsWith('belly_mid')&&j===0&&c.r2>.1){c.lv=1;}
  if(c.m==='clay'&&c.r2>.93)c.lv+=1.2;};
 m.display=disp({guiT:[0,.4,0]});m.build();}
// ---------- BUST (front = north, -z)
{const m=new Model('bust');m.dirt=hex('#6a6a66');m.dirtTop=5;m.lift={marble:.75,hair:.6,stone:.2};m.noise=.45;
 m.group='pedestal';m.box('base1',[3,0,4],[13,1.5,12],'stone').box('base2',[3.6,1.5,4.6],[12.4,2.5,11.4],'stone').box('base3',[4.5,2.5,5.5],[11.5,3.5,10.5],'stone');
 m.disc('socle',4.2,3.5,4.6,'stone');m.box('plaque',[6,.2,3.6],[10,1.3,4.6],'stone');
 m.group='torso';m.box('chest',[4.8,5.2,6.1],[11.2,8.2,10.1],'marble').box('chest_low',[5.8,4.4,6.6],[10.2,5.4,9.8],'marble');
 for(const s of[1,-1]){const b=(n,x0,x1,y0,y1,z0,z1,r,mt='marble')=>{const a=8+x0*s,c=8+x1*s;m.box(n+(s>0?'_l':'_r'),[Math.min(a,c),y0,z0],[Math.max(a,c),y1,z1],mt,{r});};
  b('shoulder',2.6,5,6,8.3,6.4,9.9);b('shoulder_cut',2.3,4.7,4.9,6.9,6.6,9.7,['z',45*s,[8+3.6*s,6.2,8]]);b('trapezius',.8,4.3,7.6,8.8,6.8,9.6,['z',-22.5*s,[8+2.4*s,8.3,8]]);
  if(s<0){b('pectoral',.1,2.9,6.0,7.8,5.6,6.7,null);b('collarbone',.4,3,7.7,8.7,5.8,6.8,['z',22.5*s,[8+.6*s,8,6]]);}}
 m.group='drape';for(const[n,cx,cy,len,z]of[['fold_a',8.5,6.7,5.4,5.0],['fold_b',9.45,5.95,4.4,5.35],['fold_c',10.3,5.2,2.8,5.7]])m.box(n,[cx-len/2,cy-.65,z],[cx+len/2,cy+.65,z+1.4],'hair',{r:['z',45,[cx,cy,6]]});
 m.box('drape_top',[9.3,7.5,5.6],[11.9,8.9,10.3],'hair',{r:['z',-22.5,[10.6,8.2,8]]}).box('drape_back',[8.4,5.4,9.5],[12,8.1,10.7],'hair');
 m.group='head';m.disc('neck',3,8,10.3,'marble',{cz:8.2});
 m.box('skull',[5.7,10.6,5.6],[10.3,14.8,10.2],'marble').box('jaw',[6.2,9.8,5.7],[9.8,10.9,9],'marble').box('chin',[7,9.6,5.4],[9,10.6,6.4],'marble')
  .box('nose',[7.5,11.4,4.95],[8.5,13,6],'marble',{r:['x',22.5,[8,13.2,5.6]]}).box('brow',[5.9,12.9,5.2],[10.1,13.9,6.2],'marble')
  .box('ear_l',[10,11.6,7.6],[11,13,8.7],'marble').box('ear_r',[5,11.6,7.6],[6,13,8.7],'marble');
 m.group='hair';m.box('hair_top',[5.5,14.4,6],[10.5,15.7,10.3],'hair').box('hair_crown',[6.2,15,6.8],[9.8,16,9.8],'hair').box('hair_back',[5.6,11,9.6],[10.4,14.8,10.9],'hair').box('hair_nape',[6.4,9.8,9.2],[9.6,11.2,10.3],'hair')
  .box('hair_side_l',[9.7,12.8,6.8],[10.8,15,10.4],'hair').box('hair_side_r',[5.2,12.8,6.8],[6.3,15,10.4],'hair')
  .box('fringe_l',[7.9,14.1,5.32],[10.5,15.2,6.82],'hair',{r:['z',-22.5,[8,15.2,6]]}).box('fringe_r',[5.5,14.1,5.3],[8.1,15.2,6.8],'hair',{r:['z',22.5,[8,15.2,6]]})
  .box('temple_l',[9.6,12.6,5.8],[10.7,14.4,7],'hair',{r:['x',22.5,[10,13.5,6.4]]}).box('temple_r',[5.3,12.6,5.8],[6.4,14.4,7],'hair',{r:['x',22.5,[6,13.5,6.4]]})
  .box('band',[5.35,14.0,8.2],[10.65,16.1,9.2],'marble')
  .box('bun',[6.6,12,10.6],[9.4,14.85,12],'hair').box('bun45',[6.6,12,10.7],[9.4,14.8,11.9],'hair',{r:['z',45,[8,13.4,11]]}).box('bun_core',[7.4,12.8,11.1],[8.6,14,12.3],'hair',{r:['z',22.5,[8,13.4,11.5]]});
 m.paint=c=>{const{e,p,fn,i,j,w,h,N}=c;
  if(e.name==='skull'&&fn==='north'){ // 5 wide x 4 high ; u0 = +x
   const f=['     ','.   .','.o.o.','.. ..'][j]?.[i];
   if(f==='o'){c.col=hex('#5f6075');return;} if(f==='.')c.lv-=.8;}
  if(e.name==='jaw'&&fn==='north'&&i>0&&i<w-1){c.col=hex('#80798a');return;}
  if(e.name==='chin')c.lv-=.7; if(e.name==='fold_b')c.lv-=.8;
  if(e.name==='plaque'&&fn==='north'){c.lv=i%2?1:2.6;}
  if(c.m==='hair'){const k=fn==='north'||fn==='south'?Math.round(p[0]*1.3+p[1]*.6):Math.round(p[2]*1.3+p[1]*.5);if(((k%2)+2)%2)c.lv-=1;}
  if(/base/.test(e.name)&&N[1]<.5&&(j===h-1))c.lv-=.4;
  if(c.m!=='hair'){ // grey veins, chips
   const v=Math.sin(p[0]*1.1+p[1]*.9+Math.sin(p[2]*1.3)*1.4);if(Math.abs(v)<.11)c.lv-=1;
   if(c.edge&&c.r2>.9)c.lv-=1.6;}
  else if(c.r2>.93)c.lv-=1;};
 m.display=disp({guiR:[12,205,0]});m.build();}
// ---------- CHEST
{const m=new Model('chest');m.dirt=hex('#2b2620');m.lift={gold:.8,wood:.15};m.noise=.5;m.dirtTop=3.5;const cy=5.5,cz=8;
 m.group='body';m.box('body',[2,1,3],[14,5.6,13],'wood').box('board_f',[2.2,2.4,2.75],[13.8,3.9,13.25],'wood2');
 m.box('floor_rail',[1.7,.8,2.7],[14.3,1.9,13.3],'iron').box('rim_rail',[1.75,4.7,2.72],[14.25,5.7,13.28],'iron');
 for(const x of[1.5,12.9])for(const z of[2.55,11.85]){m.box('post',[x,1,z],[x+1.6,5.8,z+1.6],'iron');m.box('foot',[x-.1,0,z-.05],[x+1.7,1.2,z+1.65],'wood2');}
 for(const x of[4.1,10.7])m.box('strap',[x,.9,2.47],[x+1.2,5.8,13.53],'iron');
 const arc=(n,x0,x1,r,mt)=>{const s=2*r*Math.tan(Math.PI/16)/2;let i=0;const o=(f,t,a)=>{const k=.015*i++;m.box(n+i,[x0+k,...f],[x1-k,...t],mt,{r:a?['x',a,[8,cy,cz]]:null});};
  o([cy,cz-s],[cy+r,cz+s],0);for(const a of[22.5,-22.5,45,-45])o([cy,cz-s],[cy+r,cz+s],a);
  o([cy,cz-r],[cy+s,cz+r],0);o([cy-s,cz-r],[cy+s,cz],22.5);o([cy-s,cz],[cy+s,cz+r],-22.5);};
 m.group='lid';arc('lid_board',2,14,5,'wood');m.group='bands';arc('band_l',4,5.4,5.5,'iron');arc('band_r',10.6,12,5.5,'iron');
 m.group='lock';m.box('lock_plate',[6.4,3,2],[9.6,6.2,3],'gold').box('lock_diamond',[7,3.6,1.6],[9,5.6,2.6],'gold',{r:['z',45,[8,4.6,2]]}).box('hasp',[7.2,5.6,1.8],[8.8,7.6,2.9],'gold',{r:['x',22.5,[8,5.6,2.6]]}).box('keyhole',[7.5,4,1.4],[8.5,5.2,2.4],'dark');
 m.group='handles';for(const s of[1,-1]){const b=(n,x0,x1,y0,y1,z0,z1,r)=>{const a=8+x0*s,c=8+x1*s;m.box(n+(s>0?'_l':'_r'),[Math.min(a,c),y0,z0],[Math.max(a,c),y1,z1],'iron',{r});};
  b('grip',6.1,7.1,2.2,3.3,6.6,9.4);b('grip_a',6.13,7.08,2.5,4.4,5.6,6.6,['x',-45,[8,3.3,6.2]]);b('grip_b',6.13,7.08,2.5,4.4,9.4,10.4,['x',45,[8,3.3,9.8]]);b('mount_a',5.9,6.9,3.6,4.8,4.6,6);b('mount_b',5.9,6.9,3.6,4.8,10,11.4);}
 m.paint=c=>{const{e,p,fn,i,j,w,h,N}=c;
  if(c.m==='wood'||c.m==='wood2'){
   const along=Math.floor(p[0]*.55),row=e.name.startsWith('lid')?+e.name.slice(9):Math.floor(p[1]);
   if(fn==='west'||fn==='east'){const z=Math.floor(p[2]);if(z%2===0)c.lv-=.7;}
   else{const g=hash(along,row*9,p[1]>5.5?3:7);if(g<.3)c.lv-=.9;else if(g>.8)c.lv+=.7;
    if(e.name==='body'&&j===h-1)c.lv-=1; if(c.r2>.95)c.lv=0;}
   if(c.edge&&c.r2>.85)c.lv+=1;}
  if(c.m==='iron'){if(/strap|post/.test(e.name)&&w<=2&&h>2&&(e.name==='post'?j===1:j===1||j===h-2)&&i===0)c.lv=4;
   if(/band/.test(e.name)&&w<=2&&h>1&&j===0)c.lv=/(1|3|5|7)$/.test(e.name)?3.6:2.4;
   if(/rail/.test(e.name)&&i%3===1&&j===0)c.lv=3.6; if(c.r2>.9&&w*h>3){c.col=hex(c.r>.5?'#6b3f2a':'#8a5233');return;}}
  if(c.m==='gold'){c.dirt=0;if(e.name==='lock_plate')c.lv=Math.max(c.lv,j===h-1?1:2); if(e.name==='lock_plate'&&fn==='north'&&(i===0||i===w-1)&&(j===0||j===h-1))c.lv=0;}
  if(e.name==='keyhole'){c.lv=1;}};
 m.display=disp({guiT:[0,1.5,0],headT:[0,13,0],guiS:[.95,.95,.95]});m.build();}
// ---------- PAINTING
{const m=new Model('painting');m.dirt=hex('#4a3216');m.lift={gold:.45};m.dirtTop=3;
 m.group='canvas';m.box('canvas',[2.3,2.3,7.9],[13.7,10.7,9],'canvas').box('back',[1,1.3,8.4],[15,11.7,9.5],'canvas');
 m.group='frame';
 const fr=(n,o,wd,z0,z1,rot)=>{ // o = inset from outer rect 0..16 x .5..12.5
  const x0=.2+o,x1=15.8-o,y0=.6+o,y1=12.4-o,k=.02;const z=(z0+z1)/2;
  m.box(n+'_top',[x0,y1-wd,z0],[x1,y1,z1],'gold',{r:rot?['x',45,[8,y1-wd/2,z]]:null}).box(n+'_bottom',[x0,y0,z0],[x1,y0+wd,z1],'gold',{r:rot?['x',45,[8,y0+wd/2,z]]:null});
  m.box(n+'_right',[x0+k,y0+k,z0+k],[x0+wd,y1-k,z1-k],'gold',{r:rot?['y',45,[x0+wd/2,6,z]]:null}).box(n+'_left',[x1-wd,y0+k,z0+k],[x1-k,y1-k,z1-k],'gold',{r:rot?['y',45,[x1-wd/2,6,z]]:null});};
 fr('outer',0,1.3,7.2,9.4);fr('bead',.75,1,6.9,7.9,true);fr('lip',1.3,1,7.35,8.8);
 m.group='corners';for(const[x,y]of[[1.5,1.9],[14.5,1.9],[1.5,11.1],[14.5,11.1]]){m.box('corner_plate',[x-1.5,y-1.5,6.7],[x+1.5,y+1.5,8],'gold').box('corner_diamond',[x-.85,y-.85,6.2],[x+.85,y+.85,7.3],'gold',{r:['z',45,[x,y,7]]});}
 m.group='crest';for(const a of[0,22.5,-22.5,45,-45])m.box('petal',[7.5,11.6,6.7+Math.abs(a)/300],[8.5,14-Math.abs(a)/60,8.2-Math.abs(a)/300],'gold',{r:a?['z',a,[8,11.4,7]]:null});
 m.box('crest_boss',[7.1,11,6.2],[8.9,12.6,7.6],'gold').box('scroll_l',[9.2,11.9,6.9],[12.4,12.9,8.3],'gold',{r:['z',-22.5,[9.4,12.4,7]]}).box('scroll_r',[3.6,11.9,6.9],[6.8,12.9,8.3],'gold',{r:['z',22.5,[6.6,12.4,7]]});
 m.group='trim';m.box('foot_boss',[7.2,.4,6.4],[8.8,2,7.6],'gold',{r:['z',45,[8,1.2,7]]}).box('foot_l',[9,.56,6.7],[11,1.7,7.8],'gold').box('foot_r',[5,.56,6.7],[7,1.7,7.8],'gold');
 for(const x of[1.2,14.8])m.box('side_boss',[x-.7,5.8,6.5],[x+.7,7.2,7.6],'gold',{r:['z',45,[x,6.5,7]]});
 const pic=['aabbccbaaab','abwwbbbbwwb','bbbwwbmbbbb','bbbbbmsmbcc','msnmnnnntnn','gGhgGGhgtTg','GgGhfGghGGh','gGfgGgGgGfg'];
 const P={a:'#3f7fc4',b:'#67a8dc',c:'#a5d2e6',w:'#fbf6e6',s:'#f4f3ee',m:'#8390ab',n:'#566585',g:'#5c9a3d',G:'#437a34',h:'#93c052',t:'#27502d',T:'#1c3c26',f:'#f0c74a'};
 m.paint=c=>{const{e,p,fn,i,j,w,h}=c;
  if(e.name==='canvas'&&fn==='north'){const ch=pic[Math.min(pic.length-1,Math.round(j*(pic.length-1)/(h-1)))][Math.min(10,i)];let q=hex(P[ch]);if(c.r2>.9)q=mix(q,hex('#7c6a4c'),.25);if(j===0||i===0)q=mix(q,hex('#22202c'),.28);c.col=q;return;}
  if(e.name==='back'&&(i===0||j===0||i===w-1||j===h-1||i===Math.floor(w/2)))c.lv-=1.2; else if(e.name==='back'){if(j%3===0)c.lv-=.7; if(c.r2>.8)c.lv+=.9; if(c.r2<.12)c.lv-=.9;}
  if(c.m==='gold'){if(/outer|lip/.test(e.name)&&(w>5||h>5)){if((w>h?i:j)%3===0)c.lv-=.8;}
   if(e.name==='corner_plate'&&fn==='north'&&(i===1||j===1))c.lv+=.8; if(e.name==='petal'&&e.r&&Math.abs(e.r[1])===22.5)c.lv-=.9;
   if(/bead/.test(e.name)&&(w>h?i:j)%2)c.lv+=1; if(c.r2>.94&&w*h>4){c.col=hex('#7d4a34');return;}}};
 m.display=disp({guiR:[0,180,0],guiT:[0,1,0],fixT:[0,1,0],headT:[0,13,0],tpR:[75,180,0],fpR:[0,195,0]});m.build();}
// ---------- ORB
{const m=new Model('orb');m.dirtTop=0;const C=7;
 m.group='gem';m.disc('gem_mid',14,C-2.2,C+2.2,'gem',{n:16,e:.008});
 for(const s of[1,-1]){const d=(n,D,a,b,k)=>m.disc(n+(s>0?'_t':'_b'),D,s>0?C+a:C-b,s>0?C+b:C-a,'gem',{n:k,e:.008});
  d('gem_a',12.7,2.1,3.7,16);d('gem_b',10.5,3.6,5.1,8);d('gem_c',7.6,5,6.2,8);d('gem_d',4.4,5.9,7,8);}
 m.group='band';m.disc('band',16,C-.9,C+.9,'gold',{n:16,e:.01});
 m.group='ring';{const r=7.75,s=r*Math.tan(Math.PI/16);let i=0;const o=(f,t,a)=>{const k=.012*i++;m.box('ring'+i,[...f,7.2+k],[...t,8.8-k],'gold',{r:a?['z',a,[8,C,8]]:null});};
  for(const a of[0,22.5,-22.5,45,-45])o([8-s,C+r-1.7],[8+s,C+r],a);o([8+r-1.7,C-s],[8+r,C+s],22.5);o([8-r,C-s],[8-r+1.7,C+s],-22.5);}
 m.group='finial';m.box('finial_base',[6.9,14.3,6.9],[9.1,15.3,9.1],'gold').box('finial_base45',[6.9,14.32,6.9],[9.1,15.28,9.1],'gold',{r:['y',45,[8,14,8]]}).box('finial_gem',[7.4,15,7.4],[8.6,16.2,8.6],'gem',{r:['y',45,[8,15,8]]});
 m.group='studs';for(const[x,z]of[[8,.3],[8,15.7],[.3,8],[15.7,8]]){const a=x===8;m.box('stud',[x-(a?.8:.5),C-.8,z-(a?.5:.8)],[x+(a?.8:.5),C+.8,z+(a?.5:.8)],'gem',{r:[a?'z':'x',45,[x,C,z]]});}
 const Lt=[.45,.6,-.66];
 m.paint=c=>{const{e,p,N,r,r2}=c;
  if(e.name.startsWith('gem')){const d=[(p[0]-8)/7,(p[1]-C)/7,(p[2]-8)/7],k=d[0]*Lt[0]+d[1]*Lt[1]+d[2]*Lt[2];
   let v=1.9+k*1.5+(r-.5)*.35; if(c.edge&&c.j===0)v+=.4;
   const back=-k; if(back>.72)v+=1.1; // light passing through to the far side
   const fac=Math.sin(d[0]*7+d[1]*5)*Math.sin(d[2]*7-d[1]*4);if(fac>.55)v+=.8;if(fac<-.6)v-=.7;
   if(k>.935){c.col=hex(k>.975?'#fff4ff':'#f3c8ff');return;}
   if(r2>.965){c.col=hex('#ff9df2');return;}
   c.lv=v;}
  if(e.name==='stud'||e.name==='finial_gem')c.lv+=1;
  if(c.m==='gold'){if(/band/.test(e.name)&&Math.abs(N[1])<.5&&c.i===1&&c.j===0)c.lv=4;if(r2>.93)c.lv-=1.3;}};
 m.display=disp({guiR:[22,205,0],guiS:[.95,.95,.95]});m.build();}
