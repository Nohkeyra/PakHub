"""Builds the dining hall around the 3D table, bakes its light and writes it for the app.
Needs `pip install bpy numpy pillow` (Python 3.13):
  python hall.py <empty work folder>          bakes the light, about 10 minutes on four cores
  python export.py <the same work folder>     writes app/src/main/assets/hall
With MODE=look it only draws two quick pictures of the hall.

Metres; x to the right, y away from the guest, z up. The table of the order stands at the middle, where the hall is empty."""
import bpy, math, random, sys, os
from math import sin, cos, pi
OUT=os.path.abspath(sys.argv[1]); os.makedirs(OUT,exist_ok=True); BATIK=os.path.dirname(os.path.abspath(__file__))+'/../../app/src/main/res/drawable-nodpi/batik_cloth.webp'; SIZE=int(os.environ.get('SIZE','2048')); SAMPLES=int(os.environ.get('SAMPLES','48'))
MODE=os.environ.get('MODE','bake')
random.seed(4)
bpy.ops.wm.read_factory_settings(use_empty=True)
sc=bpy.context.scene; sc.render.engine='CYCLES'; sc.cycles.device='CPU'; sc.cycles.samples=SAMPLES; sc.cycles.max_bounces=5
objs=[]
def lin(h): 
    f=lambda c:((c/255+.055)/1.055)**2.4 if c/255>.04045 else c/255/12.92
    return (f(h>>16&255),f(h>>8&255),f(h&255),1)
mats={}
def mat(name,colour=0xffffff,emit=0,kind=None):
    if name in mats: return mats[name]
    m=bpy.data.materials.new(name); m.use_nodes=True; n=m.node_tree.nodes; l=m.node_tree.links
    n.clear(); out=n.new('ShaderNodeOutputMaterial')
    if emit:
        e=n.new('ShaderNodeEmission'); e.inputs[0].default_value=lin(colour); e.inputs[1].default_value=emit; l.new(e.outputs[0],out.inputs[0])
        if kind=='garden':
            tc=n.new('ShaderNodeNewGeometry'); sep=n.new('ShaderNodeSeparateXYZ'); l.new(tc.outputs['Position'],sep.inputs[0])
            noi=n.new('ShaderNodeTexNoise'); noi.inputs['Scale'].default_value=1.7; noi.inputs['Detail'].default_value=6; l.new(tc.outputs['Position'],noi.inputs['Vector'])
            add=n.new('ShaderNodeMath'); add.operation='MULTIPLY_ADD'; add.inputs[1].default_value=2.6; l.new(noi.outputs[0],add.inputs[0]); l.new(sep.outputs['Z'],add.inputs[2])
            r=n.new('ShaderNodeValToRGB'); mp=n.new('ShaderNodeMath'); mp.operation='DIVIDE'; mp.inputs[1].default_value=5.2; l.new(add.outputs[0],mp.inputs[0]); l.new(mp.outputs[0],r.inputs[0])
            e0=r.color_ramp.elements; e0[0].position=.25; e0[0].color=lin(0x2f4a22); e0[1].position=.9; e0[1].color=lin(0xffe9c4)
            for p,c in((.45,0x5d7c35),(.6,0xa9b56a),(.72,0xf3dca8)): x=e0.new(p); x.color=lin(c)
            l.new(r.outputs[0],e.inputs[0])
    else:
        d=n.new('ShaderNodeBsdfDiffuse'); d.inputs[0].default_value=lin(colour); l.new(d.outputs[0],out.inputs[0])
        g=n.new('ShaderNodeNewGeometry')
        if kind in('planks','wood'):
            mp=n.new('ShaderNodeMapping'); l.new(g.outputs['Position'],mp.inputs[0])
            mix=n.new('ShaderNodeMix'); mix.data_type='RGBA'; mix.blend_type='MULTIPLY'; mix.inputs[0].default_value=1
            noi=n.new('ShaderNodeTexNoise'); noi.inputs['Detail'].default_value=5; m2=n.new('ShaderNodeMapping'); m2.inputs['Scale'].default_value=(1.2,9,9) if kind=='planks' else (9,9,.9); l.new(g.outputs['Position'],m2.inputs[0]); l.new(m2.outputs[0],noi.inputs['Vector'])
            r=n.new('ShaderNodeValToRGB'); r.color_ramp.elements[0].color=(.55,.5,.46,1); r.color_ramp.elements[1].color=(1.25,1.2,1.15,1); r.color_ramp.elements[0].position=.3; r.color_ramp.elements[1].position=.7; l.new(noi.outputs[0],r.inputs[0])
            l.new(r.outputs[0],mix.inputs[7])
            if kind=='planks':
                b=n.new('ShaderNodeTexBrick'); b.inputs['Scale'].default_value=1; b.inputs['Brick Width'].default_value=1.3; b.inputs['Row Height'].default_value=.15; b.inputs['Mortar Size'].default_value=.003
                c=lin(colour); b.inputs['Color1'].default_value=c; b.inputs['Color2'].default_value=tuple(v*.74 for v in c[:3])+(1,); b.inputs['Mortar'].default_value=tuple(v*.15 for v in c[:3])+(1,)
                l.new(mp.outputs[0],b.inputs[0]); l.new(b.outputs[0],mix.inputs[6])
            else: mix.inputs[6].default_value=lin(colour)
            l.new(mix.outputs[2],d.inputs[0])
        if kind=='batik':
            im=n.new('ShaderNodeTexImage'); im.image=bpy.data.images.load(BATIK,check_existing=True); uv=n.new('ShaderNodeUVMap'); uv.uv_map='src'; l.new(uv.outputs[0],im.inputs[0])
            hs=n.new('ShaderNodeHueSaturation'); hs.inputs['Value'].default_value=.8; l.new(im.outputs[0],hs.inputs['Color']); l.new(hs.outputs[0],d.inputs[0])
    mats[name]=m; return m
