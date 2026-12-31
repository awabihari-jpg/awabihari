from vlib import *
PI=math.pi; rnd=random.Random(5)
def noisy(name,c1,c2,scale,rough=.7,bump=0,c3=None,**k):
    x=N(name); p=x.pos(); f=x.noise(p,scale,6,.6); x.l(x.ramp(f,[(.3,c1),(.55,c2),(.75,c3 or c2)]),x.b.inputs['Base Color']); x.set(Roughness=rough,**k)
    if bump: x.bump(x.noise(p,scale*6,4,.6),bump,.05)
    M[name]=x.m
noisy('wall','#efe9da','#f8f3e6',.25,.55,.03,'#fffaf0'); noisy('wall2','#0f35a8','#1440bd',.3,.35); noisy('base','#0b1f66','#102a80',.6,.5); noisy('gpanel','#1238b2','#1a47cf',.5,.35)
P('trim','#ffc648',.32,.45,Coat_Weight=.4)
P('frame','#0a1a4e',.35,.4); P('rail','#f0bf4c',.2,.95)
x=N('winb'); x.b.inputs['Base Color'].default_value=srgb('#0d3aa6'); x.set(Roughness=.06,Coat_Weight=1.0,Specular_IOR_Level=.9); M['winb']=x.m
def lit(n,c1,c2,s):
    x=N(n); p=x.pos(); f=x.noise(p,.3,1,.4); r=x.ramp(f,[(.3,c1),(.7,c2)]); x.l(r,x.b.inputs['Emission Color']); x.b.inputs['Base Color'].default_value=srgb('#3a2a10'); x.set(Emission_Strength=s,Roughness=.05,Coat_Weight=1.0); M[n]=x.m
lit('warm','#ffb63c','#ffdc8c',1.35); lit('warm2','#f79f28','#ffc65c',1.1)
x=N('rglass'); x.b.inputs['Base Color'].default_value=srgb('#a9c8ff'); x.set(Roughness=.03,Alpha=.30,Specular_IOR_Level=.8); M['rglass']=x.m
noisy('lawn','#2f9a25','#46b52f',.5,.9,.4,'#63c63c'); noisy('road','#6f757c','#7d838a',.8,.85,.15); noisy('pave','#f3b21a','#f8bf2b',.5,.75,.05,'#fdca3c'); noisy('trunk','#4a4a78','#6a5f78',2,.9,.3)
def leafmat(n,a,b):
    x=N(n); oi=x.n('ShaderNodeObjectInfo'); p=x.pos(); f=x.noise(p,1.3,3,.7); x.l(x.ramp(f,[(.3,a),(.7,b)]),x.b.inputs['Base Color']); x.set(Roughness=.55,Subsurface_Weight=0.0); M[n]=x.m
leafmat('leaf','#123a94','#2c66d6'); leafmat('leaf2','#0d2f80','#1f52bd'); leafmat('palm','#2a63d8','#7fb0ff')
# ---- building local coords: front = -y, x 0..BW, y 0..BD ; collected objects are then parented & rotated
BW,BD,FH,NF=23.0,15.0,3.25,5
B0=set(COL.objects)
def b(x0,y0,z0,x1,y1,z1,m,bev=.02): return box(x0,y0,z0,x1,y1,z1,m,bev,1)
def wall_window(face,c,z,w,h,m,fr=.07,sill=True):
    """face: 'f' front(y=0) or 'l' left(x=0); c centre along wall"""
    if face=='f':
        b(c-w/2-fr,-.07,z-fr,c+w/2+fr,.02,z+h+fr,'frame'); b(c-w/2,-.09,z,c+w/2,0,z+h,m); b(c-.03,-.12,z,c+.03,-.05,z+h,'frame')
        if sill: b(c-w/2-.25,-.38,z-.2,c+w/2+.25,.02,z-.08,'trim'); b(c-w/2-.25,-.42,z+h+.1,c+w/2+.25,.02,z+h+.24,'trim')
    else:
        b(-.07,c-w/2-fr,z-fr,.02,c+w/2+fr,z+h+fr,'frame'); b(-.09,c-w/2,z,0,c+w/2,z+h,m); b(-.12,c-.03,z,-.05,c+.03,z+h,'frame')
        if sill: b(-.38,c-w/2-.25,z-.2,.02,c+w/2+.25,z-.08,'trim'); b(-.42,c-w/2-.25,z+h+.1,.02,c+w/2+.25,z+h+.24,'trim')
