"""independent read-back: OCR single-line crops of the finished artwork (grayscale, isolated)"""
import sys,subprocess,warnings; warnings.filterwarnings('ignore'); import pymupdf; from PIL import Image,ImageOps
from concurrent.futures import ThreadPoolExecutor
p=pymupdf.open(sys.argv[1])[0]
L=[('₹24,99,999',2,29.3,63,42.3,9,'eng',0),('+91 94587 81538',10,107,50,111.8,14,'eng',0),('OMG GIFT — BULLET 350 + ATHER 450*',16,78,62.2,82.2,22,'eng',1),('RENTAL INCOME TILL GRIHA PRAVESH*',4.5,85.7,73.5,89.5,18,'eng',1),
('हर फ्लैट, कोने का फ्लैट',2,15,76.3,26.6,6,'hin',0),('FULLY FURNISHED 2BHK. FOUR CORNER FLATS ON EVERY FLOOR.',2,26.9,76,29.0,24,'eng',0),('2BHK FULLY FURNISHED ECONOMICAL FLAT',5,42.35,73,44.95,18,'eng',0),('Up to 36 months / ₹10 per sq ft on 765 sq ft super built-up area*',6,90.1,72,92.3,26,'eng',0),
('Possession in 36 Months / गृह प्रवेश 36 महीने में',8,99.7,70,103.5,18,'eng+hin',0),('A VASTUMITRA INITIATIVE',24.5,9.9,57,12,24,'eng',0),('बाहरी दीवार पर रसोई',58,52.5,75.6,55.2,24,'hin',0),('बाथरूम में अपनी खिड़की',2.6,69.5,23,72.3,24,'hin',0),('ढकी हुई बालकनी',61,69.5,75.6,72.4,24,'hin',0),('दो लिफ्ट',2.6,50.2,10,53,24,'hin',0),('awabihari@gmail.com',51,107,65.8,108.6,40,'eng',0)]
def f(i):
    t,a,b,c,d,dpi,lang,dark=L[i]; m=dpi/72; px=p.get_pixmap(matrix=pymupdf.Matrix(m,m),clip=pymupdf.Rect(*[(v+.25)*72 for v in (a,b,c,d)])); im=Image.frombytes('RGB',(px.width,px.height),px.samples)
    g=im.split()[0] if not dark else im.convert('L')
    if not dark: g=ImageOps.invert(g)
    g=g.point(lambda v:0 if v<110 else 255); g=ImageOps.expand(g,40,255); fn=f'{sys.argv[1]}.{i}.png'; g.save(fn); return fn
fs=[f(i) for i in range(len(L))]
import os; os.environ['OMP_THREAD_LIMIT']='1'
r=lambda i:subprocess.run(['tesseract',fs[i],'-','-l',L[i][6],'--psm','7'],capture_output=True,text=True).stdout.strip()
with ThreadPoolExecutor(4) as e:
    for i,o in enumerate(e.map(r,range(len(L)))): print('OK  ' if ''.join(o.split())==''.join(L[i][0].split()) else 'DIFF',repr(L[i][0]),'->',repr(o)); os.remove(fs[i])
