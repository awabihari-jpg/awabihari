import bpy, bmesh, math, random, sys, json
from mathutils import Vector, noise, Matrix
random.seed(7)
bpy.ops.wm.read_factory_settings(use_empty=True)
SC=bpy.context.scene; COL=SC.collection
H=3.9; W,D=67.0,52.0
# ---------- materials ----------
def srgb(h):
    h=h.lstrip('#'); c=[int(h[i:i+2],16)/255 for i in (0,2,4)]
    return tuple(((v/12.92) if v<=.04045 else ((v+.055)/1.055)**2.4) for v in c)+(1,)
class N:
    def __init__(s,name):
        s.m=bpy.data.materials.new(name); s.m.use_nodes=True; s.t=s.m.node_tree; s.b=s.t.nodes.get('Principled BSDF')
        if s.b is None:
            s.b=s.t.nodes.new('ShaderNodeBsdfPrincipled'); o=s.t.nodes.new('ShaderNodeOutputMaterial'); s.t.links.new(s.b.outputs[0],o.inputs[0])
        s.co=None
    def n(s,typ,**k):
        x=s.t.nodes.new(typ)
        for a,v in k.items(): setattr(x,a,v)
        return x
    def l(s,a,b): s.t.links.new(a,b)
    def pos(s,scale=(1,1,1),rot=(0,0,0)):
        g=s.n('ShaderNodeNewGeometry'); m=s.n('ShaderNodeMapping'); s.l(g.outputs['Position'],m.inputs['Vector'])
        m.inputs['Scale'].default_value=scale; m.inputs['Rotation'].default_value=rot; return m.outputs[0]
    def ramp(s,fac,stops):
        r=s.n('ShaderNodeValToRGB'); s.l(fac,r.inputs[0]); e=r.color_ramp.elements
        while len(e)<len(stops): e.new(.5)
        for q,(p,c) in zip(e,stops): q.position=p; q.color=srgb(c) if isinstance(c,str) else c
        return r.outputs[0]
    def noise(s,vec,scale,detail=4,rough=.5,dist=0):
        x=s.n('ShaderNodeTexNoise'); s.l(vec,x.inputs['Vector']); x.inputs['Scale'].default_value=scale; x.inputs['Detail'].default_value=detail; x.inputs['Roughness'].default_value=rough; x.inputs['Distortion'].default_value=dist; return x.outputs[0]
    def bump(s,h,strength=.2,dist=.02):
        x=s.n('ShaderNodeBump'); s.l(h,x.inputs['Height']); x.inputs['Strength'].default_value=strength; x.inputs['Distance'].default_value=dist; s.l(x.outputs[0],s.b.inputs['Normal'])
    def set(s,**k):
        for a,v in k.items():
            s.b.inputs[a.replace('_',' ')].default_value=v
        return s
def plain(name,c,rough=.5,metal=0,**k):
    x=N(name); x.b.inputs['Base Color'].default_value=srgb(c); x.set(Roughness=rough,Metallic=metal,**k); return x.m
def fabric(name,c1,c2,scale=9,sheen=.4):
    x=N(name); p=x.pos(); f=x.noise(p,scale,6,.65); x.l(x.ramp(f,[(.3,c1),(.7,c2)]),x.b.inputs['Base Color'])
    x.set(Roughness=.92,Sheen_Weight=sheen); x.bump(x.noise(p,42,3,.7),.35,.03); return x.m
def wood(name,c1,c2,c3,along='x',rough=.38,plank=None,coat=.15):
    x=N(name); sc=(1.2,14,14) if along=='x' else ((14,1.2,14) if along=='y' else (14,14,1.2))
    p=x.pos(sc); f=x.noise(p,.55,8,.62,1.1); col=x.ramp(f,[(.25,c1),(.5,c2),(.78,c3)])
    if plank:
        q=x.pos((1,1,1),(0,0,0 if along=='x' else math.pi/2)); br=x.n('ShaderNodeTexBrick'); x.l(q,br.inputs['Vector'])
        br.inputs['Scale'].default_value=1; br.inputs['Brick Width'].default_value=4.2; br.inputs['Row Height'].default_value=plank; br.inputs['Mortar Size'].default_value=.012
        br.inputs['Color1'].default_value=(.72,.72,.72,1); br.inputs['Color2'].default_value=(1.08,1.04,1,1); br.inputs['Mortar'].default_value=(.22,.18,.15,1)
        mx=x.n('ShaderNodeMix',data_type='RGBA',blend_type='MULTIPLY'); mx.inputs[0].default_value=1; x.l(col,mx.inputs[6]); x.l(br.outputs[0],mx.inputs[7]); col=mx.outputs[2]
    x.l(col,x.b.inputs['Base Color']); x.set(Roughness=rough,Coat_Weight=coat,Coat_Roughness=.2); x.bump(f,.08,.02); return x.m
def marble(name,base,mid,vein,tile=None,grout='#b9ad98',rough=.12,scale=.16):
    x=N(name); p=x.pos(); f=x.noise(p,scale,9,.6,2.2); s=x.n('ShaderNodeMath',operation='SUBTRACT'); x.l(f,s.inputs[0]); s.inputs[1].default_value=.5
    a=x.n('ShaderNodeMath',operation='ABSOLUTE'); x.l(s.outputs[0],a.inputs[0]); col=x.ramp(a.outputs[0],[(0,vein),(.018,mid),(.09,base)])
    if tile:
        br=x.n('ShaderNodeTexBrick',offset=0.0); x.l(p,br.inputs['Vector']); br.inputs['Scale'].default_value=1
        br.inputs['Brick Width'].default_value=tile; br.inputs['Row Height'].default_value=tile; br.inputs['Mortar Size'].default_value=.014
        br.inputs['Color1'].default_value=(.97,.97,.97,1); br.inputs['Color2'].default_value=(1.02,1.02,1.02,1); br.inputs['Mortar'].default_value=srgb(grout)
        mx=x.n('ShaderNodeMix',data_type='RGBA',blend_type='MULTIPLY'); mx.inputs[0].default_value=1; x.l(col,mx.inputs[6]); x.l(br.outputs[0],mx.inputs[7]); col=mx.outputs[2]
    x.l(col,x.b.inputs['Base Color']); x.set(Roughness=rough,Coat_Weight=.35,Coat_Roughness=.05); return x.m
