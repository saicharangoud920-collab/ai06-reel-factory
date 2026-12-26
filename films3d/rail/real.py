"""Photoreal railway test: Poly Haven (CC0) HDRI + PBR textures, real Indian broad-gauge scale,
golden-hour light, low tracking camera, Cycles + denoise. Renders a few stills.
blender -b -P films3d/rail/real.py -- --out /tmp/prev/real/r_ --res 1080x1920 --samples 64"""
import json
import math
import os
import sys
import urllib.request

import bpy

argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
opt = {argv[i][2:]: argv[i + 1] for i in range(0, len(argv) - 1, 2)}
OUT = opt.get("out", "/tmp/prev/real/r_")
W, H = map(int, opt.get("res", "1080x1920").split("x"))
SAMPLES = int(opt.get("samples", "64"))
CACHE = "/tmp/ph"
os.makedirs(CACHE, exist_ok=True)
UA = {"User-Agent": "ai06-reel-factory (CC0 assets from polyhaven.com)"}


def get(url):
    return urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=120).read()


def api(path):
    return json.loads(get("https://api.polyhaven.com/" + path))


def pick(kind, words, cat=None):
    assets = api(f"assets?t={kind}" + (f"&c={cat}" if cat else ""))
    for w in words:
        for aid in sorted(assets):
            if w in aid:
                return aid
    return sorted(assets)[0]


def fetch(url, name):
    p = os.path.join(CACHE, name)
    if not os.path.exists(p):
        open(p, "wb").write(get(url))
    return p


def texture_set(aid, res="2k"):
    files = api(f"files/{aid}")
    out = {}
    for key, names in {"diff": ["Diffuse", "diff"], "nor": ["nor_gl"], "rough": ["Rough", "rough"],
                       "disp": ["Displacement", "disp"], "arm": ["arm"]}.items():
        for n in names:
            if n in files and res in files[n]:
                fmt = "jpg" if "jpg" in files[n][res] else list(files[n][res])[0]
                out[key] = fetch(files[n][res][fmt]["url"], f"{aid}_{key}.{fmt}")
                break
    print("texture", aid, list(out))
    return out


def pbr(name, tex, scale=1.0, disp=0.0, metal=0.0):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    nt = m.node_tree
    bsdf = nt.nodes["Principled BSDF"]
    bsdf.inputs["Metallic"].default_value = metal
    coord = nt.nodes.new("ShaderNodeTexCoord")
    mp = nt.nodes.new("ShaderNodeMapping")
    mp.inputs["Scale"].default_value = (scale, scale, scale)
    nt.links.new(coord.outputs["UV"], mp.inputs["Vector"])

    def img(path, non_color=False):
        n = nt.nodes.new("ShaderNodeTexImage")
        n.image = bpy.data.images.load(path)
        if non_color:
            n.image.colorspace_settings.name = "Non-Color"
        nt.links.new(mp.outputs["Vector"], n.inputs["Vector"])
        return n
    if "diff" in tex:
        nt.links.new(img(tex["diff"]).outputs["Color"], bsdf.inputs["Base Color"])
    if "rough" in tex:
        nt.links.new(img(tex["rough"], True).outputs["Color"], bsdf.inputs["Roughness"])
    elif "arm" in tex:
        sep = nt.nodes.new("ShaderNodeSeparateColor")
        nt.links.new(img(tex["arm"], True).outputs["Color"], sep.inputs["Color"])
        nt.links.new(sep.outputs["Green"], bsdf.inputs["Roughness"])
    if "nor" in tex:
        nm = nt.nodes.new("ShaderNodeNormalMap")
        nt.links.new(img(tex["nor"], True).outputs["Color"], nm.inputs["Color"])
        nt.links.new(nm.outputs["Normal"], bsdf.inputs["Normal"])
    if disp and "disp" in tex:
        d = nt.nodes.new("ShaderNodeDisplacement")
        d.inputs["Scale"].default_value = disp
        nt.links.new(img(tex["disp"], True).outputs["Color"], d.inputs["Height"])
        nt.links.new(d.outputs["Displacement"], nt.nodes["Material Output"].inputs["Displacement"])
        m.displacement_method = "BOTH"
    return m


# ---------- scene ----------
bpy.ops.wm.read_factory_settings(use_empty=True)
sc = bpy.context.scene
sc.render.engine = "CYCLES"
sc.cycles.device = "CPU"
sc.cycles.samples = SAMPLES
sc.cycles.use_denoising = True
sc.cycles.denoiser = "OPENIMAGEDENOISE"
sc.render.resolution_x, sc.render.resolution_y = W, H
sc.view_settings.view_transform = "AgX"
sc.view_settings.look = "AgX - Punchy"
sc.cycles.max_bounces = 6

# golden-hour sky (real HDRI)
hid = pick("hdris", ["sunset", "evening", "golden", "dusk"], "sunrise-sunset")
hfiles = api(f"files/{hid}")["hdri"]["2k"]["hdr"]["url"]
hdr = fetch(hfiles, f"{hid}.hdr")
print("hdri", hid)
world = bpy.data.worlds.new("w")
sc.world = world
world.use_nodes = True
env = world.node_tree.nodes.new("ShaderNodeTexEnvironment")
env.image = bpy.data.images.load(hdr)
mapn = world.node_tree.nodes.new("ShaderNodeMapping")
mapn.inputs["Rotation"].default_value = (0, 0, math.radians(float(opt.get("sunrot", "200"))))
co = world.node_tree.nodes.new("ShaderNodeTexCoord")
world.node_tree.links.new(co.outputs["Generated"], mapn.inputs["Vector"])
world.node_tree.links.new(mapn.outputs["Vector"], env.inputs["Vector"])
world.node_tree.links.new(env.outputs["Color"], world.node_tree.nodes["Background"].inputs["Color"])
world.node_tree.nodes["Background"].inputs["Strength"].default_value = 1.2

