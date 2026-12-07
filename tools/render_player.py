from offhand_sim import *
import sys
import matplotlib; matplotlib.use('Agg')
import matplotlib.pyplot as plt
from mpl_toolkits.mplot3d.art3d import Poly3DCollection
from PIL import Image
MODEL='/home/claude/matara/resourcepack/assets/diyojen/models/item/katara_matarasi_bel.json'
TEX='/home/claude/matara/resourcepack/assets/diyojen/textures/item/katara_matarasi_bel.png'
tex=Image.open(TEX).convert('RGB')
def col(uv):
    x0,y0,x1,y1=[int(v*2) for v in uv]; return np.array(tex.crop((x0,y0,x1,y1))).reshape(-1,3).mean(0)/255
def solve_translation(rot, scale, target):
    base={'rotation':rot,'translation':[0,0,0],'scale':[scale]*3}
    c0=(chain(base)@np.array([.5,.5,.5,1]))[:3]*16
    J=np.zeros((3,3))
    for i in range(3):
        t=[0,0,0]; t[i]=1
        J[:,i]=(chain({**base,'translation':t})@np.array([.5,.5,.5,1]))[:3]*16-c0
    return list(np.round(np.linalg.solve(J,np.array(target)-c0),2))
FACES={'down':[0,1,5,4],'up':[2,3,7,6],'west':[0,1,3,2],'east':[4,5,7,6],'north':[0,2,6,4],'south':[1,3,7,5]}
def boxpolys(f,t):
    c=[np.array([x,y,z]) for x in (f[0],t[0]) for y in (f[1],t[1]) for z in (f[2],t[2])]
    return [[c[i] for i in idx] for idx in FACES.values()]
def P(p): return (p[0],p[2],-p[1])  # çizim: x, z, yukarı
def render(disp,out,title=''):
    player=[((-4,-8,-4),(4,0,4),(0.62,0.45,0.35)),((-4,0,-2),(4,12,2),(0.25,0.5,0.6)),((-8,-2,-2),(-4,10,2),(0.62,0.45,0.35)),((4,-2,-2),(8,10,2),(0.62,0.45,0.35)),((-4,12,-2),(0,24,2),(0.2,0.25,0.5)),((0,12,-2),(4,24,2),(0.2,0.25,0.5))]
    M=chain(disp); items=model_boxes(MODEL)
    fig=plt.figure(figsize=(14,5)); views=[(5,-90,'Önden'),(5,0,'Soldan'),(5,90,'Arkadan'),(25,-40,'Sol-ön 3/4'),(25,140,'Sol-arka 3/4')]
    for k,(el,az,t) in enumerate(views):
        ax=fig.add_subplot(1,5,k+1,projection='3d')
        for f,tt,c in player:
            ax.add_collection3d(Poly3DCollection([[P(p) for p in poly] for poly in boxpolys(f,tt)],facecolor=c,edgecolor=(0,0,0,.3),linewidth=.3,alpha=.9))
        for corners,e in items:
            cs=[(M@p)[:3]*16 for p in corners]
            for fn,idx in FACES.items():
                ax.add_collection3d(Poly3DCollection([[P(cs[i]) for i in idx]],facecolor=np.clip(col(e['faces'][fn]['uv'])*{'up':1,'down':.6}.get(fn,.82),0,1),edgecolor=(0,0,0,.35),linewidth=.3))
        ax.set_xlim(-12,12); ax.set_ylim(-12,12); ax.set_zlim(-24,8); ax.set_box_aspect((24,24,32))
        ax.view_init(el,az); ax.set_axis_off(); ax.set_title(t,fontsize=9)
    fig.suptitle(title,fontsize=9); plt.tight_layout(); plt.savefig(out,dpi=80)
if __name__=='__main__':
    rot=[float(v) for v in sys.argv[1].split(',')]; scale=float(sys.argv[2]); target=[float(v) for v in sys.argv[3].split(',')]
    tr=solve_translation(rot,scale,target)
    d={'rotation':rot,'translation':tr,'scale':[scale]*3}
    print(json.dumps(d)); render(d,sys.argv[4],json.dumps(d))