M=dict(
 wall=plain('wall','#efe6d6',.7), ext=plain('ext','#e9dcc3',.65), cap=plain('cap','#e9bd57',.34,1.0), gold=plain('gold','#e0ad45',.22,1.0),
 slab=plain('slab','#c08a2c',.3,1.0), steel=plain('steel','#8f99a8',.3,1.0), dark=plain('dark','#1a1c22',.3), chrome=plain('chrome','#e6e8ec',.08,1.0),
 oak=wood('oak','#8a5a30','#b07a45','#cb9860','x',.33,.62), oaky=wood('oaky','#8a5a30','#b07a45','#cb9860','y',.33,.62),
 walnut=wood('walnut','#3a2213','#5b3820','#7a5030','z',.35), walnutx=wood('walnutx','#432716','#663f24','#875a37','x',.3), 
 tile=marble('tile','#f1e6d2','#eadcc3','#d9c6a2',2.6), lobby=marble('lobby','#e9dcc4','#dcc8a2','#c09a58',2.6), bath=marble('bath','#dfe5ea','#c3ccd6','#8d9aab',1.0,'#8e98a4',.18,.3),
 kit=marble('kit','#eee7da','#ddd2be','#bfae91',1.6), counter=marble('counter','#1f2127','#2b2d35','#6d6350',None,rough=.08,scale=.35), top=marble('top','#f6f1e8','#e9e0d0','#c7ae7f',None,rough=.08,scale=.22),
 deck=wood('deck','#7b4a28','#9c6336','#b97f4c','x',.5,.45,0),
 cream=fabric('cream','#cdbb9d','#e2d3ba'), white=fabric('white','#f1ede6','#fdfbf7',7,.2), navy=fabric('navy','#122a66','#20408c'), goldf=fabric('goldf','#c08a26','#dfb050'),
 taupe=fabric('taupe','#8d7a64','#ab9780'), rug=fabric('rug','#d7c6a6','#efe4ce',3), rugb=fabric('rugb','#1b3473','#2a4a96',3),
 cab=plain('cab','#17306f',.28,Coat_Weight=.6), cabl=plain('cabl','#f0e8d8',.3,Coat_Weight=.4), ceramic=plain('ceramic','#fbfbf9',.1,Coat_Weight=.8),
 leaf=plain('leaf','#2f6b34',.5), leaf2=plain('leaf2','#4a8a3f',.5), pot=plain('pot','#efe7d8',.4), soil=plain('soil','#35241a',.9), black=plain('black','#0e0f12',.12,Coat_Weight=.6))
g=N('glass'); g.b.inputs['Base Color'].default_value=srgb('#d8ecf4'); g.set(Roughness=.02,Transmission_Weight=1,IOR=1.08,Alpha=.38); M['glass']=g.m
e=N('lamp'); e.b.inputs['Base Color'].default_value=srgb('#fff0d0'); e.b.inputs['Emission Color'].default_value=srgb('#ffd9a0'); e.set(Emission_Strength=3.0); M['lamp']=e.m
# ---------- mesh helpers ----------
def add(me,mat,bev=0,seg=2,smooth=False,sub=0):
    o=bpy.data.objects.new(me.name,me); COL.objects.link(o); me.materials.append(M[mat])
    if smooth: me.shade_smooth()
    if bev:
        b=o.modifiers.new('b','BEVEL'); b.width=bev; b.segments=seg; b.limit_method='ANGLE'; b.harden_normals=False
        me.shade_smooth()
        if hasattr(me,'set_sharp_from_angle'): me.set_sharp_from_angle(angle=math.radians(40))
    if sub: s=o.modifiers.new('s','SUBSURF'); s.levels=s.render_levels=sub
    return o
def box(x0,y0,z0,x1,y1,z1,mat,bev=.02,seg=2):
    x0,x1=sorted((x0,x1)); y0,y1=sorted((y0,y1)); z0,z1=sorted((z0,z1))
    v=[(x,y,z) for z in (z0,z1) for y in (y0,y1) for x in (x0,x1)]
    f=[(0,2,3,1),(4,5,7,6),(0,1,5,4),(1,3,7,5),(3,2,6,7),(2,0,4,6)]
    me=bpy.data.meshes.new('box'); me.from_pydata(v,[],f); me.update(); m=min(x1-x0,y1-y0,z1-z0)
    return add(me,mat,min(bev,m*.48) if bev else 0,seg)
def cyl(x,y,z0,z1,r,mat,r2=None,n=32,bev=.01):
    bm=bmesh.new(); bmesh.ops.create_cone(bm,cap_ends=True,segments=n,radius1=r,radius2=r if r2 is None else r2,depth=z1-z0)
    me=bpy.data.meshes.new('cyl'); bm.to_mesh(me); bm.free(); me.transform(Matrix.Translation((x,y,(z0+z1)/2))); return add(me,mat,bev,2)
def ell(x,y,z,rx,ry,rz,mat):
    bm=bmesh.new(); bmesh.ops.create_uvsphere(bm,u_segments=28,v_segments=18,radius=1); me=bpy.data.meshes.new('e'); bm.to_mesh(me); bm.free()
    me.transform(Matrix.Translation((x,y,z))@Matrix.Diagonal((rx,ry,rz,1))); return add(me,mat,smooth=True)
