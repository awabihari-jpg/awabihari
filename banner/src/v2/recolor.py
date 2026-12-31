"""shift green reflections/accents of the vehicle renders to the gold + royal-blue theme"""
import sys,numpy as np,cv2; from PIL import Image; Image.MAX_IMAGE_PIXELS=None
src,dst,accent=sys.argv[1:4]; im=np.array(Image.open(src).convert('RGBA')); h=cv2.cvtColor(im[...,:3],cv2.COLOR_RGB2HSV); H,S,V=h[...,0],h[...,1],h[...,2]
g=(H>=28)&(H<=92)&(S>22); strong=g&(S>95)&(V>95)&(H>45) if accent=='gold' else np.zeros_like(g)
w=g&~strong; H[w]=110; S[w]=np.minimum(255,S[w].astype(int)*9//10).astype(np.uint8)
H[strong]=22; S[strong]=np.maximum(S[strong],205); V[strong]=np.minimum(255,V[strong].astype(int)*125//100).astype(np.uint8)
im[...,:3]=cv2.cvtColor(h,cv2.COLOR_HSV2RGB); Image.fromarray(im).save(dst,compress_level=2); print(dst,im.shape,int(g.sum()),int(strong.sum()))
