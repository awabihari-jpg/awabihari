import sys, json, os; from pdfx import *; from deco import *; from shape import *
from PIL import ImageFilter
Image.MAX_IMAGE_PIXELS=None
HERE=os.path.dirname(os.path.abspath(__file__)); LOW='--low' in sys.argv; OUT=sys.argv[1]
U=os.environ.get('LOGO_DIR','/root/.claude/uploads/26e3c2a6-9b63-5255-9016-33712810675f/')
ICC='/usr/share/color/icc/PSOcoated_v3.icc'
W,H=120,78; d=Doc(W,H,'ORANGE CITY Landscape Banner 78 x 120 in',ICC,'FOGRA51','PSO Coated v3 (ECI) - FOGRA51')
ND='NotoSansDevanagari[wdth,wght].ttf'
C62=font(ND,wdth=62.5,wght=800); C75=font(ND,wdth=75,wght=800); D90=font(ND,wdth=90,wght=700); PB=font('Poppins-Bold.ttf'); PX=font('Poppins-ExtraBold.ttf'); PS=font('Poppins-SemiBold.ttf'); PM=font('Poppins-Medium.ttf')
MX=font('Montserrat[wght].ttf',wght=800)
# ---- theme colours (CMYK)
BLUE=(100,72,0,2); BDK=(100,86,14,20); BMD=(92,54,0,0); BLT=(64,20,0,0)
GRN=(84,16,100,2); GDK=(92,36,100,34); GLT=(62,0,96,0)
RED=(8,100,96,2); RDK=(20,100,100,34); YEL=(0,18,96,0); YLT=(0,5,48,0); YDK=(6,40,100,2); YPL=(0,8,56,0)
WHITE=(0,0,0,0); INK=(100,88,32,46); SH=(100,84,40,56)
GV=[(0,(0,3,38,0)),(.40,(0,14,88,0)),(.58,(2,30,100,0)),(1,(0,8,66,0))]
GD=[(0,(0,5,50,0)),(.3,(1,24,96,0)),(.5,(0,5,52,0)),(.72,(6,38,100,3)),(1,(0,14,84,0))]
LOG={}
idt=lambda u,v:(u,v)
def T(text,f,size,x,y,paint=WHITE,al='l',maxw=None,track=0,gold=False,sh=.05,edge=0,ref=None,tf=idt,ec=(10,56,100,30),shc=SH):
    p,a=shape(f,text,size,track)
    if maxw and a>maxw: size*=maxw/a; p,a=shape(f,text,size,track)
    x0=x-(a if al=='r' else a/2 if al=='c' else 0); q=xf(p,lambda u,v:tf(x0+u,y-v)); b=bbox(p); B=bbox(q)
    if sh: d.fill(xf(q,lambda u,v:(u+sh*.8,v+sh)),shc,.85)
    if edge: d.stroke(q,ec,edge)
    d.fill(q,('lin',(0,B[1],0,B[3] if ref is None else y),GV) if gold else paint)
    cap=bbox(shape(f,'H',size)[0])[3]; LOG[text]=dict(cap_in=round(cap,2),em=round(size,2),x0=round(B[0],2),x1=round(B[2],2),top=round(B[1],2),bottom=round(B[3],2))
    return x0,x0+a,cap
def em(f,cap): return cap/bbox(shape(f,'H',1)[0])[3]
def glow(cx,cy,rx,ry,c,a=1.0,n=300,pw=1.7):
    yy,xx=np.mgrid[0:n,0:n]; r=np.hypot((xx-n/2+.5)/(n/2),(yy-n/2+.5)/(n/2)); m=np.clip(1-r,0,1)**pw*255*a
    d.image(Image.fromarray(m.astype('uint8'),'L'),cx-rx,cy-ry,2*rx,2*ry,cmyk=c)