def grid(fn,nu,nv,mat,smooth=True):
    v=[fn(i/nu,j/nv) for j in range(nv+1) for i in range(nu+1)]
    f=[(j*(nu+1)+i,j*(nu+1)+i+1,(j+1)*(nu+1)+i+1,(j+1)*(nu+1)+i) for j in range(nv) for i in range(nu)]
    me=bpy.data.meshes.new('g'); me.from_pydata(v,[],f); me.update(); return add(me,mat,smooth=smooth)
class Fr:
    """local frame: origin (ox,oy), 'u' along width, 'v' = depth away from back wall. face: direction the front looks."""
    def __init__(s,ox,oy,face): s.o=(ox,oy); s.f={'S':((1,0),(0,-1)),'W':((0,1),(-1,0)),'N':((1,0),(0,1)),'E':((0,1),(1,0))}[face]; s.face=face
    def p(s,u,v): (a,b),(c,d)=s.f; return s.o[0]+u*a+v*c,s.o[1]+u*b+v*d
    def box(s,u0,v0,z0,u1,v1,z1,mat,bev=.02,seg=2): a=s.p(u0,v0); b=s.p(u1,v1); return box(a[0],a[1],z0,b[0],b[1],z1,mat,bev,seg)
    def cyl(s,u,v,z0,z1,r,mat,**k): x,y=s.p(u,v); return cyl(x,y,z0,z1,r,mat,**k)
def pillow(fr,u,v,z,w,d,t,mat,tilt=0,rot=0):
    seed=random.random()*50
    def fn(sgn):
        def f(a,b):
            U,V=a*2-1,b*2-1; pin=1-.07*(U*U*V*V)
            h=max(0,(1-abs(U)**2.6)*(1-abs(V)**2.6))**.42*t/2*sgn
            h+=.018*noise.noise((U*2.2+seed,V*2.2,sgn))*(1-max(abs(U),abs(V))**4)
            pu,pv=U*w/2*(1.0-.05*(1-V*V)),V*d/2*(1.0-.05*(1-U*U))
            c,s_=math.cos(rot),math.sin(rot); pu,pv=pu*c-pv*s_,pu*s_+pv*c
            ct,st=math.cos(tilt),math.sin(tilt); vv=pv*ct+h*st; zz=-pv*st+h*ct
            x,y=fr.p(u+pu,v+vv); return (x,y,z+zz)
        return f
    grid(fn(1),20,20,mat); grid(fn(-1),20,20,mat)
def cloth(fr,u0,u1,v0,v1,ztop,drop,mat,over=.75,seed=0,sides=(1,1,0,1),amp=.05,n=46,thick=.0):
    """draped cloth over top rect; sides: u0,u1,v0,v1 overhang"""
    a0=u0-(over if sides[0] else 0); a1=u1+(over if sides[1] else 0); b0=v0-(over if sides[2] else 0); b1=v1+(over if sides[3] else 0)
    def f(a,b):
        U=a0+(a1-a0)*a; V=b0+(b1-b0)*b
        du=max(u0-U,U-u1,0); dv=max(v0-V,V-v1,0); d=math.hypot(du,dv) if du and dv else max(du,dv)
        r=.16; k=min(d/r,1.0)
        z=ztop-(r*(1-math.cos(k*math.pi/2))) - max(0,d-r)
        out=r*math.sin(k*math.pi/2)*.75
        cu=min(max(U,u0),u1); cv=min(max(V,v0),v1); su=(-1 if U<u0 else 1 if U>u1 else 0); sv=(-1 if V<v0 else 1 if V>v1 else 0)
        wav=.05*math.sin((cu*4.2 if sv else cv*4.2)+seed)*min(1,max(0,d-r)/.4)
        nz=amp*noise.noise((U*.9+seed,V*.9,seed))+amp*.5*noise.noise((U*2.3+seed,V*1.7,seed+3))
        x,y=fr.p(cu+su*(out+wav),cv+sv*(out+wav)); return (x,y,max(ztop-drop,z)+nz*(1 if d<r else .3)+.03)
    grid(f,n,n,mat)
# ---------- furniture ----------
def bed(fr,w=5.2,l=6.5,accent='navy'):
    fr.box(-.15,0,0.15,w+.15,.42,3.3,'taupe',.12,4)
    k=6
    for i in range(k): fr.box(-.1+(w+.2)*i/k+.02,.36,1.0,-.1+(w+.2)*(i+1)/k-.02,.56,3.2,'taupe',.09,4)
    fr.box(0,.3,.3,w,l,.95,'walnutx',.06,3); fr.box(.25,.6,0,w-.25,l-.3,.3,'dark',0)
    fr.box(.08,.5,.95,w-.08,l-.08,1.78,'white',.22,5)
    cloth(fr,.08,w-.08,2.5,l-.08,1.82,.85,'white',.72,random.random()*20,(1,1,0,1),.09)
    fr.box(-.02,2.35,1.80,w+.02,2.95,1.98,'cream',.08,3)
    cloth(fr,.0,w-.0,4.55,5.95,2.0,.86,accent,.7,random.random()*20,(1,1,0,0),.05)
    for c in (w*.27,w*.73):
        pillow(fr,c,1.2,2.25,2.15,1.45,.62,'white',-.62); pillow(fr,c,1.72,2.24,1.75,1.25,.52,'cream',-.55)
    pillow(fr,w*.5,2.15,2.22,1.25,.85,.42,accent,-.6)
