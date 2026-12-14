import cairocffi as cairo, math, os, sys
PI=math.pi
def C(h,a=1):
    h=h.lstrip('#'); return tuple(int(h[i:i+2],16)/255 for i in (0,2,4))+(a,)
class P:
    def __init__(s,c): s.c=c
    def ell(s,x,y,rx,ry,col,rot=0):
        c=s.c; c.save(); c.translate(x,y); c.rotate(rot); c.scale(rx,ry); c.arc(0,0,1,0,2*PI); c.restore()
        c.set_source_rgba(*C(col) if isinstance(col,str) else col); c.fill()
    def circ(s,x,y,r,col): s.ell(x,y,r,r,col)
    def poly(s,pts,col):
        c=s.c; c.move_to(*pts[0])
        for p in pts[1:]: c.line_to(*p)
        c.close_path(); c.set_source_rgba(*C(col)); c.fill()
    def rrect(s,x,y,w,h,r,col):
        c=s.c; c.new_sub_path(); c.arc(x+w-r,y+r,r,-PI/2,0); c.arc(x+w-r,y+h-r,r,0,PI/2)
        c.arc(x+r,y+h-r,r,PI/2,PI); c.arc(x+r,y+r,r,PI,1.5*PI); c.close_path(); c.set_source_rgba(*C(col)); c.fill()
    def stroke(s,col,w,cap=True):
        c=s.c; c.set_source_rgba(*C(col)); c.set_line_width(w)
        c.set_line_cap(cairo.LINE_CAP_ROUND if cap else cairo.LINE_CAP_BUTT); c.set_line_join(cairo.LINE_JOIN_ROUND); c.stroke()
    def line(s,pts,col,w):
        c=s.c; c.move_to(*pts[0])
        for p in pts[1:]: c.line_to(*p)
        s.stroke(col,w)
    def eyes(s,x,y,gap,r,col='#2e2b38',shine=True):
        for dx in (-gap,gap):
            s.circ(x+dx,y,r,col)
            if shine: s.circ(x+dx+r*0.3,y-r*0.35,r*0.33,'#ffffff')
    def smile(s,x,y,w,col='#2e2b38',lw=8):
        c=s.c; c.arc(x,y-w*0.2,w*0.6,0.2*PI,0.8*PI); s.stroke(col,lw)
    def wmouth(s,x,y,w,col='#2e2b38',lw=7):  # cat-like ω
        c=s.c; c.arc(x-w/2,y,w/2,0.05*PI,0.95*PI); c.new_sub_path(); c.arc(x+w/2,y,w/2,0.05*PI,0.95*PI); s.stroke(col,lw)
    def blush(s,x,y,gap,r=26,a=0.55):
        for dx in (-gap,gap): s.ell(x+dx,y,r,r*0.62,C('#ff8fa3',a))
    def shadow(s,x,y,rx):
        s.ell(x,y,rx,rx*0.13,C('#000000',0.12))

# ───────── animals ─────────
def cat(p):
    p.shadow(400,705,210)
    p.ell(400,580,170,130,'#f6a04d')                  # body
    p.ell(400,620,90,80,'#fff1e0')                    # belly
    c=p.c; c.move_to(560,600); c.curve_to(680,600,690,470,640,430); p.stroke('#f6a04d',38)  # tail
    for sx in (-1,1):
        p.poly([(400+sx*175,240),(400+sx*190,90),(400+sx*70,180)],'#f6a04d')
        p.poly([(400+sx*160,215),(400+sx*170,125),(400+sx*95,185)],'#ffb3c1')
    p.ell(400,330,215,175,'#f6a04d')                  # head
    for dx in (-60,0,60): p.ell(400+dx,180,14,40,C('#d97f2e'),0)  # stripes
    p.eyes(400,330,80,22); p.blush(400,385,130)
    p.poly([(388,372),(412,372),(400,386)],'#ff7f96')
    p.wmouth(400,392,32)
    for sy in (-1,1):
        for sx in (-1,1):
            p.line([(400+sx*120,375+sy*14),(400+sx*235,365+sy*30)],'#7a4a22',5)
    for sx in (-1,1): p.ell(400+sx*75,690,45,28,'#f6a04d')