def mesh(verts,faces,m,uvs=None):
    me=bpy.data.meshes.new('m'); me.from_pydata(verts,[],faces); me.update()
    u=me.uv_layers.new(name='src')
    if uvs:
        for i,x in enumerate(uvs): u.data[i].uv=x
    o=bpy.data.objects.new('o',me); sc.collection.objects.link(o); me.materials.append(m); objs.append(o); return o
def box(c,s,m,rot=0,skip=()):
    x,y,z=(v/2 for v in s); v=[(a*x,b*y,k*z) for k in(-1,1) for b in(-1,1) for a in(-1,1)]
    v=[(c[0]+p[0]*cos(rot)-p[1]*sin(rot),c[1]+p[0]*sin(rot)+p[1]*cos(rot),c[2]+p[2]) for p in v]
    f={'bottom':(0,2,3,1),'top':(4,5,7,6),'front':(0,1,5,4),'back':(2,6,7,3),'left':(0,4,6,2),'right':(1,3,7,5)}
    return mesh(v,[q for k,q in f.items() if k not in skip],m)
def quad(p,m,uv=True): return mesh(p,[(0,1,2,3)],m,[(0,0),(1,0),(1,1),(0,1)] if uv else None)
def lathe(c,prof,m,n=16,wave=0,cap=True):
    v=[];f=[]
    for i,(r,z) in enumerate(prof):
        for k in range(n):
            a=2*pi*k/n; rr=r+(wave*sin(a*n/2) if i==0 else 0); v.append((c[0]+rr*cos(a),c[1]+rr*sin(a),c[2]+z))
    for i in range(len(prof)-1):
        for k in range(n): f.append((i*n+k,i*n+(k+1)%n,(i+1)*n+(k+1)%n,(i+1)*n+k))
    if cap: f.append(tuple((len(prof)-1)*n+k for k in range(n)))
    return mesh(v,f,m)