def nightstand(fr,u):
    fr.box(u,.05,.25,u+1.25,1.25,1.55,'walnut',.04); fr.box(u+.06,1.25,.95,u+1.19,1.29,1.45,'walnutx',.02); fr.box(u+.45,1.29,1.17,u+.8,1.33,1.22,'gold',.01)
    fr.cyl(u+.62,.6,1.55,1.62,.2,'gold'); fr.cyl(u+.62,.6,1.6,2.2,.035,'gold'); fr.cyl(u+.62,.6,2.15,2.75,.36,'lamp',r2=.26)
def wardrobe(fr,w=5.8,h=5.0,d=1.95):
    fr.box(0,.0,0,w,d-.08,h,'walnut',.03); fr.box(-.04,-.0,h,w+.04,d+.05,h+.12,'walnutx',.03); fr.box(-.05,d+.02,h+.01,w+.05,d+.07,h+.11,'gold',.01)
    n=4
    for i in range(n):
        a=w*i/n; b=w*(i+1)/n; mat='cabl' if i in (0,3) else 'walnut'
        fr.box(a+.03,d-.08,.25,b-.03,d+.03,h-.06,mat,.025); hx=b-.17 if i%2==0 else a+.17
        fr.box(hx-.035,d+.03,h*.36,hx+.035,d+.11,h*.66,'gold',.02)
    fr.box(.05,.0,0,w-.05,d-.02,.25,'dark',0)
def sofa(fr,w=7.0):
    dp=3.0
    fr.box(.05,.1,.35,w-.05,dp-.05,1.0,'cream',.12,4); fr.box(.03,.0,.37,w-.03,.75,2.65,'cream',.22,5)
    for a in (0,w-.7): fr.box(a,.05,.35,a+.7,dp,1.95,'cream',.2,5)
    n=3; iw=(w-1.4)/n
    for i in range(n):
        a=.7+iw*i; fr.box(a+.02,.7,.98,a+iw-.02,dp+.04,1.52,'cream',.17,5)
        pillow(fr,a+iw/2,.98,2.05,iw*.96,1.35,.72,'cream',-1.15)
    for u,m in ((1.35,'navy'),(w-1.35,'navy'),(w-2.25,'goldf')): pillow(fr,u,1.45,2.0,1.25,1.2,.5,m,-1.0,random.uniform(-.12,.12))
    for u in (.35,w-.35):
        for v in (.3,dp-.3): fr.cyl(u,v,0,.36,.07,'gold')
def coffee(fr,u,v,r=1.15):
    fr.cyl(u,v,1.12,1.24,r,'counter',bev=.03,n=64); fr.cyl(u,v,.05,1.12,.12,'gold'); fr.cyl(u,v,0,.07,.7,'gold',n=48)
def rug(x0,y0,x1,y1,m='rug',b='rugb'):
    box(x0,y0,.0,x1,y1,.07,b,.03); box(x0+.35,y0+.35,.03,x1-.35,y1-.35,.09,m,.02)
def chair(cx,cy,face):
    fr=Fr(cx,cy,face)
    for u in (-.62,.62):
        for v in (-.6,.6): fr.box(u-.05,v-.05,0,u+.05,v+.05,1.4,'gold',.02)
    fr.box(-.78,-.75,1.35,.78,.78,1.72,'navy',.14,4); fr.box(-.76,-.85,1.6,.76,-.58,3.15,'navy',.13,4)
def dining(cx,cy,ax='x'):
    L,B=5.4,3.2
    a,b=(L/2,B/2) if ax=='x' else (B/2,L/2)
    rug(cx-a-1.6,cy-b-1.6,cx+a+1.6,cy+b+1.6,'cream','goldf')
    box(cx-a,cy-b,2.38,cx+a,cy+b,2.56,'top',.05,3); box(cx-a+.05,cy-b+.05,2.28,cx+a-.05,cy+b-.05,2.39,'gold',.02)
    for s in (-1,1):
        if ax=='x': box(cx+s*a*.55-.12,cy-b*.55,0,cx+s*a*.55+.12,cy+b*.55,2.3,'walnut',.03)
        else: box(cx-a*.55,cy+s*b*.55-.12,0,cx+a*.55,cy+s*b*.55+.12,2.3,'walnut',.03)
    if ax=='x':
        for u in (-1.35,1.35): chair(cx+u,cy-b-.55,'N'); chair(cx+u,cy+b+.55,'S')
    else:
        for u in (-1.35,1.35): chair(cx-a-.55,cy+u,'E'); chair(cx+a+.55,cy+u,'W')
    cyl(cx,cy,2.56,2.95,.2,'ceramic',r2=.13); plantleaves(cx,cy,2.9,.5,14)
def plantleaves(x,y,z,r,n):
    vs=[];fs=[]
    for i in range(n):
        a=random.random()*6.283; el=random.uniform(.35,1.35); L=r*random.uniform(.8,1.5); w=L*.2; k=6; b0=len(vs)
        for j in range(k+1):
            t=j/k; rad=L*t*math.cos(el)*(1+.25*t); zz=L*t*math.sin(el)-.45*L*t*t; ww=w*math.sin(math.pi*min(1,t*.93+.07))
            for s in (-1,1): vs.append((x+math.cos(a)*rad-math.sin(a)*ww*s,y+math.sin(a)*rad+math.cos(a)*ww*s,z+zz))
        for j in range(k): q=b0+2*j; fs.append((q,q+1,q+3,q+2))
    me=bpy.data.meshes.new('leaf'); me.from_pydata(vs,[],fs); me.update(); add(me,random.choice(['leaf','leaf2']),smooth=True)
def plant(x,y,s=1.0):
    cyl(x,y,0.02,.95*s,.36*s,'pot',r2=.5*s,bev=.03); cyl(x,y,.9*s,.96*s,.45*s,'soil'); plantleaves(x,y,.9*s,1.15*s,34)
