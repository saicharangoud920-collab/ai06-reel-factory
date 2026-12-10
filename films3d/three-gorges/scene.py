"""Three Gorges Dam, built step by step: a procedural 3D scene for Blender (Cycles, CPU).

  blender -b -P scene.py -- --timing build/timing.json --out frames/f_ --res 1080x1920 --samples 24 \
          [--start 1 --end 400] [--step 1]

Units: 1 Blender unit = 10 m. River flows along +Y. Dam axis at y = 0.
A simplified illustration: channel -> closure -> cofferdams + dry pit -> concrete blocks -> blast, water, power.
"""
import argparse
import json
import math
import random
import sys

import bpy

argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
ap = argparse.ArgumentParser()
ap.add_argument("--timing", required=True)
ap.add_argument("--out", required=True)
ap.add_argument("--res", default="1080x1920")
ap.add_argument("--samples", type=int, default=24)
ap.add_argument("--start", type=int, default=0)
ap.add_argument("--end", type=int, default=0)
ap.add_argument("--step", type=int, default=1)
A = ap.parse_args(argv)

T = json.load(open(A.timing))
FPS = T["fps"]
STEPS = {s["id"]: s for s in T["steps"]}


def F(sec):
    return int(round(sec * FPS)) + 1


def S(sid, k=0.0):
    """time inside a step: k=0 start, k=1 end"""
    s = STEPS[sid]
    return s["start"] + (s["end"] - s["start"]) * k


rng = random.Random(7)

# ------------------------------------------------------------------ scene setup
bpy.ops.wm.read_factory_settings(use_empty=True)
sc = bpy.context.scene
sc.render.engine = "CYCLES"
sc.cycles.device = "CPU"
sc.cycles.samples = A.samples
sc.cycles.use_denoising = True
try:
    sc.cycles.denoiser = "OPENIMAGEDENOISE"
except Exception:
    pass
sc.cycles.max_bounces = 4
sc.cycles.diffuse_bounces = 2
sc.cycles.glossy_bounces = 2
sc.cycles.transmission_bounces = 2
sc.cycles.use_adaptive_sampling = True
w, h = map(int, A.res.split("x"))
sc.render.resolution_x, sc.render.resolution_y = w, h
sc.render.resolution_percentage = 100
sc.render.fps = FPS
sc.frame_start = 1
sc.frame_end = T["frames"]
sc.render.image_settings.file_format = "PNG"
sc.render.film_transparent = False
sc.render.use_persistent_data = True
try:
    sc.view_settings.exposure = -0.6
    sc.view_settings.view_transform = "AgX"
    sc.view_settings.look = "AgX - Medium High Contrast"
except Exception:
    pass

# world: physical sky
world = bpy.data.worlds.new("World")
sc.world = world
world.use_nodes = True
wn = world.node_tree.nodes
bg = wn["Background"]
try:
    sky = wn.new("ShaderNodeTexSky")
    sky.sky_type = "NISHITA"
    sky.sun_elevation = math.radians(28)
    sky.sun_rotation = math.radians(210)
    sky.altitude = 200
    sky.sun_disc = False          # the sun lamp lights the scene; a sky sun disc overexposes everything
    world.node_tree.links.new(sky.outputs["Color"], bg.inputs["Color"])
    bg.inputs["Strength"].default_value = 0.22
except Exception:
    bg.inputs["Color"].default_value = (0.45, 0.6, 0.85, 1)
    bg.inputs["Strength"].default_value = 0.8

sun_data = bpy.data.lights.new("Sun", "SUN")
sun_data.energy = 2.2
sun_data.angle = math.radians(2.0)
sun_data.color = (1.0, 0.95, 0.86)
sun = bpy.data.objects.new("Sun", sun_data)
sun.rotation_euler = (math.radians(55), 0, math.radians(30))
sc.collection.objects.link(sun)


