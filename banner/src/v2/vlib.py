import os,sys,math,random
_src=open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','r3d','scene.py')).read()
exec(_src[:_src.index('# ---------- furniture')])
import numpy as np
def P(n,c,r=.4,m=0,**k): M[n]=plain(n,c,r,m,**k)
P('paint','#07080a',.16,0,Coat_Weight=1.0,Coat_Roughness=.02); P('satin','#121316',.38,0,Coat_Weight=.25); P('rubber','#141416',.75); P('leather','#1a1613',.55,0,Sheen_Weight=.2)
P('alloy','#a9adb4',.3,1.0); P('engine','#2a2c30',.42,.6); P('case','#3a3d42',.33,.85); P('chrome','#f2f3f5',.05,1.0); P('goldline','#e9b83f',.3,.6); P('red','#c20d12',.12,0,Coat_Weight=1.0); P('amber','#ff7a00',.12,0,Coat_Weight=1.0)
P('white','#f2f4f6',.18,0,Coat_Weight=1.0,Coat_Roughness=.03); P('grey','#6d747d',.3,0,Coat_Weight=.6); P('dgrey','#25282d',.35,0,Coat_Weight=.4); P('seat2','#5a1620',.5,0,Sheen_Weight=.2); P('green','#36c23a',.3); P('screen','#0a1626',.05,0,Coat_Weight=1.0)
P('lens','#eef4fa',.03,0,Coat_Weight=1.0)
x=N('led'); x.b.inputs['Base Color'].default_value=(1,1,1,1); x.b.inputs['Emission Color'].default_value=(1,1,1,1); x.set(Emission_Strength=4.0); M['led']=x.m
# all vehicle geometry: x forward, z up, camera on -y side. unit = 100 mm
def obj(vs,fs,mat,smooth=True,sharp=None,bev=0,sub=0,solid=0):
    me=bpy.data.meshes.new('m'); me.from_pydata(vs,[],fs); me.validate(); me.update(); o=bpy.data.objects.new('m',me); COL.objects.link(o); me.materials.append(M[mat])
    bm=bmesh.new(); bm.from_mesh(me); bmesh.ops.recalc_face_normals(bm,faces=bm.faces); bm.to_mesh(me); bm.free()
    if solid: s=o.modifiers.new('t','SOLIDIFY'); s.thickness=solid; s.offset=0
    if bev: b=o.modifiers.new('b','BEVEL'); b.width=bev; b.segments=3; b.limit_method='ANGLE'
    if sub: s=o.modifiers.new('s','SUBSURF'); s.levels=s.render_levels=sub
    if smooth:
        me.shade_smooth()
        if sharp: me.set_sharp_from_angle(angle=math.radians(sharp))
    return o
def catm(pts,n):
    p=np.array(pts,float); m=len(p); out=[]
    for k in range(n+1):
        t=k/n*(m-1); i=min(int(t),m-2); f=t-i; a,b,c,d=p[max(i-1,0)],p[i],p[i+1],p[min(i+2,m-1)]
        out.append(.5*((2*b)+(-a+c)*f+(2*a-5*b+4*c-d)*f*f+(-a+3*b-3*c+d)*f**3))
    return np.array(out)
def tube(pts,r,mat,n=48,seg=16,r1=None,cap=True):
    c=catm(pts,n) if len(pts)>2 else np.array([np.array(pts[0],float)+(np.array(pts[1],float)-np.array(pts[0],float))*i/8 for i in range(9)]); N_=len(c)
    t=np.gradient(c,axis=0); t/=np.linalg.norm(t,axis=1)[:,None]; up=np.array([0,1.,0]) if abs(t[0][1])<.9 else np.array([1.,0,0]); vs=[];fs=[]
    u=np.cross(t[0],up); u/=np.linalg.norm(u)
    for i in range(N_):
        u=u-t[i]*u.dot(t[i]); u/=np.linalg.norm(u); w=np.cross(t[i],u); rr=r if r1 is None else r+(r1-r)*i/(N_-1)
        for k in range(seg): a=2*math.pi*k/seg; vs.append(tuple(c[i]+rr*(u*math.cos(a)+w*math.sin(a))))
    for i in range(N_-1):
        for k in range(seg): fs.append((i*seg+k,i*seg+(k+1)%seg,(i+1)*seg+(k+1)%seg,(i+1)*seg+k))
    if cap: fs+= [tuple(range(seg)),tuple(range((N_-1)*seg,N_*seg))]
    return obj(vs,fs,mat,sharp=50)
