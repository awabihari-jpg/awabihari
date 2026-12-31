"""share of each theme colour family in the finished artwork (trim area), CIELAB hue classes"""
import sys,numpy as np; from PIL import Image; from skimage.color import rgb2lab
im=Image.open(sys.argv[1]).convert('RGB'); im.thumbnail((1200,1200)); L=rgb2lab(np.asarray(im)/255.); C=np.hypot(L[...,1],L[...,2]); h=np.degrees(np.arctan2(L[...,2],L[...,1]))%360
n=(C<13)|((L[...,0]<18)&(C<20)); cl=np.where(n,0,np.where((h>=325)|(h<52),1,np.where(h<106,2,np.where(h<205,3,4))))
t=dict(grey=8,red=8,yellow=23,green=31,blue=31); s=sum(t.values()); r=[(cl==i).mean()*100 for i in range(5)]
for (k,v),x in zip(t.items(),r): print(f'{k:7s} {x:5.1f}%   target {v}% ({v/s*100:.1f})')
if len(sys.argv)>2: Image.fromarray(np.array([[150,150,150],[215,20,25],[255,205,0],[30,150,50],[20,90,200]],'uint8')[cl]).save(sys.argv[2])