def pic(fn,x,yb,w,box=None,feather=24,cut=10,q=86):
    """place a render: 'w' = width in inches of the opaque object, yb = its lowest point; keeps soft ground shadow"""
    im=Image.open(fn).convert('RGBA'); al=np.asarray(im.split()[3]).astype(np.float32)
    ys,xs=np.where(al>215); x0,x1=np.percentile(xs,.02),np.percentile(xs,99.98); y1=ys.max(); k=w/(x1-x0)
    f=max(3,int(im.width*.05)); e=np.ones_like(al); r=np.linspace(0,1,f); e[:,:f]*=r; e[:,-f:]*=r[::-1]; e[:f,:]*=r[:,None]; e[-f:,:]*=r[::-1][:,None]
    m=np.clip((al-cut)*255/(255-cut),0,255); m=np.where(al>215,m,m*e); im.putalpha(Image.fromarray(m.astype('uint8'))); 
    d.image(im,x-x0*k,yb-y1*k,im.width*k,im.height*k,q=q); return im.width/(im.width*k)
def dens(p,n=14):
    """subdivide straight segments so curved transforms stay smooth"""
    out=[];cur=st=None
    for o,pts in p:
        if o=='m': cur=st=pts[0]; out.append((o,pts))
        elif o in 'lh' :
            e=pts[0] if o=='l' else st
            for i in range(1,n+1): t=i/n; out.append(('l',[(cur[0]+(e[0]-cur[0])*t,cur[1]+(e[1]-cur[1])*t)]))
            cur=e
            if o=='h': out.append(('h',[]))
        else: out.append((o,pts)); cur=pts[-1]
    return out
# ============ 01 sky
d.layer('01 Sky')
d.fill(rect(-BL,-BL,W+2*BL,58),('lin',(0,0,0,50),[(0,(100,82,8,12)),(.28,(100,68,0,2)),(.62,(84,42,0,0)),(1,(56,16,0,0))]))
cx,cy=57,47; rays=[]
for k in range(26):
    a=math.pi+k*math.pi/26; b=a+math.pi/52; rays+=poly([(cx,cy),(cx+140*math.cos(a),cy+140*math.sin(a)),(cx+140*math.cos(b),cy+140*math.sin(b))])
d.o('q'); d.path(rect(-BL,-BL,W+2*BL,58)); d.o('W n'); d.fill(rays,(58,14,0,0),.13); d.o('Q')
glow(28,34,40,26,(38,4,0,0),.55); glow(84,42,46,16,(44,6,0,0),.5)
# ============ 02 site
d.layer('02 Building + Landscape (concept render)')
SX,SY,SW=-BL,13.0,W+2*BL; tiles=HERE+'/v2/site.png'
im=Image.open(tiles if (os.path.exists(tiles) and not LOW) else HERE+'/v2/s1.png'); d.image(im,SX,SY,SW,SW*im.height/im.width,q=78)
# ============ 03 brand plate
def plate(x,y,w,h,r,inner,rim=.2,sh=.3):
    d.fill(xf(rrect(x,y,w,h,r),lambda u,v:(u+sh*.6,v+sh)),SH,.6); d.fill(rrect(x,y,w,h,r),('lin',(x,y,x+w,y+h),GD)); d.fill(rrect(x+rim,y+rim,w-2*rim,h-2*rim,r-rim*.7),inner)
