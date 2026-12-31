"""Minimal native-CMYK, layered, outlined-type PDF/X-4 writer (pikepdf)."""
import io, math, datetime, uuid, numpy as np, pikepdf
from pikepdf import Name, Dictionary, Array, Stream, String
from PIL import Image, ImageCms
BL=.25
def tac(c,lim=288):
    """cap total ink of a CMYK image: scale C, M, Y down where the sum is above lim %"""
    import numpy as np; a=np.array(c); m=a.sum(2,dtype=np.uint16)>lim*2.55
    if m.any(): q=a[m].astype(np.float32); q[:,:3]*=((lim*2.55-q[:,3])/np.maximum(q[:,:3].sum(1),1))[:,None]; a[m]=q.astype(np.uint8); return Image.fromarray(a,'CMYK')
    return c
class Doc:
    def __init__(s,w,h,title,icc,cond,condname):
        s.w,s.h=w,h; s.pdf=pikepdf.new(); s.layers=[]; s.res=Dictionary(XObject=Dictionary(),Shading=Dictionary(),ExtGState=Dictionary(),Properties=Dictionary()); s.n=0
        s.title=title; s.icc=icc; s.cond=cond; s.condname=condname; s.cur=None; s.sh={}; s.gs={}
        s.srgb=ImageCms.createProfile('sRGB'); s.cm=ImageCms.getOpenProfile(icc)
        s.tf=ImageCms.buildTransform(s.srgb,s.cm,'RGB','CMYK',ImageCms.Intent.RELATIVE_COLORIMETRIC,ImageCms.Flags.BLACKPOINTCOMPENSATION|ImageCms.Flags.HIGHRESPRECALC)
    def layer(s,name): s.cur=[]; s.layers.append((name,s.cur)); return s
    def X(s,x): return (x+BL)*72
    def Y(s,y): return (s.h+BL-y)*72
    def o(s,t): s.cur.append(t)
    def uid(s,p): s.n+=1; return f'{p}{s.n}'
    def path(s,p):
        f=lambda q:f'{s.X(q[0]):.3f} {s.Y(q[1]):.3f}'
        r=[]
        for op,pts in p:
            if op=='h': r.append('h')
            else: r.append(' '.join(f(q) for q in pts)+' '+op)
        s.o('\n'.join(r))
    def alpha(s,a,blend=None):
        k=(a,blend)
        if k not in s.gs:
            n=s.uid('GS'); d=Dictionary(Type=Name.ExtGState,ca=a,CA=a)
            if blend: d.BM=Name('/'+blend)
            s.res.ExtGState['/'+n]=s.pdf.make_indirect(d); s.gs[k]=n
        s.o(f'/{s.gs[k]} gs')
    def shading(s,kind,co,stops,ext=(True,True)):
        fn=[]; 
        for (a,c0),(b,c1) in zip(stops,stops[1:]): fn.append(Dictionary(FunctionType=2,Domain=[0,1],C0=[v/100 for v in c0],C1=[v/100 for v in c1],N=1))
        F=fn[0] if len(fn)==1 else Dictionary(FunctionType=3,Domain=[0,1],Functions=Array(fn),Bounds=[t for t,_ in stops[1:-1]],Encode=[0,1]*len(fn))
        if kind=='lin': c=[s.X(co[0]),s.Y(co[1]),s.X(co[2]),s.Y(co[3])]; t=2
        else: c=[s.X(co[0]),s.Y(co[1]),co[2]*72,s.X(co[3]),s.Y(co[4]),co[5]*72]; t=3
        n=s.uid('Sh'); s.res.Shading['/'+n]=s.pdf.make_indirect(Dictionary(ShadingType=t,ColorSpace=Name.DeviceCMYK,Coords=[round(v,3) for v in c],Function=F,Extend=list(ext))); return n
    @staticmethod
    def col(c): return ' '.join(f'{v/100:.4f}' for v in c)
    def fill(s,p,paint,a=1,even=False,blend=None):
        s.o('q'); 
        if a<1 or blend: s.alpha(a,blend)
        e='*' if even else ''
        if paint[0] in('lin','rad'): s.path(p); s.o(f'W{e} n'); s.o('/'+s.shading(*paint)+' sh')
        else: s.o(s.col(paint)+' k'); s.path(p); s.o('f'+e)
        s.o('Q')
    def stroke(s,p,c,w,a=1,cap=1,join=1,dash=None):
        s.o('q'); 
        if a<1: s.alpha(a)
        s.o(f'{s.col(c)} K {w*72:.3f} w {cap} J {join} j'+(f' [{" ".join(f"{d*72:.2f}" for d in dash)}] 0 d' if dash else '')); s.path(p); s.o('S Q')
    def image(s,im,x,y,w,h,cmyk=None,q=93,clip=None):
        """RGBA PIL image -> CMYK DCT + SMask; or cmyk tuple + L mask"""
        n=s.uid('Im'); sm=None
        if im.mode in('RGBA','L'):
            al=im.split()[-1]; ms=al.tobytes(); 
            if min(al.getextrema())<255: sm=Stream(s.pdf,ms); sm.Type=Name.XObject; sm.Subtype=Name.Image; sm.Width,sm.Height=al.size; sm.ColorSpace=Name.DeviceGray; sm.BitsPerComponent=8
        if cmyk is not None:
            st=Stream(s.pdf,bytes(round(v*2.55) for v in cmyk)); st.Width=st.Height=1; 
        else:
            c=tac(ImageCms.applyTransform(im.convert('RGB'),s.tf)); b=io.BytesIO(); c.save(b,'JPEG',quality=q,subsampling=0); st=Stream(s.pdf,b.getvalue()); st.Filter=Name.DCTDecode; st.Width,st.Height=im.size; st.Decode=[1,0]*4
        st.Type=Name.XObject; st.Subtype=Name.Image; st.ColorSpace=Name.DeviceCMYK; st.BitsPerComponent=8; st.Interpolate=False
        if sm is not None: st.SMask=s.pdf.make_indirect(sm)
        s.res.XObject['/'+n]=s.pdf.make_indirect(st); s.o('q')
        if clip: s.path(clip); s.o('W n')
        s.o(f'{w*72:.3f} 0 0 {h*72:.3f} {s.X(x):.3f} {s.Y(y+h):.3f} cm /{n} Do Q')
    def save(s,fn,layered=True):
        pdf=s.pdf; ocgs=[]; body=[]
        for i,(name,ops) in enumerate(s.layers):
            g=pdf.make_indirect(Dictionary(Type=Name.OCG,Name=String(name))); ocgs.append(g); s.res.Properties[f'/L{i}']=g; body+= [f'/OC /L{i} BDC']+ops+['EMC']
        W,H=(s.w+2*BL)*72,(s.h+2*BL)*72; b=BL*72
        pg=pdf.make_indirect(Dictionary(Type=Name.Page,MediaBox=[0,0,W,H],BleedBox=[0,0,W,H],TrimBox=[b,b,W-b,H-b],Resources=s.res,Contents=pdf.make_indirect(Stream(pdf,'\n'.join(body).encode())),
            Group=Dictionary(Type=Name.Group,S=Name.Transparency,CS=Name.DeviceCMYK,I=True,K=False)))
        pdf.pages.append(pikepdf.Page(pg))
        pdf.Root.OCProperties=Dictionary(OCGs=Array(ocgs),D=Dictionary(Name=String('Banner layers'),Order=Array(ocgs[::-1]),ON=Array(ocgs),BaseState=Name.ON)); pdf.Root.PageMode=Name.UseOC
        prof=Stream(pdf,open(s.icc,'rb').read()); prof.N=4
        pdf.Root.OutputIntents=Array([Dictionary(Type=Name.OutputIntent,S=Name.GTS_PDFX,OutputConditionIdentifier=String(s.cond),OutputCondition=String(s.condname),RegistryName=String('http://www.color.org'),Info=String(s.condname),DestOutputProfile=pdf.make_indirect(prof))])
        now=datetime.datetime.now(datetime.timezone.utc).replace(microsecond=0); iso=now.strftime('%Y-%m-%dT%H:%M:%S+00:00'); d="D:"+now.strftime('%Y%m%d%H%M%S')+"+00'00'"; u=uuid.uuid4()
        pdf.docinfo=pdf.make_indirect(Dictionary(Title=String(s.title),Creator=String('Banner build script'),Producer=String('pikepdf'),CreationDate=String(d),ModDate=String(d),Trapped=Name('/False')))
        x=f'''<?xpacket begin="\ufeff" id="W5M0MpCehiHzreSzNTczkc9d"?>
<x:xmpmeta xmlns:x="adobe:ns:meta/"><rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#"><rdf:Description rdf:about="" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:xmp="http://ns.adobe.com/xap/1.0/" xmlns:pdf="http://ns.adobe.com/pdf/1.3/" xmlns:xmpMM="http://ns.adobe.com/xap/1.0/mm/" xmlns:pdfxid="http://www.npes.org/pdfx/ns/id/">
<dc:format>application/pdf</dc:format><dc:title><rdf:Alt><rdf:li xml:lang="x-default">{s.title}</rdf:li></rdf:Alt></dc:title>
<xmp:CreateDate>{iso}</xmp:CreateDate><xmp:ModifyDate>{iso}</xmp:ModifyDate><xmp:MetadataDate>{iso}</xmp:MetadataDate><xmp:CreatorTool>Banner build script</xmp:CreatorTool>
<pdf:Producer>pikepdf</pdf:Producer><pdf:Trapped>False</pdf:Trapped><xmpMM:DocumentID>uuid:{u}</xmpMM:DocumentID><xmpMM:InstanceID>uuid:{uuid.uuid4()}</xmpMM:InstanceID><xmpMM:RenditionClass>default</xmpMM:RenditionClass><xmpMM:VersionID>1</xmpMM:VersionID>
<pdfxid:GTS_PDFXVersion>PDF/X-4</pdfxid:GTS_PDFXVersion></rdf:Description></rdf:RDF></x:xmpmeta>
<?xpacket end="w"?>'''
        m=Stream(pdf,x.encode()); m.Type=Name.Metadata; m.Subtype=Name.XML; pdf.Root.Metadata=pdf.make_indirect(m)
        pdf.save(fn,force_version='1.6',compress_streams=True,object_stream_mode=pikepdf.ObjectStreamMode.disable,static_id=False,recompress_flate=True)