def lathe(prof,c,mat,axis='y',n=96,tilt=0,sharp=35,cap=True):
    """prof: [(radius, along)]; axis y or x (x tilted by 'tilt' about y)"""
    vs=[];fs=[];m=len(prof); ct,st=math.cos(tilt),math.sin(tilt)
    for r,h in prof:
        for k in range(n):
            a=2*math.pi*k/n; p,q=r*math.cos(a),r*math.sin(a)
            if axis=='y': vs.append((c[0]+p,c[1]+h,c[2]+q))
            elif axis=='z': vs.append((c[0]+p,c[1]+q,c[2]+h))
            else: vs.append((c[0]+h*ct-q*st,c[1]+p,c[2]+h*st+q*ct))
    for i in range(m-1):
        for k in range(n): fs.append((i*n+k,i*n+(k+1)%n,(i+1)*n+(k+1)%n,(i+1)*n+k))
    if cap and prof[0][0]>1e-4: fs.append(tuple(range(n)))
    if cap and prof[-1][0]>1e-4: fs.append(tuple(range((m-1)*n,m*n)))
    return obj(vs,fs,mat,sharp=sharp)
def se(a,e): c=math.cos(a); return math.copysign(abs(c)**(2/e),c)
class Loft:
    """stations along x: (x, ztop, zbot, halfwidth, exp, widest(0..1 height of max width))"""
    def __init__(s,st,n=64): s.s=catm(st,n)
    def pt(s,i,a,off=0):
        x,zt,zb,hw,e,*r=s.s[i]; yc=r[0] if r else 0; zc=(zt+zb)/2; hz=(zt-zb)/2; return (x,yc+(hw+off)*se(a,e),zc+(hz+off)*se(a-math.pi/2,e))
    def make(s,mat,seg=72,sharp=None,**k):
        vs=[];fs=[];n=len(s.s)
        for i in range(n): vs+=[s.pt(i,2*math.pi*j/seg) for j in range(seg)]
        for i in range(n-1):
            for j in range(seg): fs.append((i*seg+j,i*seg+(j+1)%seg,(i+1)*seg+(j+1)%seg,(i+1)*seg+j))
        fs+=[tuple(range(seg)),tuple(range((n-1)*seg,n*seg))]; s.o=obj(vs,fs,mat,sharp=sharp or 60,**k); return s
    def line(s,path,r,mat):
        """path [(station frac, angle rad)] drawn on surface"""
        pts=[]; q=catm(path,60)
        for f,a in q:
            t=max(0,min(1,f))*(len(s.s)-1); i=min(int(t),len(s.s)-2); g=t-i; A=np.array(s.pt(i,a,.012)); B=np.array(s.pt(i+1,a,.012)); pts.append(tuple(A+(B-A)*g))
        return tube(pts,r,mat,n=90,seg=8)
class LoftZ(Loft):
    """stations along z: (z, xfront, xback, halfwidth, exp)"""
    def pt(s,i,a,off=0):
        z,xf,xb,hw,e=s.s[i][:5]; xc=(xf+xb)/2; hx=(xf-xb)/2; return (xc+(hx+off)*se(a,e),(hw+off)*se(a-math.pi/2,e),z)
def fender(cx,cz,R,a0,a1,hw,depth,mat,n=60,m=18,p=2.6,edge=None):
    vs=[];fs=[]
    for i in range(n+1):
        a=math.radians(a0+(a1-a0)*i/n); tp=min(1,.55+6*min(i/n,1-i/n))
        for j in range(m+1): t=j/m*2-1; r=R-depth*abs(t)**p; vs.append((cx+r*math.cos(a),hw*tp*t,cz+r*math.sin(a)))
    for i in range(n):
        for j in range(m): q=i*(m+1)+j; fs.append((q,q+1,q+m+2,q+m+1))
    obj(vs,fs,mat,solid=.05)
    if edge:
        for t in (-1,1): tube([(cx+(R-depth)*math.cos(math.radians(a0+(a1-a0)*i/12)),hw*t*min(1,.55+6*min(i/12,1-i/12)),cz+(R-depth)*math.sin(math.radians(a0+(a1-a0)*i/12))) for i in range(13)],edge[1],edge[0],n=70,seg=8)
def tyre(cx,cz,R,sec,hw,mat='rubber',tread=True):
    pr=[]; 
    for k in range(25):
        a=math.pi*(k/24); y=-hw*math.cos(a); pr.append((R-sec+sec*math.sin(a)**.62,y))
    lathe([(R-sec-.02,-hw*.7)]+pr+[(R-sec-.02,hw*.7)],(cx,0,cz),mat,n=160,sharp=50,cap=False)
    if tread:
        for k in range(64):
            a=2*math.pi*k/64
            for s in (-1,1):
                f=lambda t,y,r:(cx+r*math.cos(a+t),y,cz+r*math.sin(a+t)); pts=[]
                for q in range(5): y=s*hw*(.12+.17*q); r=R-sec+sec*math.sin(math.acos(max(-1,min(1,-y/hw))))**.62+.004; pts.append(f(.012*q*1.6,y,r))
                tube(pts,.022,'dark',n=8,seg=5)
def bx(x0,y0,z0,x1,y1,z1,mat,bev=.05,seg=3,rot=0,piv=None):
    o=box(x0,y0,z0,x1,y1,z1,mat,bev,seg)
    if rot: px,pz=piv or ((x0+x1)/2,(z0+z1)/2); o.data.transform(Matrix.Translation((px,0,pz))@Matrix.Rotation(rot,4,'Y')@Matrix.Translation((-px,0,-pz)))
    return o