d.layer('03a Brand Plate'); BX,BY,BW_,BH=2.0,2.0,41.6,11.5
plate(BX,BY,BW_,BH,1.5,('lin',(0,BY,0,BY+BH),[(0,(0,2,24,0)),(1,(0,8,52,0))]))
d.layer('03b ORANGE CITY Logo (supplied art - swap official vector here)')
im=Image.open(U+'d6034f31-image.webp').crop((40,40,3800,3590)); ar=im.height/im.width; lh=9.7; lw=lh/ar
im=im.resize((round(lw*(60 if LOW else 300)),round(lh*(60 if LOW else 300))),Image.LANCZOS)
al=im.split()[3].filter(ImageFilter.GaussianBlur(.8 if not LOW else .1)).point(lambda v:max(0,min(255,int((v-150)*255/90)))); im.putalpha(al)
d.image(im,BX+.95,BY+BH/2-lh/2+.05,lw,lh,q=95)
d.layer('03c Company Logo (supplied art, vectorised - swap official vector here)')
cm=json.load(open(HERE+'/work/company_mark.json')); mw=8.7; cxr=BX+BW_-6.2; mx=cxr-mw/2; my=BY+.8
d.fill([(o,[(mx+q[0]*mw,my+q[1]*mw) for q in p]) for o,p in cm['path']],(10,46,100,14),even=True)
T('AWADH BIHARI',PB,1.25,cxr,BY+8.85,INK,'c',10.4,.02,sh=0); T('INFRATECH PVT LTD',PS,1.0,cxr,BY+10.25,INK,'c',10.4,.02,sh=0)
d.layer('03d Brand Text'); bxl,bxr=BX+lw+1.7,cxr-6.3
T('ORANGE CITY',MX,4.0,(bxl+bxr)/2,BY+6.4,RED,'c',bxr-bxl,sh=0); T('— A VASTUMITRA INITIATIVE',PB,1.9,(bxl+bxr)/2,BY+8.5,INK,'c',bxr-bxl,sh=0)
d.stroke(poly([(cxr-5.75,BY+1.6),(cxr-5.75,BY+BH-1.6)],False),YDK,.07)
# ============ 04 headline
d.layer('04 Hero Headline'); hx=82.6
T('हर फ्लैट, कोने का फ्लैट',C62,10.6,hx,11.05,al='c',maxw=70.4,gold=True,sh=.2,edge=.12,ec=(100,90,30,50))
T('FULLY FURNISHED 2BHK. FOUR CORNER FLATS ON EVERY FLOOR.',PB,2.4,hx,14.75,YLT,'c',69.6,sh=.09)
# ============ 05 price
d.layer('05 Price Panel')
SK=.014; tl=lambda u,v:(u,v-(u-hx)*SK)
px,py,pw,ph=49.4,16.55,66.4,14.2
P_=lambda x,y,w,h,r:xf(rrect(x,y,w,h,r),tl)
d.fill(xf(P_(px,py,pw,ph,2.4),lambda u,v:(u+.25,v+.45)),SH,.6); d.fill(P_(px,py,pw,ph,2.4),('lin',(px,py,px+pw,py+ph),GD)); d.fill(P_(px+.42,py+.42,pw-.84,ph-.84,2.05),('lin',(0,py,0,py+ph),[(0,(4,100,92,0)),(.55,(10,100,98,6)),(1,(22,100,100,34))]))
T('₹24,99,999',C62,em(C62,10.05),hx,py+11.1,al='c',gold=True,sh=.28,edge=.16,ref=1,tf=tl,ec=(20,80,100,50),shc=(30,100,100,60))
# ---- ribbons
def ribbon(x0,x1,y,h,face,fold,dk,tail=5.2,drop=1.2,bow=.55,rimc=None):
    c=(x0+x1)/2; hw=(x1-x0)/2; tf=lambda u,v:tl(u,v+bow*((u-c)/hw)**2-bow)
    for s in (-1,1):
        X=lambda a:c+s*(hw-a); t=[(X(3.0),y+drop),(X(-tail),y+drop),(X(-tail+1.9),y+drop+h/2),(X(-tail),y+drop+h),(X(3.0),y+drop+h)]
        q=xf(dens(poly(t)),tf); d.fill(xf(q,lambda u,v:(u+.2,v+.35)),SH,.5); d.fill(q,fold); d.fill(xf(dens(poly([(X(0),y+h),(X(3.0),y+h),(X(3.0),y+h+drop)])),tf),dk)
    b=xf(dens(rect(x0,y,x1-x0,h),24),tf); d.fill(xf(b,lambda u,v:(u+.1,v+.38)),SH,.5); d.fill(b,face)
    if rimc:
        for yy in (y+.34,y+h-.34): d.stroke(xf(dens(poly([(x0+.2,yy),(x1-.2,yy)],False),30),tf),rimc,.08)
    return tf
