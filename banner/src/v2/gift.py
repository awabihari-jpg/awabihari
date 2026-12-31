from vlib import *
P('box','#d60f18',.28,0,Coat_Weight=.6); P('rib','#ffc21a',.25,.25,Coat_Weight=.8,Sheen_Weight=.3)
PI=math.pi
def R(x0,y0,z0,x1,y1,z1,m,b=.06): return bx(x0,y0,z0,x1,y1,z1,m,b,4)
R(-4,-4,0,4,4,7,'box',.12); R(-4.3,-4.3,6.6,4.3,4.3,8.3,'box',.14)
for a in (0,1):
    f=(lambda x0,y0,z0,x1,y1,z1:R(x0,y0,z0,x1,y1,z1,'rib',.03)) if a==0 else (lambda x0,y0,z0,x1,y1,z1:R(y0,x0,z0,y1,x1,z1,'rib',.03))
    f(-.75,-4.06,0,.75,4.06,6.7); f(-.75,-4.37,6.55,.75,4.37,8.37)
def loop(ang,L,h,w,tw=.0):
    vs=[];fs=[];n=60; ca,sa=math.cos(ang),math.sin(ang)
    for i in range(n+1):
        t=i/n*2*PI; r=L*(1-math.cos(t))/2; z=8.45+h*math.sin(t)*(.55+.45*math.sin(t/2))+h*.42*(1-math.cos(t))/2; ww=w*(.35+.65*math.sin(t/2)**.8)
        for s in (-1,-.5,0,.5,1): px,py=r,s*ww; vs.append((px*ca-py*sa,px*sa+py*ca,z+.12*(1-s*s)))
    for i in range(n):
        for j in range(4): q=i*5+j; fs.append((q,q+1,q+6,q+5))
    obj(vs,fs,'rib',solid=.07,sub=1)
for k in range(6): loop(k*PI/3+.3,4.0,1.9,1.0)
for k in range(5): loop(k*2*PI/5+.1,2.6,2.6,.85)
bpy.ops.mesh.primitive_uv_sphere_add(radius=.75,location=(0,0,9.3),segments=40,ring_count=24); o=bpy.context.object; o.data.materials.append(M['rib']); o.data.shade_smooth()
for a in (-1.9,-1.1):
    q=[(math.cos(a)*r,math.sin(a)*r,z) for r,z in ((.5,8.8),(2.4,8.95),(4.2,8.6),(5.0,7.0),(4.8,5.4))]; c=catm(q,40); vs=[];fs=[]; s=np.array([-math.sin(a),math.cos(a),0])
    for p in c: vs+=[tuple(p-s*.6),tuple(p+s*.6)]
    for i in range(40): fs.append((2*i,2*i+1,2*i+3,2*i+2))
    obj(vs,fs,'rib',solid=.06)
w=int(A.get('--w','700')); STD=1; finish((0,0,5.6),32,10,60,95,A['--out'],w,w,int(A.get('--spp','20')),.2)