def kitchen_run(fr,w,sink=None,hob=None,ends=(0,0)):
    d=2.0
    fr.box(0,0,.3,w,d-.1,2.75,'cab',.02); fr.box(.05,0,0,w-.05,d-.3,.3,'dark',0); fr.box(-.02,0,2.75,w+.02,d+.06,2.9,'counter',.025)
    n=max(2,round(w/1.5))
    for i in range(n):
        a=w*i/n; b=w*(i+1)/n; fr.box(a+.02,d-.1,.33,b-.02,d-.02,2.7,'cab',.02); fr.box(a+.12,d-.02,2.42,b-.12,d+.05,2.49,'gold',.015)
    if sink is not None:
        fr.box(sink-.75,.4,2.9,sink+.75,1.65,2.915,'chrome',.005); fr.box(sink-.66,.49,2.55,sink+.66,1.56,2.918,'steel',.01); fr.box(sink-.6,.55,2.917,sink+.6,1.5,2.921,'dark',.0)
        fr.cyl(sink,.28,2.9,3.55,.05,'gold'); fr.box(sink-.045,.28,3.5,sink+.045,.85,3.58,'gold',.03)
    if hob is not None:
        fr.box(hob-1.05,.35,2.9,hob+1.05,1.7,2.96,'black',.02)
        for u in (-.55,.55):
            fr.cyl(hob+u,1.0,2.96,3.0,.33,'steel',n=40); fr.cyl(hob+u,1.0,3.0,3.05,.16,'dark'); 
            for t in range(4):
                an=t*math.pi/2+.78; x,y=fr.p(hob+u+.24*math.cos(an),1.0+.24*math.sin(an)); box(x-.03,y-.03,2.98,x+.03,y+.03,3.09,'dark',.01)
def bathroom(x0,y0,x1,y1,ext):
    """ext 'W' or 'E' = outside wall side; fixtures on north wall facing south"""
    s=1 if ext=='W' else -1; X=lambda t:(x0+t if ext=='W' else x1-t)
    fr=Fr(0,y1-.22,'S')
    a,b=sorted((X(.45),X(3.1)))
    box(a,y0+.3,0,b,y1-.25,.1,'ceramic',.03); box(X(3.1)-.03,y0+.3,.1,X(3.1)+.03,y1-1.7,3.6,'glass',0); box(X(3.1)-.05,y0+.3,3.6,X(3.1)+.05,y1-1.7,3.68,'gold',.01)
    cyl(X(1.2),y1-.45,2.0,3.9,.04,'chrome'); cyl(X(1.2),y1-.85,3.82,3.88,.34,'chrome'); box(X(1.2)-.03,y1-.85,3.86,X(1.2)+.03,y1-.4,3.92,'chrome',.01)
    c=X(4.3); box(c-.62,y1-.95,1.2,c+.62,y1-.25,2.55,'ceramic',.1,4); 
    ell(c,y1-1.75,1.05,.62,.92,.42,'ceramic'); box(c-.36,y1-2.0,0,c+.36,y1-.6,1.0,'ceramic',.14,4); ell(c,y1-1.75,1.38,.62,.9,.1,'ceramic')
    a,b=sorted((X(5.5),X(7.75))); box(a,y1-1.85,.7,b,y1-.25,2.35,'walnut',.03); box(a-.03,y1-1.9,2.35,b+.03,y1-.22,2.48,'counter',.02)
    ell((a+b)/2,y1-1.05,2.66,.68,.5,.2,'ceramic'); ell((a+b)/2,y1-1.05,2.8,.55,.38,.08,'bath'); cyl((a+b)/2,y1-.42,2.48,3.15,.045,'gold'); box((a+b)/2-.04,y1-.85,3.08,(a+b)/2+.04,y1-.4,3.15,'gold',.02)
# ---------- shell ----------
for x0,y0,x1,y1 in ((0,0,28,D),(39,0,W,D),(27,8,40,44)):
    k=.0 if x0!=27 else .01
    box(x0-.75,y0-.75+k,-1.5+k,x1+.75,y1+.75-k,-.62-k,'slab',.1,4); box(x0-.85,y0-.85+k,-.62+k,x1+.85,y1+.85-k,-.42-k,'gold',.05,3); box(x0-.7,y0-.7+k,-.42+k,x1+.7,y1+.7-k,-.02-k,'ext',.04,2)
def wx(fl,x): return W-x if fl[0] else x
def wy(fl,y): return D-y if fl[1] else y
_k=[0]
def wall(fl,x0,y0,x1,y1,t,ops=(),mat='wall',h=H):
    """axis-aligned wall, centreline local coords; ops: (a,b,kind) along axis from start in local coordinate values"""
    hor=abs(y1-y0)<1e-6; _k[0]+=1; q_=(_k[0]*7)%23; h=h-q_*.0016; t=t-q_*.0022
    def seg(a,b,z0,z1,m,tt=t,bev=0.0,cap=False):
        if b-a<1e-3: return
        if hor: q=(wx(fl,a),wy(fl,y0-tt/2),wx(fl,b),wy(fl,y0+tt/2))
        else: q=(wx(fl,x0-tt/2),wy(fl,a),wx(fl,x0+tt/2),wy(fl,b))
        box(q[0],q[1],z0,q[2],q[3],z1,m,bev)
        if cap: box(min(q[0],q[2])-.0,min(q[1],q[3])-.0,z1,max(q[0],q[2])+.0,max(q[1],q[3])+.0,z1+.09,'cap',.0)
    s,e=(x0,x1) if hor else (y0,y1); s-=t/2-.004; e+=t/2-.004; cur=s
    for a,b,k in sorted(ops):
        seg(cur,a,0,h,mat,cap=True)
        if k=='win':
            sill=1.9; seg(a,b,0,sill,mat); seg(a-.02,b+.02,sill,sill+.1,'cabl',t+.22,.02)
            seg(a,b,sill+.1,h,'glass',.06); seg(a,b,h,h+.09,'cap',t*.5)
            mid=(a+b)/2
            for q in (a+.05,mid,b-.05): seg(q-.05,q+.05,sill+.1,h,'dark',.16)
            seg(a,b,sill+.1,sill+.2,'dark',.16)
        elif k=='slide':
            seg(a,b,0,h,'glass',.05); seg(a,b,h,h+.09,'cap',t*.5); seg(a,b,0,.1,'dark',.3)
            for q in (a+.06,a+(b-a)/3,a+2*(b-a)/3,b-.06): seg(q-.06,q+.06,.0,h,'dark',.18)
        elif k[0]=='d':  # door: d,hinge(0/1),swing(+/-1)
            hz=int(k[1]); sw=1 if k[2]=='+' else -1; L=b-a-.1
            for q in (a+.06,b-.06): seg(q-.07,q+.07,0,h,'walnut',t+.1)
            hx=a+.12 if hz==0 else b-.12; 
            if hor: p=(wx(fl,hx-.06),wy(fl,y0),wx(fl,hx+.06),wy(fl,y0+sw*L))
            else: p=(wx(fl,x0),wy(fl,hx-.06),wx(fl,x0+sw*L),wy(fl,hx+.06))
            box(p[0],p[1],.05,p[2],p[3],h-.05,'walnutx',.02)
        cur=b
    seg(cur,e,0,h,mat,cap=True)