# ---- path builders (inches, y down) ----
K=.5522847498
def rect(x,y,w,h): return [('m',[(x,y)]),('l',[(x+w,y)]),('l',[(x+w,y+h)]),('l',[(x,y+h)]),('h',[])]
def rrect(x,y,w,h,r):
    k=r*(1-K); return [('m',[(x+r,y)]),('l',[(x+w-r,y)]),('c',[(x+w-k,y),(x+w,y+k),(x+w,y+r)]),('l',[(x+w,y+h-r)]),('c',[(x+w,y+h-k),(x+w-k,y+h),(x+w-r,y+h)]),('l',[(x+r,y+h)]),('c',[(x+k,y+h),(x,y+h-k),(x,y+h-r)]),('l',[(x,y+r)]),('c',[(x,y+k),(x+k,y),(x+r,y)]),('h',[])]
def notch(x,y,w,h,r):
    """rectangle with concave scooped corners"""
    k=r*K; return [('m',[(x+r,y)]),('l',[(x+w-r,y)]),('c',[(x+w-r,y+k),(x+w-k,y+r),(x+w,y+r)]),('l',[(x+w,y+h-r)]),('c',[(x+w-k,y+h-r),(x+w-r,y+h-k),(x+w-r,y+h)]),('l',[(x+r,y+h)]),('c',[(x+r,y+h-k),(x+k,y+h-r),(x,y+h-r)]),('l',[(x,y+r)]),('c',[(x+k,y+r),(x+r,y+k),(x+r,y)]),('h',[])]
