import sys, json, os; from pdfx import *; from deco import *; from shape import *
from PIL import ImageFilter
Image.MAX_IMAGE_PIXELS=None
HERE=os.path.dirname(os.path.abspath(__file__)); LOW='--low' in sys.argv; OUT=sys.argv[1]
U=os.environ.get('LOGO_DIR','/root/.claude/uploads/26e3c2a6-9b63-5255-9016-33712810675f/')
ICC='/usr/share/color/icc/PSOcoated_v3.icc'
W,H=78,120; d=Doc(W,H,'ORANGE CITY Vertical Banner 120 x 78 in',ICC,'FOGRA51','PSO Coated v3 (ECI) - FOGRA51')
ND='NotoSansDevanagari[wdth,wght].ttf'
C62=font(ND,wdth=62.5,wght=800); C75=font(ND,wdth=75,wght=800); D90=font(ND,wdth=90,wght=700); PB=font('Poppins-Bold.ttf'); PX=font('Poppins-ExtraBold.ttf'); PS=font('Poppins-SemiBold.ttf'); PM=font('Poppins-Medium.ttf')
MX=font('Montserrat[wght].ttf',wght=800)
CREAM=(1,4,12,0); WHITE=(0,0,0,0); NAVY=(100,90,32,45); INK=(100,92,42,62); ORANGE=(0,62,98,0); SH=(100,92,40,66)
GV=[(0,(1,5,36,0)),(.42,(6,24,78,0)),(.6,(13,34,92,4)),(1,(3,14,58,0))]      # vertical type gold
GD=[(0,(2,8,45,0)),(.3,(8,28,82,0)),(.5,(2,9,46,0)),(.72,(17,40,96,8)),(1,(5,20,68,0))]  # diagonal metal
LOG={}
def T(text,f,size,x,y,paint=CREAM,al='l',maxw=None,track=0,gold=False,sh=.05,edge=0,ref=None):
    """y = baseline. size=em in inches. returns (x0,x1,capheight)"""
    p,a=shape(f,text,size,track)
    if maxw and a>maxw: size*=maxw/a; p,a=shape(f,text,size,track)
    x0=x-(a if al=='r' else a/2 if al=='c' else 0); q=xf(p,lambda u,v:(x0+u,y-v)); b=bbox(p)
    if sh: d.fill(xf(q,lambda u,v:(u+sh*.8,v+sh)),SH,.85)
    if edge: d.stroke(q,(28,58,100,34),edge)
    d.fill(q,('lin',(0,y-b[3],0,y-min(0,b[1]) if ref is None else y),GV) if gold else paint)
    cap=bbox(shape(f,'H',size)[0])[3]; LOG[text]=dict(cap_in=round(cap,2),em=round(size,2),x0=round(x0+b[0],2),x1=round(x0+b[2],2),top=round(y-b[3],2),bottom=round(y-b[1],2))
    return x0,x0+a,cap
def em(f,cap): return cap/bbox(shape(f,'H',1)[0])[3]
def glow(cx,cy,rx,ry,c,a=1.0,n=300):
    yy,xx=np.mgrid[0:n,0:n]; r=np.hypot((xx-n/2+.5)/(n/2),(yy-n/2+.5)/(n/2)); m=np.clip(1-r,0,1)**1.7*255*a
    d.image(Image.fromarray(m.astype('uint8'),'L'),cx-rx,cy-ry,2*rx,2*ry,cmyk=c)
def rule(y,x0=6,x1=72,w=.07):
    """tapered gold rule with centre diamond"""
    c=(x0+x1)/2; d.fill(poly([(x0,y),(c,y-w),(x1,y),(c,y+w)]),('lin',(x0,0,x1,0),[(0,(22,46,98,14)),(.5,(2,8,45,0)),(1,(22,46,98,14))]))
    d.fill(poly([(c-.75,y),(c,y-.36),(c+.75,y),(c,y+.36)]),('lin',(0,y-.36,0,y+.36),GV))
