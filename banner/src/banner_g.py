"""ORANGE CITY portrait banner 78 x 120 in - royal blue + shining gold, glassmorphism panels"""
import sys, json, os, subprocess, random, cv2; from pdfx import *; from deco import *; from shape import *; from qr import qr_path
from PIL import ImageFilter
Image.MAX_IMAGE_PIXELS=None
HERE=os.path.dirname(os.path.abspath(__file__)); LOW='--low' in sys.argv; OUT=sys.argv[1]; V=HERE+'/v2/'
U=os.environ.get('LOGO_DIR','/root/.claude/uploads/26e3c2a6-9b63-5255-9016-33712810675f/')
ICC='/usr/share/color/icc/PSOcoated_v3.icc'; W,H=78,120
mk=lambda:Doc(W,H,'ORANGE CITY Vertical Banner 78 x 120 in - Royal Blue and Gold',ICC,'FOGRA51','PSO Coated v3 (ECI) - FOGRA51')
ND='NotoSansDevanagari[wdth,wght].ttf'
C62=font(ND,wdth=62.5,wght=800); C75=font(ND,wdth=75,wght=800); D90=font(ND,wdth=90,wght=700); PB=font('Poppins-Bold.ttf'); PX=font('Poppins-ExtraBold.ttf'); PS=font('Poppins-SemiBold.ttf'); PM=font('Poppins-Medium.ttf'); MX=font('Montserrat[wght].ttf',wght=800)
WHITE=(0,0,0,0); ROYAL=(100,74,0,2); RDEEP=(100,88,8,24); INK=(100,90,18,34); SH=(100,88,24,56); RED=(6,100,94,2); GOLD=(0,16,78,0); GLT=(0,4,36,0); BRZ=(26,62,100,42)
SHINE=[(0,(0,2,20,0)),(.22,(0,10,56,0)),(.46,(2,28,92,0)),(.50,(14,46,100,12)),(.57,(0,16,74,0)),(.80,(0,3,30,0)),(1,(4,32,94,2))]      # polished-metal gold
BAR=[(0,(6,38,100,6)),(.12,(0,14,76,0)),(.3,(0,2,24,0)),(.45,(0,14,80,0)),(.62,(0,3,32,0)),(.85,(0,16,82,0)),(1,(8,40,100,8))]
LOG={}
def T(text,f,size,x,y,paint=WHITE,al='l',maxw=None,track=0,gold=False,sh=.06,edge=0,ref=None,ex=0,ec=GLT,tf=None):
    p,a=shape(f,text,size,track)
    if maxw and a>maxw: size*=maxw/a; p,a=shape(f,text,size,track)
    x0=x-(a if al=='r' else a/2 if al=='c' else 0); g=tf or (lambda u,v:(u,v)); q=xf(p,lambda u,v:g(x0+u,y-v)); b=bbox(p); B=bbox(q)
    if ex:   # stacked extrusion for a cast-metal look
        n=max(4,int(ex/.05)); d.fill(xf(q,lambda u,v:(u+ex*1.5,v+ex*1.9)),SH,.5)
        for k in range(n,0,-1): t=ex*k/n; d.fill(xf(q,lambda u,v:(u+t*.55,v+t)),(34-8*(1-k/n),68,100,52-22*(1-k/n)))
    elif sh: d.fill(xf(q,lambda u,v:(u+sh*.8,v+sh)),SH,.8)
    if edge: d.stroke(q,ec,edge*2)      # under the face, so overlapping glyph parts stay clean
    d.fill(q,('lin',(0,B[1],0,B[3] if ref is None else y),SHINE) if gold else paint)
    cap=bbox(shape(f,'H',size)[0])[3]; LOG[text]=dict(cap_in=round(cap,2),em=round(size,2),x0=round(B[0],2),x1=round(B[2],2),top=round(B[1],2),bottom=round(B[3],2)); return x0,x0+a,cap
