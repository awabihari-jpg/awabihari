import sys
src=open(__import__('os').path.join(__import__('os').path.dirname(__import__('os').path.abspath(__file__)),'scene.py')).read()
item=sys.argv[sys.argv.index('--item')+1]
head=src[:src.index('# ---------- shell')]; tail=src[src.index('# ---------- light + camera')]if 0 else src[src.index('# ---------- light + camera'):]
exec(head)
X0,Y0=33.,26.
if item=='bed': bed(Fr(X0,Y0,'W')); ex=(X0-7.2,Y0-.9,X0+.1,Y0+6.1,3.4)
if item=='wardrobe': wardrobe(Fr(X0,Y0,'S'),6.4,7.0); ex=(X0-.1,Y0-2.1,X0+6.5,Y0,7.1)
if item=='sofa': sofa(Fr(X0,Y0,'S'),7.0); ex=(X0,Y0-3.1,X0+7,Y0,2.9)
if item=='dining':
    random.seed(3); rug_=rug; globals()['rug']=lambda *a,**k:None; dining(X0,Y0); ex=(X0-2.9,Y0-3.1,X0+2.9,Y0+3.1,3.2)
if item=='kitchen':
    kitchen_run(Fr(X0,Y0,'S'),5.5,2.0,None); kitchen_run(Fr(X0+7.6,Y0-6.4,'W'),6.4,None,2.6)
    box(X0-.02,Y0,2.9,X0+7.6,Y0+.12,4.4,'top',.01); box(X0+7.6,Y0-6.4,2.9,X0+7.72,Y0+.12,4.4,'top',.01)
    f=Fr(X0,Y0,'S'); f.box(0,0,4.9,6.48,1.1,6.9,'cabl',.02); f.box(-.03,0,6.9,6.44,1.14,6.98,'gold',.01)
    for i in range(4): f.box(6.4*i/4+.03,1.1,4.93,6.4*(i+1)/4-.03,1.16,6.87,'cabl',.02); f.box(6.4*i/4+.12,1.16,5.0,6.4*i/4+.18,1.24,5.7,'gold',.01)
    f=Fr(X0+7.6,Y0-6.4,'W'); f.box(0,0,4.9,6.38,1.1,6.9,'cabl',.02); f.box(0,0,6.9,6.4,1.14,6.98,'gold',.01)
    for i in range(3): f.box(5.2*i/3+.03,1.1,4.93,5.2*(i+1)/3-.03,1.16,6.87,'cabl',.02); f.box(5.2*i/3+.12,1.16,5.0,5.2*i/3+.18,1.24,5.7,'gold',.01)
    ex=(X0-.1,Y0-6.5,X0+7.8,Y0+.2,7.1)
tail=tail.replace("cs=[proj((x,y,z)) for x in (-.9,W+.9) for y in (-.9,D+.9) for z in (-1.5,H+1.2)]","cs=[proj((x,y,z)) for x in (ex[0],ex[2]) for y in (ex[1],ex[3]) for z in (0,ex[4])]")
tail=tail.replace("cam.type='ORTHO'","cam.type='ORTHO'; cam.sensor_fit='HORIZONTAL'"); exec(tail)
