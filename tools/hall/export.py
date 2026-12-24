"""Writes what hall.py made to the app: hall.webp, the light, and hall.bin, the shape.

hall.bin: the number of corners, of indices and of indices of the floor, and a zero, as 32-bit numbers; then for every
corner x, y, z (32767 is 12 metres), a zero, u and v as 16-bit numbers; then the indices as 16-bit numbers, floor first."""
import numpy as np
from PIL import Image
import struct,os,sys
R=os.path.dirname(os.path.abspath(__file__))+'/../../app/src/main/assets/hall/'; os.makedirs(R,exist_ok=True)
os.chdir(sys.argv[1])
a=np.maximum(np.load('bake.npy')[...,:3],0); print('bake mean',a.mean(),'p99',np.percentile(a,99))
def tone(x):  # soft shoulder, so the windows do not burn out
    x=x*1.15; y=np.where(x<.6,x,.6+.4*(1-np.exp(-(x-.6)/.4))); return np.where(y<=.0031308,y*12.92,1.055*np.maximum(y,1e-6)**(1/2.4)-.055)
im=Image.fromarray((np.clip(tone(a),0,1)*255+.5).astype(np.uint8)); im.save(R+'hall.webp',quality=82,method=6)
m=np.load('mesh.npz'); p=m['pos'];u=m['uv']
q=np.concatenate([np.round(p/12*32767),np.round(u*65535)],1).astype(np.int32)
t=p.reshape(-1,3,3); flat=(t[:,:,1].max(1)<.05); order=np.concatenate([np.where(flat)[0],np.where(~flat)[0]])
q=q.reshape(-1,3,5)[order].reshape(-1,5)
v,i=np.unique(q,axis=0,return_inverse=True); print('vertices',len(v),'floor corners',flat.sum()*3,'corners',len(i)); assert len(v)<65536
with open(R+'hall.bin','wb') as f:
    f.write(struct.pack('<4i',len(v),len(i),int(flat.sum()*3),0))
    b=np.zeros(len(v),dtype=[('p','<i2',4),('u','<u2',2)]); b['p'][:,:3]=v[:,:3]; b['u']=v[:,3:]; f.write(b.tobytes()); f.write(i.reshape(-1).astype('<u2').tobytes())
print({n:os.path.getsize(R+n) for n in os.listdir(R)})
