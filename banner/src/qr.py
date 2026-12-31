"""vector QR (single merged path, 100K on white, 4-module quiet zone)"""
import qrcode
from qrcode.constants import ERROR_CORRECT_M
URL='https://wa.me/919458781538'
def qr_path(x,y,size,url=URL):
    q=qrcode.QRCode(error_correction=ERROR_CORRECT_M,border=0); q.add_data(url,optimize=0); q.make(fit=True); m=q.get_matrix(); n=len(m); u=size/(n+8); p=[]
    for r in range(n):
        c=0
        while c<n:
            if m[r][c]:
                e=c
                while e<n and m[r][e]: e+=1
                a,b=x+(c+4)*u,y+(r+4)*u; w,h=(e-c)*u,u; p+=[('m',[(a,b)]),('l',[(a+w,b)]),('l',[(a+w,b+h)]),('l',[(a,b+h)]),('h',[])]; c=e
            else: c+=1
    return p,n,u
