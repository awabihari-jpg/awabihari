"""feather-merge the site tiles into one RGBA strip"""
import os,numpy as np; from PIL import Image; Image.MAX_IMAGE_PIXELS=None
D=os.path.dirname(os.path.abspath(__file__)); W,H=18090,round(18090*44.4/120); T=[(0,26,2.2),(25.4,51,2.2),(50.4,74,14),(73.4,97,14),(96.4,120,14)]; out=np.zeros((H,W,4),np.uint8); prev=0
for i,(a,b,y) in enumerate(T):
    t=np.asarray(Image.open(f'{D}/site_{i}.png').convert('RGBA')).astype(np.float32); x0=round(a/120*W); y1=H; y0=y1-t.shape[0]; x1=min(W,x0+t.shape[1]); t=t[:,:x1-x0]
    ov=max(0,prev-x0); w=np.ones(t.shape[1],np.float32); w[:ov]=np.linspace(0,1,ov) if ov else 1
    r=out[y0:y1,x0:x1].astype(np.float32); w=w[None,:,None]; out[y0:y1,x0:x1]=np.clip(r*(1-w)+t*w+.5,0,255).astype(np.uint8); prev=x1; print(i,t.shape,x0,x1,'overlap',ov)
Image.fromarray(out).save(D+'/site.png',compress_level=1); print(out.shape)
