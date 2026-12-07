from offhand_sim import *
import itertools
def axes(disp):
    M=chain(disp); c=M@np.array([.5,.5,.5,1])
    out={}
    for n,v in (('x',(1,.5,.5)),('y',(.5,1,.5)),('z',(.5,.5,1))):
        d=(M@np.array([*v,1]))-c; out[n]=np.round(d[:3]/np.linalg.norm(d[:3]),3)
    return out,c[:3]*16
best=[]
for rx,ry,rz in itertools.product([0,90,180,270],repeat=3):
    a,_=axes({'rotation':[rx,ry,rz],'scale':[1,1,1]})
    # hedef: model x -> oyuncu önü (-z), model y -> yukarı (-y), model z -> yana (+-x)
    if np.allclose(a['x'],[0,0,-1],atol=1e-3) and np.allclose(a['y'],[0,-1,0],atol=1e-3):
        best.append((rx,ry,rz,a['z']))
print(best)
