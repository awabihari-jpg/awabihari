"""Text shaping to outlines: uharfbuzz + fontTools instancer cache."""
import os,uharfbuzz as hb
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer
from fontTools.pens.recordingPen import DecomposingRecordingPen
F=os.path.join(os.path.dirname(__file__),'fonts/')
_c={}
def font(name,**ax):
    key=(name,tuple(sorted(ax.items())))
    if key in _c: return _c[key]
    path=F+name
    if ax:
        out=F+'inst_'+name.split('[')[0]+'_'+'_'.join(f'{k}{v}' for k,v in sorted(ax.items()))+'.ttf'
        if not os.path.exists(out):
            f=TTFont(path); f=instancer.instantiateVariableFont(f,ax); f.save(out)
        path=out
    tt=TTFont(path); face=hb.Face(hb.Blob.from_file_path(path)); hf=hb.Font(face)
    _c[key]=(tt,hf,tt['head'].unitsPerEm,tt.getGlyphSet(),tt.getGlyphOrder()); return _c[key]
import re
def shape(fnt,text,size,track=0):
    """script-aware: splits Latin / Devanagari runs so matras reorder correctly"""
    runs=[r for r in re.findall(r'[\u0900-\u097F][\u0900-\u097F\u200c\u200d ,]*|[^\u0900-\u097F]+',text) if r]
    out=[];x=0
    for r in runs:
        p,a=_shape(fnt,r,size,track); out+=[(o,[(q[0]+x,q[1]) for q in pts]) for o,pts in p]; x+=a+track*size
    return out,x-track*size
def _shape(fnt,text,size,track=0):
    """returns (list of path cmds [(op,pts)], advance) in same units as size, baseline at y=0"""
    tt,hf,upm,gs,order=fnt; s=size/upm
    b=hb.Buffer(); b.add_str(text); b.guess_segment_properties(); hb.shape(hf,b,{'kern':True,'liga':True})
    x=0; out=[]
    for i,p in zip(b.glyph_infos,b.glyph_positions):
        assert i.codepoint!=0,('missing glyph',text,i.cluster)
        pen=DecomposingRecordingPen(gs); gs[order[i.codepoint]].draw(pen)
        ox,oy=x+p.x_offset,p.y_offset
        T=lambda q:((q[0]+ox)*s,(q[1]+oy)*s)
        cur=None
        for op,a in pen.value:
            if op=='moveTo': cur=a[0]; out.append(('m',[T(cur)]))
            elif op=='lineTo': cur=a[0]; out.append(('l',[T(cur)]))
            elif op=='curveTo': out.append(('c',[T(q) for q in a])); cur=a[-1]
            elif op=='qCurveTo':
                pts=list(a)
                if pts[-1] is None:  # all off-curve
                    pts=pts[:-1]; st=((pts[-1][0]+pts[0][0])/2,(pts[-1][1]+pts[0][1])/2); cur=st; out.append(('m',[T(st)])); pts=pts+[st]
                for k in range(len(pts)-1):
                    c=pts[k]; e=pts[k+1] if k==len(pts)-2 else ((c[0]+pts[k+1][0])/2,(c[1]+pts[k+1][1])/2)
                    c1=(cur[0]+2/3*(c[0]-cur[0]),cur[1]+2/3*(c[1]-cur[1])); c2=(e[0]+2/3*(c[0]-e[0]),e[1]+2/3*(c[1]-e[1]))
                    out.append(('c',[T(c1),T(c2),T(e)])); cur=e
            else: out.append(('h',[]))
        x+=p.x_advance+track*upm
    return out,(x-track*upm)*s
def bbox(path):
    xs=[q[0] for o,p in path for q in p]; ys=[q[1] for o,p in path for q in p]
    return min(xs),min(ys),max(xs),max(ys)