TE,TI=.72,.42
def floor(fl,x0,y0,x1,y1,m,z=0): box(wx(fl,x0),wy(fl,y0),-.03,wx(fl,x1),wy(fl,y1),z,m,0)
def flat(fl,noNwin=False):
    floor(fl,0,0,11,11,'oak'); floor(fl,0,16,11,26,'oak'); floor(fl,0,11,8.5,16,'bath'); floor(fl,8.5,11,11,16,'tile'); floor(fl,11,0,18,8.5,'kit')
    floor(fl,11,8.5,28,26,'tile'); floor(fl,18,4.5,28,8.5,'tile'); floor(fl,18,0,28,4.5,'deck')
    wall(fl,0,0,0,26,TE,[(3,8,'win'),(12.4,14.8,'win'),(18.6,23.6,'win')],'ext')
    wall(fl,0,0,18,0,TE,([] if noNwin else [(3,8,'win')])+[(12.3,16.7,'win')],'ext')
    wall(fl,18,0,18,4.5,TE,[],'ext'); wall(fl,18,4.5,28,4.5,TI,[(19,27.2,'slide')],'ext')
    wall(fl,28,4.5,28,26,TE,[(19.2,22,'d1-')],'wall'); 
    # balcony rail
    r=lambda a,b,c,d,z0,z1,m,bv=0: box(wx(fl,a),wy(fl,b),z0,wx(fl,c),wy(fl,d),z1,m,bv)
    r(18.4,-.3,28.3,.2,0,.45,'ext'); r(18.4,-.08,28,-.02,.45,3.0,'glass'); r(18.4,-.17,28.1,.07,3.0,3.12,'gold',.03)
    r(27.95,-.3,28.35,4.3,0,.45,'ext'); r(28.12,0,28.18,4.3,.45,3.0,'glass'); r(28.03,-.17,28.27,4.3,3.0,3.12,'gold',.03)
    r(27.85,-.35,28.4,.2,0,H,'ext'); r(27.85,-.35,28.4,.2,H,H+.09,'cap')
    wall(fl,11,0,11,11,TI); wall(fl,0,11,11,11,TI,[(8.4,10.6,'d0-')]); wall(fl,0,16,11,16,TI,[(8.4,10.6,'d0+')])
    wall(fl,8.5,11,8.5,16,TI,[(12.4,14.4,'d0+')]); wall(fl,11,16,11,26,TI); wall(fl,18,4.5,18,8.5,TI); wall(fl,16.6,8.5,18,8.5,TI); wall(fl,11,8.5,12,8.5,TI)
SWf,SEf,NWf,NEf=(0,0),(1,0),(0,1),(1,1)
flat(SWf); flat(SEf); flat(NWf); flat(NEf,True)
wall((0,0),0,26,28,26,TI); wall((0,0),39,26,67,26,TI)
# core
floor((0,0),28,8,39,44,'lobby')
wall((0,0),28,8,39,8,TE,[(30.5,36.5,'win')],'ext'); wall((0,0),28,44,39,44,TE,[],'ext')
nst=9
for i in range(nst):
    y=17.2-i*.72; box(28.45,y-.72,0,33.2,y,.26*(i+1),'lobby',.02); box(28.45,y-.05,.26*(i+1)-.01,33.2,y+.02,.26*(i+1)+.012,'gold',0)
yl=17.2-nst*.72; box(28.45,8.4,0,38.55,yl,2.34+.1,'lobby',.02)
for i in range(6):
    y=yl+i*.72; box(33.8,y,0,38.55,y+.72,2.44+.24*(i+1),'lobby',.02); box(33.8,y-.02,2.44+.24*(i+1)-.01,38.55,y+.05,2.44+.24*(i+1)+.012,'gold',0)
