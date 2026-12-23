/*
 skin.js - PNG を読む(外部ライブラリなし)。マイクラのスキンの各部の色を一覧で出す
 使い方: node scripts/skin.js スキン.png      部位ごとに色コードの表を表示(. は透明)
 コードから: const s=require('./skin.js')(fs.readFileSync(p)); s.px[y*s.w+x] -> [r,g,b,a]
*/
const fs=require('fs'),zlib=require('zlib');
function dec(b){let p=8,id=[],w,h,bd,ct,pl,tr;while(p<b.length){const l=b.readUInt32BE(p),t=b.toString('latin1',p+4,p+8),d=b.subarray(p+8,p+8+l);if(t==='IHDR'){w=d.readUInt32BE(0);h=d.readUInt32BE(4);bd=d[8];ct=d[9];}if(t==='IDAT')id.push(d);if(t==='PLTE')pl=d;if(t==='tRNS')tr=d;p+=12+l;}
 const r=zlib.inflateSync(Buffer.concat(id)),ch={0:1,2:3,3:1,4:2,6:4}[ct],bpp=Math.max(1,ch*bd/8),st=Math.ceil(w*ch*bd/8),o=[];let prev=Buffer.alloc(st),q=0;
 for(let y=0;y<h;y++){const f=r[q++],c=Buffer.from(r.subarray(q,q+st));q+=st;for(let i=0;i<st;i++){const a=i>=bpp?c[i-bpp]:0,u=prev[i],k=i>=bpp?prev[i-bpp]:0;let v=0;if(f===1)v=a;if(f===2)v=u;if(f===3)v=(a+u)>>1;if(f===4){const e=a+u-k,x=Math.abs(e-a),z=Math.abs(e-u),n=Math.abs(e-k);v=x<=z&&x<=n?a:z<=n?u:k;}c[i]=(c[i]+v)&255;}prev=c;
  for(let x=0;x<w;x++){if(ct===3){const ix=(c[(x*bd)>>3]>>(8-bd-(x*bd)%8))&((1<<bd)-1);o.push([pl[ix*3],pl[ix*3+1],pl[ix*3+2],tr&&ix<tr.length?tr[ix]:255]);}else o.push(ct===6?[...c.subarray(x*4,x*4+4)]:ct===2?[...c.subarray(x*3,x*3+3),255]:[c[x*ch],c[x*ch],c[x*ch],255]);}}
 return{w,h,px:o,ct,bd};}
module.exports=dec;
if(require.main===module){const s=dec(fs.readFileSync(process.argv[2]));console.log(s.w,s.h,s.ct,s.bd);
const at=(x,y)=>{const c=s.px[y*s.w+x];return c[3]<20?'  .   ':c.slice(0,3).map(v=>v.toString(16).padStart(2,'0')).join('');};
const R=(n,x,y,w,h)=>{let any=0;const L=[];for(let j=0;j<h;j++){const r=[];for(let i=0;i<w;i++){const v=at(x+i,y+j);if(!v.includes('.'))any=1;r.push(v);}L.push(r.join(' '));}if(any)console.log('## '+n+'\n'+L.join('\n'));else console.log('## '+n+' empty');};
R('head top',8,0,8,8);R('head R/F/L/B',0,8,32,8);R('hat top',40,0,8,8);R('hat R/F/L/B',32,8,32,8);R('body F',20,20,8,12);R('body B',32,20,8,12);R('body side',16,20,4,12);R('jacket F',20,36,8,12);R('jacket B',32,36,8,12);R('arm R',40,20,16,12);R('arm L',32,52,16,12);R('sleeve R',40,36,16,12);R('leg R',0,20,16,12);R('leg L',16,52,16,12);R('pants R',0,36,16,12);R('pants L',0,52,16,12);}
