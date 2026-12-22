from PIL import Image
import random
OUT=(27,20,32,255)
R={
 'wood':['#3e2416','#5e3a24','#8a5a34','#b9864f'],
 'steel':['#353c4a','#58627a','#8f9bb0','#dce4ee'],
 'white':['#7d7890','#aaa5bc','#dcd8e6','#ffffff'],
 'orange':['#6e2a10','#ad4f1a','#e3812c','#ffc272'],
 'green':['#1c4627','#2c7239','#4aad57','#a3e594'],
 'red':['#561421','#952433','#d0404c','#ff9a92'],
 'blue':['#1b2f5c','#2a529c','#4a86da','#aed3ff'],
 'smoke':['#44445a','#727489','#a7a9bc','#eceef6'],
 'gold':['#62400e','#a06b1a','#dca63a','#fff2a8'],
 'clay':['#552716','#8a4225','#c26839','#efa874'],
 'cloth':['#8d8577','#bdb5a6','#e7e1d4','#ffffff'],
 'skin':['#7a4a34','#b8785a','#e3a882','#ffd6b8'],
 'leather':['#3b2416','#62402a','#8f6440','#c09464'],
 'black':['#16121c','#2a2433','#443c50','#6b6178'],
 'yellow':['#6a4a08','#b08410','#eec230','#fff3a0'],
 'paper':['#8a8070','#c2b8a4','#ebe4d2','#ffffff'],
}
def hexc(h): return tuple(int(h[i:i+2],16) for i in (1,3,5))+(255,)
class S:
    def __init__(s,w=16,h=16,seed=1): s.w,s.h=w,h; s.px={}; s.rnd=random.Random(seed)
    def put(s,x,y,m,t=2):
        if 0<=x<s.w and 0<=y<s.h: s.px[(x,y)]=[m,t]
    def grid(s,rows,key,ox=0,oy=0):
        for y,row in enumerate(rows):
            for x,c in enumerate(row):
                if c in key:
                    m,t=key[c]; s.put(ox+x,oy+y,m,t)
    def render(s,bevel=True,outline=True,wear=0.0):
        im=Image.new('RGBA',(s.w,s.h),(0,0,0,0))
        filled=set(s.px)
        for (x,y),(m,t) in s.px.items():
            tt=t
            if bevel:
                # 上・左が空なら明るく、下・右が空なら暗く（左上からの光）
                if (x,y-1) not in filled or (x-1,y) not in filled: tt+=1
                if (x,y+1) not in filled or (x+1,y) not in filled: tt-=1
                # 素材の境目も少し暗く
                for nx,ny in ((x+1,y),(x,y+1)):
                    if (nx,ny) in filled and s.px[(nx,ny)][0]!=m: tt-=0
            if wear and s.rnd.random()<wear: tt+=s.rnd.choice((-1,1))
            tt=max(0,min(3,tt))
            im.putpixel((x,y),hexc(R[m][tt]))
        if outline:
            for x in range(s.w):
                for y in range(s.h):
                    if (x,y) in filled: continue
                    if any((x+dx,y+dy) in filled for dx,dy in ((1,0),(-1,0),(0,1),(0,-1))):
                        im.putpixel((x,y),OUT)
        return im

def arrow(head_mat,fletch,head):
    s=S(seed=len(head_mat))
    # 羽根: 尾の両側（軸に平行な2枚）
    for x in range(0,7):
        for y in range(9,16):
            d=x-y; w=x+y
            if -15<=d<=-6 and 12<=w<=18 and abs(w-15)>=1:
                s.put(x,y,fletch,3 if w<15 else 1)
    # 軸（2px、木）
    for x in range(2,12):
        for y in range(3,14):
            if x+y in (14,15) and x-y>=-11 and x-y<=7:
                s.put(x,y,'wood',2 if x+y==14 else 1)
    s.put(1,14,'wood',0); s.put(0,15,'wood',0); s.put(1,13,'wood',1)
    head(s)
    return s

