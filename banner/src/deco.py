"""Vector ornaments + vehicle silhouettes."""
import math
from pdfx import *
def area(p): return sum(a[0]*b[1]-b[0]*a[1] for a,b in zip(p,p[1:]+p[:1]))/2
def orient(p): return p if area(p)>0 else p[::-1]
def scroll(x,y,th,L,k0,k1,w0,w1,pw=2.2,n=90,belly=.0,ball=True):
    """tapered spiral stem. heading th(rad), curvature k0->k1 along length"""
    P=[];ds=L/n
    for i in range(n+1):
        t=i/n; P.append((x,y,th,(w0+(w1-w0)*t)*(1+belly*math.sin(math.pi*t)))); k=k0+(k1-k0)*t**pw; th+=k*ds; x+=math.cos(th)*ds; y+=math.sin(th)*ds
    A=[(a-math.sin(h)*w/2,b+math.cos(h)*w/2) for a,b,h,w in P]; B=[(a+math.sin(h)*w/2,b-math.cos(h)*w/2) for a,b,h,w in P]
    out=[orient(A+B[::-1])]
    if ball: r=w1*1.9; out.append(orient([(x+r*math.cos(q*math.pi/12),y+r*math.sin(q*math.pi/12)) for q in range(24)]))
    return out,P
def leaf(x,y,th,L,w,curl=0.0,n=22):
    A=[];B=[];cx,cy=x,y
    for i in range(n+1):
        t=i/n; ww=w*(math.sin(math.pi*t**.75))**.9*(1-.25*t) if 0<t<1 else 0; h=th+curl*t; A.append((cx-math.sin(h)*ww/2,cy+math.cos(h)*ww/2)); B.append((cx+math.sin(h)*ww/2,cy-math.cos(h)*ww/2)); cx+=math.cos(h)*L/n; cy+=math.sin(h)*L/n
    return orient(A+B[::-1])
def corner(sc=1.0):
    """ornate corner, apex near (0,0), arms along +x and +y"""
    polys=[]
    def arm():
        o=[]
        s1,P=scroll(.55,.55,math.radians(8),13.2,-.02,1.75,.42,.12,6.0,belly=.35); o+=s1
        s2,Q=scroll(P[22][0],P[22][1],math.radians(48),6.4,-.05,-2.3,.30,.10,2.6,belly=.3); o+=s2
        s3,R=scroll(P[52][0],P[52][1],math.radians(-24),4.6,.1,-0.0,.22,.05,1,belly=.4,ball=False); 
        s4,T=scroll(P[46][0],P[46][1],math.radians(38),3.9,-.1,-3.1,.22,.09,2.0,belly=.2); o+=s4
        s5,V=scroll(P[60][0],P[60][1],math.radians(-9),8.6,.012,.02,.26,.05,1,belly=.5,ball=False); o+=s5
        for i,a,l,w,c in ((10,62,1.7,.55,-.8),(16,70,1.5,.5,-.9),(30,58,1.6,.5,-.9),(36,66,1.3,.45,-1),(56,60,1.3,.42,.9),(64,74,1.05,.36,1)):
            x,y,h,_=P[i]; o.append(leaf(x,y,h+math.radians(a),l,w,c))
        for i,a,l,w,c in ((22,-55,1.2,.4,.9),(34,-60,1.1,.36,.9),(48,-62,.95,.32,1.0),(26,58,1.0,.34,-.9)):
            x,y,h,_=Q[i]; o.append(leaf(x,y,h+math.radians(a),l,w,c))
        for i,a,l,w,c in ((26,38,1.25,.36,-.9),(44,36,1.05,.3,-.9),(60,34,.8,.24,-.9)):
            x,y,h,_=V[i]; o.append(leaf(x,y,h+math.radians(a),l,w,c)); 
        return o
    a=arm(); polys+=a; polys+=[orient([(y,x) for x,y in p]) for p in a]
    # fan palmette on the diagonal
    for q,l,w in ((45,3.9,.95),(45-19,3.2,.72),(45+19,3.2,.72),(45-36,2.4,.55),(45+36,2.4,.55)): polys.append(leaf(1.05,1.05,math.radians(q),l,w))
    polys.append(orient([(1.05+.52*math.cos(t*math.pi/12),1.05+.52*math.sin(t*math.pi/12)) for t in range(24)]))
    return [[(x*sc,y*sc) for x,y in p] for p in polys]