def em(f,cap): return cap/bbox(shape(f,'H',1)[0])[3]
def glow(cx,cy,rx,ry,c,a=1.0,n=300,pw=1.7):
    yy,xx=np.mgrid[0:n,0:n]; r=np.hypot((xx-n/2+.5)/(n/2),(yy-n/2+.5)/(n/2)); m=np.clip(1-r,0,1)**pw*255*a
    d.image(Image.fromarray(m.astype('uint8'),'L'),cx-rx,cy-ry,2*rx,2*ry,cmyk=c)
def glint(x,y,r,a=1):
    glow(x,y,r*.75,r*.75,(0,0,10,0),.8*a,120); q=[]
    for k in range(16): t=k*math.pi/8; z=r*(1 if k%4==0 else .30 if k%4==2 else .075); q.append((x+z*math.cos(t),y+z*math.sin(t)))
    d.fill(poly(q),WHITE,a)
def pic(fn,x,yb,w,q=86,cut=10):
    im=Image.open(fn).convert('RGBA'); al=np.asarray(im.split()[3]).astype(np.float32); ys,xs=np.where(al>215); x0,x1=np.percentile(xs,.02),np.percentile(xs,99.98); y1=ys.max(); k=w/(x1-x0)
    f=max(3,int(im.width*.05)); e=np.ones_like(al); r=np.linspace(0,1,f); e[:,:f]*=r; e[:,-f:]*=r[::-1]; e[:f,:]*=r[:,None]; e[-f:,:]*=r[::-1][:,None]
    m=np.clip((al-cut)*255/(255-cut),0,255); m=np.where(al>215,m,m*e); im.putalpha(Image.fromarray(m.astype('uint8'))); d.image(im,x-x0*k,yb-y1*k,im.width*k,im.height*k,q=q)
def sphere(cx,cy,r,kind):
    c={'gold':[(0,(0,0,14,0)),(.35,(0,12,66,0)),(.75,(4,34,98,2)),(1,(18,56,100,22))],'blue':[(0,(18,2,0,0)),(.4,(62,28,0,0)),(1,(100,72,0,6))],'red':[(0,(0,40,30,0)),(.4,(2,96,88,0)),(1,(18,100,100,34))]}[kind]
    glow(cx,cy,r*1.7,r*1.7,c[1][1],.5); d.fill(ell(cx,cy,r),('rad',(cx-r*.35,cy-r*.4,0,cx,cy,r),c))
# ================= BACKDROP (drawn twice: once to sample for the frosted glass, once for real)
SX,SY,SW=-BL,42.0,W+2*BL
def backdrop(low):
    d.layer('01 Royal Blue Background')
    d.fill(rect(-BL,-BL,W+2*BL,H+2*BL),('lin',(0,0,0,H),[(0,(100,86,2,16)),(.14,(100,74,0,3)),(.40,(98,64,0,0)),(.56,(100,72,0,2)),(.78,(100,78,0,8)),(1,(100,90,8,26))]))
    cx,cy=39,62; rays=[]
    for k in range(30):
        a=math.pi+k*math.pi/30; b=a+math.pi/75; rays+=poly([(cx,cy),(cx+130*math.cos(a),cy+130*math.sin(a)),(cx+130*math.cos(b),cy+130*math.sin(b))])
    d.o('q'); d.path(rect(-BL,-BL,W+2*BL,66)); d.o('W n'); d.fill(rays,(40,8,0,0),.10); d.o('Q')
    glow(39,56,46,30,(58,22,0,0),.75); glow(39,64,34,14,(0,22,72,0),.35); glow(39,18,44,16,(72,34,0,0),.5)
    d.layer('02 Building (concept render)')
    n=V+('site_p.png' if low else 'site_n.png'); im=Image.open(n if os.path.exists(n) else V+'n1.png').convert('RGBA'); a=np.asarray(im.split()[3]).astype(np.float32); f=int(im.height*.16); a[-f:]*=np.linspace(1,0,f)[:,None]; im.putalpha(Image.fromarray(a.astype('uint8'))); d.image(im,SX,SY,SW,SW*im.height/im.width,q=80)
    d.layer('03 Bokeh + Spheres'); R=random.Random(11)
    for _ in range(64):
        x,y=R.uniform(0,W),R.choice((R.uniform(48,76),R.uniform(48,112))); r=R.choice((.10,.14,.2,.28)); glow(x,y,r*4.5,r*4.5,(0,18,74,0),.55,60); d.fill(ell(x,y,r),(0,4,34,0),R.uniform(.6,.95))
    for s in ((76.0,29.6,3.4,'gold'),(1.6,43.6,3.0,'gold'),(75.6,84.0,3.6,'blue'),(2.6,92.6,3.8,'gold'),(75.4,100.6,3.0,'red'),(1.8,104.6,3.2,'blue'),(12,33,6.5,'blue'),(60,38,7,'blue'),(26,86,4.5,'blue'),(44,109,5.5,'blue'),(30,97,3.6,'gold'),(56,95,3.2,'gold')): sphere(*s)