HT=.6+FH*NF
b(-.5,-.5,0,BW+.5,BD+.5,.6,'base'); b(0,0,.6,BW,BD,HT,'wall')
b(0-.02,-.03,.6,BW+.02,BD,.6+FH-.35,'base')
for i in range(1,NF+1):
    z=.6+i*FH; b(-.18,-.18,z-.32,BW+.18,BD+.18,z,'trim')
# green bays between the balcony stacks + green side elevation
pass
# central core: blue feature with vertical glazing, rises above roof
cx0,cx1=9.4,13.6; b(cx0,-.9,.6,cx1,1,HT+2.6,'wall2'); b(cx0-.12,-1.05,HT+2.6,cx1+.12,1.2,HT+2.85,'trim'); b(cx0,1,HT,cx1,6,HT+2.4,'wall2'); b(cx0-.12,1,HT+2.4,cx1+.12,6.1,HT+2.62,'trim')
b(10.35,-.98,.6+FH+.2,12.65,-.85,HT+1.9,'winb')
for i in range(1,NF+1):
    z=.6+i*FH; b(10.3,-1.03,z-.16,12.7,-.85,z+.16,'trim')
for xx in (10.3,11.12,11.88,12.64): b(xx-.045,-1.05,.6+FH+.2,xx+.045,-.85,HT+1.9,'frame')
for i in range(1,NF): b(10.45,-.995,.6+i*FH+.3,11.05,-.9,.6+i*FH+2.4,'warm2') if i%2 else b(11.95,-.995,.6+i*FH+.3,12.55,-.9,.6+i*FH+2.4,'warm2')
# entrance
b(8.6,-3.6,3.05,14.4,-.5,3.4,'trim'); b(8.7,-3.5,3.4,14.3,-.6,3.5,'gpanel'); 
for xx in (8.95,13.85): b(xx,-3.4,0,xx+.28,-3.12,3.05,'wall2')
b(10.1,-1.0,.6,12.9,-.85,2.95,'warm')
for xx in (10.05,11.45,12.85): b(xx,-1.06,.6,xx+.1,-.85,2.95,'frame')
for k in range(4): b(9.4-.3*k*.6,-1.6-.4*k,0,13.6+.3*k*.6,-1.0,.6-.15*k,'trim')
# balconies, two mirrored corners on front; left one wraps around the corner
def balc(x0,x1,z,wrap=0):
    y0=-1.9; b(x0,y0,z-.22,x1,0,z,'trim')
    b(x0+.7,-.1,z+.02,x1-.7,.02,z+2.5,'frame'); b(x0+.8,-.13,z+.05,x1-.8,-.02,z+2.42,'warm' if rnd.random()<.75 else 'warm2')
    n=4
    for k in range(n+1): xx=x0+.8+(x1-x0-1.6)*k/n; b(xx-.035,-.17,z+.02,xx+.035,-.02,z+2.45,'frame')
    b(x0+.06,y0+.05,z+.12,x1-.06,y0+.08,z+1.0,'rglass'); b(x0,y0+.02,z+1.0,x1,y0+.12,z+1.08,'rail')
    for xx in (x0+.05,x1-.09): b(xx,y0+.06,z+.12,xx+.03,-.05,z+1.0,'rglass'); b(xx-.02,y0+.02,z+1.0,xx+.06,0,z+1.08,'rail')
    for k in range(5): xx=x0+.03+(x1-x0-.12)*k/4; b(xx,y0+.03,z,xx+.06,y0+.1,z+1.05,'rail')
    b(x0+.3,-.9,z+2.93,x1-.3,-.7,z+2.98,'warm')
leafspots=[]
for i in range(1,NF):
    z=.6+i*FH
    for x0,x1 in ((-.2,5.6),(17.4,BW+.2)): 
        balc(x0,x1,z); leafspots.append((rnd.uniform(x0+.6,x1-.6),-1.35,z,.55)); leafspots.append((rnd.uniform(x0+.6,x1-.6),-1.35,z,.42))
    for c in (7.5,15.5): wall_window('f',c,z+.75,1.7,1.5,'winb' if (i+int(c))%3 else 'warm2')
    for c,w in ((2.2,2.2),(5.6,.8),(9.4,.8),(12.6,2.2)): wall_window('l',c,z+(.75 if w>1 else 1.35),w,1.5 if w>1 else .85,'warm' if (i*3+int(c))%5==0 else 'winb')