# ------------------------------------------------------------------ helpers
def mat(name, color, rough=0.6, metal=0.0, emit=None, noise=None, bump=0.0):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    nt = m.node_tree
    p = nt.nodes["Principled BSDF"]
    p.inputs["Base Color"].default_value = (*color, 1)
    p.inputs["Roughness"].default_value = rough
    p.inputs["Metallic"].default_value = metal
    if emit:
        p.inputs["Emission Color"].default_value = (*emit, 1)
        p.inputs["Emission Strength"].default_value = 0.0
    if noise:  # (color2, scale): mottled surface
        tex = nt.nodes.new("ShaderNodeTexNoise")
        tex.inputs["Scale"].default_value = noise[1]
        ramp = nt.nodes.new("ShaderNodeValToRGB")
        ramp.color_ramp.elements[0].color = (*color, 1)
        ramp.color_ramp.elements[1].color = (*noise[0], 1)
        nt.links.new(tex.outputs["Fac"], ramp.inputs["Fac"])
        nt.links.new(ramp.outputs["Color"], p.inputs["Base Color"])
    if bump:
        tex2 = nt.nodes.new("ShaderNodeTexNoise")
        tex2.inputs["Scale"].default_value = 3.0
        bn = nt.nodes.new("ShaderNodeBump")
        bn.inputs["Strength"].default_value = bump
        nt.links.new(tex2.outputs["Fac"], bn.inputs["Height"])
        nt.links.new(bn.outputs["Normal"], p.inputs["Normal"])
    return m


def water_mat(name):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    nt = m.node_tree
    p = nt.nodes["Principled BSDF"]
    p.inputs["Base Color"].default_value = (0.01, 0.06, 0.09, 1)
    p.inputs["Roughness"].default_value = 0.06
    coord = nt.nodes.new("ShaderNodeTexCoord")
    mapn = nt.nodes.new("ShaderNodeMapping")
    nt.links.new(coord.outputs["Object"], mapn.inputs["Vector"])
    tex = nt.nodes.new("ShaderNodeTexNoise")
    tex.inputs["Scale"].default_value = 1.6
    tex.inputs["Detail"].default_value = 6
    nt.links.new(mapn.outputs["Vector"], tex.inputs["Vector"])
    bn = nt.nodes.new("ShaderNodeBump")
    bn.inputs["Strength"].default_value = 0.25
    nt.links.new(tex.outputs["Fac"], bn.inputs["Height"])
    nt.links.new(bn.outputs["Normal"], p.inputs["Normal"])
    # flowing ripples: slide the pattern downstream over the whole film
    loc = mapn.inputs["Location"]
    loc.default_value = (0, 0, 0)
    loc.keyframe_insert("default_value", frame=1)
    loc.default_value = (0, -T["duration"] * 0.9, 0)
    loc.keyframe_insert("default_value", frame=T["frames"])
    for fc in (nt.animation_data.action.fcurves if nt.animation_data and nt.animation_data.action else []):
        for kp in fc.keyframe_points:
            kp.interpolation = "LINEAR"
    return m