d=mk(); backdrop(True); d.save(OUT+'.bd.pdf'); BR=12
subprocess.run(['gs','-q','-dNOPAUSE','-dBATCH','-sDEVICE=tiff32nc',f'-r{BR}','-sOutputFile='+OUT+'.bd.tif',OUT+'.bd.pdf'],check=True)
BD=np.asarray(Image.open(OUT+'.bd.tif')).astype(np.float32)/2.55; BD=cv2.GaussianBlur(BD,(0,0),1.15*BR); os.remove(OUT+'.bd.pdf'); os.remove(OUT+'.bd.tif')
d=mk(); backdrop(LOW)
def cmyk_img(a,x,y,w,h,clip,q=88):
    n=d.uid('Im'); b=io.BytesIO(); Image.fromarray(np.clip(a*2.55+.5,0,255).astype(np.uint8),'CMYK').save(b,'JPEG',quality=q,subsampling=0)
    st=Stream(d.pdf,b.getvalue()); st.Filter=Name.DCTDecode; st.Width,st.Height=a.shape[1],a.shape[0]; st.Decode=[1,0]*4; st.Type=Name.XObject; st.Subtype=Name.Image; st.ColorSpace=Name.DeviceCMYK; st.BitsPerComponent=8; st.Interpolate=False
    d.res.XObject['/'+n]=d.pdf.make_indirect(st); d.o('q'); d.path(clip); d.o('W n'); d.o(f'{w*72:.3f} 0 0 {h*72:.3f} {d.X(x):.3f} {d.Y(y+h):.3f} cm /{n} Do Q')
def glass(x,y,w,h,r,tint=.46,tc=(100,76,0,4),hi=.34,rim=.13,sh=.55,sheen=.16):
    """frosted glass: blurred artwork behind the panel + tint + light falling from top-left + bright rim"""
    pad=2.2; m=np.zeros((int((h+2*pad)*10),int((w+2*pad)*10)),np.uint8); cv2.rectangle(m,(int(pad*10),int(pad*10)),(int((pad+w)*10),int((pad+h)*10)),255,-1); m=cv2.GaussianBlur(m,(0,0),7); d.image(Image.fromarray((m*sh).astype(np.uint8),'L'),x-pad+.25,y-pad+.7,w+2*pad,h+2*pad,cmyk=(100,92,20,58))
    q=30 if LOW else 151; W_,H_=int(math.ceil(w*q)),int(math.ceil(h*q)); M=np.float32([[BR/q,0,(x+BL)*BR],[0,BR/q,(y+BL)*BR]]); a=cv2.warpAffine(BD,M,(W_,H_),flags=cv2.INTER_LINEAR|cv2.WARP_INVERSE_MAP,borderMode=cv2.BORDER_REPLICATE)
    a=a*(1-tint)+np.float32(tc)*tint; X,Y=np.meshgrid(np.linspace(0,1,W_,dtype=np.float32),np.linspace(0,1,H_,dtype=np.float32)); k=hi*np.clip(1-(X*.55+Y*.75),0,1)**1.4+hi*.22*np.clip(Y-.8,0,1)*5*.5
    u=X*w+Y*h*.6; 
    for c,s,g in ((w*.30,w*.045,1),(w*.38,w*.016,.8),(w*.83,w*.03,.6)): k+=sheen*g*np.exp(-((u-c)/s)**2)
    a*=(1-np.clip(k,0,.8))[...,None]; cmyk_img(a,x,y,w,h,rrect(x,y,w,h,r))
    ring=rrect(x,y,w,h,r)+rrect(x+rim,y+rim,w-2*rim,h-2*rim,r-rim); d.fill(ring,('lin',(x,y,x+w*.9,y+h),[(0,WHITE),(.22,(0,4,36,0)),(.45,(30,14,8,0)),(.7,(0,14,72,0)),(1,(0,3,30,0))]),.95,even=True)
    d.stroke(rrect(x+rim+.12,y+rim+.12,w-2*rim-.24,h-2*rim-.24,r-rim-.1),WHITE,.035,.35)