# framing portals round balcony stacks
for x0,x1 in ((-.35,5.75),(17.25,BW+.35)):
    b(x0-.12,-2.05,.6+FH-.3,x0+.18,0,HT+.55,'gpanel'); b(x1-.18,-2.05,.6+FH-.3,x1+.12,0,HT+.55,'gpanel'); b(x0-.12,-2.05,HT+.25,x1+.12,0,HT+.6,'gpanel')
b(6.35,-.12,.6+FH,6.6,0,HT-.32,'gpanel'); b(16.4,-.12,.6+FH,16.65,0,HT-.32,'gpanel'); b(8.4,-.12,.6+FH,8.65,0,HT-.32,'gpanel'); b(14.35,-.12,.6+FH,14.6,0,HT-.32,'gpanel')
b(-.14,7.05,.6+FH,0,7.95,HT-.32,'gpanel')
for c in (3,6.6,16.4,20): wall_window('f',c,1.0,2.0,1.9,'warm' if c in(3,20) else 'winb',sill=False)
for c in (3,7.5,12): wall_window('l',c,1.2,2.0,1.6,'winb',sill=False)
# parapet + roof garden pergola
for a in ((-.18,-.18,BW+.18,.05),(-.18,BD-.05,BW+.18,BD+.18),(-.18,-.18,.05,BD+.18),(BW-.05,-.18,BW+.18,BD+.18)): b(a[0],a[1],HT,a[2],a[3],HT+.95,'wall')
b(-.24,-.24,HT+.95,BW+.24,.1,HT+1.08,'trim'); b(-.24,-.24,HT+.95,.1,BD+.24,HT+1.08,'trim')
for k in range(9): b(15.2+k*.75,.8,HT+2.5,15.35+k*.75,5,HT+2.7,'gpanel')
for xx in (15.2,21.2): b(xx,1,HT,xx+.18,1.18,HT+2.5,'frame')
# ---- foliage meshes
def leaves(pts,nr,size,mat,name):
    vs=[];fs=[]
    for p,n in zip(pts,nr):
        n=Vector(n)+Vector((rnd.gauss(0,.5),rnd.gauss(0,.5),rnd.gauss(0,.5))); n.normalize(); u=n.orthogonal().normalized(); u.rotate(Matrix.Rotation(rnd.uniform(0,6.28),3,n)); w=n.cross(u); s=size*rnd.uniform(.6,1.25); c=Vector(p); k=len(vs)
        vs+= [tuple(c-u*s),tuple(c+w*s*.42+n*s*.1),tuple(c+u*s),tuple(c-w*s*.42+n*s*.1)]; fs.append((k,k+1,k+2,k+3))
    me=bpy.data.meshes.new(name); me.from_pydata(vs,[],fs); me.materials.append(M[mat]); return me
def crown(blobs,dens,size,mat,name):
    P_=[];N_=[]
    for (cx,cy,cz,r) in blobs:
        for _ in range(int(dens*r*r)):
            z=rnd.uniform(-1,1); a=rnd.uniform(0,2*PI); q=math.sqrt(1-z*z); d=(q*math.cos(a),q*math.sin(a),z); rr=r*(rnd.random()**.25)*rnd.uniform(.85,1.08); P_.append((cx+d[0]*rr,cy+d[1]*rr,cz+d[2]*rr*.85)); N_.append(d)
    return leaves(P_,N_,size,mat,name)
bl=[(0,0,5.2,2.2)]+[(1.7*math.cos(a),1.7*math.sin(a),4.3+rnd.uniform(-.4,1.0),rnd.uniform(1.2,1.7)) for a in [k*PI/3.5 for k in range(7)]]+[(0.4,.2,6.6,1.5)]
T1=crown(bl,420,.17,'leaf','T1'); T2=crown([(q[0]*.9,q[1]*.9,q[2]*.95,q[3]*.95) for q in bl[::-1]],420,.17,'leaf2','T2'); SH1=crown([(0,0,.42,.62),(.5,.2,.38,.5),(-.45,-.1,.36,.5)],1500,.085,'leaf','S1')
core=crown([(0,0,5,1.9)],10,.5,'leaf2','c')
tr=lathe([(.26,0),(.17,1.2),(.14,3.6),(.05,5.5)],(0,0,0),'trunk',axis='z',n=14); TR=tr.data; COL.objects.unlink(tr)
def palm_mesh():
    vs=[];fs=[]
    for k in range(20):
        a=2*PI*k/20+rnd.uniform(-.12,.12); el=rnd.uniform(-.15,1.0); L=rnd.uniform(2.5,3.2); d=Vector((math.cos(a),math.sin(a),0)); s=Vector((-math.sin(a),math.cos(a),0)); pt=[]
        for j in range(25): t=j/24; pt.append(d*(L*t*math.cos(el*.8))+Vector((0,0,L*(math.sin(el)*t-(.55+.25*el)*t*t))))
        for j in range(1,24):
            t=j/24; ln=1.0*math.sin(PI*min(1,t*.92+.1))**.7+.1; tg=(pt[j+1]-pt[j-1]).normalized()
            for sg in (-1,1):
                e=pt[j]+(s*sg*.8+tg*.55-Vector((0,0,.45)))*ln; q=len(vs); w=tg*.06; vs+= [tuple(pt[j]-w),tuple(pt[j]+w),tuple(e)]; fs.append((q,q+1,q+2))
    me=bpy.data.meshes.new('palm'); me.from_pydata(vs,[],fs); me.materials.append(M['palm']); return me