def finish(ctr,yaw,pitch,dist,lens,out,w,h,spp,exp=.3):
    wd=bpy.data.worlds.new('w'); SC.world=wd; wd.use_nodes=True; t=wd.node_tree; bg=t.nodes.get('Background') or t.nodes.new('ShaderNodeBackground')
    if not t.nodes.get('World Output'): o=t.nodes.new('ShaderNodeOutputWorld'); t.links.new(bg.outputs[0],o.inputs[0])
    tc=t.nodes.new('ShaderNodeTexCoord'); sx=t.nodes.new('ShaderNodeSeparateXYZ'); rp=t.nodes.new('ShaderNodeValToRGB'); t.links.new(tc.outputs['Generated'],sx.inputs[0]); mp=t.nodes.new('ShaderNodeMath'); mp.operation='MULTIPLY_ADD'; mp.inputs[1].default_value=.5; mp.inputs[2].default_value=.5; t.links.new(sx.outputs[2],mp.inputs[0]); t.links.new(mp.outputs[0],rp.inputs[0])
    e=rp.color_ramp.elements; e[0].position=0; e[0].color=srgb('#3c5230'); e[1].position=1; e[1].color=srgb('#eaf3ff')
    for p_,c_ in ((.47,'#6f8f4a'),(.5,'#26313a'),(.53,'#c5dcf2'),(.75,'#8db8ea')): q=e.new(p_); q.color=srgb(c_)
    t.links.new(rp.outputs[0],bg.inputs[0]); bg.inputs[1].default_value=.75
    def light(typ,loc,tg,en,col,size=None,sy=None,angle=None):
        l=bpy.data.lights.new('l',typ); l.energy=en; l.color=srgb(col)[:3]
        if size: l.shape='RECTANGLE'; l.size=size; l.size_y=sy or size
        if angle: l.angle=math.radians(angle)
        o=bpy.data.objects.new('l',l); COL.objects.link(o); o.location=loc; o.rotation_euler=(Vector(tg)-Vector(loc)).to_track_quat('-Z','Y').to_euler(); return o
    light('SUN',(-18,-14,34),(ctr[0],0,3),3.0,'#fff2dc',angle=5)
    light('AREA',(ctr[0]-4,-24,26),(ctr[0],0,6),5200,'#ffffff',26,8); light('AREA',(ctr[0]+26,-14,14),(ctr[0],0,6),2600,'#f4f8ff',10,18); light('AREA',(ctr[0],16,20),(ctr[0],0,7),3600,'#fff6e4',24,6)
    bpy.ops.mesh.primitive_plane_add(size=160,location=(ctr[0],0,0)); g=bpy.context.object; g.is_shadow_catcher=True
    cam=bpy.data.cameras.new('c'); co=bpy.data.objects.new('c',cam); COL.objects.link(co); SC.camera=co; cam.lens=lens; cam.sensor_width=36; cam.sensor_fit='HORIZONTAL'; cam.clip_end=1000
    a,b=math.radians(yaw),math.radians(pitch); d=Vector((math.sin(a)*math.cos(b),-math.cos(a)*math.cos(b),math.sin(b))); co.location=Vector(ctr)+d*dist; co.rotation_euler=(-d).to_track_quat('-Z','Y').to_euler()
    r=SC.render; r.resolution_x=w; r.resolution_y=h; r.film_transparent=True; r.engine='CYCLES'; r.image_settings.file_format='PNG'; r.image_settings.color_mode='RGBA'; r.image_settings.color_depth='8'; r.filepath=out
    c=SC.cycles; c.samples=spp; c.use_denoising=True; c.denoiser='OPENIMAGEDENOISE'; c.max_bounces=7; c.diffuse_bounces=2; c.glossy_bounces=5; c.transparent_max_bounces=8; c.caustics_reflective=False; c.caustics_refractive=False; c.sample_clamp_indirect=5; c.use_adaptive_sampling=True; c.adaptive_threshold=.02
    SC.view_settings.view_transform='AgX'
    try: SC.view_settings.look='AgX - Punchy' if '--punchy' in sys.argv else 'AgX - High Contrast'
    except Exception: pass
    SC.view_settings.exposure=exp+float(A.get('--dexp','0'))
    if '--std' in sys.argv: SC.view_settings.look='None'; SC.view_settings.view_transform='Standard'
    if '--crop' in A:
        x0,x1,y0,y1=map(float,A['--crop'].split(',')); r.use_border=True; r.use_crop_to_border=True; r.border_min_x,r.border_max_x,r.border_min_y,r.border_max_y=x0,x1,1-y1,1-y0
    import time; t0=time.time(); bpy.ops.render.render(write_still=True); print('RENDER',out,round(time.time()-t0),'s')
A=dict(zip(sys.argv[1:-1],sys.argv[2:]))