W,D,H=11,9,4.8
floor=mat('floor',0x7d5233,kind='planks'); wood=mat('wood',0x7a4a2a,kind='wood'); dark=mat('dark',0x4a2c1b,kind='wood'); cream=mat('cream',0xd9c3a0); ceil=mat('ceil',0xcdb797)
linen=mat('linen',0xe9dcc4); red=mat('red',0x8e1f1b); gold=mat('gold',0xc9923a); white=mat('white',0xf2ede4); leaf=mat('leaf',0x3f6b2c); leaf2=mat('leaf2',0x5d8a3a); clay=mat('clay',0xa8603a); rattan=mat('rattan',0xc39355)
garden=mat('garden',0xffffff,1.9,'garden'); bulb=mat('bulb',0xffd28a,9); cove=mat('cove',0xffc070,7); batik=mat('batik',kind='batik')
quad([(-W,-D,0),(W,-D,0),(W,D,0),(-W,D,0)],floor)
top=quad([(-W,-D,H),(-W,D,H),(W,D,H),(W,-D,H)],ceil); noshadow=[top]
for y in(-6,-3,0,3,6): noshadow.append(box((0,y,H-.12),(2*W,.22,.24),dark,skip=('top',)))
# walls with windows. side: position along the wall, a wall runs from left to right as seen from inside
def wall(o,u,length,wins,m=cream):
    """o: start corner, u: unit direction along; inside is to the left of u turned ninety degrees"""
    n=(-u[1],u[0])
    P=lambda s,z,d=0:(o[0]+u[0]*s+n[0]*d,o[1]+u[1]*s+n[1]*d,z)
    rot=math.atan2(u[1],u[0]); ww=1.9; sill=.55; topz=3.55
    q=lambda a,b,z0,z1,mm,d=0: quad([P(a,z0,d),P(b,z0,d),P(b,z1,d),P(a,z1,d)],mm)
    s=0
    for w in wins+[None]:
        a=w-ww/2 if w is not None else length
        q(s,a,0,H,m)
        if w is None: break
        b=w+ww/2; q(a,b,0,sill,m); q(a,b,topz,H,m)
        quad([P(a-.25,sill-.25,-.35),P(b+.25,sill-.25,-.35),P(b+.25,topz+.25,-.35),P(a-.25,topz+.25,-.35)],garden)
        c=P(w,0)
        for k in(-ww/2,-ww/6,ww/6,ww/2): box((c[0]+u[0]*k,c[1]+u[1]*k,(sill+topz)/2),(.07,.16,topz-sill),dark,rot)
        for z in(sill,1.55,2.55,topz): box((c[0],c[1],z),(ww+.12,.18,.08),dark,rot)
        for e in(-1,1):
            x=P(w+e*(ww/2+.22),0,.13); lathe((x[0],x[1],.12),[(.2,0),(.13,1.4),(.2,2.4),(.23,3.65)],red,10,.03)
        x=P(w,3.82,.13); box(x,(ww+1.1,.07,.07),gold,rot)
        s=b
    box(P(length/2,.5,.03),(length,.05,.09),dark,rot); box(P(length/2,.1,.03),(length,.05,.2),dark,rot)
    return P,rot
wall((-W,D),(0,-1),2*D,[2.6,6.9,11.1,15.4])
wall((W,-D),(0,1),2*D,[3.6,14.4])
wall((W,D),(-1,0),2*W,[])
wall((-W,-D),(1,0),2*W,[3.2,8.2,13.8,18.8])
# far wall: slats, a warm cove light and three batik pictures
for x in(-6.6,0,6.6):
    box((x,D-.06,2.35),(4.3,.08,3.5),dark)
    k=x-2.1
    while k<=x+2.1: box((k,D-.13,2.35),(.06,.07,3.5),wood); k+=.14
    box((x,D-.22,2.35),(2.9,.08,2.1),gold)
    quad([(x-1.38,D-.27,1.37),(x+1.38,D-.27,1.37),(x+1.38,D-.27,3.33),(x-1.38,D-.27,3.33)],batik)
    box((x,D-.2,4.18),(4.3,.12,.06),cove)
# right wall between its windows
box((W-.06,0,2.35),(.08,6.4,3.4),dark)
k=-3.1
while k<=3.1: box((W-.13,k,2.35),(.07,.06,3.4),wood); k+=.14
box((W-.22,0,2.35),(.08,4.4,2.1),gold); quad([(W-.27,2.12,1.37),(W-.27,-2.12,1.37),(W-.27,-2.12,3.33),(W-.27,2.12,3.33)],batik); box((W-.2,0,4.12),(.12,6.4,.06),cove)
for x in(-3.3,3.3): box((x,D-.2,H/2),(.55,.5,H),wood)
def ring(r0,r1,z,m,n=48):
    v=[(r*cos(2*pi*k/n),r*sin(2*pi*k/n),z) for r in(r0,r1) for k in range(n)]
    mesh(v,[(k,n+k,n+(k+1)%n,(k+1)%n) for k in range(n)],m,[c for k in range(n) for c in((k/6,0),(k/6,1),((k+1)/6,1),((k+1)/6,0))])
maroon=mat('maroon',0x5e1a18); navy=mat('navy',0x14233f)
ring(0.01,2.5,.012,maroon); ring(2.5,2.58,.013,gold); ring(2.58,3.2,.012,batik); ring(3.2,3.28,.013,gold); ring(3.28,3.5,.012,navy)
def chair(x,y,a):
    P=lambda f,s,z:(x+cos(a)*f-sin(a)*s,y+sin(a)*f+cos(a)*s,z)
    box(P(0,0,.46),(.42,.42,.06),red,a)
    box(P(0,0,.415),(.42,.42,.03),gold,a)
    for f in(-.18,.18):
        for s in(-.18,.18):
            h=.95 if f>0 else .41; box(P(f,s,h/2),(.035,.035,h),gold,a,skip=('bottom',))
    for z in(.93,.72): box(P(.18,0,z),(.03,.38,.06),gold,a)
    for s in(-.07,.07): box(P(.18,s,.72),(.02,.025,.4),gold,a)
