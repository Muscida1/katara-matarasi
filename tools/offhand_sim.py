# Minecraft 1.21.x üçüncü şahıs sol el: item modelinin oyuncu model uzayındaki yerini hesaplar.
# Oyuncu model uzayı (piksel): +y aşağı, ön = -z, oyuncunun solu = +x.
import json, math, sys
import numpy as np
D=math.pi/180
def T(x,y,z): M=np.eye(4); M[:3,3]=[x,y,z]; return M
def S(x,y,z): return np.diag([x,y,z,1.0])
def Rx(a): c,s=math.cos(a),math.sin(a); return np.array([[1,0,0,0],[0,c,-s,0],[0,s,c,0],[0,0,0,1]])
def Ry(a): c,s=math.cos(a),math.sin(a); return np.array([[c,0,s,0],[0,1,0,0],[-s,0,c,0],[0,0,0,1]])
def Rz(a): c,s=math.cos(a),math.sin(a); return np.array([[c,-s,0,0],[s,c,0,0],[0,0,1,0],[0,0,0,1]])
def chain(disp, arm_x=-math.pi/10):
    rot=disp.get('rotation',[0,0,0]); tr=disp.get('translation',[0,0,0]); sc=disp.get('scale',[1,1,1])
    # ModelPart.translateAndRotate (sol kol, pivot 5,2,0 px) + kol açısı (ZYX)
    M=T(5/16,2/16,0)@Rz(0)@Ry(0)@Rx(arm_x)
    # ItemInHandLayer
    M=M@Rx(-90*D)@Ry(180*D)@T(-1/16,0.125,-0.625)
    # ItemTransform.apply(leftHand=true): y,z dönüşü ve x ötelemesi ters
    M=M@T(-tr[0]/16,tr[1]/16,tr[2]/16)@Rx(rot[0]*D)@Ry(-rot[1]*D)@Rz(-rot[2]*D)@S(*sc)
    # model merkezleme
    M=M@T(-0.5,-0.5,-0.5)
    return M
def model_boxes(path):
    m=json.load(open(path)); out=[]
    for e in m['elements']:
        f,t=np.array(e['from'])/16,np.array(e['to'])/16
        c=[np.array([x,y,z,1]) for x in (f[0],t[0]) for y in (f[1],t[1]) for z in (f[2],t[2])]
        rot=e.get('rotation',{'origin':[8,8,8],'angle':0,'axis':'z'})
        o=np.array(rot['origin'])/16; a=rot['angle']*D
        R={'x':Rx,'y':Ry,'z':Rz}[rot['axis']](a)
        c=[(T(*o)@R@T(*(-o)))@p for p in c]
        out.append((c,e))
    return out
