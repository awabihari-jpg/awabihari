from vlib import *
PI=math.pi; RX,FX,WZ=3.3,16.35,2.2
def wheel(cx):
    tyre(cx,WZ,2.2,.52,.5)
    lathe([(1.69,-.36),(1.75,-.36),(1.75,-.3),(1.58,-.2),(1.54,0),(1.58,.2),(1.75,.3),(1.75,.36),(1.69,.36),(1.5,.16),(1.46,0),(1.5,-.16),(1.69,-.36)],(cx,0,WZ),'dgrey',n=128,cap=False); lathe([(1.735,-.375),(1.765,-.375),(1.765,-.345),(1.735,-.345),(1.735,-.375)],(cx,0,WZ),'green',n=128,cap=False)
    for k in range(5):
        a=2*PI*k/5+.35
        for d in (-.2,.2):
            tube([(cx+.38*math.cos(a+d*.6),-.1,WZ+.38*math.sin(a+d*.6)),(cx+1.0*math.cos(a+d*.5),-.17,WZ+1.0*math.sin(a+d*.5)),(cx+1.56*math.cos(a+d),-.1,WZ+1.56*math.sin(a+d))],.095,'dgrey',n=14,seg=12)
    lathe([(.2,-.62),(.34,-.58),(.42,-.3),(.42,.3),(.34,.58),(.2,.62)],(cx,0,WZ),'dgrey')
    y=-.5; lathe([(.68,y-.025),(1.02,y-.025),(1.02,y+.025),(.68,y+.025),(.68,y-.025)],(cx,0,WZ),'alloy',cap=False); lathe([(.25,y-.05),(.72,y-.05),(.72,y+.02),(.25,y+.02)],(cx,0,WZ),'dark')
    for k in range(20): a=2*PI*k/20; lathe([(.032,y-.035),(.032,y+.035)],(cx+(.8+.11*(k%2))*math.cos(a),0,WZ+(.8+.11*(k%2))*math.sin(a)),'dark',n=8)
    lathe([(0,-.72),(.15,-.7),(.18,-.6)],(cx,0,WZ),'alloy',n=24)
wheel(RX); wheel(FX)
# front fender (body colour, pointed) + dark rear hugger
fender(FX,WZ,2.55,28,158,.66,.42,'white',p=3.2); fender(RX,WZ,2.5,52,150,.6,.3,'dgrey',p=3)
# fork
ax=Vector((14.75-FX,0,6.6-WZ)).normalized()
for s in (-1,1): p=lambda t:(FX+ax.x*t,s*.72,WZ+ax.z*t); tube([p(-.2),p(2.3)],.2,'dgrey',seg=20); tube([p(2.2),p(4.6)],.15,'alloy',seg=20)
bx(FX-.95,-.68,WZ+.25,FX-.5,-.42,WZ+.95,'dgrey',.08,rot=.4)
# ---- rear body: main white shell, sharp-shouldered, tail kicks up
body=[(.55,8.35,7.85,.35,3.2),(1.1,8.5,7.35,.8,3.6),(2.2,8.55,6.75,1.18,4.0),(3.8,8.5,6.25,1.42,4.2),(5.6,8.35,5.75,1.5,4.2),(7.2,8.15,5.3,1.46,4.2),(8.4,7.95,4.9,1.32,4.0),(9.0,7.7,4.9,1.0,3.6)]
B=Loft(body,90).make('white',sharp=70)
# dark lower body
Loft([(2.6,6.7,5.9,.7,3.4),(4.0,6.35,5.1,1.12,3.8),(5.8,5.9,4.2,1.28,4),(7.4,5.45,3.45,1.3,4),(8.6,5.1,3.1,1.25,4),(9.3,4.3,3.1,1.1,3.6)],70).make('dgrey',sharp=70)
# side swoosh panel (grey insert) + green accent, laid on body surface
def patch(L,top,bot,mat,off,n=60,m=10,side=1):
    vs=[];fs=[]
    for i in range(n+1):
        f=i/n; 
        for j in range(m+1):
            t=j/m; fr=top[0][0]+(top[-1][0]-top[0][0])*f; ta=np.interp(fr,[q[0] for q in top],[q[1] for q in top]); ba=np.interp(fr,[q[0] for q in bot],[q[1] for q in bot]); a=ta+(ba-ta)*t; k=fr*(len(L.s)-1); i0=min(int(k),len(L.s)-2); g=k-i0; A=np.array(L.pt(i0,a,off)); C=np.array(L.pt(i0+1,a,off)); q=A+(C-A)*g; vs.append((q[0],q[1]*side,q[2]))
    for i in range(n):
        for j in range(m): q=i*(m+1)+j; fs.append((q,q+1,q+m+2,q+m+1))
    obj(vs,fs,mat)