box(33.42,yl-.1,0,33.58,17.2,3.9,'glass',0); box(33.38,yl-.1,3.9,33.62,17.2,4.0,'gold',.03)
# lifts
for x0 in (28.65,33.95):
    x1=x0+4.4; y0,y1=36.2,43.4
    box(x0-.25,y0-.0,0,x0,y1,H,'wall',0); box(x1,y0,0,x1+.25,y1,H,'wall',0); box(x0-.25,y1,0,x1+.25,y1+.25,H,'wall',0)
    box(x0-.25,y0,H,x0,y1,H+.09,'cap',0); box(x1,y0,H,x1+.25,y1,H+.09,'cap',0); box(x0-.25,y1,H,x1+.25,y1+.25,H+.09,'cap',0)
    box(x0+.02,y0+.14,.02,x1-.02,y1-.02,.12,'top',.02); box(x0+.9,y0+1.4,.1,x1-.9,y1-1.1,.15,'goldf',.02); box(x0+1.05,y0+1.55,.1,x1-1.05,y1-1.25,.17,'cream',.02);
    box(x0+.2,y1-.5,.13,x1-.2,y1-.36,H-.2,'cabl',.02); box(x0+.2,y0+.7,.13,x0+.32,y1-.52,H-.2,'cabl',.02); box(x1-.32,y0+.7,.13,x1-.2,y1-.52,H-.2,'cabl',.02)
    box(x1-.4,y0+2,2.6,x1-.33,y1-.7,2.7,'gold',.02); box(x0+.35,y0+1.0,H-.3,x1-.35,y0+1.12,H-.22,'lamp',.01)
    box(x0+.32,y1-.62,2.6,x1-.32,y1-.55,2.7,'gold',.02)
    m=(x0+x1)/2
    box(x0,y0-.12,0,x0+.55,y0+.25,H,'gold',.02); box(x1-.55,y0-.12,0,x1,y0+.25,H,'gold',.02)
    box(x0+.55,y0+.02,.03,m-.02,y0+.12,H-.05,'steel',.01); box(m+.02,y0+.02,.03,x1-.55,y0+.12,H-.05,'steel',.01)
box(33.32,36.05,1.9,33.68,36.2,2.9,'dark',.02); box(33.4,35.95,2.5,33.6,36.02,2.65,'lamp',.01); box(33.4,35.95,2.15,33.6,36.02,2.3,'lamp',.01)
box(33.27,36.22,0,33.73,43.38,H-.01,'wall',0); box(33.27,36.22,H-.01,33.73,43.38,H+.08,'cap',0)
rug(30.5,24,36.5,29,'rugb','goldf'); plant(29.3,27.6,1.0); plant(37.7,24.4,1.0)
# furniture ---------------------------------------------------
def R(x,y): return Fr(x,y,'S')
def bedN(x,y,ns=True): f=Fr(x,y,'S'); bed(f); (nightstand(f,-1.42) if ns else None)       # head on north wall
def bedE(x,y,ns=1): f=Fr(x,y,'W'); bed(f); (nightstand(f,5.35 if ns>0 else -1.42) if ns else None)
bedN(1.95,10.75); wardrobe(Fr(10.78,.8,'W'),5.8)
bedN(1.95,25.75); wardrobe(Fr(10.78,19.4,'W'),5.9)
bedE(66.6,.95); wardrobe(Fr(60.4,10.78,'S'),5.9)
bedE(66.6,16.9,0); wardrobe(Fr(60.2,25.78,'S'),5.9)
bedN(1.95,51.6); wardrobe(Fr(10.78,45.4,'W'),5.9)
bedN(1.95,35.75); wardrobe(Fr(10.78,26.7,'W'),5.8)
bedE(66.6,42.3,0); wardrobe(Fr(60.3,51.6,'S'),5.9)
bedE(66.6,26.8,0); wardrobe(Fr(60.2,35.78,'S'),5.9)
bathroom(0.36,11.2,8.3,15.8,'W'); bathroom(58.7,11.2,66.64,15.8,'E'); bathroom(0.36,36.2,8.3,40.8,'W'); bathroom(58.7,36.2,66.64,40.8,'E')
# kitchens
for x0,x1 in ((11.2,17.8),(49.2,55.8)):
    kitchen_run(Fr(x1,.38,'W'),7.0,None,4.6); kitchen_run(Fr(x0,.38,'N'),4.5,2.3,None)
for x0,x1 in ((11.2,17.8),(49.2,55.8)):
    kitchen_run(Fr(x0,51.62,'S'),6.6,3.3,None); kitchen_run(Fr(x1,44.4,'W'),5.2,None,2.4)
# living
rug(19.4,6.0,25.6,14.6); sofa(Fr(27.6,6.8,'W')); coffee(Fr(27.6,6.8,'W'),3.5,5.2)
rug(40.2,5.6,48.4,11.9); sofa(Fr(40.8,14.6,'S')); coffee(Fr(40.8,14.6,'S'),3.5,5.3)
rug(19.4,37.6,25.6,46.0); sofa(Fr(27.6,38.3,'W')); coffee(Fr(27.6,38.3,'W'),3.5,5.2)
rug(40.2,36.6,48.4,42.8); sofa(Fr(40.8,45.6,'S')); coffee(Fr(40.8,45.6,'S'),3.5,5.3)
dining(17.2,20.8); dining(49.6,20.8); dining(17.2,31.2); dining(49.6,31.2)
for x,y in ((19.3,1.4),(26.9,3.4),(47.7,1.4),(40.1,3.4),(19.3,50.6),(26.9,48.7),(47.7,50.6),(40.1,48.7)): plant(x,y,.85)
for x,y in ((12.1,25.1),(54.9,25.1),(12.1,34.9),(54.9,34.9)): plant(x,y,.95)
# ---------- light + camera ----------
w=bpy.data.worlds.new('w'); SC.world=w; w.use_nodes=True; t=w.node_tree; bg=t.nodes.get('Background') or t.nodes.new('ShaderNodeBackground')
if not t.nodes.get('World Output'): o=t.nodes.new('ShaderNodeOutputWorld'); t.links.new(bg.outputs[0],o.inputs[0])
tc=t.nodes.new('ShaderNodeTexCoord'); sx=t.nodes.new('ShaderNodeSeparateXYZ'); rp=t.nodes.new('ShaderNodeValToRGB'); t.links.new(tc.outputs['Generated'],sx.inputs[0]); t.links.new(sx.outputs[2],rp.inputs[0])
el=rp.color_ramp.elements; el[0].position=0; el[0].color=srgb('#6d7690'); el[1].position=.9; el[1].color=srgb('#fff6e6'); q=el.new(.35); q.color=srgb('#c9cfdd'); t.links.new(rp.outputs[0],bg.inputs[0]); bg.inputs[1].default_value=.62
def light(typ,loc,target,energy,color,size=None,angle=None):
    l=bpy.data.lights.new('l',typ); l.energy=energy; l.color=srgb(color)[:3]
    if size: l.shape='SQUARE'; l.size=size
    if angle: l.angle=math.radians(angle)
    o=bpy.data.objects.new('l',l); COL.objects.link(o); o.location=loc; o.rotation_euler=(Vector(target)-Vector(loc)).to_track_quat('-Z','Y').to_euler()