def tri(s,mat,width=0.65,start=7):
    for x in range(16):
        for y in range(16):
            d=x-y; w=abs(x+y-15)
            if start<=d<=15 and w<=(15-d)*width+0.5:
                s.put(x,y,mat,3 if x+y<15 else (2 if x+y==15 else 1))

def h_normal(s):
    tri(s,'steel')
    for p in [(9,3),(12,6)]: s.put(*p,'steel',1)
def h_impact(s):
    for x in range(10,16):
        for y in range(0,6):
            if abs(x+y-15)<=2 and x-y>=6: s.put(x,y,'orange',3 if x+y<15 else 1)
    for (x,y) in [(10,1),(14,5),(9,2),(13,6)]: s.put(x,y,'orange',2)
    for (x,y) in [(15,1),(14,0)]: s.put(x,y,'yellow',3)
def h_pull(s):
    tri(s,'green',0.45,9)
    for (x,y,t) in [(10,2,2),(9,1,3),(10,0,3),(11,0,2),(13,5,1),(14,6,1),(15,5,1)]: s.put(x,y,'green',t)
def h_cut(s):
    for x in range(8,16):
        for y in range(0,8):
            if 13<=x+y<=17 and abs((x-y)-8)<=5 and x-y>=4:
                pass
    for (x,y) in [(9,0),(10,0),(10,1),(11,1),(11,2),(12,2),(12,3),(13,3),(13,4),(14,4),(14,5),(15,5),(15,6),(13,2),(14,3),(12,1),(11,0)]:
        s.put(x,y,'red',3 if x+y<15 else 1)
    for (x,y) in [(9,0),(10,0),(11,0),(15,6),(15,5)]: s.put(x,y,'steel',3)
def h_pin(s):
    tri(s,'steel',0.35,8)
    for (x,y) in [(5,9),(4,10),(7,7),(6,8),(9,5),(8,6)]: s.put(x,y,'blue',2)
    for (x,y) in [(6,10),(8,8),(10,6)]: s.put(x,y,'blue',1)
def h_smoke(s):
    for x in range(9,16):
        for y in range(0,7):
            if (x-12.5)**2+(y-2.5)**2<=7.5: s.put(x,y,'smoke',3 if x+y<15 else 1)
    s.put(11,1,'white',3); s.put(12,1,'smoke',3)

arrows={'arrow':('steel','white',h_normal),'arrow_impact':('orange','orange',h_impact),'arrow_pull':('green','green',h_pull),
        'arrow_cut':('red','red',h_cut),'arrow_pin':('blue','blue',h_pin),'arrow_smoke':('smoke','smoke',h_smoke)}
out={}
for k,(hm,fl,h) in arrows.items(): out['item/loot/'+k]=arrow(hm,fl,h).render()

# 欠片: 割れた壺のかけら（素焼き＋金の縁の帯）
s=S(seed=7)
s.grid(['................',
        '.......cc.......',
        '......cccc......',
        '.....ccccccc....',
        '....cccccccc....',
        '...ggggggggg....',
        '...cccccccccc...',
        '..cccppcccccc...',
        '..ccpccpccccc...',
        '...cccccccccc...',
        '...ggggggggg....',
        '....cccccccc....',
        '.....cccccc.....',
        '.......ccc......',
        '........c.......',
        '................'],{'c':('clay',2),'g':('gold',2),'p':('black',2)})
s.put(5,3,'clay',3); s.put(6,2,'clay',3); s.put(9,12,'clay',1)
out['item/loot/shard']=s.render(wear=0.12)

# 包帯: 巻いたロールと、のびた端に赤い十字
s=S(seed=3)
s.grid(['................',
        '................',
        '....wwwww.......',
        '...wwwwwww......',
        '..wwwsssww......',
        '..wwsswssw......',
        '..wwswwwsw......',
        '..wwsswssww.....',
        '..wwwsssawwww...',
        '...wwwwwawwwww..',
        '....wwwwwwwrww..',
        '.........wrrrw..',
        '..........wrww..',
        '...........www..',
        '................',
        '................'],{'w':('cloth',2),'s':('cloth',1),'a':('cloth',0),'r':('red',2)})
