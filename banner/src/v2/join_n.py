"""feather-merge the evening-scene tiles into one RGBA image"""
import os,numpy as np; from PIL import Image; Image.MAX_IMAGE_PIXELS=None
D=os.path.dirname(os.path.abspath(__file__)); W=11790; H=round(W*34/78.5); T=[0,26,52]; out=np.zeros((H,W,4),np.uint8); prev=0
for i,a in enumerate(T):
    t=np.asarray(Image.open(f'{D}/night_{i}.png').convert('RGBA')).astype(np.float32); x0=round(a/78.5*W); y0=H-t.shape[0]; x1=min(W,x0+t.shape[1]); t=t[:,:x1-x0]; ov=max(0,prev-x0); w=np.ones(t.shape[1],np.float32)
    if ov: w[:ov]=np.linspace(0,1,ov)
    r=out[y0:H,x0:x1].astype(np.float32); w=w[None,:,None]; out[y0:H,x0:x1]=np.clip(r*(1-w)+t*w+.5,0,255).astype(np.uint8); prev=x1; print(i,t.shape,'overlap',ov)
Image.fromarray(out).save(D+'/site_n.png',compress_level=1); print(out.shape)