def dog(p):
    p.shadow(400,705,200)
    p.ell(400,590,160,120,'#e8c49a')
    p.ell(400,630,85,70,'#fff6ea')
    p.ell(400,330,200,175,'#e8c49a')
    for sx in (-1,1): p.ell(400+sx*195,330,60,125,'#9b6a43',sx*0.35)
    p.ell(470,270,60,50,'#c99c6e')                    # patch
    p.ell(400,400,95,70,'#fff6ea')                    # muzzle
    p.eyes(400,320,75,22)
    p.ell(400,372,30,22,'#2e2b38')
    p.smile(400,410,40); p.blush(400,395,135)
    p.ell(400,452,22,26,'#ff7f96')                    # tongue
    p.c.arc(400,452,22,0,PI); p.stroke('#ff7f96',1)
    p.line([(400,420),(400,440)],'#2e2b38',6)
    for sx in (-1,1): p.ell(400+sx*75,690,45,28,'#e8c49a')

def rabbit(p):
    p.shadow(400,710,190)
    p.ell(400,600,150,115,'#fbfbfb'); p.ell(400,640,75,60,'#ffeef2')
    for sx in (-1,1):
        p.ell(400+sx*75,150,52,150,'#fbfbfb',sx*0.12); p.ell(400+sx*75,165,26,110,'#ffc2cf',sx*0.12)
    p.ell(400,360,190,160,'#fbfbfb')
    p.eyes(400,355,70,20); p.blush(400,410,120)
    p.ell(400,397,16,12,'#ff8fa3'); p.wmouth(400,412,26)
    p.ell(560,610,40,40,'#ffffff')
    c=p.c; c.arc(400,360,190,0,2*PI); p.stroke('#e6e2ea',6)

def bear(p):
    p.shadow(400,705,210)
    p.ell(400,590,170,125,'#9a6a46'); p.ell(400,625,90,75,'#d9b38c')
    for sx in (-1,1): p.circ(400+sx*165,190,70,'#9a6a46'); p.circ(400+sx*165,190,38,'#d9b38c')
    p.ell(400,340,210,180,'#9a6a46')
    p.ell(400,405,90,68,'#d9b38c')
    p.eyes(400,325,85,21); p.ell(400,385,28,20,'#2e2b38'); p.smile(400,425,36)
    p.line([(400,395),(400,412)],'#2e2b38',6); p.blush(400,395,140)
    for sx in (-1,1): p.ell(400+sx*80,690,48,30,'#9a6a46')

def panda(p):
    p.shadow(400,705,210)
    p.ell(400,590,170,125,'#ffffff'); 
    for sx in (-1,1): p.ell(400+sx*130,600,55,80,'#2e2b38',sx*-0.4)
    for sx in (-1,1): p.circ(400+sx*170,175,66,'#2e2b38')
    p.ell(400,340,210,180,'#ffffff')
    c=p.c; c.arc(400,340,210,0,2*PI); p.stroke('#e8e6ee',6)
    for sx in (-1,1): p.ell(400+sx*82,330,48,62,'#2e2b38',sx*0.5)
    for sx in (-1,1): p.circ(400+sx*82,322,16,'#ffffff'); p.circ(400+sx*82+3,320,9,'#2e2b38')
    p.ell(400,395,26,18,'#2e2b38'); p.wmouth(400,415,26); p.blush(400,410,145,22)
    for sx in (-1,1): p.ell(400+sx*80,690,50,30,'#2e2b38')

