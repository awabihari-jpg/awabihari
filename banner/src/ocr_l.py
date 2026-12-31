"""independent read-back: OCR single-line crops of the finished artwork"""
import sys,os,subprocess,json,warnings; warnings.filterwarnings('ignore'); import pymupdf; from PIL import Image,ImageOps
from concurrent.futures import ThreadPoolExecutor
F=sys.argv[1]; p=pymupdf.open(F)[0]; J=json.load(open(F+'.log.json')); os.environ['OMP_THREAD_LIMIT']='1'
def crop(k):
    v=J[k]; hi=any('\u0900'<=c<='\u097f' for c in k); r=pymupdf.Rect(*[(q+.25)*72 for q in (v['x0']-.35,v['top']-.3,v['x1']+.35,v['bottom']+.3)]); m=min(60/v['cap_in'],110)/72; px=p.get_pixmap(matrix=pymupdf.Matrix(m,m),clip=r); im=Image.frombytes('RGB',(px.width,px.height),px.samples); return hi,im
def run(k):
    hi,im=crop(k); best=''
    for ch in (0,1,2,3):
        g=im.convert('L') if ch==3 else im.split()[ch]; g=ImageOps.autocontrast(g)
        for inv in (0,1):
            q=ImageOps.expand(ImageOps.invert(g) if inv else g,30,255); fn=f'{F}.{abs(hash((k,ch,inv)))}.png'; q.save(fn); t=subprocess.run(['tesseract',fn,'-','-l','hin+eng' if hi else 'eng','--psm','7'],capture_output=True,text=True).stdout.strip(); os.remove(fn)
            if ''.join(t.split())==''.join(k.split()): return k,t,True
            if abs(len(t)-len(k))<abs(len(best)-len(k)): best=t
    return k,best,False
with ThreadPoolExecutor(3) as e:
    for k,t,ok in e.map(run,list(J)): print('OK  ' if ok else 'DIFF',repr(k[:70]),'' if ok else '-> '+repr(t[:90]))