d.layer('06 Ribbon - 2BHK'); y1=30.95; h1=5.0
tr=ribbon(50.6,115.0,y1,h1,('lin',(50,0,116,0),[(0,(2,28,100,0)),(.2,(0,6,60,0)),(.5,(0,2,34,0)),(.8,(0,6,60,0)),(1,(2,28,100,0))]),('lin',(0,y1,0,y1+7),[(0,(2,30,100,0)),(1,(14,52,100,16))]),(30,70,100,46),tail=3.0,rimc=(12,50,100,14))
T('2BHK FULLY FURNISHED ECONOMICAL FLAT',PX,3.05,82.8,y1+h1/2+1.1,INK,'c',62.6,sh=0,tf=tr)
d.layer('07 Ribbon - Gift'); y2=36.05; h2=4.5
tr=ribbon(56.6,109.0,y2,h2,('lin',(0,y2,0,y2+h2),[(0,(4,100,92,0)),(1,(14,100,100,12))]),('lin',(0,y2,0,y2+7),[(0,(16,100,100,20)),(1,(26,100,100,42))]),(30,100,100,64),tail=3.6,rimc=(0,14,88,0))
T('OMG GIFT — BULLET 350 + ATHER 450*',C62,4.75,82.8,y2+h2/2+1.18,YLT,'c',49.8,sh=.1,tf=tr,shc=(30,100,100,60))
# ============ 08 sign board
d.layer('08 Area Sign Board'); sx,sy,sw,shh=2.1,27.2,14.6,12.6
for q in (sx+2.0,sx+sw-2.8): d.fill(rect(q,sy+shh-.2,.8,52.2-sy-shh),('lin',(q,0,q+.8,0),[(0,(60,50,45,30)),(.4,(20,15,14,0)),(1,(65,55,50,45))]))
plate(sx,sy,sw,shh,.7,('lin',(sx,sy,sx+sw,sy+shh),[(0,(84,14,100,4)),(1,(94,40,100,36))]),.34,.45)
T('765 sq ft',C62,5.5,sx+sw/2,sy+5.7,al='c',maxw=12.2,gold=True,sh=.09); T('super',PB,2.2,sx+sw/2,sy+8.0,WHITE,'c',sh=.05); T('built-up area',PB,2.2,sx+sw/2,sy+10.45,WHITE,'c',12.2,sh=.05)
# ============ 09 vehicles + gift
d.layer('09a Gift Box (3D)'); V=HERE+'/v2/'; g=lambda n,l:V+(n if os.path.exists(V+n) and not LOW else l)
glow(63.6,50,13,11,(0,6,60,0),.75,pw=1.3); pic(g('gift.png','g1.png'),58.2,55.3,9.8)
d.layer('09b Ather (3D concept)'); pic(g('ather_fix.png','a1.png'),71.4,56.7,21.8)
d.layer('09c Bullet (3D concept)'); pic(g('bullet.png','b1.png'),15.0,56.7,40.0)
d.layer('09d Vehicle Tags')
def tag(t,x,y,w):
    h=3.0; q=poly([(x+.5,y),(x+w,y-.35),(x+w-.5,y+h-.35),(x,y+h)]); d.fill(xf(q,lambda u,v:(u+.15,v+.25)),SH,.55); d.fill(q,('lin',(0,y,0,y+h),[(0,(100,70,0,0)),(1,(100,86,12,18))])); d.stroke(q,(0,14,88,0),.1); T(t,PX,1.85,x+w/2,y+h/2+.48,WHITE,'c',w-1.6,sh=0)
tag('BULLET 350',2.0,53.3,13.0); tag('ATHER 450',76.4,53.9,11.6)
# ============ 10 inclusions
d.layer('10 Inclusions Panel'); ix,iy,iw,ih=97.4,41.6,20.4,15.2
plate(ix,iy,iw,ih,1.1,('lin',(0,iy,0,iy+ih),[(0,(88,24,100,10)),(1,(94,40,100,38))]),.22,.4)
d.fill(rrect(ix+.22,iy+.22,iw-.44,2.75,.9),('lin',(0,iy,0,iy+3),[(0,(78,8,100,0)),(1,(86,22,100,10))])); d.fill(rect(ix+.22,iy+2.93,iw-.44,.08),YEL); T('IN EVERY FLAT:',PX,1.95,ix+iw/2,iy+2.3,'x','c',gold=True,sh=.06,shc=(95,45,100,60))
for i,(n,t) in enumerate((('bed','Bed'),('wardrobe','Wardrobe'),('sofa','Sofa'),('dining','Dining Table'),('kitchen','Modular Kitchen'))):
    yy=iy+3.15+i*2.36; im=Image.open(HERE+f'/r3d/it_{n}.png'); im=im.crop(im.split()[3].point(lambda v:255 if v>20 else 0).getbbox()); q=min(3.6/im.width,2.25/im.height); w_,h_=im.width*q,im.height*q
    s_=min(1,(300*w_)/im.width); im=im.resize((max(1,round(im.width*s_)),max(1,round(im.height*s_))),Image.LANCZOS)
    glow(ix+2.75,yy+1.18,2.6,1.5,(0,8,60,0),.55); d.image(im,ix+2.75-w_/2,yy+1.18-h_/2,w_,h_,q=94)
    T(t,PB,1.64,ix+5.0,yy+1.76,WHITE,maxw=14.4,sh=.05)
    if i: d.stroke(poly([(ix+.9,yy),(ix+iw-.9,yy)],False),(20,6,90,0),.035)