def fox(p):
    p.shadow(400,705,210)
    c=p.c; c.move_to(540,640); c.curve_to(700,660,720,500,640,440); c.curve_to(650,540,600,600,520,600); c.close_path()
    c.set_source_rgba(*C('#f27a3a')); c.fill()
    p.ell(655,455,30,30,'#ffffff')
    p.ell(400,590,150,115,'#f27a3a'); p.ell(400,620,80,75,'#fff6ea')
    for sx in (-1,1):
        p.poly([(400+sx*190,270),(400+sx*175,95),(400+sx*60,200)],'#f27a3a')
        p.poly([(400+sx*168,245),(400+sx*162,130),(400+sx*95,205)],'#3a2b2b')
    c.move_to(180,320); c.curve_to(200,170,600,170,620,320); c.curve_to(600,420,470,470,400,475); c.curve_to(330,470,200,420,180,320)
    c.set_source_rgba(*C('#f27a3a')); c.fill()
    c.move_to(200,360); c.curve_to(280,350,360,380,400,475); c.curve_to(440,380,520,350,600,360); c.curve_to(560,440,460,480,400,480); c.curve_to(340,480,240,440,200,360)
    c.set_source_rgba(*C('#fff6ea')); c.fill()
    p.eyes(400,320,80,20); p.ell(400,430,22,16,'#2e2b38'); p.blush(400,380,140,24)

def penguin(p):
    p.shadow(400,725,180)
    p.ell(400,450,200,270,'#2f3a5c')
    for sx in (-1,1): p.ell(400+sx*195,470,45,120,'#2f3a5c',sx*-0.35)
    p.ell(400,500,150,210,'#ffffff')
    c=p.c; c.move_to(250,300); c.curve_to(270,220,380,250,400,290); c.curve_to(420,250,530,220,550,300); c.curve_to(560,400,240,400,250,300)
    c.set_source_rgba(*C('#ffffff')); c.fill()
    p.eyes(400,320,65,20)
    p.poly([(370,355),(430,355),(400,390)],'#ffab40')
    p.blush(400,365,115,22)
    for sx in (-1,1): p.ell(400+sx*60,715,55,22,'#ffab40')

def owl(p):
    p.shadow(400,725,190)
    p.ell(400,430,210,280,'#8d6748')
    for sx in (-1,1): p.poly([(400+sx*170,230),(400+sx*200,120),(400+sx*90,190)],'#8d6748')
    p.ell(400,510,140,170,'#e9d3b5')
    for y in (440,500,560):
        for dx in (-55,0,55):
            p.c.arc(400+dx,y,22,0.15*PI,0.85*PI); p.stroke('#c7a985',6)
    for sx in (-1,1): p.circ(400+sx*85,300,78,'#fff8ec'); p.circ(400+sx*85,300,40,'#2e2b38'); p.circ(400+sx*85+12,288,13,'#ffffff')
    p.poly([(380,350),(420,350),(400,395)],'#ffab40')
    for sx in (-1,1): p.ell(400+sx*200,470,40,130,'#76533a',sx*-0.2)
    for sx in (-1,1):
        for k in (-1,0,1): p.ell(400+sx*60+k*18,712,10,22,'#ffab40')
    p.blush(400,370,150,22)

def frog(p):
    p.shadow(400,705,230)
    p.ell(400,560,230,160,'#6cc56c')
    p.ell(400,600,140,100,'#d8f2c0')
    for sx in (-1,1): p.circ(400+sx*120,330,85,'#6cc56c'); p.circ(400+sx*120,330,55,'#ffffff'); p.circ(400+sx*120,335,30,'#2e2b38'); p.circ(400+sx*120+10,325,10,'#ffffff')
    p.ell(400,450,240,130,'#6cc56c')
    p.c.arc(400,430,120,0.15*PI,0.85*PI); p.stroke('#2e6b3a',10)
    p.blush(400,470,170,30)
    for sx in (-1,1): p.circ(400+sx*30,420,6,'#2e6b3a')
    for sx in (-1,1): p.ell(400+sx*160,690,65,25,'#6cc56c')