# ============ 01 background
d.layer('01 Background')
d.fill(rect(-BL,-BL,W+2*BL,H+2*BL),('lin',(0,0,0,H),[(0,(100,92,34,48)),(.22,(100,86,22,26)),(.5,(100,84,18,18)),(.75,(100,88,26,34)),(1,(100,93,38,54))]))
glow(39,60,52,34,(88,62,2,0),.62); glow(39,36,46,20,(95,72,5,4),.55)
# tone-on-tone jaali lattice
seg=[]; s=3.25
for i in range(-1,26):
    for j in range(-1,38):
        cx=i*s+(s/2 if j%2 else 0); cy=j*s*.94
        if cy>114: continue
        k=[(cx+q*math.cos(a*math.pi/8),cy+q*math.sin(a*math.pi/8)) for a in range(16) for q in ((1.28 if a%2==0 else .82),)]
        seg+=poly(k); seg+=ell(cx,cy,.34)
d.stroke(seg,(86,62,6,4),.022,.16)
# ============ 02 frame + filigree
d.layer('02 Gold Frame + Filigree')
FB=112.9
fr=rect(1.05,1.05,W-2.1,FB-1.05); d.stroke(fr,SH,.30,.7); d.stroke(fr,(8,28,84,0),.17); d.stroke(rect(1.42,1.42,W-2.84,FB-1.79),(6,24,72,0),.045)
cn=corner(.98)
def put(fx,fy,k=1.0,y0=1.05,y1=FB):
    f=lambda u,v:((1.0+u*k) if not fx else W-1.0-u*k,(y0-.05+v*k) if not fy else y1+.05-v*k)
    P=[orient([f(*q) for q in p]) for p in cn]; c=[z for p in P for z in poly(p)]
    d.fill(xf(c,lambda u,v:(u+.09,v+.12)),SH,.8); a=f(0,0); b=f(13,13); d.fill(c,('lin',(a[0],a[1],b[0],b[1]),GD)); d.stroke(c,(1,5,28,0),.018,.8)
put(0,0); put(1,0); put(0,1,.62); put(1,1,.62)
# ============ 03 brand bar
LB=(4.55,3.35,11.6,10.2)
def logobox(x,y,w,h):
    d.fill(xf(notch(x,y,w,h,.8),lambda u,v:(u+.16,v+.2)),SH,.7); d.fill(notch(x,y,w,h,.8),('lin',(x,y,x+w,y+h),GD)); d.fill(notch(x+.16,y+.16,w-.32,h-.32,.74),CREAM); d.stroke(notch(x+.36,y+.36,w-.72,h-.72,.68),(10,32,84,0),.04)
