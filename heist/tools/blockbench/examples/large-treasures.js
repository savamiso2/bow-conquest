/*
 large-treasures.js - 大物15種の定義(立像 棺 聖像 樽 時計 王冠 金庫 卵 座像 甲冑 地球儀 玉座 竪琴 竜の頭骨 船)
 使い方: node examples/large-treasures.js [名前 ...]   例: node examples/large-treasures.js safe harp
 新しいモデルを作るときは、形が近いものを探して写すと早い
*/
const{Model,RAMPS,hex,mix,hash,disp,side,wear,grain,pix,run}=require('../scripts/kit.js');
const defs={
statue(m){m.lift={gold:.4,stone:.1};m.dirtTop=3;m.max=[10,26,10];
 m.group='pedestal';m.disc('ped',6.6,0,1.6,'stone').disc('ped2',5.4,1.6,2.7,'gold');
 m.group='legs';m.box('foot_l',[8.2,2.6,5.4],[10,3.8,8.8],'gold').box('foot_r',[6,2.6,6.2],[7.8,3.8,9.6],'gold').box('shin_l',[8.3,3.6,6.8],[9.9,6.6,8.7],'gold').box('shin_r',[6.1,3.6,7.4],[7.7,6.6,9.3],'gold').box('thigh_l',[8.1,6.2,6.4],[10.2,9.4,9],'gold').box('thigh_r',[5.8,6.2,7],[7.9,9.4,9.6],'gold');
 m.group='body';m.box('kilt',[5.4,8.4,6],[10.6,10.8,10.2],'gold').box('kilt_front',[6.9,7,5.2],[9.1,11,6.6],'gold').sym('kilt_flare',[9.4,7.6,6.2],[11,10.6,10],'gold',['z',22.5,[10,10.6,8]]).box('belt',[5.1,10.6,5.7],[10.9,11.8,10.4],'bronze').box('waist',[5.7,11.6,6.2],[10.3,14,10],'gold').box('chest',[4.6,13.6,5.7],[11.4,17.4,10.5],'gold').sym('pec',[8.2,14.4,5],[10.9,16.8,6.2],'gold').box('collar',[5.4,16.4,5.2],[10.6,17.8,10.7],'bronze');
 m.box('cape',[5,8,10.2],[11,17.2,11.4],'gold').box('cape_low',[4.7,4.8,10.4],[11.3,8.6,11.6],'gold',{r:['x',-22.5,[8,8.4,11]]});
 m.group='arms';m.box('shoulder_up',[10.6,15.4,6.6],[12.8,18,9.6],'gold').box('arm_up',[11.1,17.4,7.1],[12.8,21,9.1],'gold').box('bracer_up',[10.95,19.4,6.95],[12.95,20.6,9.25],'bronze').box('hand_up',[11.15,20.8,7.2],[12.85,22.5,9],'gold').box('torch',[11.4,22,7.5],[12.6,24,8.7],'bronze').box('star',[11.05,23.3,7.2],[12.75,25.0,8.9],'teal',{r:['y',45,[11.9,24,8.05]]}).box('star_top',[11.4,24.8,7.5],[12.5,26,8.6],'gold');
 m.box('shoulder_dn',[3.2,14.6,6.6],[5.4,17.4,9.6],'gold').box('arm_dn',[3.3,11.4,7],[5,15,9.1],'gold').box('fore_dn',[3.3,10.2,4.4],[5,12,8.4],'gold',{r:['x',22.5,[4,11.2,7.6]]}).ring('shield','z',2.2,0,3.4,4.8,[5.3,10.6,4],'gold',{n:8,arc:t=>1}).box('shield_boss',[4.7,10,3],[5.9,11.2,4.2],'teal',{r:['z',45,[5.3,10.6,3.6]]});
 m.group='head';m.box('neck',[6.8,17.2,6.8],[9.2,18.6,9.4],'gold').box('head',[5.4,18.2,5.4],[10.6,23,10.6],'gold').box('nose',[7.5,19.6,4.4],[8.5,21.2,5.8],'gold',{r:['x',22.5,[8,21.2,5.4]]}).box('brow',[5.6,21,4.8],[10.4,22,6],'gold').box('chin',[7,17.9,5],[9,18.9,6.4],'gold').box('hair',[5,19,8],[11,23.4,11],'bronze').box('band',[5,22.2,5],[11,23.4,11],'bronze');
 for(const[a,y]of[[0,26],[22.5,25.5],[-22.5,25.5]])m.box('crest',[7.3,22.6,6.4+Math.abs(a)/900],[8.7,y,8.2-Math.abs(a)/900],'gold',{r:a?['z',a,[8,21,7]]:null});
 m.paint=c=>{const{e,p,fn,i,j,w,h}=c;
  if(e.name==='head'&&fn==='north'){const f=['.....','.....','.K.K.','.MMM.','.....'][j]?.[i];if(f==='K'){c.col=hex('#3a1a10');return;}if(f==='M'){c.lv=.6;}}
  if(/cape/.test(e.name)&&(Math.floor(p[0])%2))c.lv-=1;if(/kilt/.test(e.name)&&side(c)&&i%2)c.lv-=.9;if(e.name.startsWith('shield')&&fn==='north'&&Math.hypot(p[0]-5.3,p[1]-10.6)>1.6)c.lv-=.9;
  if(c.m==='gold'||c.m==='bronze'){if(e.name==='chin')c.lv-=.9;if(c.r2>.97||(c.r2>.86&&p[1]<5)){c.col=hex(c.r>.5?'#4f8a6c':'#36685a');return;}}wear(c);};
 m.display=disp(10,26,10);},
coffin(m){m.lift={stone:.25,iron:.2};m.dirt=hex('#45483a');m.dirtTop=4;m.noise=.2;m.max=[32,9,11];m.turn=true;
 m.group='case';m.box('plinth',[2.8,0,-7.7],[13.2,1.5,23.7],'stone').box('case',[3.5,1.4,-7],[12.5,4.4,23],'stone').box('rim',[2.8,4,-7.7],[13.2,5.2,23.7],'stone');for(const z of[-3.4,1.6,6.6,11.6,16.6])m.sym('pilaster',[12,1.4,z],[13.1,4.2,z+1.8],'stone');
 m.group='lid';m.box('lid',[3.3,5.1,-7.2],[12.7,6.3,23.2],'stone').box('lid_top',[4.3,6.1,-6.2],[11.7,7,22.2],'stone');
 m.group='relief';m.box('nemes',[5,6.8,-5.6],[11,8,-.6],'stone').sym('nemes_wing',[9.8,6.7,-4.6],[11.6,7.7,1],'stone',['y',22.5,[10.6,7,-2]]).box('face',[6,7.4,-4.6],[10,8.5,-.4],'marble').box('nose',[7.5,8,-2.9],[8.5,9,-1.3],'marble').box('beard',[7.4,7,-.6],[8.6,8.1,2],'marble').box('crown',[6.6,7.4,-6],[9.4,8.7,-4.8],'stone')
  .box('torso',[4.9,6.8,.6],[11.1,7.7,8.4],'stone').sym('shoulder',[9.6,6.8,.8],[11.7,7.9,3.2],'stone',['y',-22.5,[10.6,7,2]]).box('arm_a',[4.9,7.2,4],[11.1,8.4,5.5],'marble',{r:['y',22.5,[8,7.8,4.8]]}).box('arm_b',[4.9,7.3,4],[11.1,8.6,5.5],'marble',{r:['y',-22.5,[8,7.8,4.8]]}).box('robe',[5.5,6.8,8],[10.5,7.6,18.4],'stone').box('robe_fold',[7.4,7,8],[8.6,8.2,18],'stone').sym('robe_edge',[9.3,7,9],[10.3,7.9,18],'stone').box('foot_slab',[5.6,6.8,18],[10.4,8,20.8],'stone').sym('foot',[8.2,7.4,18],[10,8.8,20.2],'marble',['y',22.5,[9,8,19]]);
 m.group='metal';for(const z of[-8,21.4]){m.sym('corner',[11.1,1.1,z],[13.5,5.5,z+2.6],'iron');m.sym('corner_stud',[12.2,2.6,z<0?-6.9:22.1],[13.5,3.7,z<0?-5.8:23.2],'bronze');}
 m.paint=c=>{const{e,p,fn,i,j,w,h}=c;
  if(e.name==='case'&&side(c)&&j===1){const g=hash(Math.floor(p[2]),Math.floor(p[0]),9);if(g>.35){c.m=g>.8?'teal':'ebony';c.lv=g>.8?2:1.6;}return;}
  if(e.name==='rim'&&side(c)&&(Math.floor(p[2]+p[0]+40)%4===0))c.lv-=1.2;
  if(e.name==='lid_top')c.lv-=1.3;if(/^(lid|plinth|case)$/.test(e.name))c.lv-=.5;
  if(e.name==='face'&&fn==='up'){if((i===0||i===w-1)&&j===2){c.col=hex('#3f404e');return;}if(j===h-1){c.lv=1;}}
  if(/nemes|robe/.test(e.name)&&fn==='up'&&Math.floor(p[2]+20)%2)c.lv-=.9;
  if(c.m==='iron'&&c.r2>.82){c.col=hex(c.r>.5?'#6b3f2a':'#8a5233');return;}
  if(c.m!=='iron'){const v=Math.sin(p[2]*.8+Math.sin(p[0]*1.3)*1.6+p[1]);if(Math.abs(v)<.08)c.lv-=1.4;if(c.r2>.975&&c.m==='stone'){c.col=hex('#7d8468');return;}}wear(c);};
 m.display=disp(32,9,11,{guiR:[30,205,0]});},
idol(m){m.lift={gold:.4,wood:.5,velvet:.4};m.max=[8,14,8];m.dirtTop=2;
 m.group='base';m.box('base',[4.1,0,4.1],[11.9,1.4,11.9],'ebony').box('base2',[4.7,1.3,4.7],[11.3,2.4,11.3],'gold');
 m.group='body';m.disc('robe',5.6,2.3,5.4,'wood').disc('robe_up',4.6,5.4,8.2,'wood').disc('sash',5.9,4.6,5.8,'velvet').box('sash_tail',[8.4,2.5,4.7],[9.8,5.4,5.8],'velvet',{r:['z',22.5,[9.1,5.2,5.2]]}).box('sash_cross',[5.4,6.1,5.1],[10.6,7.2,6.3],'velvet',{r:['z',45,[8,6.7,5.7]]}).box('knot',[8.3,4.5,4.3],[9.9,6,5.6],'velvet',{r:['z',45,[9.1,5.2,5]]});
 m.group='arms';m.box('yoke',[4.3,7.6,7],[11.7,8.8,9],'gold').sym('hand',[8.1,5.7,4.4],[9.4,7.4,6],'gold');
 m.group='head';m.box('head',[5.8,8.4,5.8],[10.2,12,10.2],'wood').box('mask',[6.2,8.6,5],[9.8,11.4,6.2],'gold').box('nose',[7.5,9.2,4.2],[8.5,10.6,5.4],'gold').box('crown',[5.4,11.4,5.4],[10.6,12.5,10.6],'gold').box('crown45',[6.1,11.42,6.1],[9.9,12.9,9.9],'gold',{r:['y',45,[8,12,8]]}).box('topknot',[7.1,12.4,7.1],[8.9,14,8.9],'wood',{r:['y',45,[8,13,8]]});
 m.group='bells';const bell=(x,y,z,a)=>{const r=['x',a,[x,y+2.2,z]];m.box('bell_loop',[x-.5,y+1.7,z-.5],[x+.5,y+2.7,z+.5],'bronze',{r}).box('bell',[x-.8,y+.5,z-.8],[x+.8,y+2,z+.8],'gold',{r}).box('bell_lip',[x-1.05,y-.4,z-1.05],[x+1.05,y+.7,z+1.05],'gold',{r});};
 bell(10.9,5.0,7.6,22.5);bell(5.1,5.0,7.6,-22.5);bell(10.9,8.8,8,-22.5);bell(5.1,8.8,8,22.5);
 m.paint=c=>{const{e,p,fn,i,j,w,h}=c;
  if(e.name==='mask'&&fn==='north'){if(j===1&&(i===0||i===w-1)){c.col=hex('#2a1210');return;}if(j===h-1&&i>0&&i<w-1){c.lv=.8;}}
  if(e.name==='bell_lip'&&side(c))c.lv+=.7;if(c.m==='velvet'&&i%3===2){c.m='gold';c.lv=2.4;}if(e.name==='base2'&&side(c)&&i%2)c.lv-=1;
  if(/wood|ebony/.test(c.m))grain(c);else wear(c);};
 m.display=disp(8,14,8);},
barrel(m){m.lift={wood:.35,iron:.2,gold:.2};m.max=[12,14,12];m.dirtTop=3;
 m.group='staves';m.disc('st_a',9.6,.4,2.4,'wood',{n:16}).disc('st_b',10.8,2.4,5,'wood',{n:16}).disc('st_c',11.4,5,9,'wood',{n:16}).disc('st_d',10.8,9,11.6,'wood',{n:16}).disc('st_e',9.6,11.6,13,'wood',{n:16});
 m.group='rims';m.ring('rim_t','y',4.8,3.7,12.8,14,[8,0,8],'wood',{n:8}).ring('rim_b','y',4.8,3.7,0,1.2,[8,0,8],'wood',{n:8,arc:t=>1});
 m.group='hoops';m.disc('hoop_m',12,6.3,7.7,'iron',{n:8}).disc('hoop_t',11.3,10.2,11.4,'iron',{n:8}).disc('hoop_b',11.3,2.6,3.8,'iron',{n:8});
 m.group='tap';m.box('tap',[7.4,1,2.1],[8.6,2.2,4],'gold').box('tap_spout',[7.45,.1,2.05],[8.55,1.4,3.1],'gold').box('tap_key',[7.1,2,2.6],[8.9,3,4],'gold',{r:['y',45,[8,2.5,3.5]]}).box('bung',[7.1,8.2,2.05],[8.9,10,3.2],'wood2',{r:['z',45,[8,9.1,2.6]]});
 m.paint=c=>{const{e,p,fn,i,j,w,h,N}=c;
  if(/^st_|^rim/.test(e.name)){if(side(c)){c.lv=2.3+(c.r-.5)*.5-(p[1]<2?.4:0)+(/^rim/.test(e.name)&&j===0?.8:0);const a=Math.floor((Math.atan2(p[2]-8,p[0]-8)/Math.PI+1)*12+.01);const g=hash(a,7,7);if(g<.33)c.lv-=.8;else if(g>.72)c.lv+=.7;if(hash(a,Math.floor(p[1]*.7),4)>.86)c.lv-=.9;}
   else if(/^st_/.test(e.name)){c.lv=(Math.floor(p[0])%2?1.2:1.9)+(c.r-.5)*.6;}
   if(p[1]<4&&p[2]<5&&Math.abs(p[0]-8)<2&&c.r2>.6){c.col=hex('#5b1a24');return;}if(c.r2<.04)c.lv-=1;return;}
  if(/hoop/.test(e.name)){if(side(c)&&i%3===1)c.lv=3.7;if(c.r2>.86){c.col=hex(c.r>.5?'#6b3f2a':'#8a5233');return;}}wear(c);};
 m.display=disp(12,14,12);},
clock(m){m.lift={gold:.4,ebony:.7,cloth:.5,wood:.35};m.max=[10,28,8];
 m.group='plinth';m.box('plinth',[3,0,4],[13,1.7,12],'ebony').box('cabinet',[3.6,1.6,4.9],[12.4,7.4,11.6],'wood').box('panel',[4.9,2.6,4.2],[11.1,6.6,5.4],'wood2').box('panel_gem',[7.2,3.8,4.02],[8.8,5.4,5],'gold',{r:['z',45,[8,4.6,4.5]]}).box('mold1',[3.1,7.2,4.2],[12.9,8.4,11.8],'gold');
 m.group='trunk';m.box('trunk',[4.6,8.4,7.2],[11.4,17,11],'dark').sym('stile',[10.3,8.4,5.2],[11.8,17,8],'wood').box('rail_low',[5.6,8.4,5.3],[10.4,9.5,7.4],'wood').box('rail_top',[5.6,15.7,5.3],[10.4,17,7.4],'wood').sym('trunk_side',[10.8,8.4,7.8],[12,17,11.4],'wood').box('trunk_back',[4.4,8.4,10.6],[11.6,17,11.7],'wood2').box('rod',[7.5,11.5,6.1],[8.5,16,7.1],'gold').ring('bob','z',1.6,0,5.7,7,[8,11.4,6],'gold',{n:8}).box('weight',[9.2,12.6,6.2],[10.2,15.4,7.4],'bronze');
 m.group='hood';m.box('mold2',[3.1,16.4,4.4],[12.9,17.5,11.9],'gold').box('hood',[3.7,17.4,5.4],[12.3,25,11.5],'wood').sym('hood_post',[11.5,17.4,4.9],[12.7,25,6.2],'ebony').box('dial_back',[4.6,17.8,5.1],[11.4,24.6,6.2],'cloth').box('dial',[5,18.2,4.95],[11,24.2,6],'cloth').ring('bezel','z',4.1,3.05,4.55,5.7,[8,21.2,5],'gold').box('hand_m',[7.5,20.9,4.2],[8.5,23.7,5.2],'dark').box('hand_h',[7.5,20.9,4.3],[8.5,22.9,5.3],'dark',{r:['z',-45,[8,21.2,4.8]]}).box('hub',[7.4,20.6,4.02],[8.6,21.8,5],'gold',{r:['z',45,[8,21.2,4.5]]});
 m.group='crown';m.box('mold3',[3,24.8,4.3],[13,26,12],'gold').sym('pediment',[8.8,25.5,5.4],[12.6,26.7,9.4],'wood',['z',-22.5,[12.2,26,7]]).box('crown_block',[7,25.8,5],[9,27,9.6],'ebony').box('finial',[7.3,26.6,6],[8.7,28,7.4],'gold',{r:['y',45,[8,27,6.7]]}).sym('finial_side',[11.4,25.9,5.2],[12.5,27.4,6.3],'gold',['y',45,[11.95,26,5.75]]);
 m.paint=c=>{const{e,p,fn,i,j,w,h}=c;
  if(e.name==='dial'&&fn==='north'){pix(c,['..KK..','.K..K.','K....K','K....K','.K..K.','..KK..'],{K:'#3a2a30'});if(c.col)return;c.lv=3.3;return;}
  if(e.name==='trunk'&&fn==='north'){c.lv=1;if((i-j+20)%7===0){c.col=hex('#4a5a70');return;}if((i-j+20)%7===1){c.col=hex('#2c3546');return;}}
  if(e.name==='panel'&&fn==='north'&&(i===0||i===w-1||j===0||j===h-1)){c.m='gold';c.lv=2;return;}
  if(/mold/.test(e.name)&&side(c)&&i%2)c.lv-=.9;if(/wood|ebony/.test(c.m))grain(c);else wear(c);};
 m.display=disp(10,28,8);},
crown(m){m.lift={gold:.45,velvet:.4,teal:.4};m.max=[9,7,9];m.dirtTop=0;
 m.group='ring';m.ring('band','y',4.25,3.2,.8,3,[8,0,8],'gold').ring('trim','y',4.45,3.3,0,1.1,[8,0,8],'gold',{n:8});
 m.group='velvet';m.disc('cap',6.6,.6,3.6,'velvet').disc('cap_top',5,3.6,4.7,'velvet').box('cap_button',[7.3,4.5,7.3],[8.7,5.6,8.7],'gold',{r:['y',45,[8,5,8]]});
 m.group='points';for(let k=0;k<8;k++){const q=k>>1,big=k%2===0,a=big?0:45,H=big?5.4:4.6,b=[[-.95,-4.2,.95,-3.1],[3.1,-.95,4.2,.95],[-.95,3.1,.95,4.2],[-4.2,-.95,-3.1,.95]][q];
  m.box('point',[8+b[0],2.6,8+b[1]],[8+b[2],H-1,8+b[3]],'gold',{r:a?['y',a,[8,3,8]]:null});const nz=b[2]-b[0]>1.5;const s=nz?[-.5,.5,b[1],b[3]]:[b[0],b[2],-.5,.5];m.box('point_top',[8+s[0],H-1.1,8+s[2]],[8+s[1],H+(big?.2:.3),8+s[3]],'gold',{r:a?['y',a,[8,3,8]]:null});
  if(big){const cx=8+(b[0]+b[2])/2,cz=8+(b[1]+b[3])/2;m.box('pearl',[cx-.55,5.65,cz-.55],[cx+.55,6.75,cz+.55],'cloth',{r:[nz?'z':'x',45,[cx,6.2,cz]]});}
  const g=[[-.6,-4.5,.6,-3.6],[3.6,-.6,4.5,.6],[-.6,3.6,.6,4.5],[-4.5,-.6,-3.6,.6]][q];if(big)m.box('gem_'+'rgbg'[q],[8+g[0],1.4,8+g[1]],[8+g[2],2.6,8+g[3]],['velvet','teal','lapis','teal'][q],{r:[nz?'z':'x',45,[8+(g[0]+g[2])/2,2,8+(g[1]+g[3])/2]]});}
 m.paint=c=>{const{e,p,fn,i,j,w,h}=c;
  if(/^gem/.test(e.name)){c.lv=j===0?3.6:2.2;return;}if(e.name==='pearl'){c.lv=j===0?4:2.8;return;}
  if(e.name.startsWith('trim')&&side(c)&&i%2)c.lv-=1.1;if(/^band/.test(e.name)&&side(c)&&Math.hypot(p[0]-8,p[2]-8)>4&&j===0&&c.r2>.55){c.m=['velvet','lapis','teal'][Math.floor(c.r*2.99)];c.lv=3;return;}if(e.name==='point_top'&&h>1&&j===1)c.lv-=.6;if(c.m==='velvet'&&i%2)c.lv-=.6;wear(c);};
 m.display=disp(9,7,9);},
safe(m){m.lift={steel:-.35,iron:.15,gold:.3};m.dirt=hex('#5a3a28');m.dirtTop=4;m.max=[14,16,13];
 m.group='body';for(const z of[3,11.8])m.sym('foot',[11.6,0,z],[14.4,1.5,z+2.5],'iron');m.box('body',[1.6,1.3,3.6],[14.4,15.4,14.1],'steel').box('top_plate',[1.1,14.6,3.1],[14.9,15.9,14.5],'iron').box('base_plate',[1.1,1.2,3.1],[14.9,2.6,14.5],'iron').sym('edge',[13.2,2.4,3.05],[14.95,14.8,4.8],'iron').sym('edge_back',[13.2,2.4,12.7],[14.9,14.8,14.45],'iron').sym('side_panel',[13.8,4.2,6.2],[14.8,13,11.4],'steel').box('back_panel',[4,4.2,13.4],[12,13,14.5],'steel');
 m.group='door';m.box('door',[3,2.9,2.8],[13,14.3,4.4],'steel').box('door_panel',[4.4,4.2,2.4],[11.6,13,3.6],'steel').box('door_bar_t',[4,12,2.2],[12,13.2,3.4],'iron').box('door_bar_b',[4,3.9,2.2],[12,5.1,3.4],'iron');for(const y of[4.4,10.8]){m.box('hinge',[12.4,y,2.1],[14,y+2,3.7],'iron').box('hinge45',[12.6,y+.02,2.3],[13.8,y+1.98,3.5],'iron',{r:['y',45,[13.2,y,2.9]]});}
 m.group='lock';m.ring('dial','z',1.9,0,2,3.2,[8,9.9,2.6],'iron',{n:8}).box('dial_in',[7,8.9,1.7],[9,10.9,2.7],'gold').box('dial_in45',[7,8.9,1.72],[9,10.9,2.7],'gold',{r:['z',45,[8,9.9,2.2]]}).box('dial_mark',[7.5,11.4,1.8],[8.5,12.4,2.9],'velvet');
 for(const a of[0,45,-45])m.box('wheel',[5.6,6.3,1.8+Math.abs(a)/900+(a<0?.03:0)],[10.4,7.3,2.8],'gold',{r:a?['z',a,[8,6.8,2.3]]:null});m.box('wheel_v',[7.5,4.4,1.86],[8.5,9.2,2.8],'gold').box('wheel_hub',[7.2,6,1.5],[8.8,7.6,2.8],'gold',{r:['z',45,[8,6.8,2.2]]});
 m.group='rivets';for(const y of[3.6,13])m.sym('rivet',[13.5,y-.5,2.6],[14.6,y+.6,3.6],'bronze',['z',45,[14.05,y+.05,3]]);m.box('badge',[6.6,13.2,2.3],[9.4,14.3,3.4],'gold');
 m.paint=c=>{const{e,p,fn,i,j,w,h}=c;
  if(c.m==='steel'){const a=RAMPS.paint;c.m='paint';if(c.r2>.975||(c.edge&&c.r2>.87)){c.m='steel';c.lv=c.r>.5?3:2;return;}if(c.r2<.02){c.col=hex('#7a4a35');return;}if(/panel/.test(e.name)&&(i===0||j===0))c.lv+=.4;}
  if(c.m==='iron'){if(side(c)&&w>3&&i%3===1&&/plate|bar/.test(e.name))c.lv=3.7;if(/^edge/.test(e.name)&&i===0&&j%3===1)c.lv=3.7;if(c.r2>.93){c.col=hex('#7a4a35');return;}}
  if(e.name==='badge'&&fn==='north'&&i%2===0)c.lv-=1.2;wear(c);};
 m.display=disp(14,16,13);},
egg(m){m.lift={scale:.3};m.max=[10,14,10];m.dirtTop=0;
 m.group='shell';const d=(n,D,a,b,k)=>m.disc(n,D,a,b,'scale',{n:k,e:.008});d('e1',4.8,0,1.1,8);d('e2',7.2,1.1,2.5,8);d('e3',9,2.5,4.2,16);d('e4',9.8,4.2,7.6,16);d('e5',9,7.6,9.6,16);d('e6',7.4,9.6,11.4,8);d('e7',5.4,11.4,12.9,8);d('e8',3.2,12.9,14,8);
 m.group='scales';const row=(n,R,y,hh,off)=>{for(let k=0;k<8;k++){const q=(k>>1),a=(k%2?45:0)+off,A=a>45?a-90:a;const b=[[-.9,-R,.9,-R+1.2],[R-1.2,-.9,R,.9],[-.9,R-1.2,.9,R],[-R,-.9,-R+1.2,.9]][q];m.box(n,[8+b[0],y,8+b[1]],[8+b[2],y+hh,8+b[3]],'scale',{r:A?['y',A,[8,y,8]]:null});}};
 row('sc_a',4.85,8,1.5,0);row('sc_b',4.05,10,1.4,22.5);row('sc_c',4.85,2.7,1.4,22.5);
 m.box('crack_a',[7.3,6.4,2.95],[8.4,8.9,4.2],'glow',{r:['z',22.5,[8,7.6,3.5]]}).box('crack_b',[7.6,4.6,2.95],[8.7,7,4.2],'glow',{r:['z',-45,[8,5.8,3.5]]});
 m.paint=c=>{const{e,p,fn,i,j,w,h,N}=c;const a=Math.atan2(p[2]-8,p[0]-8);
  if(c.m==='glow'){c.lv=fn==='north'?3+(i+j)%2:2;return;}
  if(side(c)&&!/^sc_/.test(e.name))c.lv=2+(p[1]-6)*.07+N[0]*.2-N[2]*.25+(c.r-.5)*.4;const row=Math.floor(p[1]*.95),col=Math.floor((a/Math.PI+1)*8+(row%2)*.5);if(side(c)){const f=((a/Math.PI+1)*8+(row%2)*.5)%1;if(f<.25)c.lv-=1.1;else if(f>.45&&f<.8)c.lv+=.6;}
  if(hash(col,row,5)>.8){c.m='velvet';c.lv+=.1;}
  const cx=8+Math.sin(p[1]*2.1)*1.1;if(p[2]<5.5&&Math.abs(p[0]-cx)<.65&&p[1]>3&&p[1]<11){c.m='glow';c.lv=p[1]>5&&p[1]<9?2.9:1.6;return;}if(p[2]<5.5&&Math.abs(p[0]-cx)<1.5&&p[1]>3&&p[1]<11)c.lv-=.8;
  if(/^sc_/.test(e.name)&&j===0)c.lv+=.7;};
 m.display=disp(10,14,10);},
golden_idol(m){m.lift={gold:.35,teal:.6};
 m.group='pedestal';m.box('base1',[2,0,3],[14,2,13],'stone').box('base2',[3,2,4],[13,3.6,12],'stone').box('tablet',[5.5,.4,2.4],[10.5,3,4.2],'stone');
 m.group='legs';m.sym('thigh',[8.6,3.6,4.8],[13,6,9.6],'gold').sym('knee',[11,3.6,4.2],[13.6,6.4,7],'gold',['y',45,[12.3,5,5.6]]).sym('foot',[8.1,3.6,3.4],[10.8,5,5.2],'gold',['y',-22.5,[9.4,4,4.4]]);
 m.group='torso';m.box('torso',[5,5.5,6.2],[11,12,11],'gold').box('belly',[5.6,5.8,5.4],[10.4,10,7],'gold').box('back_plate',[5.8,6,10.4],[10.2,17,12],'gold').box('collar',[4.6,11,5.6],[11.4,12.6,11.3],'teal').box('pendant',[7.2,9.4,4.9],[8.8,11,6],'teal',{r:['z',45,[8,10.2,5.4]]});
 m.sym('shoulder',[10.6,9.6,6.6],[13.3,12.2,10.2],'gold',['z',-22.5,[11.9,11,8]]).sym('arm',[11.2,7,6.8],[13.1,10.6,9.6],'gold').sym('forearm',[8.9,6.6,4.8],[13,8.4,6.8],'gold',['y',22.5,[12,7.5,6.4]]).sym('bracelet',[11.05,8.4,6.6],[13.3,9.5,9.8],'teal');
 m.box('orb',[7,6.4,3.8],[9,8.4,5.8],'teal').box('orb45',[7,6.42,3.8],[9,8.38,5.8],'teal',{r:['y',45,[8,7.4,4.8]]});
 m.group='head';m.box('head',[4.8,12.4,5.4],[11.2,17.4,11],'gold').box('jaw',[5.6,12.1,4.8],[10.4,13.6,6.4],'gold').box('nose',[7.4,14,4.3],[8.6,16,5.8],'gold',{r:['x',22.5,[8,16,5.5]]}).box('nose_ring',[7,13.5,4.2],[9,14.5,5.2],'teal').box('brow',[5.2,15.9,4.7],[10.8,17,6],'gold');
 for(const s of[1,-1])m.ring('ear'+(s>0?'_l':'_r'),'x',1.9,0,s>0?11:3.8,s>0?12.2:5,[8,14.4,8],'gold',{n:8,arc:t=>t<180});
 m.group='headdress';m.box('band',[4.4,17,5],[11.6,18.6,11.4],'teal').box('band_gem',[7,16.8,4.2],[9,18.8,5.8],'gold',{r:['z',45,[8,17.8,5]]});
 [[0,24],[22.5,23.6],[-22.5,23.6],[45,22.8],[-45,22.8]].forEach(([a,y],i)=>{m.box('feather',[6.9,17.5,8.2+i*.02],[9.1,y,9.8-i*.02],'gold',{r:a?['z',a,[8,16,9]]:null});m.box('feather_in',[7.45,18,7.4+i*.02],[8.55,y-1.6,8.6],'teal',{r:a?['z',a,[8,16,9]]:null});});
 m.paint=c=>{const{e,p,fn,i,j,w,h}=c;
  if(e.name==='head'&&fn==='north'&&pix(c,['......','.TKKT.','.TKKT.','......','......'].map(r=>r),{T:'teal',K:'gold'}))return;
  if(e.name==='jaw'&&fn==='north'&&j===0){c.col=hex(i%2?'#2a1210':'#fff0b8');return;}
  if(/base|tablet/.test(e.name)&&side(c)&&j===Math.floor(h/2)&&i%3!==1)c.lv-=1.2;
  if(/^feather_[lr0-9]?/.test(e.name)&&0)return; if(e.name==='feather'&&side(c)){if(j%3===2)c.lv-=1;if(j===0)c.lv=4;}
  if(/belly|torso/.test(e.name)&&side(c)&&(i+j)%4===0)c.lv-=.8; if(e.name==='band'||e.name==='collar'){if(i%3===1){c.m='gold';c.lv=3;}}
  if(e.name==='back_plate'&&fn==='south'&&(i+j)%2)c.lv-=.9; wear(c);};
 m.display=disp(12,24,10);},
armor(m){m.lift={steel:.35,gold:.3,velvet:.4};
 m.group='stand';m.disc('base',12,0,1.5,'ebony');m.box('pole',[7.2,1.4,8.6],[8.8,15,10.2],'ebony');
 m.group='legs';m.sym('sabaton',[8.7,1.5,3.8],[11.3,3,9.4],'steel').sym('toe',[8.9,1.5,2.8],[11.1,2.6,5],'steel').sym('greave',[8.9,2.8,5.9],[11.1,8,9],'steel').sym('knee',[8.6,7.5,5.2],[11.4,9.6,8.8],'steel').sym('knee_point',[9.2,7.8,4.5],[10.8,9.4,6],'gold',['z',45,[10,8.6,5.4]]).sym('cuisse',[8.4,9.2,5.7],[11.3,13.2,9.6],'steel');
 m.group='torso';m.sym('tasset',[8.15,11.6,4.9],[12.1,14.6,10.2],'steel',['z',22.5,[9,14.4,8]]).box('belt',[4.5,14.1,5.2],[11.5,15.4,10.2],'leather').box('buckle',[7.1,13.9,4.6],[8.9,15.6,5.8],'gold').box('waist',[5,15.2,5.7],[11,17.2,10],'steel').box('breast',[4.2,16.9,5.1],[11.8,21.6,10.4],'steel').box('ridge',[7.1,17,4.3],[8.9,21.4,6.1],'steel',{r:['y',45,[8,19,5.4]]}).sym('pec',[8.3,18,4.5],[11.3,21,5.8],'steel').box('gorget',[5.8,21.2,5.6],[10.2,22.8,9.8],'steel');
 m.group='arms';m.sym('pauldron',[11,19.4,4.9],[14.6,22,10.5],'steel',['z',-22.5,[11.6,21,8]]).sym('pauldron2',[11.6,18,5.3],[15.1,20,10.1],'steel',['z',-22.5,[12,20,8]]).sym('pauldron_trim',[11,21.6,5.6],[13.6,22.8,9.8],'gold',['z',-22.5,[11.6,21,8]]).sym('upper_arm',[12.2,14.6,6.4],[14.2,19,9],'steel').sym('elbow',[11.9,13.6,6],[14.5,15.6,8.8],'steel',['x',45,[13.2,14.6,7.4]]).sym('forearm',[8.9,13.8,4.1],[13.8,15.6,6.2],'steel',['y',22.5,[13.2,14.6,6.6]]).sym('gauntlet',[8.05,13.5,1.9],[10.2,15.5,4.4],'leather');
 m.group='sword';m.box('blade',[7.2,1.5,2.5],[8.8,12.4,3.5],'steel').box('guard',[5,12.2,2.2],[11,13.4,3.8],'gold').sym('guard_tip',[10.4,12.1,2.3],[11.6,13.3,3.7],'gold',['z',45,[11,12.7,3]]).box('grip',[7.4,13.3,2.4],[8.6,16.4,3.6],'leather').box('pommel',[7.1,16,2.1],[8.9,17.8,3.9],'gold',{r:['z',45,[8,16.9,3]]});
 m.group='helmet';m.disc('helm',5.8,22.4,27,'steel',{cz:7.8}).disc('helm_top',4.2,27,28,'steel',{cz:7.8}).box('visor',[5.3,23.6,4],[10.7,25.8,6.6],'steel').box('beak',[6.5,22.4,4.2],[9.5,24,7.2],'steel',{r:['y',45,[8,23,5.7]]}).box('brow',[5.1,25.5,3.8],[10.9,26.7,7],'gold').box('comb',[7.4,27,4.6],[8.6,29,10.6],'gold').box('plume1',[7.1,28.4,5.4],[8.9,30.6,10.4],'velvet').box('plume2',[7.15,27.2,9],[8.85,30,12.8],'velvet',{r:['x',22.5,[8,29,10]]}).box('plume3',[7.2,22.6,11.2],[8.8,28,13.2],'velvet',{r:['x',-22.5,[8,27,12]]});
 m.paint=c=>{const{e,p,fn,i,j,w,h}=c;
  if(e.name==='visor'&&side(c)&&j===0){c.col=hex(fn==='north'&&i===Math.floor(w/2)?'#465067':'#0d0f18');return;}
  if(e.name==='beak'&&side(c)&&i%2&&j===0){c.lv=0;}
  if(c.m==='steel'&&side(c)){if(i===(w>>1)&&h>2)c.lv+=.8;if(/breast|tasset|cuisse|pauldron/.test(e.name)&&j===h-1){c.m='gold';c.lv=2.4;}if(c.r2>.95){c.col=hex('#7a4a35');return;}}
  if(e.name==='grip'&&j%2)c.lv-=1;if(/plume/.test(e.name)&&(Math.floor(p[2]*1.2+p[1])%2))c.lv-=1;if(e.name==='blade'&&i===0)c.lv-=1;if(e.name==='belt'&&i%2)c.lv-=.7;if(c.m==='ebony')grain(c);else wear(c);};
 m.display=disp(16,31,12);},
globe(m){m.lift={gold:.35,wood:.4};const C=14.2;
 m.group='stand';m.disc('base',8.4,1,2.4,'wood').box('base_trim',[5.4,2.4,5.4],[10.6,3.4,10.6],'gold').disc('knob',4.4,3.4,5.4,'wood').box('stem',[7,5.4,7],[9,7.4,9],'gold');
 for(const a of[0,1,2,3]){const v=[[1,0],[-1,0],[0,1],[0,-1]][a],cx=8+v[0]*4.6,cz=8+v[1]*4.6;m.box('foot',[cx-1.1-Math.abs(v[0])*.6,0,cz-1.1-Math.abs(v[1])*.6],[cx+1.1+Math.abs(v[0])*.6,1.8,cz+1.1+Math.abs(v[1])*.6],'gold');}
 m.group='sphere';m.disc('sph_mid',12,C-2,C+2,'sea',{n:16,e:.008});for(const s of[1,-1]){const d=(n,D,a,b,k)=>m.disc(n+(s>0?'_t':'_b'),D,s>0?C+a:C-b,s>0?C+b:C-a,'sea',{n:k,e:.008});d('sph_a',10.8,1.9,3.5,16);d('sph_b',8.4,3.4,4.8,8);d('sph_c',5.2,4.7,6,8);}
 m.group='meridian';m.ring('meridian','z',7.5,6.3,7.4,8.6,[8,C,8],'gold');m.box('axis_top',[7.2,C+7.2,7.2],[8.8,C+8.8,8.8],'gold',{r:['y',45,[8,C,8]]}).box('axis_tip',[7.5,C+8.6,7.5],[8.5,C+9.8,8.5],'gold');
 m.group='horizon';m.ring('horizon','y',7.6,6.4,C-.6,C+.6,[8,C,8],'wood',{n:8});
 m.paint=c=>{const{e,p,fn,i,j,w,h}=c;
  if(/^sph/.test(e.name)){const d=[(p[0]-8)/6,(p[1]-C)/6,(p[2]-8)/6];const f=Math.sin(d[0]*3.1+1.2+d[1]*1.5)+Math.sin(d[2]*3.4-.6+d[0]*1.7)+Math.sin(d[1]*4.2+d[2]*2.3+.5);
   if(Math.abs(d[1])>.83){c.m='cloth';c.lv+=.8;}else if(f>.75){c.m='land';c.lv+=f>1.7?.9:.1;if(f>2.15){c.m='bone';}}else{if(f>.35)c.lv+=1.1;else c.lv+=(d[1]*.6-.1);}return;}
  if(/horizon/.test(e.name)&&fn==='up'&&i%2){c.m='gold';c.lv=3;}if(/meridian/.test(e.name)&&(i+j)%3===0)c.lv-=1;if(c.m==='wood')grain(c);else wear(c);};
 m.display=disp(16,24,16);},
throne(m){m.lift={gold:.35,velvet:.45,ebony:.7};
 m.group='base';m.box('dais',[1,0,1],[15,1.6,15],'stone').box('step',[3,0,-.4],[13,1,2],'stone');
 m.group='seat';for(const z of[2,11.4])m.sym('leg',[11.6,1.6,z],[14,6.4,z+2.4],'gold');m.box('apron',[2.2,5.6,2.4],[13.8,8.8,13.4],'ebony').box('apron_trim',[1.9,7.8,2],[14.1,9,13.6],'gold').box('apron_gem',[7,5.4,1.6],[9,7.4,3.2],'teal',{r:['z',45,[8,6.4,2.4]]}).sym('swag',[8.6,5,2],[11.6,6.4,3.4],'gold',['z',22.5,[9,6,2.6]]).box('cushion',[3.2,8.9,2.5],[12.8,10.6,11.5],'velvet').box('cushion_top',[4,10,3.4],[12,11.2,11.3],'velvet');
 m.group='back';m.box('back',[2.8,9,11.6],[13.2,22.4,13.4],'ebony').box('back_pad',[4,11,10.6],[12,20,12],'velvet').box('pad_frame_t',[3.5,19.6,10.4],[12.5,20.8,12.2],'gold').sym('pad_frame',[11.6,10.6,10.4],[12.7,20.4,12.1],'gold').sym('post',[12.6,8.8,11.1],[14.5,23.4,13.9],'gold').sym('post_ball',[12.55,23.2,11.5],[14.55,25.2,13.5],'gold').sym('post_ball45',[12.55,23.22,11.5],[14.55,25.18,13.5],'gold',['y',45,[13.55,24,12.5]]);
 m.group='crest';m.box('top_rail',[3,21.6,11.2],[13,23.2,13.7],'gold');for(const[a,y]of[[0,28],[22.5,27],[-22.5,27],[45,25.8],[-45,25.8]])m.box('ray',[7.2,21.5,11.6+Math.abs(a)/400],[8.8,y,13.2-Math.abs(a)/400],'gold',{r:a?['z',a,[8,20.8,12]]:null});m.box('crest_gem',[6.9,21.4,10.5],[9.1,23.6,12.4],'teal',{r:['z',45,[8,22.5,11]]});
 m.group='arms';m.sym('arm_post',[12.2,8.9,3],[14,13.2,4.8],'gold').sym('arm',[12,13,3.4],[14.2,14.4,11.6],'ebony').sym('arm_pad',[12.3,14.2,4.8],[13.9,15.3,10.6],'velvet');for(const s of[1,-1])m.ring('arm_scroll'+(s>0?'_l':'_r'),'x',1.6,0,s>0?11.8:1.6,s>0?14.4:4.2,[8,13.6,3.4],'gold',{n:8,arc:t=>t<180});
 m.paint=c=>{const{e,p,fn,i,j,w,h}=c;
  if(c.m==='velvet'){if((i+j)%4===0&&j%2===0&&w>3){c.lv-=1.2;}else if((i+j)%4===1&&w>3)c.lv+=.5;if(e.name==='back_pad'&&fn==='north'&&i%3===1&&j%3===1){c.m='gold';c.lv=3;}return;}
  if(e.name==='back'&&fn==='south'){if(i%3===0||j%5===0)c.lv-=1;if((i===5||i===4)&&j>3&&j<9){c.m='gold';c.lv=2;}}
  if(/leg|post_|arm_post|^post/.test(e.name)&&side(c)&&h>3&&(j%4===1))c.lv-=1.2;if(e.name==='apron_trim'&&side(c)&&i%2)c.lv-=.9;if(e.name==='apron'&&side(c)&&i%3===1&&j===1){c.m='gold';c.lv=2;}
  if(c.m==='ebony')grain(c);else wear(c);};
 m.display=disp(14,28,15);},
harp(m){m.lift={gold:.35,wood:.45,cloth:.6};
 m.group='foot';m.box('foot',[4,0,5],[14.4,1.4,11],'ebony').box('foot2',[5.4,1.4,5.8],[14,2.6,10.2],'gold');for(const x of[4.6,13.8])for(const z of[5.4,10.6])m.box('claw',[x-.9,0,z-.9],[x+.9,1.7,z+.9],'gold',{r:['y',45,[x,0,z]]});
 m.group='soundbox';const sb=['z',22.5,[6.6,10.4,8]];m.box('soundbox',[5,1.6,6],[8,19.6,10],'wood',{r:sb}).box('sound_edge_a',[7.4,2,5.6],[8.4,19.4,6.9],'gold',{r:sb}).box('sound_edge_b',[7.4,2,9.1],[8.4,19.4,10.4],'gold',{r:sb}).box('sound_spine',[4.4,3,7],[5.6,18.6,9],'ebony',{r:sb}).box('sound_cap',[4.6,18.8,5.7],[8.6,20.6,10.3],'gold',{r:sb});for(const y of[6,10.5,15])m.box('rosette',[5.8,y-.8,5.4],[7.4,y+.8,6.6],'gold',{r:sb});
 m.group='column';m.disc('col',2.2,2.6,23,'gold',{cx:13}).disc('col_base',3.4,2.6,4,'gold',{cx:13}).disc('col_ring',3,12,13.2,'ebony',{cx:13}).disc('col_cap',3.6,21.6,23.2,'gold',{cx:13});
 m.group='neck';m.box('neck_a',[1.6,18.9,7],[6.4,21.1,9],'wood',{r:['z',-22.5,[3,20,8]]}).box('neck_b',[4.4,18.2,7.02],[9.2,20.2,8.98],'wood').box('neck_c',[8,18.6,7.04],[12.6,20.7,8.96],'wood',{r:['z',45,[9.4,19.4,8]]}).box('neck_d',[10.8,22.2,7.06],[14.2,24.4,8.94],'wood').box('neck_trim',[4.6,20,6.6],[9,21.1,9.4],'gold').box('neck_trim2',[8.4,20.4,6.62],[12.6,21.5,9.38],'gold',{r:['z',45,[9.4,19.4,8]]});
 m.group='crown';m.box('crown',[11.6,24.2,6.6],[14.4,25.4,9.4],'gold');for(const[a,y]of[[0,28],[22.5,27.4],[-22.5,27.4]])m.box('leaf',[12.4,25,7.4+Math.abs(a)/900],[13.6,y,8.6],'gold',{r:a?['z',a,[13,24,8]]:null});m.box('crown_gem',[12.1,24.4,6],[13.9,26.2,7.3],'teal',{r:['z',45,[13,25.3,6.6]]}).box('curl',[1,19.4,6.6],[3,21.4,9.4],'gold',{r:['z',45,[2,20.4,8]]});
 m.group='strings';[[4.7,14,18.6],[6.3,10.2,18.6],[7.9,6.4,18.6],[9.5,2.5,19.4],[11.1,2.5,21]].forEach(([x,a,b],i)=>m.box('string',[x-.4,a,7.6],[x+.4,b,8.4],'cloth',{thin:1}));
 m.paint=c=>{const{e,p,fn,i,j,w,h}=c;
  if(e.name==='string'){c.lv=3+((j%4===0)?-1:0);if(Math.abs(p[0]-7.9)<.5){c.col=hex(j%4?'#c2383d':'#971d30');}return;}
  if(/^col\d/.test(e.name)&&side(c)){const k=Math.floor(p[1]+Math.atan2(p[2]-8,p[0]-13)*2/Math.PI*2+40)%4;if(k===0)c.lv-=1.3;if(k===1)c.lv+=.7;}
  if(e.name==='soundbox'){if((fn==='north'||fn==='south')&&i===1&&j%4===2){c.m='gold';c.lv=2.5;}grain(c);return;}
  if(/neck_trim|edge/.test(e.name)&&(w>h?i:j)%2)c.lv-=.9;if(/wood|ebony/.test(c.m))grain(c);else wear(c);};
 m.display=disp(16,28,7,{guiR:[12,200,0]});},
dragon_skull(m){m.lift={bone:.2,ebony:.3};m.shift=[0,-1.2,0];m.dirt=hex('#5a5a38');m.dirtTop=4;
 m.group='cranium';m.box('cranium',[4.2,6.4,8],[11.8,12,17],'bone').box('crown',[5.4,11.4,9],[10.6,13.2,16.4],'bone').box('occiput',[5,5.4,16],[11,10.8,20],'bone').sym('brow',[9.8,11,5.6],[13,13,12.4],'bone',['z',-22.5,[11,12,9]]).sym('socket',[11.2,8,7.6],[12.3,11.2,11.6],'dark').sym('socket_front',[8.9,8.8,6.9],[11.4,11.2,8.6],'dark').sym('cheek',[11,5.2,7.4],[13.2,8.4,15.4],'bone').sym('cheek_spike',[12,5.6,14],[13.4,7.6,18.6],'bone',['y',22.5,[12.6,6.5,15]]);
 m.group='snout';m.box('snout',[5,6.2,-2],[11,9.6,8.4],'bone').box('snout_top',[6,8.6,-1.4],[10,10.8,9],'bone',{r:['x',-22.5,[8,10.6,9]]}).box('nose',[5.4,6,-6],[10.6,9,-1.6],'bone').box('nose_tip',[6.2,5.4,-6.9],[9.8,8.2,-4.6],'bone').sym('nostril',[9.2,7.4,-6.4],[10.9,8.7,-4.4],'dark').box('nose_horn',[7.2,8.4,-4.4],[8.8,12.4,-2.6],'ebony',{r:['x',22.5,[8,8.6,-3.4]]});
 m.group='teeth_top';[-5.6,-3.2,-.8,1.6,4].forEach((z,i)=>m.sym('fang',[9.7,i<1?3.4:4.6,z],[10.8,6.6,z+1.2],'cloth',i<1?null:['z',22.5*(i%2?1:-1)*.0+0||22.5,[10.2,6.4,z]]));
 m.group='jaw';m.box('jaw_front',[5.8,1.4,-5.4],[10.2,3.2,3],'bone').sym('jaw_bar',[9.4,1.2,-2],[11.8,3.4,14],'bone').sym('jaw_hinge',[10,2.4,12.6],[12.4,7,16.2],'bone',['x',22.5,[11,4,14]]).box('chin',[6.6,1.2,-6.2],[9.4,2.8,-4],'bone');[-4.4,-2,.4].forEach(z=>m.sym('tooth',[9.1,2.8,z],[10.1,4.9,z+1],'cloth'));
 m.group='horns';m.sym('horn_a',[9.4,11,13],[12.2,13.8,18.4],'ebony',['x',-22.5,[11,12,14]]).sym('horn_b',[9.8,13.2,17],[11.9,15.3,22.6],'ebony',['x',-45,[11,14.2,17.6]]).sym('horn_c',[10.2,17.2,20.8],[11.5,21.6,22.2],'ebony',['x',-22.5,[11,17.4,21.4]]).sym('horn_side',[11.4,9.8,14.6],[13,11.4,19.6],'ebony',['y',22.5,[12,10.6,15]]);
 [[9.6,14.6],[12,15.2],[14.4,14.8]].forEach(([z,y])=>m.box('spike',[7.4,12.6,z],[8.6,y,z+1.4],'bone',{r:['x',22.5,[8,12.8,z+.7]]}));
 m.paint=c=>{const{e,p,fn,i,j,w,h}=c;
  if(/socket/.test(e.name)){c.lv=.6;if(c.r2>.8){c.col=hex('#6b2a1c');return;}}
  if(c.m==='bone'){const v=Math.sin(p[0]*1.7+Math.sin(p[2]*.9)*2+p[1]*.8);if(Math.abs(v)<.13)c.lv-=1.4;if(/snout$|cranium|crown/.test(e.name)&&fn==='up'&&Math.abs(p[0]-8)<.6)c.lv-=.9;if(c.r2>.94){c.col=hex('#7d7a4c');return;}}
  if(/horn/.test(e.name)&&Math.floor(p[1]+p[2])%2===0)c.lv+=1.1;if(/fang|tooth/.test(e.name)){c.lv=side(c)?3.4-j*.0-(j===0?1.4:0):2;}wear(c);};
 m.display=disp(16,20,30,{guiR:[25,225,0]});},
ship(m){m.lift={gold:.35,wood:.4,cloth:.35,velvet:.4};
 m.group='stand';m.box('board',[3.6,0,-1],[12.4,1.4,18],'ebony').box('plate',[6,.2,-1.6],[10,1.2,0],'gold');for(const z of[1.6,13]){m.sym('cradle',[8.6,1.4,z],[11.2,4.6,z+1.6],'gold',['z',-22.5,[9,1.4,z]]);m.box('cradle_mid',[7,1.2,z],[9,3.6,z+1.58],'gold');}
 m.group='hull';m.box('keel',[7,2.8,-3],[9,4.4,19.4],'ebony').box('hull_low',[5.4,4,-1],[10.6,6.2,18.6],'wood').box('hull_mid',[4.4,6,0],[11.6,8.6,19.6],'wood').box('wale',[4,7.4,.4],[12,8.5,19.9],'gold').sym('bow',[8.3,4.4,-5],[11.3,8.58,1.4],'wood',['y',22.5,[11.2,6,1]]).box('stem',[7.2,3.4,-6.4],[8.8,9.6,-4],'ebony',{r:['x',-22.5,[8,4,-4]]}).box('deck_fore',[5.4,8.4,-3],[10.6,10,2],'wood2').sym('rail',[11,8.5,2],[12,9.7,14],'wood2').box('castle',[4.2,8.5,13.6],[11.8,12.2,20.2],'wood').box('castle_rail',[3.8,12,13.2],[12.2,13.2,20.6],'gold').box('stern_win',[5,8.8,19.6],[11,11.6,21],'gold').box('lantern',[7.2,13,19.4],[8.8,15,21],'gold',{r:['y',45,[8,14,20.2]]}).box('figurehead',[7.3,8.6,-8.6],[8.7,10.8,-6.4],'gold',{r:['x',45,[8,9.7,-7.5]]});
 for(const z of[4,7,10])m.sym('cannon',[11.2,6.1,z],[12.9,7.2,z+1.1],'iron');
 m.group='masts';const mast=(n,z,y)=>m.box(n,[7.4,8,z-.6],[8.6,y,z+.6],'ebony');mast('mast_main',8,29.6);mast('mast_fore',.6,25.4);mast('mast_mizzen',15.8,24);m.box('bowsprit',[7.45,9.4,-11.6],[8.55,10.5,-2.6],'ebony',{r:['x',22.5,[8,10,-3]]});
 m.group='sails';const sail=(n,z,x,y0,y1)=>{const ym=(y0+y1)/2;m.box(n+'_yard',[8-x-.8,y1,z-1.7],[8+x+.8,y1+1.1,z-.5],'ebony').box(n+'_top',[8-x,ym,z-1.9],[8+x,y1+.1,z-.8],'cloth',{r:['x',22.5,[8,y1,z-1.2]]}).box(n+'_low',[8-x-.4,y0,z-1.9],[8+x+.4,ym+.3,z-.82],'cloth',{r:['x',-22.5,[8,y0,z-1.2]]});};
 sail('main_course',8,5.4,12.6,18.8);sail('main_top',8,4,21,26);sail('fore_course',.6,4.4,12,17);sail('fore_top',.6,3.2,18.8,22.8);sail('mizzen',15.8,3.6,15.4,20.4);
 m.group='flags';m.box('flag_main',[7.5,28,8.4],[8.5,30,12.4],'velvet').box('flag_fore',[7.5,24.2,1],[8.5,25.8,4],'velvet').box('flag_mizzen',[7.5,22.6,16.2],[8.5,24.2,19.4],'velvet').box('nest',[6.6,20,7],[9.4,21.2,9.6],'wood2');
 m.paint=c=>{const{e,p,fn,i,j,w,h}=c;
  if(/_top$|_low$|^mizzen_/.test(e.name)&&c.m==='cloth'){if(i%3===2)c.lv-=.7;if(e.name==='main_course_top'&&(fn==='north'||fn==='south')&&Math.abs(p[0]-8)<1.3&&j>0){c.m='velvet';c.lv=2.4;}if(e.name==='main_course_low'&&(fn==='north'||fn==='south')&&Math.abs(p[0]-8)<1.3&&j<h-1){c.m='velvet';c.lv=2.4;}if(c.r2>.95)c.lv-=1;return;}
  if(e.name==='stern_win'&&fn==='south'&&i%2===1&&j<h-1){c.col=hex(j?'#ffd977':'#fff3bd');return;}
  if(/hull|bow_|castle$/.test(e.name)){if(side(c)){const r=Math.floor(p[1]*1.0);if(r%2)c.lv-=.8;if(e.name==='hull_low'&&j===h-1)c.m='teal';if(e.name==='castle'&&(fn==='east'||fn==='west')&&j===1&&i%2){c.m='gold';c.lv=3.2;}}else if(i%2)c.lv-=.8;}
  if(/flag/.test(e.name)&&i%3===1)c.lv+=.8;if(/wood|ebony/.test(c.m))grain(c);else wear(c);};
 m.display=disp(14,30,31,{guiR:[20,235,0]});},
};
run(defs);