def hamster(p):
    p.shadow(400,705,220)
    p.ell(400,470,230,230,'#f0b87a')
    p.ell(400,560,160,150,'#fff6ea')
    for sx in (-1,1): p.circ(400+sx*150,270,50,'#f0b87a'); p.circ(400+sx*150,270,26,'#ffc2cf')
    p.eyes(400,410,85,20); p.ell(400,455,14,10,'#ff8fa3'); p.wmouth(400,468,22)
    p.blush(400,470,140,30)
    p.ell(400,560,46,62,'#7a5236'); p.ell(400,560,30,46,'#b07a52')        # seed
    for sx in (-1,1): p.ell(400+sx*48,555,26,20,'#f7c9a0')
    for sx in (-1,1): p.ell(400+sx*90,690,40,22,'#f7c9a0')

def chick(p):
    p.shadow(400,705,190)
    p.circ(400,460,230,'#ffd84d')
    for sx in (-1,1): p.ell(400+sx*225,500,50,85,'#f7c531',sx*-0.5)
    c=p.c; c.move_to(400,235); c.curve_to(380,170,430,160,420,210); c.curve_to(440,180,470,200,430,240); p.stroke('#f7c531',18)
    p.eyes(400,420,80,22)
    p.poly([(365,460),(435,460),(400,505)],'#ff8f40')
    p.blush(400,480,140,30)
    for sx in (-1,1): p.line([(400+sx*70,680),(400+sx*70,705),(400+sx*45,715)],'#ff8f40',12); p.line([(400+sx*70,705),(400+sx*95,715)],'#ff8f40',12)

def whale(p):
    p.shadow(400,690,260)
    c=p.c
    c.move_to(140,480); c.curve_to(140,300,350,250,470,290); c.curve_to(600,330,640,430,610,520); c.curve_to(580,620,250,650,140,480)
    c.set_source_rgba(*C('#4f8fe0')); c.fill()
    c.move_to(160,520); c.curve_to(230,600,480,620,600,540); c.curve_to(560,640,250,650,160,520); c.set_source_rgba(*C('#cfe3ff')); c.fill()
    c.move_to(600,470); c.curve_to(660,450,690,400,690,350); c.curve_to(720,380,740,330,760,320); c.curve_to(760,400,700,470,600,500); c.close_path()
    c.set_source_rgba(*C('#4f8fe0')); c.fill()
    p.eyes(300,440,0,18); p.circ(400,440,18,'#2e2b38'); p.circ(405,434,6,'#ffffff')
    p.smile(350,480,40); p.blush(350,480,85,20)
    for dx,h in ((-30,0),(0,-20),(30,0)):
        c.move_to(400,270); c.curve_to(400+dx*0.5,220,400+dx*1.5,180+h,400+dx*2,170+h); p.stroke('#8fc3ff',14)
    for x,y,r in ((335,150,16),(400,130,20),(470,150,16)): p.circ(x,y,r,'#bfe0ff')

# ───────── objects ─────────
def book(p):
    p.shadow(400,640,260)
    c=p.c
    for sx,col in ((-1,'#5b6cff'),(1,'#5b6cff')):
        c.move_to(400,600); c.line_to(400+sx*290,560); c.line_to(400+sx*290,260); c.line_to(400,300); c.close_path(); c.set_source_rgba(*C(col)); c.fill()
    for sx in (-1,1):
        c.move_to(400,580); c.curve_to(400+sx*120,530,400+sx*200,540,400+sx*270,545); c.line_to(400+sx*270,250); c.curve_to(400+sx*200,245,400+sx*120,240,400,285); c.close_path()
        c.set_source_rgba(*C('#fffaf0')); c.fill()
        for k in range(5):
            y=320+k*42; c.move_to(400+sx*60,y+8); c.curve_to(400+sx*120,y-12,400+sx*180,y-10,400+sx*230,y-8); p.stroke('#d8d2c4',8)
    p.line([(400,290),(400,585)],'#e5dfcf',6)
    p.rrect(560,150,40,150,8,'#ff6b6b'); p.poly([(560,300),(600,300),(580,280)],'#fffaf0')