d.layer('03a Logo Boxes'); logobox(*LB); logobox(W-LB[0]-LB[2],*LB[1:])
d.layer('03b ORANGE CITY Logo (supplied art - swap official vector here)')
im=Image.open(U+'d6034f31-image.webp').crop((40,40,3800,3590)); ar=im.height/im.width; lh=8.9; lw=lh/ar
im=im.resize((round(lw*(60 if LOW else 300)),round(lh*(60 if LOW else 300))),Image.LANCZOS)
# clean the ragged matte: pull the alpha in slightly
al=im.split()[3].filter(ImageFilter.GaussianBlur(.8 if not LOW else .1)).point(lambda v:max(0,min(255,int((v-150)*255/90)))); im.putalpha(al)
d.image(im,LB[0]+LB[2]/2-lw/2,LB[1]+LB[3]/2-lh/2+.05,lw,lh,q=95)
d.layer('03c Company Logo (supplied art, vectorised - swap official vector here)')
cm=json.load(open(HERE+'/work/company_mark.json')); mw=8.0; mh=mw*cm['aspect']; rx=W-LB[0]-LB[2]; mx=rx+LB[2]/2-mw/2; my=LB[1]+.95
d.fill([(o,[(mx+q[0]*mw,my+q[1]*mw) for q in p]) for o,p in cm['path']],(18,42,95,5),even=True)
T('AWADH BIHARI',PB,1.12,rx+LB[2]/2,LB[1]+8.15,NAVY,'c',9.6,.02,sh=0); T('INFRATECH PVT LTD',PS,.86,rx+LB[2]/2,LB[1]+9.2,NAVY,'c',9.2,.03,sh=0)
d.layer('03d Brand Text')
T('ORANGE CITY',MX,5.0,39,8.5,al='c',maxw=39.6,track=.01,gold=True,sh=.12,edge=.05,ref=1)
T('— A VASTUMITRA INITIATIVE',PS,2.3,39,11.75,CREAM,'c',38.6,.04,sh=.06)
# ============ 04 headline
d.layer('04 Hero Headline')
rule(14.35,14,64)
T('हर फ्लैट, कोने का फ्लैट',C62,10.6,39,24.75,al='c',maxw=73.6,gold=True,sh=.2,edge=.09)
T('FULLY FURNISHED 2BHK. FOUR CORNER FLATS ON EVERY FLOOR.',PB,2.4,39,28.75,CREAM,'c',72.6,sh=.07)
# ============ 05 price
d.layer('05 Price + Offer Badge')
glow(31,35.5,34,9,(78,48,0,0),.5)
T('₹24,99,999',C62,em(C62,10.05),2.35,40.0,gold=True,sh=.28,edge=.12,ref=1)
bx,by,br=69.45,35.3,6.25
star=[(bx+(br if i%2 else br-.62)*math.cos(i*math.pi/28),by+(br if i%2 else br-.62)*math.sin(i*math.pi/28)) for i in range(56)]
d.fill(xf(poly(star),lambda u,v:(u+.16,v+.22)),SH,.75); d.fill(poly(star),('lin',(bx-br,by-br,bx+br,by+br),GD)); d.fill(ell(bx,by,br-.95),('rad',(bx-1.5,by-2,0,bx,by,br),[(0,(0,48,92,0)),(1,(2,74,100,4))])); d.stroke(ell(bx,by,br-1.25),(1,5,28,0),.05)
T('765 sq ft',C62,4.4,bx,by-.15,WHITE,'c',9.15,sh=.07); T('super built-up',PB,1.4,bx,by+1.7,WHITE,'c',8.7,sh=0); T('area',PB,1.4,bx,by+3.25,WHITE,'c',sh=0)
T('2BHK FULLY FURNISHED ECONOMICAL FLAT',PX,3.0,39,44.65,CREAM,'c',68.5,sh=.08)
# ============ 06 floor plan
J=json.load(open(HERE+'/r3d/plan.json')); PW=43.4; k=PW/(J['u1']-J['u0']); PH=PW*J['h']/J['w']; PX0=39-PW/2; PY0=45.55
def pt(p): return PX0+(p[0]-J['u0'])*k, PY0+(J['v1']-p[1])*k
ctr,ri,upv=J['ctr'],J['right'],J['up']
def P3(x,y,z): q=[x-ctr[0],y-ctr[1],z-ctr[2]]; return pt((sum(a*b for a,b in zip(q,ri)),sum(a*b for a,b in zip(q,upv))))
d.layer('06 Floor Plan Visual (3D render)')
glow(39,PY0+PH*.52,33,18,(60,30,0,0),.55)
im=Image.open(HERE+'/r3d/plan.png')
if LOW and im.width>2000: im=im.resize((im.width//4,im.height//4),Image.LANCZOS)
a=im.split()[3]; sm=a.resize((660,round(660*im.height/im.width))); big=Image.new('L',(sm.width+160,sm.height+160)); big.paste(sm,(80,80)); big=big.filter(ImageFilter.GaussianBlur(16)).point(lambda v:int(v*.72)); u=PW/660
d.image(big,PX0-80*u+.3,PY0-80*u+1.0,big.width*u,big.height*u,cmyk=(100,92,40,66))
d.image(im,PX0,PY0,PW,PH,q=91)
# ============ 07 labels
d.layer('07 Flat Labels + Callouts')
def plate(n,x,y):
    w,h=6.7,1.95; x-=w/2; y-=h/2
    d.fill(xf(rrect(x,y,w,h,.42),lambda u,v:(u+.12,v+.2)),SH,.6); d.fill(rrect(x,y,w,h,.42),('lin',(x,y,x+w,y+h),GD)); d.fill(rrect(x+.13,y+.13,w-.26,h-.26,.34),NAVY)
    T(f'FLAT {n}',PX,1.58,x+w/2,y+h/2+.55,(2,8,45,0),'c',sh=0)
for n,(x,y) in {1:(15.6,39.8),2:(51.6,39.8),4:(15.6,12.6),3:(51.6,12.6)}.items(): plate(n,*P3(x,y,5.2))
LG=(3,12,55,0)
def call(lines,hi,x,y,al,elbow,target):
    """text block with bilingual lines + leader"""
    yy=y
    for t in lines: X=T(t,PB,2.15,x,yy,CREAM,al,sh=.06); yy+=2.3
    T(hi,D90,2.1,x,yy+.05,(3,14,62,0),al,sh=.06)
    q=[elbow[0]]+elbow[1:]+[target]; d.stroke(poly(q,False),SH,.2,.55); d.stroke(poly(q,False),LG,.09)
    d.fill(ell(*target,.46),SH,.6); d.fill(ell(*target,.4),LG); d.fill(ell(*target,.25),ORANGE); 
    e=elbow[0]; d.fill(ell(*e,.16),LG)
lf=P3(33.5,41,4.2); kt=P3(52.5,51.6,2.95); bw=P3(0,13.6,2.9); bc=P3(44.3,2.2,.6)
call(['Two Lifts'],'दो लिफ्ट',2.9,49.9,'l',[(2.9,53.3),(lf[0]-(lf[1]-53.3)*.62,53.3)],lf)
call(['Kitchen on','Outside Wall'],'बाहरी दीवार पर रसोई',75.1,49.9,'r',[(75.1,55.6),(57.3,55.6),(47.6,45.9),(kt[0]+3.2,45.9)],kt)
yl=72.6
call(['Bathroom with','Own Window'],'बाथरूम में अपनी खिड़की',2.9,66.9,'l',[(2.9,yl),(bw[0]-(yl-bw[1])*.8,yl)],bw)
call(['Covered','Balcony'],'ढकी हुई बालकनी',75.1,66.9,'r',[(75.1,yl),(bc[0]+(yl-bc[1])*.8,yl)],bc)
# ============ 08 gift + rental
d.layer('08 Gift Ribbon + Vehicles')
ry,rh=77.7,5.0; rx0,rx1=15.7,62.7
def tail(sg):
    f=lambda x:x if sg<0 else W-x
    p=poly([(f(9.2),ry+1.0),(f(17.6),ry+1.0),(f(17.6),ry+rh+1.0),(f(9.2),ry+rh+1.0),(f(11.0),ry+rh/2+1.0)]); d.fill(p,('lin',(f(9),0,f(17.6),0),[(0,(8,28,82,0)),(1,(28,54,100,28))]))
    d.fill(poly([(f(rx0),ry+rh),(f(17.6),ry+rh),(f(17.6),ry+rh+1.0)]),(38,66,100,55))
def veh(fn,x,yb,w):
    o,(a,b,c_,e)=fn(); kk=w/(c_-a); h=(e-b)*kk; y=yb-h; f=lambda p:xf(p,lambda X,Y:(x+(X-a)*kk,y+h-(Y-b)*kk))
    d.fill(ell(x+w/2,yb+.05,w*.5,.42),SH,.55)
    for p,t,eo in o:
        q=f(p)
        if eo in(2,3): d.stroke(q,SH if eo==2 else (4,16,60,0),.035); continue
        d.fill(q,{0:('lin',(x,y,x,yb),[(0,(3,11,50,0)),(.5,(7,26,80,0)),(1,(20,44,98,12))]),1:('lin',(x,y,x,yb),[(0,(0,3,20,0)),(1,(4,15,58,0))]),2:(100,90,42,64),3:(100,90,40,60)}[t],even=bool(eo))
glow(9,80,9.5,6.5,(55,25,0,0),.75); glow(69,80,9.5,6.5,(55,25,0,0),.75)
tail(-1); tail(1)
p=rect(rx0,ry,rx1-rx0,rh); d.fill(xf(p,lambda u,v:(u,v+.22)),SH,.6); d.fill(p,('lin',(rx0,0,rx1,0),[(0,(14,36,92,4)),(.18,(3,12,52,0)),(.5,(1,6,36,0)),(.82,(3,12,52,0)),(1,(14,36,92,4))]))
for yy in (ry+.3,ry+rh-.3): d.stroke(poly([(rx0+.2,yy),(rx1-.2,yy)],False),(24,50,100,22),.06)
veh(bullet,2.45,84.6,13.2); veh(ather,63.2,84.6,12.2)
T('OMG GIFT — BULLET 350 + ATHER 450*',C62,4.2,39.2,ry+rh/2+1.05,INK,'c',44.6,sh=0)
d.layer('09 Rental Offer')
y0=85.3; sh_=notch(3.0,y0,72,4.55,.6); d.fill(xf(sh_,lambda u,v:(u+.1,v+.2)),SH,.6); d.fill(sh_,('lin',(3,y0,75,y0+4.55),GD)); d.fill(notch(3.18,y0+.18,71.64,4.19,.54),CREAM)
T('RENTAL INCOME TILL GRIHA PRAVESH*',C75,4.6,39,y0+3.72,NAVY,'c',67.6,sh=0)
T('Up to 36 months / ₹10 per sq ft on 765 sq ft super built-up area*',PS,1.95,39,91.72,CREAM,'c',71.5,sh=.05)
# ============ 10 inclusions
d.layer('10 Inclusions')
iy=92.6; ih=6.95; d.fill(rrect(2.7,iy,72.6,ih,.5),(100,92,36,56),.72); d.stroke(rrect(2.7,iy,72.6,ih,.5),(8,28,84,0),.06)
d.fill(poly([(2.7+.06,iy+.06),(13.6,iy+.06),(15.0,iy+ih/2),(13.6,iy+ih-.06),(2.76,iy+ih-.06)]),('lin',(2.7,iy,14,iy+ih),GD))
T('IN',PX,2.3,8.0,iy+2.55,INK,'c',sh=0); T('EVERY',PX,2.3,8.0,iy+4.45,INK,'c',9.4,sh=0); T('FLAT:',PX,2.3,8.0,iy+6.35,INK,'c',sh=0)
CW=[10.6,12.2,10.8,12.6,13.6]; CX=[15.4+sum(CW[:i]) for i in range(6)]
for i,(n,t) in enumerate((('bed','Bed'),('wardrobe','Wardrobe'),('sofa','Sofa'),('dining','Dining Table'),('kitchen','Modular Kitchen'))):
    cx=CX[i]+CW[i]/2; cw=CW[i]; f=HERE+f'/r3d/it_{n}.png'
    if os.path.exists(f):
        im=Image.open(f); bb=im.split()[3].point(lambda v:255 if v>20 else 0).getbbox(); im=im.crop(bb); mh=4.95; mw=cw-1.0; q=min(mw/im.width,mh/im.height); w_,h_=im.width*q,im.height*q
        glow(cx,iy+2.9,6.2,3.4,(48,20,0,0),.8); d.image(im.resize((im.width//3,im.height//3)) if LOW else im,cx-w_/2,iy+.35+(mh-h_)/2,w_,h_,q=93)
    T(t,PB,1.36,cx,iy+6.55,CREAM,'c',cw-.6,sh=.05)
    if i: d.stroke(poly([(CX[i],iy+.9),(CX[i],iy+ih-.6)],False),(6,24,72,0),.06)
T('Possession in 36 Months / गृह प्रवेश 36 महीने में',PB,2.65,39,102.6,al='c',maxw=71.5,gold=True,sh=.08)
# ============ 11 contact
d.layer('11 Contact'); rule(103.85,10,64)
def handset(cx,cy,r,c):
    d.fill(ell(cx,cy,r),('lin',(cx-r,cy-r,cx+r,cy+r),GD)); u=r*.6
    a=[(-.62,-.92),(-.2,-1.0),(.02,-.42),(-.26,-.14),(.16,.28),(.44,0),(1.0,.2),(.92,.62),(.5,.98),(-.16,.62),(-.7,.06),(-.98,-.5)]
    d.fill(smooth([(cx+q[0]*u,cy+q[1]*u) for q in a],t=.42),c)
handset(6.3,108.1,2.5,INK)
T('Call or WhatsApp',PB,1.9,10.1,106.45,CREAM,sh=.05)
T('+91 94587 81538',C75,em(C75,4.12),9.95,111.4,gold=True,sh=.12,edge=.05,ref=1)
for i,(t,f_) in enumerate((('awabihari.com',PB),('awabihari@gmail.com',PB),('Masti Fatehpur,',PS),('Begusarai, Bihar',PS))):
    T(t,f_,1.36,51.3,106.3+i*1.72,CREAM,'l',14.2,sh=.04)
d.stroke(poly([(50.5,105.1),(50.5,111.7)],False),(6,24,72,0),.06)
# ============ 12 QR
d.layer('12 QR Placeholder (replace with official vector QR)')
qx,qy,qs=66.75,104.2,7.95
d.fill(rrect(qx-.3,qy-.3,qs+.6,qs+.6,.35),('lin',(qx,qy,qx+qs,qy+qs),GD)); d.fill(rect(qx,qy,qs,qs),WHITE)
m=.9; L=1.5
for a,b,e,g in ((0,0,1,1),(1,0,-1,1),(0,1,1,-1),(1,1,-1,-1)):
    X0=qx+m+a*(qs-2*m); Y0=qy+m+b*(qs-2*m); d.stroke(poly([(X0+L*e,Y0),(X0,Y0),(X0,Y0+L*g)],False),(0,0,0,100),.12,cap=0,join=0)
T('QR',PX,2.5,qx+qs/2,qy+4.3,(0,0,0,100),'c',sh=0); T('PLACE HERE',PB,.74,qx+qs/2,qy+5.45,(0,0,0,100),'c',sh=0)
# ============ 13 legal
d.layer('13 Legal Strip'); d.fill(rect(-BL,114,W+2*BL,6+BL),CREAM); d.fill(rect(-BL,113.9,W+2*BL,.16),('lin',(0,0,W,0),GD))
legal='For information only; not an agreement. Images are concept visuals. The flats are not ready yet; possession is within 36 months of booking. Price, rent, and all benefits are as per the written agreement. Rental is ₹10 per sq ft on 765 sq ft super built-up area, till possession, up to 36 months. Sizes are before plaster. CIN\u00a0U68200BR2025PTC079144.'
LS=.90; words=legal.split(' '); lines=[]; cur=''
for w_ in words:
    t=(cur+' '+w_).strip()
    if shape(PM,t,LS)[1]>73.4: lines.append(cur); cur=w_
    else: cur=t
lines.append(cur)
for i,t in enumerate(lines): T(t,PM,LS,2.3,115.3+i*1.12,INK,sh=0)
x_=2.3+shape(PM,lines[-1],LS)[1]+.5; assert len(lines)==3 and x_<55; T('*Terms and conditions apply.',PB,LS,x_,115.3+2*1.12,INK,sh=0)
print(len(lines),'legal lines, em pt',LS*72)
d.save(OUT); json.dump(LOG,open(OUT+'.log.json','w'),ensure_ascii=False,indent=0)