def ell(cx,cy,rx,ry=None):
    ry=rx if ry is None else ry; a,b=rx*K,ry*K
    return [('m',[(cx+rx,cy)]),('c',[(cx+rx,cy+b),(cx+a,cy+ry),(cx,cy+ry)]),('c',[(cx-a,cy+ry),(cx-rx,cy+b),(cx-rx,cy)]),('c',[(cx-rx,cy-b),(cx-a,cy-ry),(cx,cy-ry)]),('c',[(cx+a,cy-ry),(cx+rx,cy-b),(cx+rx,cy)]),('h',[])]
def poly(pts,close=True): return [('m',[pts[0]])]+[('l',[p]) for p in pts[1:]]+([('h',[])] if close else [])
def smooth(pts,close=True,t=.5):
    """Catmull-Rom -> bezier through points"""
    n=len(pts); g=(lambda i:pts[i%n]) if close else (lambda i:pts[max(0,min(n-1,i))]); r=[('m',[pts[0]])]
    for i in range(n if close else n-1):
        p0,p1,p2,p3=g(i-1),g(i),g(i+1),g(i+2); f=t/1.5
        r.append(('c',[(p1[0]+(p2[0]-p0[0])*f*.5,p1[1]+(p2[1]-p0[1])*f*.5),(p2[0]-(p3[0]-p1[0])*f*.5,p2[1]-(p3[1]-p1[1])*f*.5),p2]))
    return r+([('h',[])] if close else [])
def xf(p,f): return [(o,[f(*q) for q in pts]) for o,pts in p]