def clock(p):
    p.shadow(400,705,190)
    for sx in (-1,1): p.circ(400+sx*130,190,62,'#ffcf4d'); p.line([(400+sx*110,240),(400+sx*90,255)],'#e0a92a',10)
    for sx in (-1,1): p.line([(400+sx*110,600),(400+sx*150,690)],'#c94f4f',22)
    p.circ(400,420,230,'#ff6b6b'); p.circ(400,420,190,'#fff8ec')
    for k in range(12):
        a=k*PI/6; r1=165; r2=150 if k%3 else 135
        p.line([(400+r1*math.sin(a),420-r1*math.cos(a)),(400+r2*math.sin(a),420-r2*math.cos(a))],'#c9bfb0',8)
    p.line([(400,420),(400,315)],'#2e2b38',14); p.line([(400,420),(480,460)],'#2e2b38',14); p.circ(400,420,16,'#ff6b6b')
    p.rrect(370,165,60,30,10,'#e05555')
    p.eyes(400,505,55,12,shine=False); p.smile(400,545,26,lw=6); p.blush(400,535,95,18)

def bottle(p):
    p.shadow(400,720,150)
    p.rrect(330,120,140,70,18,'#4fb3a9')
    p.rrect(300,180,200,40,14,'#d8f2ee')
    p.rrect(250,210,300,500,90,'#bfe9ff')
    c=p.c; c.new_sub_path(); p.rrect(262,380,276,318,80,'#6cc6f0')
    p.rrect(250,210,300,500,90,C('#ffffff',0) if False else '#ffffff00') if False else None
    for x,y,r in ((330,460,14),(450,520,10),(380,600,18),(470,640,9)): p.circ(x,y,r,C('#ffffff',0.6))
    p.rrect(285,250,24,110,12,C('#ffffff',0.7) if False else '#ffffff')
    p.eyes(400,470,55,16,shine=True); p.smile(400,505,28,lw=7); p.blush(400,500,100,20)

def headphones(p):
    p.shadow(400,690,240)
    c=p.c; c.arc(400,420,230,PI,2*PI); p.stroke('#5b6cff',44,cap=True)
    c.arc(400,420,230,1.08*PI,1.92*PI); p.stroke('#8f9bff',14)
    for sx in (-1,1):
        p.rrect(400+sx*230-55,380,110,250,50,'#5b6cff'); p.rrect(400+sx*230-40+sx*-20 if False else 400+sx*230-38-sx*18,410,76,190,36,'#ffd6e0')
    for k,(x,y) in enumerate(((330,250),(470,220),(400,160))):
        p.circ(x,y,16,'#ff8fa3'); p.line([(x+14,y),(x+14,y-70),(x+40,y-80)],'#ff8fa3',9)

def lamp(p):
    p.shadow(400,720,170)
    p.ell(400,700,150,30,'#5b5f7a')
    p.line([(400,690),(330,470),(470,300)],'#7b809e',24)
    for x,y in ((330,470),(400,690)): p.circ(x,y,22,'#5b5f7a')
    c=p.c; c.save(); c.translate(500,270); c.rotate(0.55)
    c.move_to(-120,40); c.line_to(120,40); c.line_to(70,-110); c.line_to(-70,-110); c.close_path(); c.set_source_rgba(*C('#ffcf4d')); c.fill()
    c.restore()
    g=cairo.RadialGradient(560,420,10,560,420,220); g.add_color_stop_rgba(0,*C('#fff3b0',0.7)); g.add_color_stop_rgba(1,*C('#fff3b0',0))
    c.set_source(g); c.arc(560,420,220,0,2*PI); c.fill()
    p.circ(575,395,34,'#fff8d6')
    p.eyes(480,240,30,10,shine=False)