PM_=palm_mesh(); pt_=lathe([(.24,0),(.17,.5),(.16,2),(.15,4),(.13,6.2),(.17,6.4)],(0,0,0),'trunk',axis='z',n=14); PT=pt_.data; COL.objects.unlink(pt_)
def inst(me,loc,s=1,rz=None,sz=None):
    o=bpy.data.objects.new('i',me); COL.objects.link(o); o.location=loc; o.scale=(s,s,sz or s); o.rotation_euler=(0,0,rnd.uniform(0,6.28) if rz is None else rz); return o
for (x,y,z,s) in leafspots: b(x-.2,y-.2,z,x+.2,y+.2,z+.32,'wall2'); inst(SH1,(x,y,z+.28),s)
for k in range(16): inst(SH1,(rnd.uniform(14.8,22.3),rnd.uniform(.5,1.2),HT+.55),rnd.uniform(.7,1.1))
for k in range(9): inst(SH1,(rnd.uniform(.6,8.6),rnd.uniform(.5,.9),HT+.6),rnd.uniform(.6,.9))
# ---- place building
D0=92.0; IN=.84   # metres per inch at distance D0
def wx(xin): return (xin-39.25)*IN
ROT=math.radians(30); base=Vector((wx(float(A.get('--bx','32.4'))),0,0))
R_=Matrix.Translation(base)@Matrix.Rotation(ROT,4,'Z')
bpy.context.view_layer.update()
for o in list(COL.objects):
    if o not in B0 and o.data and o.name.split('.')[0]!='x': o.matrix_world=R_@o.matrix_world
def g(x0,y0,x1,y1,z,m):
    me=bpy.data.meshes.new('g'); me.from_pydata([(x0,y0,z),(x1,y0,z),(x1,y1,z),(x0,y1,z)],[],[(0,1,2,3)]); me.materials.append(M[m]); o=bpy.data.objects.new('g',me); COL.objects.link(o); return o
g(-160,-80,160,160,0,'lawn')
x=N('floor'); p=x.pos((1,1,1)); x.l(x.ramp(x.noise(p,.35,4,.6),[(.3,'#0b2a92'),(.7,'#123bb8')]),x.b.inputs['Base Color']); x.set(Roughness=.13,Specular_IOR_Level=.9,Coat_Weight=1.0,Coat_Roughness=.06); x.bump(x.noise(p,1.6,3,.5),.05,.02); M['floor']=x.m
g(-160,-90,160,60,.02,'floor')
# path to entrance
for t in range(26): q=R_@Vector((11.5,-3.4-t*.9,0)); 
def tree(x,y,s,kind=0): inst(TR,(x,y,0),s); inst(T1 if kind==0 else T2,(x,y,0),s)
def palm(x,y,s): inst(PT,(x,y,0),s); inst(PM_,(x,y,6.3*s),s*1.05)
for k in range(38): tree(wx(-6)+k*2.1+rnd.uniform(-.6,.6),rnd.uniform(26,40),rnd.uniform(1.7,2.4),k%2)
for x,y,s in ((wx(3.0),-5,1.25),(wx(10.5),-1,1.0),(wx(66),-4,1.3),(wx(73.5),-7,1.15),(wx(78),2,1.2)): palm(x,y,s)
for k in range(74): inst(SH1,(wx(-3)+k*.98+rnd.uniform(-.3,.3),10+rnd.uniform(-.6,.6),0),rnd.uniform(2.6,3.6))
q=[R_@Vector((x,y,0)) for x,y in ((1,-3.2),(3,-3.2),(5,-3.2),(7,-3.2),(16,-3.2),(18,-3.2),(20,-3.2),(22,-3.2),(-1.6,1),(-1.6,4),(-1.6,7),(-1.6,10))]
for v in q:
    for _ in range(3): inst(SH1,(v.x+rnd.uniform(-.8,.8),v.y+rnd.uniform(-.4,.4),0),rnd.uniform(.8,1.15))