# ============ 11 rental + features
d.layer('11 Rental Offer + Features'); ry,rh=57.2,7.8
d.fill(rect(-BL,ry-.45,W+2*BL,.5),SH,.35); d.fill(rect(-BL,ry,W+2*BL,rh),('lin',(0,ry,0,ry+rh),[(0,(78,8,100,0)),(1,(90,30,100,20))])); d.fill(rect(-BL,ry-.06,W+2*BL,.2),('lin',(0,0,W,0),GD))
T('RENTAL INCOME TILL GRIHA PRAVESH*',C75,4.35,2.6,ry+3.85,al='l',maxw=63.4,gold=True,sh=.12,shc=(95,45,100,60))
T('Up to 36 months / ₹10 per sq ft on 765 sq ft super built-up area*',PB,1.86,2.6,ry+6.4,YLT,maxw=63.4,sh=.06,shc=(95,45,100,60))
d.fill(poly([(68.2,ry+.9),(68.32,ry+.9),(68.32,ry+rh-.9),(68.2,ry+rh-.9)]),YEL)
def tick(cx,cy,r):
    d.fill(ell(cx,cy,r),('lin',(cx-r,cy-r,cx+r,cy+r),GD)); d.stroke(poly([(cx-r*.48,cy+r*.02),(cx-r*.1,cy+r*.42),(cx+r*.55,cy-r*.4)],False),GDK,r*.26)
