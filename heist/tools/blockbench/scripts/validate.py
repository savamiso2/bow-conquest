"""
validate.py - 保存したファイルの検査と zip 化
何をするか: 角度(±22.5/45だけ)、座標(-16..32)、UV(0..16)、6つの表示設定、.json と .bbmodel の要素数、テクスチャの参照先、実寸を調べる
使い方: python validate.py フォルダ 名前 [名前 ...] [--max 幅,高さ,奥行き] [--zip 出力.zip]
  問題があれば NG と理由を出して終了コード1。zip は全部OKのときだけ作り、同じ名前の zip があれば上書きせず止まる
"""
import argparse,json,math,os,sys,zipfile
sys.stdout.reconfigure(encoding='utf-8')
A=argparse.ArgumentParser();A.add_argument('dir');A.add_argument('names',nargs='+');A.add_argument('--max');A.add_argument('--zip');a=A.parse_args()
SLOTS=['gui','ground','fixed','head','thirdperson_righthand','firstperson_righthand']
def rot(p,ax,d):
    c,s=math.cos(math.radians(d)),math.sin(math.radians(d));x,y,z=p
    return {'x':(x,y*c-z*s,y*s+z*c),'y':(x*c+z*s,y,-x*s+z*c),'z':(x*c-y*s,x*s+y*c,z)}[ax]
ng=0;files=[]
for n in a.names:
    P=lambda e:os.path.join(a.dir,e);why=[]
    fs=[n+'.bbmodel',n+'.json',n+'.png','preview_'+n+'.png'];miss=[f for f in fs if not os.path.exists(P(f))]
    if miss:print('NG',n,'ファイルがない',miss);ng+=1;continue
    j=json.load(open(P(n+'.json'),encoding='utf8'));b=json.load(open(P(n+'.bbmodel'),encoding='utf8'));pts=[];turned=0
    for e in j['elements']:
        r=e.get('rotation') or {};g=r.get('angle',0);turned+=bool(g)
        if any(v<-16 or v>32 for v in e['from']+e['to']):why.append('座標 '+e.get('name','?'))
        if g not in(-45,-22.5,0,22.5,45):why.append('角度 '+e.get('name','?'))
        if any(v<0 or v>16 for f in e['faces'].values() for v in f['uv']):why.append('UV '+e.get('name','?'))
        for k in range(8):
            p=[(e['to'] if k>>i&1 else e['from'])[i] for i in range(3)]
            if g:o=r['origin'];q=rot([p[i]-o[i] for i in range(3)],r['axis'],g);p=[q[i]+o[i] for i in range(3)]
            pts.append(p)
    S=[max(p[i] for p in pts)-min(p[i] for p in pts) for i in range(3)]
    if len(j['elements'])!=len(b['elements']):why.append('要素数が .bbmodel と違う')
    lack=[s for s in SLOTS if s not in j.get('display',{})]
    if lack:why.append('表示設定なし '+','.join(lack))
    if a.max and any(v>float(m)+.02 for v,m in zip(S,a.max.split(','))):why.append('大きすぎる')
    print('NG' if why else 'OK',n,'要素',len(j['elements']),'回転',turned,'大きさ','x'.join('%.1f'%v for v in S),j['textures'].get('0'),*why);ng+=bool(why);files+=fs
if ng:sys.exit(1)
if a.zip:
    if os.path.exists(a.zip):sys.exit('同じ名前の zip があるので止めました: '+a.zip)
    with zipfile.ZipFile(a.zip,'w',zipfile.ZIP_DEFLATED) as z:
        for f in files:z.write(os.path.join(a.dir,f),os.path.basename(os.path.abspath(a.dir))+'/'+f)
    print('zip',a.zip,len(files),'ファイル')