# ============ 04 brand
d.layer('04a Brand Glass'); glass(2.2,2.2,73.6,10.2,1.5,tint=.92,tc=(0,0,1,0),hi=.6,sheen=.0)
d.layer('04b ORANGE CITY Logo (supplied art - swap official vector here)')
im=Image.open(U+'d6034f31-image.webp').crop((40,40,3800,3590)); ar=im.height/im.width; lh=8.9; lw=lh/ar
im=im.resize((round(lw*(60 if LOW else 300)),round(lh*(60 if LOW else 300))),Image.LANCZOS); al=im.split()[3].filter(ImageFilter.GaussianBlur(.8 if not LOW else .1)).point(lambda v:max(0,min(255,int((v-150)*255/90)))); im.putalpha(al); d.image(im,3.3,7.3-lh/2+.05,lw,lh,q=95)
d.layer('04c Company Logo (supplied art, vectorised - swap official vector here)')
cm=json.load(open(HERE+'/work/company_mark.json')); mw=9.4; mx,my=48.3,7.3-mw*cm['aspect']/2; d.fill([(o,[(mx+q[0]*mw,my+q[1]*mw) for q in p]) for o,p in cm['path']],('lin',(mx,my,mx+mw,my+7),[(0,(4,30,92,2)),(.45,(14,50,100,16)),(.6,(2,26,88,0)),(1,(18,54,100,22))]),even=True)
d.layer('04d Brand Text'); T('ORANGE CITY',MX,4.6,13.6,7.7,RED,maxw=31.6,sh=0); T('— A VASTUMITRA INITIATIVE',PB,2.2,13.6,10.35,ROYAL,maxw=31.6,sh=0); d.fill(rect(46.6,3.8,.08,7),(4,32,92,4))
T('AWADH BIHARI',PB,2.25,58.8,7.05,INK,maxw=15.6,sh=0); T('INFRATECH PVT LTD',PS,1.8,58.8,9.35,INK,maxw=15.6,sh=0)
# ============ 05 headline
d.layer('05 Hero Headline'); T('हर फ्लैट, कोने का फ्लैट',C62,10.6,39,22.95,al='c',maxw=72.8,gold=True,ex=.34,edge=.05)
T('FULLY FURNISHED 2BHK. FOUR CORNER FLATS ON EVERY FLOOR.',PB,2.4,39,26.85,WHITE,'c',72.8,sh=.09)
# ============ 06 price
d.layer('06 Price Glass'); glass(2.4,28.05,73.2,15.4,2.4,tint=.42)
T('₹24,99,999',C62,em(C62,10.9),39,40.3,al='c',gold=True,ex=.42,edge=.06,ref=1)
glint(11.9,30.3,1.7); glint(66.6,33.0,1.2,.9); glint(31.2,30.0,1.0,.8); glint(20.9,14.6,1.1,.9); glint(63.2,15.0,1.3)
d.layer('07 Gold Bar - 2BHK'); gb=(5.2,43.0,67.6,4.9); d.fill(xf(rrect(*gb,1.0),lambda u,v:(u+.15,v+.4)),SH,.6); d.fill(rrect(*gb,1.0),('lin',(gb[0],gb[1],gb[0]+gb[2],gb[1]+gb[3]),BAR)); d.stroke(rrect(gb[0]+.22,gb[1]+.22,gb[2]-.44,gb[3]-.44,.8),(16,54,100,18),.06); d.stroke(rrect(*gb,1.0),(0,0,16,0),.06)
T('2BHK FULLY FURNISHED ECONOMICAL FLAT',PX,3.1,39,43.0+2.45+1.08,INK,'c',64.6,sh=0)
# ============ 08 chips over the scene
d.layer('08 Glass Chips'); glass(2.6,49.0,16.6,9.5,1.5,tint=.36); cx=10.9
T('765 sq ft',C62,5.6,cx,53.3,al='c',maxw=14.4,gold=True,ex=.12); T('super',PB,1.95,cx,55.55,WHITE,'c'); T('built-up area',PB,1.95,cx,57.5,WHITE,'c',14.2)
glass(58.8,49.0,16.6,9.5,1.5,tint=.36); cx=67.1
T('Possession in',PB,2.0,cx,51.7,WHITE,'c',14.6); T('36 Months',PX,3.0,cx,54.55,al='c',maxw=14.6,gold=True,ex=.09); T('गृह प्रवेश 36 महीने में',D90,1.9,cx,57.4,WHITE,'c',14.8)
# ============ 09 vehicles
d.layer('09a Gold Stage Rings')
def stage(cx,cy,rx,ry):
    glow(cx,cy,rx*1.25,ry*2.0,(0,18,70,0),.55); d.fill(ell(cx,cy+.45,rx,ry),(100,90,16,46),.75); d.fill(ell(cx,cy,rx,ry),('lin',(cx-rx,0,cx+rx,0),BAR)); d.fill(ell(cx,cy,rx-.28,ry-.12),('rad',(cx,cy-ry*.4,0,cx,cy,rx),[(0,(80,40,0,0)),(.55,(100,72,0,2)),(1,(100,86,4,22))])); d.stroke(ell(cx,cy,rx-1.3,ry-.42),(0,16,76,0),.05,.8)