for sd in (1,-1):
    patch(B,[(.18,PI-.05),(.5,PI+.04),(.93,PI+.12)],[(.18,PI-.04),(.5,PI+.42),(.93,PI+.55)],'grey',.02,side=sd); patch(B,[(.16,PI-.10),(.5,PI-.03),(.94,PI+.05)],[(.16,PI-.07),(.5,PI+.02),(.94,PI+.10)],'green',.028,side=sd)
# seat: long split seat, maroon-black
st=[(1.0,9.0,8.45,.55,2.6),(1.5,9.5,8.4,1.0,2.9),(2.8,9.68,8.35,1.28,3.1),(4.3,9.5,8.3,1.36,3.1),(5.6,9.12,8.2,1.38,3.1),(7.0,8.85,8.05,1.28,3.0),(8.3,8.7,7.85,1.02,2.8),(8.95,8.45,7.9,.6,2.4)]
S1=Loft(st,80).make('leather')
for a in (PI-.5,.5): S1.line([(.03,a),(.3,a),(.6,a),(.96,a)],.025,'red')
S1.line([(.42,PI),(.40,PI-.7),(.40,PI/2+.0),(.40,.7),(.42,0)],.035,'dark')
# grab rail + tail lamp
for s in (-1,1): tube([(3.4,s*1.42,8.55),(1.9,s*1.4,8.95),(.7,s*1.05,9.25),(.35,s*.45,9.3),(.3,0,9.3)],.13,'dgrey')
bx(.42,-.72,7.98,.62,.72,8.22,'red',.06); bx(.34,-.7,8.05,.44,.7,8.13,'red',.03)
# plate holder / hugger arm
tube([(2.5,0,6.9),(1.7,0,6.25),(1.15,0,5.2)],.24,'dgrey',seg=20); bx(.98,-.72,4.55,1.08,.72,5.4,'dgrey',.03,rot=-.3)
for s in (-1,1): lathe([(.07,.2),(.13,.1),(.12,-.1),(0,-.2)],(1.35,s*.85,6.0),'amber',axis='x',n=24); tube([(1.5,0,6.0),(1.35,s*.75,6.0)],.06,'dgrey')
# swingarm, belt case, motor, shock
bx(RX-.4,-.98,1.85,8.6,-.72,2.55,'alloy',.12,4,rot=-.12,piv=(RX,2.2)); lathe([(.85,-.72),(.9,-1.02),(.74,-1.16),(.3,-1.2),(.26,-1.12),(0,-1.12)],(7.9,0,3.0),'dgrey',n=80); lathe([(.92,-.98),(.95,-1.0),(.92,-1.05)],(7.9,0,3.0),'green',n=80,cap=False)
bx(6.2,-.9,2.4,9.4,.9,4.0,'dgrey',.25,4); tube([(RX+.6,-.75,2.6),(4.9,-.8,5.9)],.2,'dgrey',seg=20); 
co=[]; a=Vector((RX+.8,-.76,2.95)); d=Vector((4.8,-.8,5.6))-a; u=Vector((d.z,0,-d.x)).normalized()
for k in range(8*14+1): t=k/(8*14); an=2*PI*8*t; co.append(tuple(a+d*t+(u*math.cos(an)+Vector((0,1,0))*math.sin(an))*.3))
tube(co,.05,'green',n=360,seg=8)
# floorboard
Loft([(8.5,4.35,3.3,1.25,5),(9.4,4.2,3.0,1.55,6),(11.2,4.15,2.95,1.6,6),(13.0,4.2,3.05,1.52,6),(13.9,4.5,3.3,1.3,5)],50).make('white',sharp=60); bx(9.2,-1.42,4.16,13.2,1.42,4.24,'rubber',.03)
for k in range(9): bx(9.5+k*.42,-1.3,4.22,9.62+k*.42,1.3,4.29,'dark',.02,1)
Loft([(8.8,3.3,2.5,1.1,4),(10.0,3.15,2.2,1.3,5),(12.2,3.15,2.25,1.28,5),(13.4,3.3,2.7,1.0,4)],40).make('dgrey',sharp=60)
# ---- front apron (sharp prow): white shell, dark centre, LED headlamp
apr=[(3.3,14.0,13.1,1.0,3.2),(4.2,14.75,13.0,1.45,2.8),(5.4,15.35,13.05,1.72,2.5),(6.6,15.75,13.1,1.85,2.35),(7.5,15.85,13.15,1.82,2.3),(8.4,15.45,13.2,1.62,2.3),(9.3,14.85,13.2,1.3,2.4),(10.0,14.4,13.25,1.0,2.6)]
AP=LoftZ(apr,80).make('white',sharp=70)
def zpatch(f0,f1,at,ab,mat,off,n=40,m=30):
    vs=[];fs=[]
    for i in range(n+1):
        t=i/n; fr=f0+(f1-f0)*t; w=ab(t); k=fr*(len(AP.s)-1); i0=min(int(k),len(AP.s)-2); g=k-i0
        for j in range(m+1): a=PI*0+(-w+2*w*j/m); A0=np.array(AP.pt(i0,a,off)); C=np.array(AP.pt(i0+1,a,off)); vs.append(tuple(A0+(C-A0)*g))
    for i in range(n):
        for j in range(m): q=i*(m+1)+j; fs.append((q,q+1,q+m+2,q+m+1))
    obj(vs,fs,mat)