# warm uplights washing the facade + palms
def up(loc,tg,e,c='#ffb84a',sz=1.6):
    l=bpy.data.lights.new('u','AREA'); l.energy=e; l.color=srgb(c)[:3]; l.shape='RECTANGLE'; l.size=sz; l.size_y=.4; o=bpy.data.objects.new('u',l); COL.objects.link(o); o.location=loc; o.rotation_euler=(Vector(tg)-Vector(loc)).to_track_quat('-Z','Y').to_euler()
for x in (2.7,7.5,15.5,20.3): up(R_@Vector((x,-6.2,.4)),R_@Vector((x,-.5,10)),1900)
up(R_@Vector((11.5,-7,.4)),R_@Vector((11.5,-.8,13)),1700,'#ffd58a')
for y in (3,9): up(R_@Vector((-5,y,.4)),R_@Vector((0,y,9)),900)
for x,y in ((wx(3.0),-5),(wx(66),-4),(wx(73.5),-7)): up((x-.8,y-1.6,.3),(x,y,7),420)
# ---- light + camera
wd=bpy.data.worlds.new('w'); SC.world=wd; wd.use_nodes=True; t=wd.node_tree; bg=t.nodes.get('Background') or t.nodes.new('ShaderNodeBackground')
if not t.nodes.get('World Output'): o=t.nodes.new('ShaderNodeOutputWorld'); t.links.new(bg.outputs[0],o.inputs[0])
bg.inputs[0].default_value=srgb('#3566e0'); bg.inputs[1].default_value=.42
l=bpy.data.lights.new('s','SUN'); l.energy=1.05; l.color=srgb('#b9ccff')[:3]; l.angle=math.radians(1.5); o=bpy.data.objects.new('s',l); COL.objects.link(o); o.rotation_euler=Vector((.35,1.0,-.72)).to_track_quat('-Z','Y').to_euler()
FW,FHI=78.5,34.0; HOR=26.6   # horizon inches from frame top
cam=bpy.data.cameras.new('c'); co=bpy.data.objects.new('c',cam); COL.objects.link(co); SC.camera=co; cam.sensor_fit='HORIZONTAL'; cam.sensor_width=36; cam.lens=36*D0/(FW*IN); cam.clip_end=2000
co.location=(0,-D0,2.6); co.rotation_euler=(PI/2,0,0); cam.shift_y=(HOR-FHI/2)/FW
r=SC.render; w=int(A.get('--w','1500')); r.resolution_x=w; r.resolution_y=round(w*FHI/FW); r.film_transparent=True; r.engine='CYCLES'; r.image_settings.file_format='PNG'; r.image_settings.color_mode='RGBA'
c=SC.cycles; c.samples=int(A.get('--spp','12')); c.use_denoising=True; c.denoiser='OPENIMAGEDENOISE'; c.max_bounces=5; c.diffuse_bounces=2; c.glossy_bounces=2; c.transparent_max_bounces=8; c.caustics_reflective=False; c.caustics_refractive=False; c.sample_clamp_indirect=4; c.use_adaptive_sampling=True; c.adaptive_threshold=.03; r.use_persistent_data=True
SC.view_settings.view_transform='Standard'; SC.view_settings.exposure=float(A.get('--exp','.1'))
import time
tiles=A.get('--tiles')
if tiles:
    r.use_border=True; r.use_crop_to_border=True
    for i,q in enumerate(tiles.split(';')):
        x0,x1,y0,y1=map(float,q.split(',')); r.border_min_x,r.border_max_x=x0/FW,x1/FW; r.border_min_y,r.border_max_y=1-y1/FHI,1-y0/FHI; r.filepath=A['--out'].replace('.png',f'_{i}.png'); t0=time.time(); bpy.ops.render.render(write_still=True); print('RENDER',i,round(time.time()-t0),'s',flush=True)
else: r.filepath=A['--out']; t0=time.time(); bpy.ops.render.render(write_still=True); print('RENDER',round(time.time()-t0),'s')