stage(19.6,74.1,17.4,3.0); stage(63.4,74.6,12.6,2.3)
g=lambda n,l:V+(n.replace('.png','_p.png') if LOW and os.path.exists(V+n.replace('.png','_p.png')) else n if os.path.exists(V+n) and not LOW else l)
d.layer('09b Gift Box (3D)'); glow(42.7,70,9,8,(0,8,62,0),.6,pw=1.3); pic(g('gift.png','g1.png'),38.0,75.4,9.6)
d.layer('09c Ather (3D concept)'); pic(g('ather_n.png','a1n.png'),53.0,75.5,21.0)
d.layer('09d Bullet (3D concept)'); pic(g('bullet_n.png','b1n_.png'),3.4,75.6,33.4)
# ============ 10 gift ribbon (the red accent)
def dens(p,n=16):
    out=[];cur=st=None
    for o,pts in p:
        if o=='m': cur=st=pts[0]; out.append((o,pts))
        elif o in 'lh':
            e=pts[0] if o=='l' else st
            for i in range(1,n+1): t=i/n; out.append(('l',[(cur[0]+(e[0]-cur[0])*t,cur[1]+(e[1]-cur[1])*t)]))
            cur=e
            if o=='h': out.append(('h',[]))
        else: out.append((o,pts)); cur=pts[-1]
    return out
d.layer('10 Gift Ribbon'); y0,h0,x0,x1=77.1,5.3,6.6,71.4; tf=lambda u,v:(u,v+.7*((u-39)/32.4)**2-.7)
for s in (-1,1):
    X=lambda a:39+s*(32.4-a); q=xf(dens(poly([(X(3),y0+1.2),(X(-4.4),y0+1.2),(X(-2.6),y0+1.2+h0/2),(X(-4.4),y0+1.2+h0),(X(3),y0+1.2+h0)])),tf); d.fill(xf(q,lambda u,v:(u+.15,v+.35)),SH,.5); d.fill(q,('lin',(0,y0,0,y0+7),[(0,(16,100,100,18)),(1,(26,100,100,42))])); d.fill(xf(dens(poly([(X(0),y0+h0),(X(3),y0+h0),(X(3),y0+h0+1.2)])),tf),(30,100,100,62))