def sun(p):
    for k in range(12):
        a=k*PI/6
        p.line([(400+230*math.cos(a),400+230*math.sin(a)),(400+320*math.cos(a),400+320*math.sin(a))],'#ffb340',30)
    p.circ(400,400,200,'#ffcf3d'); p.circ(400,400,170,'#ffe066')
    p.eyes(400,380,65,22); p.smile(400,440,44,lw=10); p.blush(400,435,115,30)

def star(p):
    pts=[]
    for k in range(10):
        a=-PI/2+k*PI/5; r=310 if k%2==0 else 140
        pts.append((400+r*math.cos(a),430+r*math.sin(a)))
    c=p.c; c.move_to(*pts[0]); [c.line_to(*q) for q in pts[1:]]; c.close_path()
    c.set_source_rgba(*C('#ffd84d')); c.fill_preserve(); p.stroke('#ffc21a',24)
    p.eyes(400,430,55,18); p.smile(400,470,34,lw=8); p.blush(400,470,100,24)
    for x,y,r in ((150,150,14),(660,180,10),(640,650,16)): p.circ(x,y,r,'#fff0a8')

def heart(p):
    c=p.c
    def H(s,col):
        c.save(); c.translate(400,420); c.scale(s,s)
        c.move_to(0,230); c.curve_to(-260,60,-300,-140,-150,-200); c.curve_to(-60,-235,0,-160,0,-110)
        c.curve_to(0,-160,60,-235,150,-200); c.curve_to(300,-140,260,60,0,230); c.close_path(); c.restore()
        c.set_source_rgba(*C(col)); c.fill()
    H(1.0,'#ff6b8a'); H(0.82,'#ff8fa8')
    p.ell(300,300,38,22,C('#ffffff',0.6),-0.6)
    p.eyes(400,400,60,20); p.smile(400,440,34,lw=8); p.blush(400,440,110,24)

def mushroom(p):
    p.shadow(400,710,170)
    p.rrect(310,420,180,290,70,'#fff3e2')
    c=p.c; c.move_to(130,460); c.curve_to(130,200,670,200,670,460); c.curve_to(600,500,200,500,130,460)
    c.set_source_rgba(*C('#ff5c5c')); c.fill()
    for x,y,r in ((260,340,38),(400,280,46),(540,350,34),(330,430,22),(480,440,24)): p.circ(x,y,r,'#ffffff')
    p.eyes(400,570,50,16); p.smile(400,605,26,lw=7); p.blush(400,600,90,20)

def onigiri(p):
    p.shadow(400,705,220)
    c=p.c; c.move_to(400,140); c.curve_to(470,140,680,520,640,620); c.curve_to(610,700,190,700,160,620); c.curve_to(120,520,330,140,400,140)
    c.set_source_rgba(*C('#ffffff')); c.fill_preserve(); p.stroke('#ece6dc',8)
    p.rrect(305,545,190,140,18,'#2f4a3a')
    p.eyes(400,420,60,18); p.smile(400,455,30,lw=7); p.blush(400,455,105,24)
    for x,y in ((330,300),(460,330),(380,520)):
        pass

ITEMS = [(f.__name__,f) for f in (cat,dog,rabbit,bear,panda,fox,penguin,owl,frog,hamster,chick,whale,
                                   book,clock,bottle,headphones,lamp,sun,star,heart,mushroom,onigiri)]
ANIMALS={'cat','dog','rabbit','bear','panda','fox','penguin','owl','frog','hamster','chick','whale'}

def render(outpng, outsvg):
    os.makedirs(outpng,exist_ok=True); os.makedirs(outsvg,exist_ok=True)
    for name,f in ITEMS:
        prefix='pic_animal_' if name in ANIMALS else 'pic_item_'
        s=cairo.ImageSurface(cairo.FORMAT_ARGB32,800,800); f(P(cairo.Context(s))); s.write_to_png(f'{outpng}/{prefix}{name}.png')
        sv=cairo.SVGSurface(f'{outsvg}/{prefix}{name}.svg',800,800); f(P(cairo.Context(sv))); sv.finish()
if __name__=='__main__':
    render(sys.argv[1], sys.argv[2])