out['item/loot/bandage']=s.render(wear=0.06)

# HUD アイコン（16x16 を7つ並べる）: COIN, ARROW, BAG, HAND, POUCH, EXIT, CLOCK
hud=[]
s=S(seed=11)
s.grid(['................','................',
        '.....yyyyyy.....',
        '....yyyyyyyy....',
        '...yyyddddyyy...',
        '...yydyyyydyy...',
        '...yydyddydyy...',
        '...yydyddydyy...',
        '...yydyyyydyy...',
        '...yyyddddyyy...',
        '....yyyyyyyy....',
        '.....yyyyyy.....',
        '................','................','................','................'],{'y':('gold',2),'d':('gold',1)})
s.put(5,3,'gold',3); s.put(4,4,'gold',3)
hud.append(s.render())
a=arrow('steel','white',h_normal); hud.append(a.render())
s=S(seed=12)
s.grid(['................','......lll.......','.....llrll......','......lrl.......',
        '.....lllll......','....llllllll....','...llllllllll...','...lllgggglll...',
        '..lllllglllllll.','..llllllgllllll.','..lllllglllllll.','..lllgggglllll..',
        '...lllllllllll..','....lllllllll...','................','................'],{'l':('leather',2),'r':('red',2),'g':('gold',2)})
hud.append(s.render(wear=0.08))
s=S(seed=13)
s.grid(['................','.....k.k.k......','....kkkkkkk.....','....kkkkkkkk....',
        '....kkkkkkkk....','.kk.kkkkkkkk....','.kkkkkkkkkkk....','..kkkkkkkkkk....',
        '...kkkkkkkkk....','....kkkkkkkk....','.....kkkkkk.....','.....ccccccc....',
        '.....ccccccc....','................','................','................'],{'k':('leather',3),'c':('red',1)})
hud.append(s.render())
s=S(seed=14)
s.grid(['................','................','...wwwwwwwwww...','..wwwwwwwwwwww..',
        '..wiiiwwwwiiiw..','..wwwwwwwwwwww..','..bbbbbggbbbbb..','..wwwwwggwwwww..',
        '..wwwwwwwwwwww..','..wiiiwwwwiiiw..','..wwwwwwwwwwww..','..bbbbbbbbbbbb..',
        '..wwwwwwwwwwww..','................','................','................'],{'w':('wood',2),'i':('wood',1),'b':('steel',1),'g':('gold',3)})
hud.append(s.render(wear=0.06))
s=S(seed=15)
s.grid(['................','...dddddddd.....','...dyyyyyyd.....','...dyyyyyyd.....',
        '...dyyyyyyd.....','...dyyyykyd.kk..','...dyyykkkkkkkk.','...dyyyykyd.kk..',
        '...dyyyyyyd.....','...dyyyyyyd.....','...dyyyyyyd.....','...dyyyyyyd.....',
        '...dddddddd.....','................','................','................'],{'d':('wood',1),'y':('yellow',2),'k':('black',1)})
hud.append(s.render())
s=S(seed=16)
s.grid(['................','.....gggggg.....','....gppppppg....','...gpppkppppg...',
        '..gppppkpppppg..','..gppppkpppppg..','..gppppkkkkppg..','..gpppppppppg...',
        '..gppppppppppg..','...gppppppppg...','....gppppppg....','.....gggggg.....',
        '................','................','................','................'],{'g':('gold',2),'p':('paper',2),'k':('black',1)})
hud.append(s.render())
sheet=Image.new('RGBA',(16*7,16),(0,0,0,0))
for i,im in enumerate(hud): sheet.paste(im,(i*16,0))
out['font/hud_icons']=sheet