b=xf(dens(rect(x0,y0,x1-x0,h0),30),tf); d.fill(xf(b,lambda u,v:(u+.1,v+.45)),SH,.55); d.fill(b,('lin',(0,y0-.6,0,y0+h0),[(0,(2,92,84,0)),(.45,(6,100,96,2)),(1,(18,100,100,22))]))
for yy in (y0+.34,y0+h0-.34): d.stroke(xf(dens(poly([(x0+.2,yy),(x1-.2,yy)],False),40),tf),(0,14,76,0),.09)
T('OMG GIFT — BULLET 350 + ATHER 450*',C62,5.8,39,y0+h0/2+1.44,al='c',maxw=60.6,gold=True,sh=.12,tf=tf)
# ============ 11 rental
d.layer('11 Rental Glass'); glass(2.4,84.2,73.2,8.1,1.6,tint=.40)
T('RENTAL INCOME TILL GRIHA PRAVESH*',C75,4.9,39,88.55,al='c',maxw=69.6,gold=True,ex=.13); T('Up to 36 months / ₹10 per sq ft on 765 sq ft super built-up area*',PB,2.05,39,91.15,WHITE,'c',69.6,sh=.07)
# ============ 12 inclusions
d.layer('12 Inclusions Glass'); iy,ih=93.2,6.9; gx=(2.4,iy,10.4,ih); d.fill(xf(rrect(*gx,1.1),lambda u,v:(u+.12,v+.35)),SH,.55); d.fill(rrect(*gx,1.1),('lin',(gx[0],iy,gx[0]+gx[2],iy+ih),BAR)); d.stroke(rrect(gx[0]+.2,iy+.2,gx[2]-.4,ih-.4,.95),(16,54,100,18),.05)
for i,t in enumerate(('IN','EVERY','FLAT:')): T(t,PX,2.2,7.6,iy+2.25+i*1.95,INK,'c',9.0,sh=0)
for i,(n,t) in enumerate((('bed','Bed'),('wardrobe','Wardrobe'),('sofa','Sofa'),('dining','Dining Table'),('kitchen','Modular Kitchen'))):
    x=13.5+i*12.52; w=12.02; glass(x,iy,w,ih,1.1,tint=.34,hi=.42,sh=.4,rim=.1); im=Image.open(HERE+f'/r3d/it_{n}.png'); im=im.crop(im.split()[3].point(lambda v:255 if v>20 else 0).getbbox()); q=min((w-2.6)/im.width,4.55/im.height); w_,h_=im.width*q,im.height*q; s_=min(1,(300*w_)/im.width); im=im.resize((max(1,round(im.width*s_)),max(1,round(im.height*s_))),Image.LANCZOS)
    glow(x+w/2,iy+2.8,5,2.6,(0,8,50,0),.5); d.image(im,x+w/2-w_/2,iy+.35+(4.6-h_)/2,w_,h_,q=94); T(t,PB,1.42,x+w/2,iy+6.3,WHITE,'c',w-.9,sh=.05)
# ============ 13 features
d.layer('13 Feature Chips'); fy,fh=100.9,4.0; F=(('Covered Balcony','ढकी हुई बालकनी'),('Two Lifts','दो लिफ्ट'),('Kitchen on Outside Wall','बाहरी दीवार पर रसोई'),('Bathroom with Own Window','बाथरूम में अपनी खिड़की')); fs=1.36; ws=[max(shape(PB,e,fs)[1],shape(D90,h,fs)[1]) for e,h in F]; ex_=(73.2-3*.6-sum(ws))/4; x=2.4
for (e,h_),w in zip(F,ws):
    glass(x,fy,w+ex_,fh,1.0,tint=.36,hi=.4,sh=.35,rim=.09); r=.82; c=x+.42+r; m=fy+fh/2; d.fill(ell(c,m,r),('lin',(c-r,m-r,c+r,m+r),BAR)); d.stroke(poly([(c-r*.48,m),(c-r*.1,m+r*.4),(c+r*.55,m-r*.42)],False),INK,r*.26); tx=c+r+.42; room=x+w+ex_-.35-tx
    T(e,PB,fs,tx,fy+1.72,WHITE,maxw=room,sh=.05); T(h_,D90,fs,tx,fy+3.3,GLT,maxw=room,sh=.05); x+=w+ex_+.6