gravel = texture_set(pick("textures", ["gravel", "pebble", "rock_ground", "rocks"]))
concrete = texture_set(pick("textures", ["concrete_floor", "concrete", "plaster"]))
metal = texture_set(pick("textures", ["rusty_metal", "rust", "metal"]))
soil = texture_set(pick("textures", ["forrest_ground", "dry_ground", "ground", "dirt"]))

m_gravel = pbr("ballast", gravel, scale=3.0, disp=0.08)
m_conc = pbr("sleeper", concrete, scale=1.5)
m_rust = pbr("rail_side", metal, scale=2.0, metal=0.6)
m_soil = pbr("soil", soil, scale=6.0, disp=0.03)
m_top = bpy.data.materials.new("rail_top")
m_top.use_nodes = True
b = m_top.node_tree.nodes["Principled BSDF"]
b.inputs["Base Color"].default_value = (0.75, 0.76, 0.78, 1)
b.inputs["Metallic"].default_value = 1.0
b.inputs["Roughness"].default_value = 0.22

L = 60.0  # metres of track
GAUGE = 1.676  # Indian broad gauge


def box(name, size, loc, mat):
    bpy.ops.mesh.primitive_cube_add(size=1, location=loc)
    o = bpy.context.object
    o.name = name
    o.scale = size
    bpy.ops.object.transform_apply(scale=True)
    bpy.ops.object.mode_set(mode="EDIT")
    bpy.ops.uv.cube_project(cube_size=1.0)
    bpy.ops.object.mode_set(mode="OBJECT")
    o.data.materials.append(mat)
    return o

# ground (soil), ballast bed (displaced gravel, real 3D stones), shoulders sloping down
bpy.ops.mesh.primitive_plane_add(size=1, location=(0, L / 2, -0.35))
g = bpy.context.object
g.scale = (60, L + 40, 1)
bpy.ops.object.transform_apply(scale=True)
g.data.materials.append(m_soil)
g.modifiers.new("s", "SUBSURF").levels = 3
g.cycles.use_adaptive_subdivision = True if hasattr(g, "cycles") else False

bpy.ops.mesh.primitive_plane_add(size=1, location=(0, L / 2, 0))
bed = bpy.context.object
bed.scale = (3.4, L + 6, 1)
bpy.ops.object.transform_apply(scale=True)
bpy.ops.object.mode_set(mode="EDIT")
bpy.ops.mesh.subdivide(number_cuts=60)
bpy.ops.uv.unwrap()
bpy.ops.object.mode_set(mode="OBJECT")
for v in bed.data.vertices:  # trapezoid shoulders
    ax = abs(v.co.x)
    if ax > 1.2:
        v.co.z = -0.35 * (ax - 1.2) / 0.5
bed.data.materials.append(m_gravel)
bed.modifiers.new("s", "SUBSURF").levels = 2
sc.cycles.feature_set = "EXPERIMENTAL"  # adaptive subdivision -> true displacement of the stones
bed.cycles.use_adaptive_subdivision = True
g.cycles.use_adaptive_subdivision = True

# concrete sleepers every 0.6 m, rails on top
y = -3.0
while y < L + 3:
    box("sleeper", (2.75, 0.25, 0.2), (0, y, 0.05), m_conc)
    y += 0.6
for sx in (-GAUGE / 2, GAUGE / 2):
    box("rail_web", (0.016, L + 6, 0.11), (sx, L / 2, 0.22), m_rust)
    box("rail_foot", (0.14, L + 6, 0.02), (sx, L / 2, 0.16), m_rust)
    box("rail_head", (0.07, L + 6, 0.045), (sx, L / 2, 0.295), m_top)

# camera shots
cam_data = bpy.data.cameras.new("cam")
cam = bpy.data.objects.new("cam", cam_data)
sc.collection.objects.link(cam)
sc.camera = cam
cam_data.dof.use_dof = True
shots = [
    # (location, rotation deg, lens, focus distance, aperture) : low tracking shot down the rails
    ((0.45, 2.0, 0.42), (88, 0, 0), 28, 4.0, 2.8),
    # close-up of the stones beside a sleeper
    ((1.05, 6.0, 0.55), (52, 0, 155), 50, 0.9, 2.0),
    # wide side view at golden hour
    ((6.5, 10.0, 1.6), (82, 0, 128), 35, 7.0, 5.6),
]
for i, (loc, rot, lens, focus, ap) in enumerate(shots):
    cam.location = loc
    cam.rotation_euler = [math.radians(a) for a in rot]
    cam_data.lens = lens
    cam_data.dof.focus_distance = focus
    cam_data.dof.aperture_fstop = ap
    sc.render.filepath = f"{OUT}{i:02d}.jpg"
    sc.render.image_settings.file_format = "JPEG"
    sc.render.image_settings.quality = 92
    bpy.ops.render.render(write_still=True)
    print("rendered", sc.render.filepath, flush=True)
