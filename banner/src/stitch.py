"""join the overlapped render tiles, soft blend, mild grade"""
from PIL import Image, ImageEnhance; import numpy as np, json, shutil, os
R=os.path.dirname(os.path.abspath(__file__))+'/r3d/'; J=json.load(open(R+'f0.json')); W,H=J['w'],J['h']; n=4; ov=.012
acc=np.zeros((H,W,4),np.float32); wt=np.zeros((H,1,1),np.float32)
for i in range(n):
    a=np.asarray(Image.open(R+f'f{i}.png').convert('RGBA'),np.float32); h=a.shape[0]
    b0=max(0,i/n-ov); y1=H-round(b0*H); y0=y1-h
    if i==n-1: y0,y1=0,h
    w=np.ones(h,np.float32); o=int(2*ov*H*.8)
    if i>0: w[-o:]=np.linspace(1,0.001,o)
    if i<n-1: w[:o]=np.minimum(w[:o],np.linspace(.001,1,o))
    w=w[:,None,None]; a[...,:3]*=a[...,3:]/255; acc[y0:y1]+=a*w; wt[y0:y1]+=w; print(i,a.shape,y0,y1)
print('min weight',wt.min()); acc/=np.maximum(wt,1e-6); al=acc[...,3:]; acc[...,:3]=np.where(al>0,acc[...,:3]*255/np.maximum(al,1e-3),0)
reg=json.load(open(R+'preg.json')); 
for k,(x,y) in enumerate(reg):
    q=np.asarray(Image.open(R+f'p{k}.png').convert('RGBA'),np.float32); h,w=q.shape[:2]; base=acc[y:y+h,x:x+w]; 
    e=[(float(np.abs(q[60:-60,60:-60,:3]-np.roll(base,(dy,dx),(0,1))[60:-60,60:-60,:3]).mean()),dx,dy) for dy in(-1,0,1) for dx in(-1,0,1)]; print('patch',k,(w,h),'best offset',min(e))
    f=60; m=np.minimum(np.minimum(np.arange(h),np.arange(h)[::-1])[:,None],np.minimum(np.arange(w),np.arange(w)[::-1])[None])/f; m=np.clip(m,0,1)[...,None]; acc[y:y+h,x:x+w]=base*(1-m)+q*m
im=Image.fromarray(np.clip(acc+.5,0,255).astype('uint8'),'RGBA'); A=im.split()[3]; g=ImageEnhance.Contrast(ImageEnhance.Color(im.convert('RGB')).enhance(1.14)).enhance(1.04); g.putalpha(A); g.save(R+'plan.png',compress_level=1); shutil.copy(R+'f0.json',R+'plan.json'); print(g.size)
