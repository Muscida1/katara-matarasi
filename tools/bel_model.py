import json, math, os
from PIL import Image, ImageDraw
OUT='/home/claude/matara/resourcepack/assets/diyojen'
# ---------------- doku 32x32
DARK=(98,40,25); BROWN=(132,57,35); TAN=(214,160,104); LTAN=(238,198,145); OUTL=(70,28,18)
GREY=(112,112,118); LGREY=(160,160,166); DGREY=(70,70,76); CORK=(176,128,84); DCORK=(128,88,54); STRAP=(92,50,30)
im=Image.new('RGBA',(32,32),(0,0,0,0)); px=im.load()
def fill(x0,y0,x1,y1,c):
    for y in range(y0,y1):
        for x in range(x0,x1): px[x,y]=c+(255,)
# A (0,0)-(8,8): koyu kahve; B (8,0)-(16,8): açık ten
fill(0,0,8,8,BROWN); fill(8,0,16,8,TAN)
for i in range(8): px[i,7]=DARK+(255,); px[8+i,7]=(196,140,88,255); px[8+i,0]=LTAN+(255,); px[i,0]=(150,68,42,255)
# C (16,0)-(24,8): üçgen desen (sol üst ten, sağ alt kahve) + koyu çizgi
for y in range(8):
    for x in range(8):
        px[16+x,y]=(TAN if x<7-y else BROWN)+(255,)
        if x==7-y: px[16+x,y]=OUTL+(255,)
# D (24,0)-(32,8): ters üçgen
for y in range(8):
    for x in range(8):
        px[24+x,y]=(BROWN if x<7-y else TAN)+(255,)
        if x==7-y: px[24+x,y]=OUTL+(255,)
# E (0,8)-(8,16): metal
fill(0,8,8,16,GREY)
for i in range(8): px[i,8]=LGREY+(255,); px[i,15]=DGREY+(255,); px[0,8+i]=LGREY+(255,)
# F (8,8)-(16,16): mantar
fill(8,8,16,16,CORK)
for (x,y) in [(9,9),(12,10),(14,13),(10,14),(13,12)]: px[x,y]=DCORK+(255,)
# G (16,8)-(24,16): kayış
fill(16,8,24,16,STRAP)
for i in range(8): px[16+i,8]=(120,68,42,255); px[16+i,15]=(64,34,20,255)
os.makedirs(OUT+'/textures/item',exist_ok=True)
im.save(OUT+'/textures/item/katara_matarasi_bel.png')
REG={'koyu':[0,0,4,4],'ten':[4,0,8,4],'ucgen':[8,0,12,4],'ucgen2':[12,0,16,4],'metal':[0,4,4,8],'mantar':[4,4,8,8],'kayis':[8,4,12,8]}
# (uv birimleri 16'lık ölçekte: 32px doku -> uv 0..16, 8px bölge = 4 uv)

# ---------------- geometri: kıvrık boynuz
angles=[0,0,22.5,22.5,22.5,45,45,45,45]
lengths=[1.7,1.8,1.9,1.9,1.9,1.9,1.9,1.9,1.8]
thick=[1.3,1.6,1.9,2.2,2.5,2.8,3.1,3.3,3.4]
pts=[(0.0,0.0)]
for a,l in zip(angles,lengths):
    x,y=pts[-1]; r=math.radians(a); pts.append((x+l*math.cos(r), y+l*math.sin(r)))
minx=min(p[0] for p in pts); maxx=max(p[0] for p in pts); miny=min(p[1] for p in pts)
ox=8-(minx+maxx)/2; oy=4.0-miny
els=[]; segs=[]
def box(cx,cy,cz,lx,ly,lz,angle,faces,name):
    e={'name':name,'from':[round(cx-lx/2,3),round(cy-ly/2,3),round(cz-lz/2,3)],'to':[round(cx+lx/2,3),round(cy+ly/2,3),round(cz+lz/2,3)],
       'rotation':{'angle':angle,'axis':'z','origin':[round(cx,3),round(cy,3),round(cz,3)]},'faces':faces}
    if angle==0: e['rotation']={'angle':0,'axis':'z','origin':[round(cx,3),round(cy,3),round(cz,3)]}
    els.append(e); segs.append((cx,cy,cz,lx,ly,lz,angle,name))
def fc(region,sides=('north','south','up','down','east','west'),alt=None):
    d={}
    for s in sides:
        uv=REG[region]
        if alt and s in alt: uv=REG[alt[s]]
        d[s]={'uv':uv,'texture':'#0'}
    return d
for i,(a,l,t) in enumerate(zip(angles,lengths,thick)):
    (x0,y0),(x1,y1)=pts[i],pts[i+1]
    cx=(x0+x1)/2+ox; cy=(y0+y1)/2+oy
    tri='ucgen' if i%2==0 else 'ucgen2'
    base='koyu' if i%2==0 else 'ten'
    box(cx,cy,8,l+0.7,t,round(t*0.85,3),a,fc(base,alt={'north':tri,'south':tri}),f'govde{i}')
# uçlar: sol uçta metal ağız + mantar, sağ uçta metal kapak
def endcap(idx,outward,name,ring,tip,tipsize):
    a=angles[idx]; r=math.radians(a)
    ex,ey=(pts[0] if outward<0 else pts[-1]); ex+=ox; ey+=oy
    d=0.5*outward
    box(ex+d*math.cos(r),ey+d*math.sin(r),8,1.2,ring,round(ring*0.9,3),a,fc('metal'),name)
    d2=(0.6+tipsize/2)*outward
    box(ex+d2*math.cos(r),ey+d2*math.sin(r),8,tipsize,round(ring*0.6,3),round(ring*0.55,3),a,fc(tip),name+'_uc')
endcap(0,-1,'agiz',1.7,'mantar',1.0)
endcap(len(angles)-1,1,'kapak',3.8,'metal',0.8)
exec(open('/home/claude/matara/tools/bel_kemer.py').read())
model={'credit':'Diyojen - Katara matarasi (bel)','texture_size':[32,32],'textures':{'0':'diyojen:item/katara_matarasi_bel','particle':'diyojen:item/katara_matarasi_bel'},
       'elements':els,'display':{'gui':{'rotation':[20,-30,0],'scale':[0.7,0.7,0.7]},'ground':{'translation':[0,2,0],'scale':[0.5,0.5,0.5]},'fixed':{'scale':[0.9,0.9,0.9]}}}
json.dump(model,open(OUT+'/models/item/katara_matarasi_bel.json','w'),indent=1)
json.dump({'model':{'type':'minecraft:model','model':'diyojen:item/katara_matarasi_bel'}},open(OUT+'/items/katara_matarasi_bel.json','w'),indent=2)
json.dump(segs,open('/tmp/segs.json','w'))
print(len(els),'element; x',round(minx+ox,2),round(maxx+ox,2),'y',round(oy+miny,2))