def plant(x,y,s):
    lathe((x,y,0),[(.2*s,0),(.28*s,.45*s),(.25*s,.45*s)],clay,12)
    for i in range(46):
        a=random.random()*2*pi; e=random.uniform(.25,1.35); L=random.uniform(.6,1.15)*s; w=.09*s
        b=(x,y,.45*s+random.random()*.35*s); mid=(b[0]+cos(a)*cos(e)*L*.55,b[1]+sin(a)*cos(e)*L*.55,b[2]+sin(e)*L*.62); tip=(b[0]+cos(a)*cos(e)*L*1.05,b[1]+sin(a)*cos(e)*L*1.05,b[2]+sin(e)*L*.72)
        px,py=-sin(a)*w,cos(a)*w; m=random.choice((leaf,leaf2))
        mesh([b,(mid[0]+px,mid[1]+py,mid[2]),tip,(mid[0]-px,mid[1]-py,mid[2])],[(0,1,2,3)],m); mesh([b,(mid[0]+px,mid[1]+py,mid[2]),tip,(mid[0]-px,mid[1]-py,mid[2])],[(3,2,1,0)],m)
def table(x,y,t):
    lathe((x,y,0),[(1.0,.02),(.84,.5),(.8,.74),(.77,.76)],linen,28,.05)
    r=.72; quad([(x+r*1.06*cos(t+k*pi/2),y+r*1.06*sin(t+k*pi/2),.768) for k in range(4)],batik)
    lathe((x,y,.77),[(.06,0),(.09,.12),(.05,.24)],gold,8)
    for i in range(16):
        a=random.random()*2*pi; e=random.uniform(.3,1.4); L=.3; b=(x,y,.98); tip=(x+cos(a)*cos(e)*L,y+sin(a)*cos(e)*L,.98+sin(e)*L); px,py=-sin(a)*.05,cos(a)*.05
        m=random.choice((leaf2,red,gold,white)); c=((b[0]+tip[0])/2,(b[1]+tip[1])/2,(b[2]+tip[2])/2+.03)
        for f in((0,1,2,3),(3,2,1,0)): mesh([b,(c[0]+px,c[1]+py,c[2]),tip,(c[0]-px,c[1]-py,c[2])],[f],m)
    for k in range(6):
        a=t+k*pi/3; chair(x+1.08*cos(a),y+1.08*sin(a),a)
        lathe((x+.55*cos(a),y+.55*sin(a),.772),[(.12,0),(.13,.012)],white,12); lathe((x+.42*cos(a+.35),y+.42*sin(a+.35),.772),[(.025,0),(.04,.13)],white,6)
    noshadow.append(box((x,y,3.9),(.02,.02,1.8),dark)); o=lathe((x,y,2.72),[(.4,0),(.36,.16),(.2,.32),(.05,.38)],rattan,16); noshadow.append(o)
    o=lathe((x,y,2.725),[(.05,.02),(.3,.0)][::-1],bulb,12); noshadow.append(o)
for i,(x,y) in enumerate([(-8.3,-5.6),(-8.3,-1.9),(-8.3,1.9),(-8.3,5.6),(8.3,-5.6),(8.3,-1.9),(8.3,1.9),(8.3,5.6),(-4.3,6.4),(0,6.5),(4.3,6.4),(-4.3,-6.4),(0,-6.5),(4.3,-6.4)]): table(x,y,i*.37)
for x,y,s in((-10.2,8.2,1.5),(10.2,8.2,1.5),(-10.2,-8.2,1.5),(10.2,-8.2,1.4),(-3.3,8.35,1),(3.3,8.35,1),(10.3,3.9,1.1),(10.3,-3.9,1.1)): plant(x,y,s)
for o in noshadow: o.visible_shadow=False
# light: the same side as the sun of the app, which is (-2.8, 5, 3) with y up and z towards the guest
s=bpy.data.lights.new('sun','SUN'); s.energy=3.4; s.angle=.12; s.color=(1,.9,.76); so=bpy.data.objects.new('sun',s); sc.collection.objects.link(so)
from mathutils import Vector
so.rotation_euler=Vector((-2.8,-3,5)).to_track_quat('Z','Y').to_euler()
wd=bpy.data.worlds.new('w'); sc.world=wd; wd.use_nodes=True; wd.node_tree.nodes['Background'].inputs[0].default_value=(1,.86,.7,1); wd.node_tree.nodes['Background'].inputs[1].default_value=.25
for x in(-7,0,7):
    a=bpy.data.lights.new('f','AREA'); a.energy=70; a.size=5; a.color=(1,.85,.66); ao=bpy.data.objects.new('f',a); ao.location=(x,0,4.4); sc.collection.objects.link(ao)
