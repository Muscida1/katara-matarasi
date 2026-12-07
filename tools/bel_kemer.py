# Kemer + sarkan askılar. Oyuncu model uzayında (piksel, +y aşağı, ön=-z, sol=+x) tasarlanır,
# sonra model koordinatına çevrilir. Matara merkezi (model 8,8,8) -> P0, ölçek SC.
import sys
sys.path.insert(0,'/home/claude/matara/tools')
SC=0.72
P0=(5.7,16.4,0.4)
def M(p):  # oyuncu -> model koordinatı
    return (8-(p[2]-P0[2])/SC, 8-(p[1]-P0[1])/SC, 8-(p[0]-P0[0])/SC)
def pbox(p0,p1,faces,name):
    a=M(p0); b=M(p1)
    f=[min(a[i],b[i]) for i in range(3)]; t=[max(a[i],b[i]) for i in range(3)]
    els.append({'name':name,'from':[round(v,3) for v in f],'to':[round(v,3) for v in t],'faces':faces})
def snap(a): return max(-45,min(45,round(a/22.5)*22.5))
def strap(p0,p1,w,name):
    a=M(p0); b=M(p1)
    dx,dy=b[0]-a[0],b[1]-a[1]; L=math.hypot(dx,dy); ang=math.degrees(math.atan2(dy,dx))
    cx,cy,cz=(a[0]+b[0])/2,(a[1]+b[1])/2,(a[2]+b[2])/2
    while ang>90: ang-=180
    while ang<-90: ang+=180
    if abs(ang)<=56.25:
        box(cx,cy,cz,L+0.6,w,w,snap(ang),fc('kayis'),name)
    else:
        r=snap(ang-90 if ang>0 else ang+90)
        box(cx,cy,cz,w,L+0.6,w,r,fc('kayis'),name)
K=1.2   # kemer kalınlığı (yükseklik, oyuncu px)
Y0,Y1=11.4,11.4+K
O=4.45  # gövde yarı genişliği + dış katman payı
Zo=2.45
pbox((-O,Y0,-Zo),(O,Y1,-Zo+0.35),fc('kayis'),'kemer_on')
pbox((-O,Y0,Zo-0.35),(O,Y1,Zo),fc('kayis'),'kemer_arka')
pbox((O-0.35,Y0,-Zo),(O,Y1,Zo),fc('kayis'),'kemer_sol')
pbox((-O,Y0,-Zo),(-O+0.35,Y1,Zo),fc('kayis'),'kemer_sag')
pbox((-0.9,Y0-0.25,-Zo-0.3),(0.9,Y1+0.25,-Zo),fc('metal'),'toka')
# matara uçlarının oyuncu uzayındaki yerleri
def P(m):  # model -> oyuncu
    return (P0[0]-(m[2]-8)*SC, P0[1]-(m[1]-8)*SC, P0[2]-(m[0]-8)*SC)
spout=P((pts[0][0]+ox, pts[0][1]+oy+0.6, 8))
mouth=P((pts[-1][0]+ox-0.8, pts[-1][1]+oy+1.0, 8))
# kemerin sol yanından iki uca sarkan askılar (biraz bolluk: uca yakın bağlanır)
strap((O+0.2,Y1-0.2,-1.7),(mouth[0]-0.1,mouth[1],mouth[2]),0.5,'aski_on')
strap((O+0.2,Y1-0.2,1.7),(spout[0]-0.1,spout[1],spout[2]),0.5,'aski_arka')
DISPLAY_SC=SC