light('SUN',(-30,60,70),(33,26,0),4.0,'#ffeccb',angle=3)
light('AREA',(-40,-30,60),(33,26,0),26000,'#ffe9c8',45)
EL=float(sys.argv[sys.argv.index('--el')+1]) if '--el' in sys.argv else 39.0
cam=bpy.data.cameras.new('c'); cam.type='ORTHO'; co=bpy.data.objects.new('c',cam); COL.objects.link(co); SC.camera=co
e=math.radians(EL); az=math.radians(45); fwd=Vector((math.cos(e)*math.cos(az),math.cos(e)*math.sin(az),-math.sin(e))); ctr=Vector((W/2,D/2,1.0))
co.location=ctr-fwd*150; co.rotation_euler=fwd.to_track_quat('-Z','Y').to_euler(); cam.clip_end=400
right=Vector((math.sin(az),-math.cos(az),0)); up=right.cross(fwd)
def proj(p): d=Vector(p)-ctr; return d.dot(right),d.dot(up)
cs=[proj((x,y,z)) for x in (-.9,W+.9) for y in (-.9,D+.9) for z in (-1.5,H+1.2)]
u0,u1=min(c[0] for c in cs)-.6,max(c[0] for c in cs)+.6; v0,v1=min(c[1] for c in cs)-.6,max(c[1] for c in cs)+.6
cam.ortho_scale=u1-u0; cam.shift_x=(u0+u1)/2/(u1-u0); cam.shift_y=(v0+v1)/2/(u1-u0)
A=dict(zip(sys.argv[1:-1],sys.argv[2:]))
RX=int(A.get('--w','1600')); RY=round(RX*(v1-v0)/(u1-u0))
r=SC.render; r.resolution_x=RX; r.resolution_y=RY; r.film_transparent=True; r.engine='CYCLES'; r.image_settings.file_format='PNG'; r.image_settings.color_mode='RGBA'; r.image_settings.color_depth='16'
c=SC.cycles; c.samples=int(A.get('--spp','32')); c.use_denoising=True; c.denoiser='OPENIMAGEDENOISE'; c.max_bounces=6; c.diffuse_bounces=3; c.glossy_bounces=3; c.transmission_bounces=4; c.transparent_max_bounces=8; c.caustics_reflective=False; c.caustics_refractive=False; c.sample_clamp_indirect=6; c.use_adaptive_sampling=True; c.adaptive_threshold=.02
SC.view_settings.view_transform='AgX'; 
try: SC.view_settings.look='AgX - High Contrast'
except Exception as ex: print(ex)
SC.view_settings.exposure=float(A.get('--exp','0.5'))
pts={k:proj(v) for k,v in dict(flat1=(5.5,45,H),flat2=(61.5,45,H),flat3=(5.5,6,H),flat4=(61.5,6,H),
  balc=(23,1.5,3.0),kitchen=(14.5,51,3.0),lifts=(33.5,36.2,3.6),bathwin=(0,38.4,3.0),bathwinE=(67,13.6,3),kitS=(52.5,.5,3),balcSE=(44,1.0,3),kitNE=(52.5,51,3),balcNE=(44,50,3),balcNW=(23,50,3)).items()}
json.dump(dict(u0=u0,u1=u1,v0=v0,v1=v1,w=RX,h=RY,pts=pts,ctr=list(ctr),right=list(right),up=list(up)),open(A['--out']+'.json','w'))
if '--tile' in A:   # i,n rows with overlap
    i,n=map(int,A['--tile'].split(',')); ov=.012; r.use_border=True; r.use_crop_to_border=True; r.border_min_x=0; r.border_max_x=1
    r.border_min_y=max(0,i/n-ov); r.border_max_y=min(1,(i+1)/n+ov)
r.filepath=A['--out']+'.png'; r.threads_mode='AUTO'
if '--patch' in A:
    import time; reg=[]
    for k,(X,Y) in enumerate(((8.7,13.4),(58.3,13.4),(8.7,38.6),(58.3,38.6))):
        u,v=proj((X,Y,1.8)); px=(u-u0)/(u1-u0)*RX; py=(v1-v)/(v1-v0)*RY; x0,y0=int(px-430),int(py-400); x1,y1=x0+860,y0+800
        r.use_border=True; r.use_crop_to_border=True; r.border_min_x=(x0+.01)/RX; r.border_max_x=(x1+.01)/RX; r.border_min_y=1-(y1-.01)/RY; r.border_max_y=1-(y0-.01)/RY
        r.filepath=A['--out']+f'{k}.png'; t0=time.time(); bpy.ops.render.render(write_still=True); reg.append((x0,y0)); print('PATCH',k,x0,y0,round(time.time()-t0),flush=True)
    json.dump(reg,open(A['--out']+'reg.json','w')); sys.exit()
import time; t0=time.time(); bpy.ops.render.render(write_still=True); print('RENDER',RX,RY,round(time.time()-t0,1),'s')
