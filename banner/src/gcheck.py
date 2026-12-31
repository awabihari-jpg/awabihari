"""QR decode (two readers) + total ink on the finished royal-gold PDF"""
import sys,os,subprocess,warnings; warnings.filterwarnings('ignore'); import pymupdf,numpy as np,cv2; from PIL import Image; from pyzbar.pyzbar import decode; Image.MAX_IMAGE_PIXELS=None
f=sys.argv[1]; WANT='https://wa.me/919458781538'; det=cv2.QRCodeDetector(); zb=lambda a:[r.data.decode() for r in decode(a)]==[WANT]; ov=lambda a:det.detectAndDecode(a)[0]==WANT
p=pymupdf.open(f)[0]; R=pymupdf.Rect(*[(v+.25)*72 for v in (62,100,78,118)]); x=p.get_pixmap(matrix=pymupdf.Matrix(60/72,60/72),clip=R); a=cv2.cvtColor(np.frombuffer(x.samples,np.uint8).reshape(x.height,x.width,3),cv2.COLOR_RGB2GRAY)
b=cv2.resize(a,None,fx=.5,fy=.5,interpolation=cv2.INTER_AREA); h,w=b.shape; M=cv2.getPerspectiveTransform(np.float32([[0,0],[w,0],[w,h],[0,h]]),np.float32([[w*.1,h*.12],[w*.9,0],[w*.95,h],[w*.05,h*.85]]))
t=[('60 px/in',a)]+[(f'{q} px/in',cv2.resize(a,None,fx=q/60,fy=q/60,interpolation=cv2.INTER_AREA)) for q in (30,20,16,12)]+[('blur+noise+dim',np.clip(cv2.GaussianBlur(b,(0,0),1.8)*.55+40+np.random.default_rng(1).normal(0,8,b.shape),0,255).astype(np.uint8)),('tilted',cv2.warpPerspective(b,M,(w,h),borderValue=90))]
for n,i in t: print('QR',n,'zbar',zb(i),'opencv',ov(i))
x=p.get_pixmap(dpi=14); print('QR whole banner zbar',zb(np.frombuffer(x.samples,np.uint8).reshape(x.height,x.width,3)))
t=f+'.ink.tif'; subprocess.run(['gs','-q','-dNOPAUSE','-dBATCH','-sDEVICE=tiff32nc','-r20','-sOutputFile='+t,f],check=True); i=np.asarray(Image.open(t)).astype(float).sum(2)/2.55; os.remove(t); print('INK max %.0f%% p99.9 %.0f%% over300 %.4f%%'%(i.max(),np.percentile(i,99.9),(i>300.5).mean()*100))