# 特殊矢を選ぶ画面の背景（チェスト54枠、176x222）
def C(m,t): return hexc(R[m][t])
gui=Image.new('RGBA',(176,222),(0,0,0,0))
from PIL import ImageDraw
g=ImageDraw.Draw(gui)
rnd=random.Random(5)
g.rectangle((0,0,175,221),fill=C('black',1))
for _ in range(900):
    x,y=rnd.randint(1,174),rnd.randint(1,220); gui.putpixel((x,y),C('black',rnd.choice((0,2))))
g.rectangle((0,0,175,221),outline=OUT)
g.rectangle((1,1,174,220),outline=C('gold',1))
g.line((2,2,173,2),fill=C('gold',3)); g.line((2,2,2,219),fill=C('gold',2))
g.line((2,219,173,219),fill=C('gold',0)); g.line((173,2,173,219),fill=C('gold',0))
for (cx,cy) in ((4,4),(171,4),(4,217),(171,217)):
    g.rectangle((cx-1,cy-1,cx+1,cy+1),fill=C('gold',3)); gui.putpixel((cx,cy),C('gold',1))
def well(x,y,frame=None):
    # 18x18 の枠（左上 x,y）。中は暗く、左上は影、右下はハイライト
    if frame:
        g.rectangle((x-1,y-1,x+18,y+18),outline=C(frame,1))
        g.line((x-1,y-1,x+18,y-1),fill=C(frame,3)); g.line((x-1,y-1,x-1,y+18),fill=C(frame,2))
    g.rectangle((x,y,x+17,y+17),fill=C('black',0))
    g.line((x,y,x+17,y),fill=OUT); g.line((x,y,x,y+17),fill=OUT)
    g.line((x+1,y+17,x+17,y+17),fill=C('black',2)); g.line((x+17,y+1,x+17,y+17),fill=C('black',2))
# 見出しの帯（タイトル文字の下地）
# タイトルの文字（濃い灰色）が読めるよう、明るい金の帯にする
g.rectangle((4,4,171,15),fill=C('gold',2)); g.line((4,4,171,4),fill=C('gold',3)); g.line((4,16,171,16),fill=C('gold',0))
# 特殊矢の棚（1段目 2〜6列）
g.rectangle((7+18*2-4,17+18*1-4,7+18*7+3,17+18*2+3),fill=C('wood',0))
g.rectangle((7+18*2-4,17+18*1-4,7+18*7+3,17+18*2+3),outline=C('gold',1))
for c in range(2,7): well(7+18*c,17+18*1,'gold')
# 棚の板目
for x in range(7+18*2-3,7+18*7+3,5): gui.putpixel((x,17+18*2+1),C('wood',1))
# 普通の矢の説明（3段目 4列）
well(7+18*4,17+18*3,'steel')
# 飾りの線
for y in (17+18*0+8, 17+18*4+8):
    for x in range(12,164,2): gui.putpixel((x,y),C('gold',0))
# プレイヤーの持ち物
g.rectangle((4,127,171,137),fill=C('gold',2)); g.line((4,127,171,127),fill=C('gold',3)); g.line((4,137,171,137),fill=C('gold',0))
for r in range(3):
    for c in range(9): well(7+18*c,139+18*r)
for c in range(9): well(7+18*c,197)
out['font/shop']=gui

import os, sys
ART=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','art')
for k,im in out.items():
    path=os.path.join(ART,k+'.png'); os.makedirs(os.path.dirname(path),exist_ok=True); im.save(path)
if len(sys.argv)>1:
    names=[k for k in out if not k.startswith('font')]
    pv=Image.new('RGBA',(len(names)*112+16,112*2+32),(40,36,48,255))
    for i,k in enumerate(names):
        im=out[k].resize((96,96),Image.NEAREST); pv.paste(im,(16+i*112,16),im)
    h=out['font/hud_icons']; h=h.resize((h.width*6,h.height*6),Image.NEAREST); pv.paste(h,(16,136),h)
    pv.save(sys.argv[1])
