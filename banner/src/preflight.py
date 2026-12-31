import sys,pikepdf,re; from pikepdf import Name
f=sys.argv[1]; p=pikepdf.open(f); ok=True
def c(n,v,info=''):
    global ok; ok&=bool(v); print(('PASS ' if v else 'FAIL ')+n,info)
pg=p.pages[0]; mb=[float(x) for x in pg.MediaBox]; tb=[float(x) for x in pg.TrimBox]; bb=[float(x) for x in pg.BleedBox]
c('1 page',len(p.pages)==1); c('Trim 78 x 120 in',abs((tb[2]-tb[0])/72-78)<1e-3 and abs((tb[3]-tb[1])/72-120)<1e-3,((tb[2]-tb[0])/72,(tb[3]-tb[1])/72)); c('Bleed 0.25 in',all(abs(abs(a-b)/72-.25)<1e-3 for a,b in zip(tb,bb)))
c('PDF 1.6',p.pdf_version=='1.6',p.pdf_version); x=p.Root.Metadata.read_bytes().decode(); c('XMP PDF/X-4','<pdfxid:GTS_PDFXVersion>PDF/X-4<' in x)
oi=p.Root.OutputIntents[0]; prof=oi.DestOutputProfile.read_bytes(); c('Output intent GTS_PDFX + embedded CMYK profile',oi.S==Name.GTS_PDFX and prof[16:20]==b'CMYK',(str(oi.OutputConditionIdentifier),len(prof)))
c('Trapped key + ID',p.docinfo.get('/Trapped')==Name('/False') and '/ID' in p.trailer); c('No encryption',not p.is_encrypted)
c('No fonts (all type outlined)','/Font' not in pg.Resources); c('Layers',len(p.Root.OCProperties.OCGs)>10,[str(g.Name) for g in p.Root.OCProperties.OCGs].__len__())
s=pg.Contents.read_bytes().decode('latin1'); c('No RGB/Gray operators',not re.search(r'(?m)(^|\s)(rg|RG|g|G|cs|CS|scn|SCN)\s*$',s)); 
cs={str(o.get('/ColorSpace')) for o in p.objects if isinstance(o,(pikepdf.Stream,pikepdf.Dictionary)) and '/ColorSpace' in o}; c('Only DeviceCMYK (+gray masks)',cs<={'/DeviceCMYK','/DeviceGray'},cs)
for m in re.finditer(r'([\d.]+) 0 0 ([\d.]+) [-\d.]+ [-\d.]+ cm /(Im\d+) Do',s):
    im=pg.Resources.XObject['/'+m[3]]; w,h=int(im.Width),int(im.Height)
    if w>1: d=w/(float(m[1])/72); c(f'{m[3]} effective DPI',d>=149.5,f'{w}x{h} @ {d:.0f} dpi')
# total ink of vector colours
t=max(sum(map(float,m.groups())) for m in re.finditer(r'([\d.]+) ([\d.]+) ([\d.]+) ([\d.]+) [kK]\b',s)); c('Vector ink <= 300%',t<=3.0,f'{t*100:.0f}%')
print('ALL PASS' if ok else 'ISSUES')