# the inside of every wall faces the middle
for o in objs:
    me=o.data
    if len(me.polygons)==1 and me.materials[0] in(cream,garden) :
        p=me.polygons[0]; c=Vector(p.center); 
        if p.normal.dot(Vector((0,0,2))-Vector((c.x,c.y,2)))<0: me.flip_normals()
print('triangles',sum(len(p.vertices)-2 for o in objs for p in o.data.polygons))
if MODE=='look':
    cam=bpy.data.cameras.new('c'); co=bpy.data.objects.new('c',cam); sc.collection.objects.link(co); sc.camera=co; cam.angle=math.radians(43); cam.clip_end=100; cam.clip_start=.05
    sc.render.resolution_x=744; sc.render.resolution_y=640; sc.cycles.samples=24; sc.view_settings.view_transform='Standard'; sc.cycles.use_denoising=True
    for i,(yaw,tilt,dist) in enumerate([(.35,1.15,5.2),(1.7,1.3,5)]):
        d=Vector((sin(tilt)*sin(yaw),-sin(tilt)*cos(yaw),cos(tilt))); co.location=Vector((0,0,.85))+d*dist; co.rotation_euler=d.to_track_quat('Z','Y').to_euler()
        sc.render.filepath=f'{OUT}/look{i}.png'; bpy.ops.render.render(write_still=True)
    sys.exit()
bpy.ops.object.select_all(action='DESELECT')
for o in objs: o.select_set(True)
# joined in two parts, because the light must pass the ceiling
def join(l):
    bpy.ops.object.select_all(action='DESELECT')
    for o in l: o.select_set(True)
    bpy.context.view_layer.objects.active=l[0]; bpy.ops.object.join(); return bpy.context.view_layer.objects.active
upper=join(noshadow); lower=join([o for o in sc.objects if o.type=='MESH' and o!=upper]); upper.visible_shadow=False
parts=[lower,upper]
bpy.ops.object.select_all(action='DESELECT')
for o in parts:
    o.select_set(True); u=o.data.uv_layers.new(name='bake'); o.data.uv_layers.active=u
bpy.ops.object.mode_set(mode='EDIT'); bpy.ops.mesh.select_all(action='SELECT')
bpy.ops.uv.smart_project(angle_limit=math.radians(60),island_margin=1.5/SIZE,area_weight=0,scale_to_bounds=False); 
bpy.ops.uv.select_all(action='SELECT'); bpy.ops.uv.average_islands_scale(); bpy.ops.uv.pack_islands(margin=1.5/SIZE,rotate=True); bpy.ops.object.mode_set(mode='OBJECT')
im=bpy.data.images.new('bake',SIZE,SIZE,float_buffer=True)
for m in mats.values():
    t=m.node_tree.nodes.new('ShaderNodeTexImage'); t.image=im; m.node_tree.nodes.active=t
sc.render.bake.margin=3; sc.render.bake.use_clear=True; sc.cycles.bake_type='COMBINED'
bpy.context.view_layer.objects.active=lower
bpy.ops.object.bake(type='COMBINED')
import numpy as np
a=np.empty(SIZE*SIZE*4,np.float32); im.pixels.foreach_get(a); np.save(OUT+'/bake.npy',a.reshape(SIZE,SIZE,4)[::-1])
pos=[];uv=[]
for o in parts:
    me=o.data; me.calc_loop_triangles(); L=me.uv_layers['bake'].data; mw=o.matrix_world
    for t in me.loop_triangles:
        for vi,li in zip(t.vertices,t.loops):
            p=mw@me.vertices[vi].co; pos.append((p.x,p.z,-p.y)); uv.append((L[li].uv[0],1-L[li].uv[1]))
np.savez(OUT+'/mesh.npz',pos=np.array(pos,np.float32),uv=np.array(uv,np.float32)); print('corners',len(pos))