def box(name, x0, x1, y0, y1, z0, z1, material, anchor="center"):
    """Axis-aligned box; the origin sits at the anchor so scaling grows from there."""
    ax = {"center": ((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2), "bottom": ((x0 + x1) / 2, (y0 + y1) / 2, z0),
          "xmin": (x0, (y0 + y1) / 2, (z0 + z1) / 2), "top": ((x0 + x1) / 2, (y0 + y1) / 2, z1)}[anchor]
    vx = [(x - ax[0], y - ax[1], z - ax[2]) for z in (z0, z1) for y in (y0, y1) for x in (x0, x1)]
    faces = [(0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)]
    me = bpy.data.meshes.new(name)
    me.from_pydata(vx, [], faces)
    me.update()
    ob = bpy.data.objects.new(name, me)
    ob.location = ax
    ob.data.materials.append(material)
    sc.collection.objects.link(ob)
    return ob


def plane(name, x0, x1, y0, y1, z, material):
    me = bpy.data.meshes.new(name)
    me.from_pydata([(x0, y0, 0), (x1, y0, 0), (x1, y1, 0), (x0, y1, 0)], [], [(0, 1, 2, 3)])
    me.update()
    ob = bpy.data.objects.new(name, me)
    ob.location = (0, 0, z)
    ob.data.materials.append(material)
    sc.collection.objects.link(ob)
    return ob


def show(ob, sec, visible=True):
    """hide/show at a moment (hidden before if visible=True)"""
    f = F(sec)
    ob.hide_render = visible
    ob.keyframe_insert("hide_render", frame=max(1, f - 1))
    ob.hide_render = not visible
    ob.keyframe_insert("hide_render", frame=f)


def key(ob, prop, frames_vals):
    for sec, val in frames_vals:
        setattr(ob, prop, val)
        ob.keyframe_insert(prop, frame=F(sec))


# ------------------------------------------------------------------ materials
M_GRASS = mat("grass", (0.05, 0.11, 0.03), 0.9, noise=((0.12, 0.15, 0.05), 0.08), bump=0.3)
M_ROCK = mat("rock", (0.16, 0.14, 0.12), 0.85, noise=((0.26, 0.23, 0.2), 0.4), bump=0.5)
M_BED = mat("riverbed", (0.14, 0.09, 0.05), 0.95, noise=((0.2, 0.14, 0.08), 0.3), bump=0.4)
M_CONC = mat("concrete", (0.5, 0.49, 0.46), 0.7, noise=((0.42, 0.41, 0.39), 0.8))
M_FRESH = mat("fresh", (0.62, 0.6, 0.55), 0.6)
M_FILL = mat("fill", (0.25, 0.2, 0.15), 0.95, noise=((0.33, 0.27, 0.2), 0.6), bump=0.6)
M_STEEL = mat("crane", (0.95, 0.62, 0.08), 0.45, metal=0.3)
M_TRUCK = mat("truck", (0.95, 0.75, 0.1), 0.5)
M_GLOW = mat("turbine", (0.2, 0.2, 0.22), 0.4, emit=(0.4, 0.85, 1.0))
M_WATER = water_mat("water")

# ------------------------------------------------------------------ terrain (a valley)
RIV_L, ISL0, ISL1, CH1 = -14.0, 10.0, 13.0, 20.0     # river from x=-14 to 10, island 10-13, new channel 13-20


def ground(x, y):
    n = 0.8 * math.sin(x * 0.21 + y * 0.13) + 0.6 * math.sin(y * 0.31 - x * 0.07) + 0.4 * math.sin(x * 0.5 + y * 0.45)
    if x < RIV_L:
        d = RIV_L - x
        return -2 + min(d, 6) * 0.5 + max(0, d - 6) * 1.4 + (n * 1.5 if d > 6 else 0)
    if x <= ISL0:
        return -2.0
    if x <= ISL1:
        return 0.7
    if x <= CH1:
        return -2.0
    d = x - CH1
    return -2 + min(d, 6) * 0.5 + max(0, d - 6) * 1.4 + (n * 1.5 if d > 6 else 0)


NX, NY = 190, 230
X0, X1, Y0, Y1 = -170.0, 180.0, -230.0, 230.0
verts, faces = [], []
for j in range(NY):
    for i in range(NX):
        x = X0 + (X1 - X0) * i / (NX - 1)
        y = Y0 + (Y1 - Y0) * j / (NY - 1)
        verts.append((x, y, min(ground(x, y), 38 + 4 * math.sin(x * 0.05 + y * 0.04))))
for j in range(NY - 1):
    for i in range(NX - 1):
        a = j * NX + i
        faces.append((a, a + 1, a + NX + 1, a + NX))
me = bpy.data.meshes.new("terrain")
me.from_pydata(verts, [], faces)
me.update()
for poly in me.polygons:
    poly.use_smooth = True
terrain = bpy.data.objects.new("terrain", me)
sc.collection.objects.link(terrain)
# colour the valley: rock slopes, grass tops, mud in the river bed (material by height)
terrain.data.materials.append(M_GRASS)
terrain.data.materials.append(M_ROCK)
terrain.data.materials.append(M_BED)
for poly in me.polygons:
    z = poly.center.z
    poly.material_index = 2 if z < -1.5 else (1 if z < 9 or poly.normal.z < 0.8 else 0)

# ------------------------------------------------------------------ actors
s1a, s1b = S("S1", 0.15), S("S1", 0.75)
# the land plug in the new channel sinks away (excavation)
plug = box("plug", ISL1 + 0.1, CH1 - 0.1, Y0, Y1, -2.0, 0.9, M_FILL, anchor="bottom")
key(plug, "scale", [(s1a, (1, 1, 1)), (s1b, (1, 1, 0.001))])
show(plug, s1b + 0.1, visible=False)
# excavators digging along the channel
for k in range(3):
    ex = box(f"digger{k}", -0.8, 0.8, -1.2, 1.2, 0, 1.0, M_TRUCK, anchor="bottom")
    arm = box(f"arm{k}", -0.15, 0.15, 0.6, 3.2, 1.0, 1.4, M_STEEL, anchor="bottom")
    arm.parent = ex
    y = -30 + k * 30
    key(ex, "location", [(S("S1", 0.0), (16.5, y, 1.0)), (s1b, (16.5, y + 6, -1.9))])
    key(ex, "rotation_euler", [(S("S1", 0.1 + 0.15 * i), (0, 0, math.radians(20 * (-1) ** i))) for i in range(5)])
    show(ex, S("S1", 0.0) - 0.2)
    show(ex, S("S2", 0.1), visible=False)
# water in the new channel
chw = plane("channel_water", ISL1, CH1 + 1.5, Y0, Y1, -2.1, M_WATER)
key(chw, "location", [(S("S1", 0.55), (0, 0, -2.1)), (S("S1", 0.95), (0, 0, 0.0))])

# river water: upstream / pit (two halves) / downstream
up_w = plane("up_water", RIV_L - 1, ISL0, Y0, -9.2, 0.0, M_WATER)
pit_u = plane("pit_up", RIV_L - 1, ISL0, -9.2, -2.0, 0.0, M_WATER)
pit_d = plane("pit_down", RIV_L - 1, ISL0, -2.0, 9.2, 0.0, M_WATER)
dn_w = plane("down_water", RIV_L - 1, ISL0, 9.2, Y1, 0.0, M_WATER)

# STEP 2: upstream cofferdam pushed across the river by trucks
s2a, s2b = S("S2", 0.1), S("S2", 0.7)
cof_u = box("cofferdam_up", RIV_L - 1, ISL0 + 0.2, -10.8, -7.8, -2.0, 1.4, M_FILL, anchor="xmin")
key(cof_u, "scale", [(s2a, (0.001, 1, 1)), (s2b, (1, 1, 1))])
for k in range(4):
    tr = box(f"truck{k}", -0.9, 0.9, -0.55, 0.55, 0, 0.9, M_TRUCK, anchor="bottom")
    bed = box(f"load{k}", -0.8, 0.2, -0.5, 0.5, 0.9, 1.3, M_FILL, anchor="bottom")
    bed.parent = tr
    trips = []
    t = s2a + k * 0.35
    while t < s2b:
        tip = RIV_L - 1 + (ISL0 + 1.2 - RIV_L) * min(1, (t - s2a + 0.6) / (s2b - s2a))
        trips += [(t, (RIV_L - 6, -9.3, 1.4)), (t + 0.6, (tip - 1.5, -9.3, 1.4))]
        t += 1.2
    key(tr, "location", trips)
    show(tr, s2a - 0.1)
    show(tr, S("S3", 0.05), visible=False)

# STEP 3: downstream cofferdam, then the pit drains
s3a, s3b, s3c = S("S3", 0.05), S("S3", 0.4), S("S3", 0.9)
cof_d = box("cofferdam_down", RIV_L - 1, ISL0 + 0.2, 7.8, 10.8, -2.0, 1.4, M_FILL, anchor="xmin")
key(cof_d, "scale", [(s3a, (0.001, 1, 1)), (s3b, (1, 1, 1))])
for pw in (pit_u, pit_d):
    key(pw, "location", [(s3b, (0, 0, 0.0)), (s3c, (0, 0, -2.3))])
# pumps: pipes over the downstream cofferdam
for k in range(3):
    pipe = box(f"pump{k}", -0.25, 0.25, 4.0, 13.0, 1.0, 1.5, M_STEEL, anchor="bottom")
    pipe.location = (-8 + k * 7, 0, 1.4)
    show(pipe, s3b)
    show(pipe, S("S4", 0.1), visible=False)

# STEP 4: the dam rises block by block; tower cranes swing
s4a, s4b = S("S4", 0.05), S("S4", 0.88)
COLS, LAYERS, LH = 12, 9, 2.1                       # 9 layers x 21 m ~ 185 m
CW = (ISL0 - RIV_L) / COLS
for L in range(LAYERS):
    depth = 7.0 * (1 - 0.72 * L / (LAYERS - 1))     # gravity dam: thick base, slim crest
    for c in range(COLS):
        x0 = RIV_L + c * CW
        z0 = -2.0 + L * LH
        b = box(f"blk{L}_{c}", x0 + 0.05, x0 + CW - 0.05, -2.0, -2.0 + depth, z0, z0 + LH - 0.06,
                M_FRESH if (L + c) % 2 else M_CONC, anchor="bottom")
        t = s4a + (s4b - s4a) * (L + rng.uniform(0, 0.9)) / LAYERS
        b.location.z += 3.0
        b.keyframe_insert("location", frame=F(t))
        b.location.z -= 3.0
        b.keyframe_insert("location", frame=F(t + 0.35))
        show(b, t)
# the channel section of the dam closes at the start of step 5
s5a = S("S5", 0.0)
for L in range(LAYERS):
    depth = 7.0 * (1 - 0.72 * L / (LAYERS - 1))
    for c in range(3):
        x0 = ISL0 + c * (CH1 + 1.5 - ISL0) / 3
        z0 = -2.0 + L * LH
        b = box(f"blkR{L}_{c}", x0 + 0.05, x0 + (CH1 + 1.5 - ISL0) / 3 - 0.05, -2.0, -2.0 + depth, z0, z0 + LH - 0.06, M_CONC, anchor="bottom")
        show(b, s4b + (L * 3 + c) * 0.03)
# tower cranes in the pit + conveyor belts
for k, x in enumerate((-10.0, -2.0, 6.0)):
    mast = box(f"mast{k}", -0.35, 0.35, -0.35, 0.35, 0, 24.0, M_STEEL, anchor="bottom")
    mast.location = (x, -5.5, -2.0)
    jib = box(f"jib{k}", -3.0, 13.0, -0.3, 0.3, 0, 0.6, M_STEEL, anchor="bottom")
    jib.location = (x, -5.5, 21.5)
    key(jib, "rotation_euler", [(s4a + i * 0.9, (0, 0, math.radians(40 + 35 * math.sin(i * 1.7 + k)))) for i in range(int((s4b - s4a) / 0.9) + 2)])
    belt = box(f"belt{k}", -0.3, 0.3, -30.0, 0.0, -0.15, 0.15, M_CONC, anchor="center")
    belt.location = (x + 1.5, -8.0, 16.0)
    belt.rotation_euler = (math.radians(-14), 0, 0)
    for ob in (mast, jib, belt):
        show(ob, s4a - 0.3)
        show(ob, S("S5", 0.25), visible=False)

# STEP 5: blast the upstream cofferdam, water rises behind the dam, turbines light up
blast = STEPS["S5"]["voice_start"] + 0.9
show(cof_u, blast, visible=False)
show(cof_d, blast + 0.6, visible=False)
for k in range(34):
    ch = box(f"rock{k}", -0.5, 0.5, -0.5, 0.5, -0.5, 0.5, M_FILL)
    x = RIV_L + rng.uniform(0, ISL0 - RIV_L)
    vx, vy, vz = rng.uniform(-3, 3), rng.uniform(-6, 2), rng.uniform(6, 14)
    pts = []
    for i in range(8):
        tt = i * 0.15
        pts.append((blast + tt, (x + vx * tt, -9.3 + vy * tt, 1.0 + vz * tt - 9.8 * tt * tt)))
    key(ch, "location", pts)
    key(ch, "rotation_euler", [(blast, (0, 0, 0)), (blast + 1.0, (rng.uniform(0, 6), rng.uniform(0, 6), 0))])
    show(ch, blast)
    show(ch, blast + 1.1, visible=False)
flash_d = bpy.data.lights.new("flash", "POINT")
flash_d.energy = 0
flash = bpy.data.objects.new("flash", flash_d)
flash.location = (-2, -9.3, 4)
sc.collection.objects.link(flash)
for sec, e in ((blast - 0.05, 0), (blast, 2.5e6), (blast + 0.5, 0)):
    flash_d.energy = e
    flash_d.keyframe_insert("energy", frame=F(sec))
res = plane("reservoir", X0, X1, Y0, -2.05, 0.0, M_WATER)
show(res, blast)
s5b = S("S5", 0.85)
key(res, "location", [(blast, (0, 0, 0.0)), (s5b, (0, 0, 15.0))])
key(pit_u, "location", [(blast, (0, 0, -2.3)), (blast + 0.8, (0, 0, 0.0))])
key(pit_d, "location", [(S("S5", 0.55), (0, 0, -2.3)), (s5b, (0, 0, 0.0))])
key(chw, "location", [(s4b, (0, 0, 0.0)), (s5b, (0, 0, 0.0))])
# turbine outlets on the downstream face
for c in range(10):
    g = box(f"turb{c}", 0, 1.4, 0, 0.2, 0, 1.4, M_GLOW)
    g.location = (RIV_L + 1.5 + c * 2.3, 5.1, -0.6)
M_GLOW.node_tree.nodes["Principled BSDF"].inputs["Emission Strength"].default_value = 0.0
M_GLOW.node_tree.nodes["Principled BSDF"].inputs["Emission Strength"].keyframe_insert("default_value", frame=F(S("S5", 0.6)))
M_GLOW.node_tree.nodes["Principled BSDF"].inputs["Emission Strength"].default_value = 25.0
M_GLOW.node_tree.nodes["Principled BSDF"].inputs["Emission Strength"].keyframe_insert("default_value", frame=F(S("S5", 0.8)))

# ------------------------------------------------------------------ camera: a drone that follows each step
cam_d = bpy.data.cameras.new("cam")
cam_d.lens = 22
cam_d.clip_end = 2000
cam = bpy.data.objects.new("cam", cam_d)
sc.collection.objects.link(cam)
sc.camera = cam
tgt = bpy.data.objects.new("target", None)
sc.collection.objects.link(tgt)
con = cam.constraints.new("TRACK_TO")
con.target = tgt
con.track_axis = "TRACK_NEGATIVE_Z"
con.up_axis = "UP_Y"

SHOTS = [  # (time, camera position, look-at)
    (S("S0", 0.0), (3, -150, 80), (3, -10, 0)),
    (S("S0", 1.0), (3, -75, 42), (3, 0, 0)),
    (S("S1", 0.15), (28, -40, 26), (16, -5, -1)),
    (S("S1", 1.0), (30, 5, 22), (16, 8, -1)),
    (S("S2", 0.1), (-38, -36, 20), (-4, -9, 0)),
    (S("S2", 1.0), (-22, -40, 26), (0, -9, 0)),
    (S("S3", 0.1), (-34, 30, 24), (-2, 4, -1)),
    (S("S3", 1.0), (-30, 4, 34), (-2, 0, -2)),
    (S("S4", 0.05), (36, -36, 26), (-2, 0, 4)),
    (S("S4", 0.5), (40, 0, 30), (-2, 0, 7)),
    (S("S4", 1.0), (30, 34, 32), (-2, 0, 9)),
    (S("S5", 0.05), (-10, -52, 30), (-2, -6, 4)),
    (S("S5", 0.55), (-26, -70, 44), (0, 0, 8)),
    (S("S5", 1.0), (18, 46, 22), (-2, 2, 5)),
    (S("S6", 0.0), (30, 60, 34), (0, 0, 6)),
    (S("S6", 1.0), (5, 130, 90), (0, -10, 4)),
]
def above(p, clear=12.0):
    x, y, z = p
    g = min(ground(x, y), 42)
    return (x, y, max(z, g + clear))


for t, cpos, tpos in SHOTS:
    cam.location = above(cpos)
    cam.keyframe_insert("location", frame=F(t))
    tgt.location = tpos
    tgt.keyframe_insert("location", frame=F(t))

# ------------------------------------------------------------------ render
fs = A.start or 1
fe = A.end or T["frames"]
sc.frame_step = A.step
sc.frame_start, sc.frame_end = fs, fe
sc.render.filepath = A.out
bpy.ops.render.render(animation=True)
