import sys,warnings; warnings.filterwarnings('ignore'); import pymupdf
f,o,dpi=sys.argv[1],sys.argv[2],float(sys.argv[3]); p=pymupdf.open(f)[0]; clip=None
if len(sys.argv)>4: a=[float(v) for v in sys.argv[4].split(',')]; clip=pymupdf.Rect(*[(v+.25)*72 for v in a])
p.get_pixmap(matrix=pymupdf.Matrix(dpi/72,dpi/72),clip=clip).save(o)