# ---------------- vehicles (mm, y up, ground=0, facing right) --------------
def ring(cx,cy,r1,r2): a=ell(cx,cy,r1); b=ell(cx,cy,r2); return a+b      # even-odd
def arcband(cx,cy,r1,r2,a0,a1,n=30):
    f=lambda r,a:(cx+r*math.cos(math.radians(a)),cy+r*math.sin(math.radians(a)))
    return poly([f(r1,a0+(a1-a0)*i/n) for i in range(n+1)]+[f(r2,a1+(a0-a1)*i/n) for i in range(n+1)])
def bar(x0,y0,x1,y1,w,w2=None):
    w2=w if w2 is None else w2; L=math.hypot(x1-x0,y1-y0); nx,ny=-(y1-y0)/L,(x1-x0)/L
    return poly([(x0+nx*w/2,y0+ny*w/2),(x1+nx*w2/2,y1+ny*w2/2),(x1-nx*w2/2,y1-ny*w2/2),(x0-nx*w/2,y0-ny*w/2)])
def bullet():
    """classic single-cylinder roadster silhouette. returns [(path,tone,evenodd)] tone: 0 gold,1 light,2 dark,3 cutline"""
    o=[]; R=(360,335); F=(1760,335); r=335
    for cx,cy in (R,F):
        o.append((ring(cx,cy,r,r-62),0,1)); o.append((ring(cx,cy,r-70,r-88),1,1))
        for i in range(20):
            a=i*18+4; b=a+(26 if i%2 else -26); c=lambda q,d:(cx+q*math.cos(math.radians(d)),cy+q*math.sin(math.radians(d))); o.append((bar(*c(46,a),*c(r-86,b),6),1,0))
        o.append((ell(cx,cy,92),2,0)); o.append((ring(cx,cy,92,80),1,1)); o.append((ell(cx,cy,34),0,0))
    # rear shock, swingarm, chain guard
    o.append((bar(360,335,820,350,58,70),0,0)); o.append((bar(405,380,470,770,30),0,0))
    for i in range(9): o.append((bar(388+i*8.2,452+i*30,446+i*8.2,440+i*30,14),1,0))
    # rear mudguard (deep valanced) + tail lamp + plate
    o.append((arcband(360,335,362,420,8,172),0,0)); o.append((bar(-52,392,-92,300,40,30),0,0)); o.append((smooth([(-55,560),(-20,640),(40,690),(10,730),(-60,690),(-100,600)]),1,0)); o.append((bar(-20,640,330,770,26),0,0))
    # front mudguard + stays
    o.append((arcband(1760,335,362,412,18,178),0,0)); o.append((bar(1760,335,1545,650,14),0,0)); o.append((bar(1760,335,1980,600,14),0,0))
    # frame
    o.append((bar(1415,900,1165,300,42),0,0)); o.append((bar(560,770,800,330,40),0,0)); o.append((bar(1400,840,560,760,46),0,0)); o.append((bar(780,250,1190,250,40),0,0))
    # engine
    o.append((smooth([(770,360),(800,245),(930,195),(1080,215),(1175,300),(1165,400),(1060,470),(880,480),(795,440)]),0,0))
    o.append((ell(1040,335,98),2,0)); o.append((ring(1040,335,98,84),1,1)); o.append((ell(1040,335,40),1,0)); o.append((ell(865,350,62),2,0)); o.append((ring(865,350,62,52),1,1))
    for i in range(8):
        w=120-(3 if i%2 else 0)-max(0,i-5)*8; y=478+i*26; o.append((rrect(985-w,y,2*w,17,8),0,0))
    o.append((rect(925,470,120,215),2,0)); 
    for i in range(8): w=118-max(0,i-5)*8; y=478+i*26; o.append((rrect(985-w,y,2*w,16,8),0,0))
    o.append((smooth([(885,690),(900,735),(985,750),(1070,735),(1085,690),(985,680)]),1,0))
    # exhaust: header bend + long silencer
    H=[(1085,640),(1190,610),(1235,500),(1225,350),(1160,215),(1040,165),(820,160)]
    o.append((smooth([(1080,662),(1200,635),(1262,505),(1252,340),(1178,192),(1048,138),(820,134),(820,186),(1032,192),(1142,238),(1198,352),(1208,496),(1172,586),(1080,614)]),1,0))
    o.append((smooth([(840,160),(800,214),(640,226),(250,222),(20,200),(-60,176),(-60,150),(20,120),(250,102),(640,98),(800,108)],t=.55),1,0)); o.append((bar(790,161,20,161,5),3,0))
    # tool box / side panel
    o.append((smooth([(590,560),(640,460),(760,450),(835,520),(840,640),(760,690),(640,680)]),0,0)); o.append((smooth([(625,562),(662,492),(752,484),(806,536),(808,626),(748,662),(654,652)]),3,2)); o.append((ell(718,572,30),1,0))
    # seat
    o.append((smooth([(250,800),(262,868),(330,905),(520,898),(650,872),(800,850),(905,862),(925,800),(820,772),(520,776),(330,770)]),2,0)); o.append((smooth([(250,800),(262,868),(330,905),(520,898),(650,872),(800,850),(905,862),(925,800),(820,772),(520,776),(330,770)]),1,3)); o.append((bar(300,806,905,806,10),1,0))
    o.append((smooth([(150,800),(170,880),(290,915),(290,893),(190,866),(172,800)]),1,0))
    # tank
    T=[(905,790),(925,880),(1010,955),(1150,985),(1300,965),(1400,900),(1405,830),(1340,775),(1120,752),(960,756)]
    o.append((smooth(T),0,0)); o.append((smooth([(1010,800),(1060,880),(1180,915),(1300,900),(1350,850),(1290,808),(1150,792)]),1,0)); o.append((ell(1130,990,38,14),1,0))
    # forks
    o.append((bar(1448,985,1600,672,66,60),0,0)); o.append((bar(1590,692,1768,318,42,38),1,0))
    # headlamp nacelle + bars
    o.append((smooth([(1375,945),(1400,1035),(1480,1062),(1580,1035),(1605,955),(1580,865),(1500,842),(1420,868)]),0,0)); o.append((smooth([(1572,1045),(1612,1048),(1640,1000),(1646,950),(1638,900),(1608,856),(1568,858)]),1,0)); o.append((bar(1578,1042,1578,862,8),3,0))
    o.append((smooth([(1430,1050),(1420,1095),(1350,1128),(1215,1120),(1130,1098),(1130,1068),(1220,1086),(1345,1094),(1392,1068),(1400,1040)]),1,0)); o.append((bar(1120,1082,1258,1104,44),0,0))
    o.append((bar(1385,1100,1340,1240,13),0,0)); o.append((ell(1320,1290,62,58),0,0)); o.append((ell(1320,1290,46,42),1,0))
    # rider peg + stand
    o.append((bar(900,215,770,20,22,18),0,0)); o.append((bar(735,18,810,18,18),0,0)); o.append((bar(1090,212,1160,212,30),2,0))
    return o,(-110,0,2100,1355)
