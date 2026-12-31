/*
 loader.js - Blockbench の中で動く部分。spec.json を読み込み、確認画像を撮り、4つのファイルに保存する
 使い方: blockbench MCP の risky_eval で読み込む(Blockbench を再起動するたびに必要。書き方は README.md)
 読み込んだあと使えるもの:
  __bow.init(フォルダ)                      spec.json のあるフォルダを決める。最初に必ず呼ぶ
  __bow.load(名前)                          新しいタブに開く。同じ名前で前に開いたタブは閉じて作り直す(手で直した分は消える)
  __bow.grid([名前...],ファイル名,大きさ)   斜め前・正面・斜め後ろを並べた画像を init のフォルダに書く
  __bow.save(名前,出力先,namespace,folder)  .bbmodel .json .png preview_*.png を書く。同名は上書きされる。fixed など抜ける表示設定も補う
*/
(async()=>{
 const read=p=>new Promise((res,rej)=>{Blockbench.read([p],{readtype:'text',errorbox:false},f=>res(f[0].content));setTimeout(()=>rej(new Error('read timeout '+p)),8000);});
 const dirOf=p=>{let q=p.split('\\').join('/');return q.endsWith('/')?q:q+'/';};
 window.__bow={BASE:'',read,init:p=>{window.__bow.BASE=dirOf(p);return window.__bow.BASE;}};
 window.__bow.load=async name=>{
  const s=JSON.parse(await read(window.__bow.BASE+name+'.spec.json'));
  const old=ModelProject.all.find(p=>p.name===name&&p.__bow);if(old){await old.close(true);}
  newProject(Formats.java_block);Project.__bow=true;Project.name=name;Project.model_identifier=name;
  Project.texture_width=s.size;Project.texture_height=s.size;
  const tex=new Texture({name:name+'.png',id:'0',particle:true}).fromDataURL(s.texture).add(false);
  await new Promise(r=>setTimeout(r,250));
  tex.uv_width=s.size;tex.uv_height=s.size;
  const groups={};
  for(const e of s.elements){
   if(!groups[e.group])groups[e.group]=new Group({name:e.group,origin:[8,0,8]}).init();
   const c=new Cube({name:e.name,from:e.from,to:e.to,origin:e.origin,autouv:0,box_uv:false,rotation:['x','y','z'].map(a=>a===e.axis?e.angle:0)});
   if(e.axis)c.rotation_axis=e.axis;
   for(const k of['north','south','east','west','up','down']){const uv=e.faces[k];c.faces[k].extend(uv?{uv,texture:tex.uuid}:{uv:[0,0,0,0],texture:null});}
   c.addTo(groups[e.group]).init();
  }
  for(const k in s.display){const d=new DisplaySlot(k,Project.display_settings||{});d.extend(s.display[k]);Project.display_settings[k]=d;}
  Canvas.updateAll();
  return{name,cubes:Cube.all.length,rot:Cube.all.filter(c=>c.rotation.some(v=>v)).length,slots:Object.keys(Project.display_settings)};
 };
 window.__bow.shot=(w=900,h=700,views)=>{
  let pv=window.__bow.pv;if(!pv){pv=window.__bow.pv=new Preview({id:'bow_shot',offscreen:true});}
  const cv=document.createElement('canvas');cv.width=w*views.length;cv.height=h;const g=cv.getContext('2d');g.fillStyle='#3b3f4a';g.fillRect(0,0,cv.width,h);
  const grid=three_grid.visible;three_grid.visible=false;
  const sel=Outliner.selected.slice();unselectAllElements();
  views.forEach((v,i)=>{pv.resize(w,h);pv.setProjectionMode(false);pv.camPers.aspect=w/h;pv.camPers.fov=30;pv.camPers.updateProjectionMatrix();
   pv.camPers.position.set(...v.pos);pv.controls.target.set(...v.t);pv.camPers.lookAt(new THREE.Vector3(...v.t));pv.camPers.updateMatrixWorld();
   pv.renderer.setClearColor(0,0);pv.renderer.render(scene,pv.camPers);g.drawImage(pv.renderer.domElement,i*w,0,w,h);});
  three_grid.visible=grid;return cv.toDataURL('image/png');};
 window.__bow.fit=()=>{scene.updateMatrixWorld(true);const b=new THREE.Box3();Cube.all.forEach(c=>b.expandByObject(c.mesh));const c=b.getCenter(new THREE.Vector3()),d=b.getSize(new THREE.Vector3()).length()/2*4.1;
  const at=(x,y,z)=>{const l=Math.hypot(x,y,z);return{pos:[c.x+x/l*d,c.y+y/l*d,c.z+z/l*d],t:[c.x,c.y,c.z]};};return[at(-22,12,-36),at(0,1,-44),at(24,16,34)];};
 const wait=ms=>new Promise(r=>setTimeout(r,ms));
 window.__bow.grid=async(names,file,S=460)=>{const B=window.__bow;Modes.options.edit.select();const cv=document.createElement('canvas');cv.width=S*3;cv.height=S*names.length;const g=cv.getContext('2d');
  for(let k=0;k<names.length;k++){await B.load(names[k]);await wait(450);const im=new Image();im.src=B.shot(S,S,B.fit());await im.decode();g.drawImage(im,0,S*k);}
  Blockbench.writeFile(B.BASE+file+'.png',{content:cv.toDataURL('image/png'),savetype:'image'});return B.BASE+file+'.png';};
 window.__bow.save=async(name,outDir,namespace,folder='item')=>{const B=window.__bow,O=dirOf(outDir),W=O.split('/').join('\\');Modes.options.edit.select();const r=await B.load(name);await wait(450);
  const t=Texture.all[0];t.namespace=namespace;t.folder=folder;
  Blockbench.writeFile(O+'preview_'+name+'.png',{content:B.shot(720,720,B.fit()),savetype:'image'});
  Blockbench.writeFile(O+name+'.png',{content:t.getDataURL(),savetype:'image'});t.path=W+name+'.png';t.saved=true;
  let j=Codecs.java_block.compile();const have=JSON.parse(j).display||{};
  for(const k of['gui','ground','fixed','head','thirdperson_righthand','firstperson_righthand'])if(!have[k])j=j.replace('"display": {','"display": {\n\t\t"'+k+'": {\n\t\t\t"rotation": [0, 0, 0],\n\t\t\t"translation": [0, 0, 0],\n\t\t\t"scale": [1, 1, 1]\n\t\t},');
  Blockbench.writeFile(O+name+'.json',{content:j,savetype:'text'});Blockbench.writeFile(O+name+'.bbmodel',{content:Codecs.project.compile(),savetype:'text'});
  Project.save_path=W+name+'.bbmodel';Project.export_path=W+name+'.json';Project.saved=true;return r;};
 return 'ready';
})()