# ============ 14 contact
d.layer('14 Contact Glass'); ky,kh=105.5,7.9; glass(2.4,ky,63.6,kh,1.5,tint=.44)
r=2.2; cx,cy=5.9,ky+kh/2; d.fill(ell(cx,cy,r),('lin',(cx-r,cy-r,cx+r,cy+r),BAR)); u=r*.6; a=[(-.62,-.92),(-.2,-1.0),(.02,-.42),(-.26,-.14),(.16,.28),(.44,0),(1.0,.2),(.92,.62),(.5,.98),(-.16,.62),(-.7,.06),(-.98,-.5)]; d.fill(smooth([(cx+q[0]*u,cy+q[1]*u) for q in a],t=.42),INK)
T('Call or WhatsApp',PB,1.7,9.2,ky+2.0,WHITE); T('+91 94587 81538',C75,em(C75,4.12),9.0,ky+6.95,gold=True,ex=.14,edge=.04,ref=1)
d.fill(rect(50.3,ky+1.0,.07,kh-2),GOLD)
for i,(t,f_) in enumerate((('awabihari.com',PB),('awabihari@gmail.com',PB),('Masti Fatehpur,',PS),('Begusarai, Bihar',PS))): T(t,f_,1.36,51.2,ky+2.0+i*1.62,WHITE,maxw=14.2,sh=.04)
d.layer('15 QR Code - WhatsApp chat'); qs=7.0; qx,qy=67.75,ky-.0; pw_=8.4; px_=75.6-pw_; d.fill(xf(rrect(px_,ky-.55,pw_,kh+.55,.8),lambda u,v:(u+.1,v+.3)),SH,.5); d.fill(rrect(px_,ky-.55,pw_,kh+.55,.8),('lin',(px_,ky,px_+pw_,ky+kh),BAR)); d.fill(rrect(px_+.18,ky-.37,pw_-.36,kh+.19,.65),WHITE)
qx=px_+pw_/2-qs/2; qy=ky-.3; qp,qn,qu=qr_path(qx,qy,qs); d.fill(qp,(0,0,0,100)); T('SCAN FOR WhatsApp',PX,1.0,px_+pw_/2,ky+kh-.42,INK,'c',7.5,sh=0); print('QR modules',qn,'module %.3f in'%qu)
# ============ 16 legal
d.layer('16 Legal Strip'); d.fill(rect(-BL,114.1,W+2*BL,H-114.1+BL),(100,90,8,34)); d.fill(rect(-BL,114.02,W+2*BL,.14),('lin',(0,0,W,0),BAR))
legal='For information only; not an agreement. Images are concept visuals. The flats are not ready yet; possession is within 36 months of booking. Price, rent, and all benefits are as per the written agreement. Rental is ₹10 per sq ft on 765 sq ft super built-up area, till possession, up to 36 months. Sizes are before plaster. CIN\u00a0U68200BR2025PTC079144.'
LS=.90; lines=[]; cur=''
for w_ in legal.split(' '):
    t=(cur+' '+w_).strip()
    if shape(PM,t,LS)[1]>73.4: lines.append(cur); cur=w_
    else: cur=t
lines.append(cur)
for i,t in enumerate(lines): T(t,PM,LS,2.3,115.35+i*1.12,WHITE,sh=0)
x_=2.3+shape(PM,lines[-1],LS)[1]+.5; assert len(lines)==3 and x_<55; T('*Terms and conditions apply.',PB,LS,x_,115.35+2*1.12,GLT,sh=0)
print('outside safe margin:',[(k,v) for k,v in LOG.items() if v['x0']<2 or v['x1']>76 or v['top']<2 or v['bottom']>118]); print({k:v['cap_in'] for k,v in LOG.items() if k[0] in '₹+ह'})
d.save(OUT); json.dump(LOG,open(OUT+'.log.json','w'),ensure_ascii=False,indent=0)