def ather():
    """sharp-edged electric scooter silhouette"""
    o=[]; R=(330,222); F=(1628,222); r=222
    for cx,cy in (R,F):
        o.append((ring(cx,cy,r,r-62),0,1)); o.append((ring(cx,cy,r-68,r-80),1,1)); c=lambda q,d:(cx+q*math.cos(math.radians(d)),cy+q*math.sin(math.radians(d)))
        for i in range(5):
            a=i*72+18; o.append((poly([c(40,a-22),c(r-74,a-9),c(r-74,a+3),c(44,a+18)]),1,0)); 
        o.append((ell(cx,cy,58),2,0)); o.append((ring(cx,cy,58,48),1,1)); o.append((ell(cx,cy,20),0,0))
    # swingarm / drive unit
    o.append((poly([(300,262),(300,186),(560,214),(800,300),(790,400),(600,352)]),1,0)); o.append((ell(700,335,92),2,0)); o.append((ring(700,335,92,78),1,1)); o.append((bar(340,300,560,640,30),0,0))
    # rear hugger & plate holder
    o.append((arcband(330,222,240,262,38,150),0,0)); o.append((poly([(140,690),(60,470),(20,470),(18,430),(110,430),(200,640)]),0,0))
    # tail + body
    body=[(28,800),(150,872),(470,846),(900,800),(938,742),(908,600),(860,470),(840,392),(905,330),(860,300),(730,430),(600,520),(430,560),(210,640)]
    o.append((poly(body),0,0)); o.append((poly([(180,700),(470,640),(700,560),(812,470),(842,560),(560,690),(260,760)]),2,0)); o.append((poly([(28,800),(150,872),(196,868),(120,782)]),1,0))
    o.append((bar(240,742,880,640,8),1,0)); 
    # seat
    o.append((smooth([(150,884),(250,962),(420,966),(560,926),(700,900),(850,888),(918,850),(900,816),(470,862),(170,884)],t=.45),2,0)); o.append((smooth([(150,884),(250,962),(420,966),(560,926),(700,900),(850,888),(918,850),(900,816),(470,862),(170,884)],t=.45),1,3))
    o.append((poly([(20,850),(60,930),(210,972),(214,950),(90,912),(58,850)]),1,0))
    # floorboard
    o.append((poly([(820,392),(905,322),(1300,322),(1352,410),(1300,412),(1270,384),(900,384)]),1,0)); o.append((poly([(850,318),(905,250),(1260,250),(1312,318)]),0,0)); o.append((bar(930,284,1240,284,8),3,0))
    # front apron
    o.append((poly([(1270,384),(1322,400),(1392,690),(1398,900),(1360,985),(1440,1010),(1512,930),(1580,742),(1560,560),(1470,430),(1380,322),(1300,322)]),0,0))
    o.append((poly([(1462,560),(1500,620),(1518,700),(1486,850),(1462,880),(1478,720)]),2,0)); o.append((poly([(1500,742),(1582,742),(1566,640),(1520,660)]),1,0)); o.append((poly([(1340,420),(1362,420),(1430,700),(1424,900),(1408,920),(1412,700)]),1,0))
    # fork + front fender
    o.append((bar(1520,520,1632,222,44,40),1,0)); o.append((poly([(1372,330),(1400,430),(1470,492),(1610,500),(1760,452),(1862,356),(1884,276),(1842,322),(1744,404),(1620,446),(1500,430),(1420,350)]),0,0))
    # cockpit
    o.append((poly([(1290,985),(1330,1060),(1420,1092),(1500,1050),(1520,985),(1440,1010),(1360,985)]),0,0)); o.append((poly([(1322,1062),(1404,1096),(1386,1122),(1308,1086)]),1,0))
    o.append((bar(1370,1050,1210,1078,26),1,0)); o.append((bar(1230,1076,1110,1090,44),0,0)); o.append((bar(1300,1062,1180,1024,12),1,0))
    o.append((bar(1392,1090,1350,1216,13),0,0)); o.append((poly([(1262,1206),(1290,1282),(1392,1300),(1412,1250),(1370,1212)]),0,0)); o.append((poly([(1284,1220),(1304,1268),(1380,1282),(1392,1250),(1362,1226)]),1,0))
    # stand
    o.append((bar(760,262,700,20,22,18),0,0)); o.append((bar(664,18,740,18,18),0,0))
    return o,(0,0,1890,1310)
