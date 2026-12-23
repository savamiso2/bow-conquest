/*
 template.js - 新しいモデルのひな形(小さな燭台)。写して書き換える
 使い方: node examples/template.js
*/
const{run,disp,side,wear,hex}=require('../scripts/kit.js');
run({
candlestick(m){m.max=[8,14,8];m.lift={gold:.4};m.dirtTop=2;m.noise=.3;
 m.group='base';m.disc('foot',6.4,0,1.2,'bronze').disc('foot_top',4.6,1.2,2.4,'gold');
 m.group='stem';m.disc('stem',2.2,2.4,7.4,'gold').disc('knob',3.6,4.2,5.6,'gold').sym('leaf',[8.8,6.2,7.4],[11.2,7.3,8.6],'bronze',['z',22.5,[9,6.8,8]]);
 m.group='cup';m.disc('dish',5.4,7.4,8.6,'gold');
 m.group='candle';m.disc('wax',2.6,8.6,12,'cloth').box('drip',[8.4,9,6.2],[9.4,11.4,7.2],'cloth').box('flame',[7.4,11.9,7.4],[8.6,13.8,8.6],'glow',{r:['y',45,[8,12,8]]});
 m.paint=c=>{if(c.e.name.startsWith('foot_top')&&side(c)&&c.i%2)c.lv-=.9;if(c.m==='glow'){c.lv=c.j===0?2.6:3.8;return;}if(c.m==='gold'&&c.r2>.965){c.col=hex('#4f8a6c');return;}wear(c);};
 m.display=disp(8,14,8);},
});