zpatch(.02,.53,0,lambda t:.42+.30*t,'dgrey',.02)                    # lower beak insert
zpatch(.53,.72,0,lambda t:1.02-.10*t,'screen',.035)                 # headlamp band
for s in (-1,1):
    for z0,z1,a0,a1 in ((.575,.60,.18,.9),(.64,.655,.22,.86)):
        vs=[];fs=[]
        for i in range(2):
            for j in range(21): a=s*(a0+(a1-a0)*j/20); fr=(z0,z1)[i]; k=fr*(len(AP.s)-1); i0=int(k); vs.append(AP.pt(i0,a,.05))
        for j in range(20): fs.append((j,j+1,22+j,21+j))
        obj(vs,fs,'led')
for s in (-1,1): zp=[]; 
# inner leg shield
bx(12.75,-1.25,4.4,13.2,1.25,9.4,'dgrey',.2,4); bx(12.6,-.7,7.2,12.85,.7,8.4,'dark',.1)
# ---- handlebar cowl, dash, grips, mirrors
Loft([(12.7,10.55,10.2,.55,2.8),(13.2,10.9,10.0,1.25,2.8),(13.9,11.0,9.85,1.5,2.7),(14.5,10.75,9.85,1.25,2.6),(14.95,10.4,9.95,.7,2.4)],50).make('white',sharp=70); bx(12.75,-1.0,10.72,13.95,1.0,10.92,'dgrey',.08,rot=-.16); bx(12.85,-.85,10.86,13.8,.85,10.95,'screen',.05,rot=-.16)
for s in (-1,1):
    tube([(13.6,s*1.0,10.4),(13.3,s*1.9,10.55),(12.8,s*2.9,10.55),(12.5,s*3.45,10.5)],.14,'dgrey'); tube([(12.98,s*2.45,10.56),(12.42,s*3.65,10.49)],.21,'rubber',seg=20); bx(13.0,s*1.95-.22,10.3,13.45,s*1.95+.22,10.8,'dgrey',.08); tube([(13.35,s*2.0,10.5),(13.3,s*2.7,10.45),(12.85,s*3.6,10.38)],.055,'alloy')
    tube([(13.3,s*1.75,10.75),(13.45,s*2.15,11.2),(13.3,s*2.6,11.55)],.075,'dgrey'); 
    Loft([(12.95,11.82,11.7,.3,3,s*2.85),(13.05,12.15,11.38,.75,3.2,s*2.85),(13.35,12.12,11.45,.7,3,s*2.85),(13.6,11.9,11.65,.35,2.6,s*2.85)],24).make('dgrey',sharp=70); o=bx(12.96,s*2.85-.62,11.48,13.02,s*2.85+.62,12.06,'screen',.02)
    pass  # front indicators are integrated in the headlamp band
# side stand
tube([(8.4,-.8,2.6),(8.0,-1.3,1.2),(7.8,-1.75,.08)],.09,'dgrey'); 
finish((8.6,0,6.1),float(A.get('--yaw','24')),7,95,112,A['--out'],int(A.get('--w','900')),int(int(A.get('--w','900'))*.78),int(A.get('--spp','20')),.2)