for i,(e,hi) in enumerate((('Covered Balcony','ढकी हुई बालकनी'),('Two Lifts','दो लिफ्ट'),('Kitchen on Outside Wall','बाहरी दीवार पर रसोई'),('Bathroom with Own Window','बाथरूम में अपनी खिड़की'))):
    x=70.0+(i//2)*20.4; y=ry+.72+(i%2)*3.45; tick(x+1.15,y+1.4,1.05); T(e,PB,1.5,x+2.75,y+1.3,WHITE,maxw=(17.2 if i<2 else 24.9),sh=.05,shc=(95,45,100,60)); T(hi,D90,1.5,x+2.75,y+2.85,YLT,sh=.05,shc=(95,45,100,60))
# ============ 12 contact
d.layer('12 Contact'); ky=ry+rh; kh=8.4
d.fill(rect(-BL,ky,W+2*BL,kh),('lin',(0,ky,0,ky+kh),[(0,(100,74,0,4)),(1,(100,90,18,28))])); d.fill(rect(-BL,ky-.09,W+2*BL,.18),('lin',(0,0,W,0),GD))
def handset(cx,cy,r,c):
    d.fill(ell(cx,cy,r),('lin',(cx-r,cy-r,cx+r,cy+r),GD)); u=r*.6
    a=[(-.62,-.92),(-.2,-1.0),(.02,-.42),(-.26,-.14),(.16,.28),(.44,0),(1.0,.2),(.92,.62),(.5,.98),(-.16,.62),(-.7,.06),(-.98,-.5)]
    d.fill(smooth([(cx+q[0]*u,cy+q[1]*u) for q in a],t=.42),c)
handset(4.8,ky+4.5,2.55,BDK); T('Call or WhatsApp',PB,1.95,8.7,ky+2.35,WHITE,sh=.05)
T('+91 94587 81538',C75,em(C75,4.2),8.5,ky+7.45,gold=True,sh=.12,edge=.05,ref=1,ec=(100,90,30,50))
d.fill(rect(50.6,ky+1.3,.09,kh-2.6),YEL)
for i,(t,f_) in enumerate((('awabihari.com',PB),('awabihari@gmail.com',PB),('Masti Fatehpur,',PS),('Begusarai, Bihar',PS))): T(t,f_,1.62,52.0,ky+2.15+i*1.74,WHITE,maxw=18.4,sh=.04)
bx_,bw_=72.0,30.6; d.fill(xf(rrect(bx_,ky+1.15,bw_,kh-2.3,1.0),lambda u,v:(u+.15,v+.28)),SH,.6); d.fill(rrect(bx_,ky+1.0,bw_,kh-2.0,1.0),('lin',(bx_,ky,bx_+bw_,ky+kh),GD)); d.fill(rrect(bx_+.24,ky+1.24,bw_-.48,kh-2.48,.82),('lin',(0,ky+1,0,ky+kh-1),[(0,(80,10,100,0)),(1,(92,34,100,26))]))
T('Possession in 36 Months',PX,2.5,bx_+bw_/2,ky+3.65,WHITE,'c',bw_-2.6,sh=.07,shc=(95,45,100,60)); T('गृह प्रवेश 36 महीने में',D90,2.55,bx_+bw_/2,ky+6.2,'x','c',bw_-2.6,gold=True,sh=.07,shc=(95,45,100,60))
# ============ 13 QR
d.layer('13 QR Code - WhatsApp chat'); from qr import qr_path; qs=7.9; qx,qy=118-.2-qs,ky+.25
d.fill(rrect(qx-.2,qy-.05,qs+.4,qs+.1,.3),('lin',(qx,qy,qx+qs,qy+qs),GD)); d.fill(rect(qx,qy+.0,qs,qs),WHITE); K_=(0,0,0,100)
qp,qn,qu=qr_path(qx,qy,qs); d.fill(qp,K_); print('QR modules',qn,'module in %.3f'%qu,'code in %.2f'%(qn*qu))
lx=106.2
T('SCAN',PX,1.75,lx,ky+2.75,WHITE,'c',5.8,sh=.05); T('FOR',PB,1.1,lx,ky+4.05,WHITE,'c',sh=.04); T('WhatsApp',PB,1.5,lx,ky+5.6,YLT,'c',6.0,sh=.04)
d.fill(poly([(lx-2.2,ky+6.45),(lx+1.0,ky+6.45),(lx+1.0,ky+6.05),(lx+2.4,ky+6.75),(lx+1.0,ky+7.45),(lx+1.0,ky+7.05),(lx-2.2,ky+7.05)]),YEL)
# ============ 14 legal
d.layer('14 Legal Strip'); ly=ky+kh; LC=BDK; d.fill(rect(-BL,ly,W+2*BL,H-ly+BL),LC); d.fill(rect(-BL,ly-.05,W+2*BL,.1),('lin',(0,0,W,0),GD))
legal='For information only; not an agreement. Images are concept visuals. The flats are not ready yet; possession is within 36 months of booking. Price, rent, and all benefits are as per the written agreement. Rental is ₹10 per sq ft on 765 sq ft super built-up area, till possession, up to 36 months. Sizes are before plaster. CIN\u00a0U68200BR2025PTC079144.'
LS=1.05; words=legal.split(' '); lines=[]; cur=''
for w_ in words:
    t=(cur+' '+w_).strip()
    if shape(PM,t,LS)[1]>115.6: lines.append(cur); cur=w_
    else: cur=t
lines.append(cur)
for i,t in enumerate(lines): T(t,PM,LS,2.2,ly+1.06+i*1.22,WHITE,sh=0)
x_=2.2+shape(PM,lines[-1],LS)[1]+.5; assert len(lines)==2 and x_<102; T('*Terms and conditions apply.',PB,LS,x_,ly+1.06+1.22,YLT,sh=0)
bad=[(k,v) for k,v in LOG.items() if v['x0']<2 or v['x1']>118 or v['top']<2 or v['bottom']>76.02]; print('outside safe margin:',bad); print({k:v['cap_in'] for k,v in LOG.items() if k[0] in '₹+ह'})
d.save(OUT); json.dump(LOG,open(OUT+'.log.json','w'),ensure_ascii=False,indent=0)
