#!/usr/bin/env python3
"""404 Engineering: .bbmodel -> Java resource pack + Bedrock resource pack + Geyser mappings.
Usage: python3 convert.py <out_dir>   (put the .bbmodel files next to this script or edit MODELS)
Model parameters:
  k      physical scale relative to the original model (1.0 = original size)
  lift   blocks from model CENTER down to the point that must sit on the armor-stand origin / pivot
  only   optional: names of outliner groups to include (propeller) ; skip: groups to exclude
  pivot  (x,y,z) in original model px that becomes the centre of the model
"""
import json, base64, os, sys, io, zipfile, uuid, shutil, math
from PIL import Image
NS = "eng404"
SHRINK = 0.5  # Java elements limited to -16..32 => shrink geometry, scale back in display transforms
HERE = os.path.dirname(os.path.abspath(__file__))
MODELS = [
  dict(id="plane_two_seat", src="plane_two_seat__2_.bbmodel", k=1.0, lift=1.75, skip=["propeller"], pivot=(0,0,0), tex="plane_two_seat"),
  dict(id="plane_propeller", src="plane_two_seat__2_.bbmodel", k=1.0, lift=0.25, only=["propeller"], pivot=(0,14,-27), tex="plane_two_seat"),
  dict(id="construction_table", src="construction_table__1_.bbmodel", k=0.65, lift=1.75, skip=[], pivot=(0,0,0), tex="construction_table"),
]
def snap(a):  # Java loader accepts only multiples of 22.5 in [-45,45]
    a = max(-45, min(45, a)); return round(a/22.5)*22.5
def find_src(name):
    for d in (HERE, os.path.join(HERE,".."), os.getcwd(), "/mnt/user-data/uploads"):
        p = os.path.join(d, name)
        if os.path.exists(p): return p
    raise SystemExit("missing "+name)
def groups_uuids(bb, names, mode):
    """collect element uuids inside outliner groups whose name in names"""
    res=set()
    def collect(n, out):
        for c in n["children"]:
            if isinstance(c,str): out.add(c)
            else: collect(c,out)
    def walk(nodes):
        for n in nodes:
            if isinstance(n,dict):
                if n["name"] in names: collect(n,res)
                else: walk(n["children"])
    walk(bb["outliner"]); return res
def select(bb, m):
    els=[e for e in bb["elements"] if e.get("type","cube")=="cube"]
    if m.get("only"):
        u=groups_uuids(bb,m["only"],"only"); els=[e for e in els if e["uuid"] in u]
    elif m.get("skip"):
        u=groups_uuids(bb,m["skip"],"skip"); els=[e for e in els if e["uuid"] not in u]
    # drop marker groups (empty) automatically; they are not cubes
    return els
def java_model(bb, m):
    els=select(bb,m); px,py,pz=m["pivot"]; k=m["k"]
    shift=-m["lift"]*16*SHRINK/k
    # centre model so that pivot x/z -> 8; y: pivot y -> 8+shift
    def T(p): return [8+(p[0]-px)*SHRINK, 8+(p[1]-py)*SHRINK+shift, 8+(p[2]-pz)*SHRINK]
    W=bb["resolution"]["width"]; H=bb["resolution"]["height"]; out=[]
    for e in els:
        f=T(e["from"]); t=T(e["to"])
        for v in f+t: assert -16<=v<=32, (e["name"],v)
        el={"name":e["name"],"from":[round(x,4) for x in f],"to":[round(x,4) for x in t],"faces":{}}
        r=e.get("rotation",[0,0,0]); o=T(e.get("origin",[0,0,0]))
        for ax,i in (("x",0),("y",1),("z",2)):
            if r[i]: el["rotation"]={"angle":snap(r[i]),"axis":ax,"origin":[round(x,4) for x in o]}
        for fn,fd in e["faces"].items():
            if fd.get("texture") is None: continue
            u=fd["uv"]; face={"uv":[round(u[0]*16/W,4),round(u[1]*16/H,4),round(u[2]*16/W,4),round(u[3]*16/H,4)],"texture":"#0"}
            if fd.get("rotation"): face["rotation"]=fd["rotation"]
            el["faces"][fn]=face
        out.append(el)
    fx=k/SHRINK
    return {"credit":"404 Engineering","texture_size":[W,H],"textures":{"0":f"{NS}:item/{m['tex']}","particle":f"{NS}:item/{m['tex']}"},
            "elements":out,
            "display":{"fixed":{"scale":[fx]*3},"head":{"scale":[round(fx/0.625,4)]*3},
                       "gui":{"rotation":[30,225,0],"scale":[round(0.55,3)]*3 if m["id"]!="plane_propeller" else [0.9]*3},
                       "thirdperson_righthand":{"scale":[0.4]*3},"firstperson_righthand":{"scale":[0.4]*3},"ground":{"scale":[0.4]*3}}}
def bedrock_geo(bb, m, anchor_neck):
    """Bedrock geometry. Armor-stand head attachable: body keeps absolute coords (floor = stand origin);
    propeller is re-centred so its pivot sits at the neck (y=24)."""
    els=select(bb,m); k=m["k"]; px,py,pz=m["pivot"]
    W=bb["resolution"]["width"]; H=bb["resolution"]["height"]; cubes=[]
    def P(p):  # model px -> bedrock px (x mirrored)
        if anchor_neck: return [-(p[0]-px)*k, 24+(p[1]-py)*k, (p[2]-pz)*k]
        return [-p[0]*k, p[1]*k, p[2]*k]
    for e in els:
        f=e["from"]; t=e["to"]; size=[(t[i]-f[i])*k for i in range(3)]
        a=P(f); b=P(t); org=[min(a[0],b[0]),min(a[1],b[1]),min(a[2],b[2])]
        c={"origin":[round(x,4) for x in org],"size":[round(x,4) for x in size],"uv":{}}
        r=e.get("rotation",[0,0,0])
        if any(r):
            c["pivot"]=[round(x,4) for x in P(e["origin"])]; c["rotation"]=[-r[0],-r[1],r[2]]
        swap={"east":"west","west":"east"}
        for fn,fd in e["faces"].items():
            if fd.get("texture") is None: continue
            u=fd["uv"]; c["uv"][swap.get(fn,fn)]={"uv":[u[0],u[1]],"uv_size":[u[2]-u[0],u[3]-u[1]]}
        cubes.append(c)
    return {"format_version":"1.12.0","minecraft:geometry":[{"description":{"identifier":f"geometry.{NS}_{m['id']}","texture_width":W,"texture_height":H,
        "visible_bounds_width":8,"visible_bounds_height":6,"visible_bounds_offset":[0,1.5,0]},
        "bones":[{"name":"root","pivot":[0,24,0],"binding":"q.item_slot_to_bone_name(c.item_slot)"},
                 {"name":"prop" if anchor_neck else "body","parent":"root","pivot":[0,24,0],"cubes":cubes}]}]}
def attachable(m):
    ident=f"{NS}:{m['id']}"
    d={"identifier":ident,"materials":{"default":"entity_alphatest","enchanted":"entity_alphatest_glint"},
       "textures":{"default":f"textures/entity/{NS}/{m['tex']}","enchanted":"textures/misc/enchanted_item_glint"},
       "geometry":{"default":f"geometry.{NS}_{m['id']}"},
       "scripts":{"parent_setup":"variable.helmet_layer_visible = 0.0;"},
       "render_controllers":["controller.render.item_default"]}
    if m["id"]=="plane_propeller":
        d["animations"]={"spin":"animation.eng404.propeller_spin"}; d["scripts"]["animate"]=["spin"]
    return {"format_version":"1.10.0","minecraft:attachable":{"description":d}}
def main(out):
    jp=os.path.join(out,"java_pack"); bp=os.path.join(out,"bedrock_pack")
    for p in (jp,bp): shutil.rmtree(p,ignore_errors=True)
    jm=f"{jp}/assets/{NS}"; 
    for d in (f"{jm}/models/item",f"{jm}/items",f"{jm}/textures/item",f"{bp}/models/entity",f"{bp}/attachables",f"{bp}/textures/entity/{NS}",f"{bp}/textures/items",f"{bp}/animations"):
        os.makedirs(d,exist_ok=True)
    texdone=set()
    for m in MODELS:
        bb=json.load(open(find_src(m["src"])))
        if m["tex"] not in texdone:
            raw=base64.b64decode(bb["textures"][0]["source"].split(",",1)[1]); img=Image.open(io.BytesIO(raw)).convert("RGBA")
            img.save(f"{jm}/textures/item/{m['tex']}.png"); img.save(f"{bp}/textures/entity/{NS}/{m['tex']}.png"); texdone.add(m["tex"])
        json.dump(java_model(bb,m),open(f"{jm}/models/item/{m['id']}.json","w"),indent=1)
        json.dump({"model":{"type":"minecraft:model","model":f"{NS}:item/{m['id']}"}},open(f"{jm}/items/{m['id']}.json","w"),indent=1)
        json.dump(bedrock_geo(bb,m,m["id"]=="plane_propeller"),open(f"{bp}/models/entity/{NS}_{m['id']}.geo.json","w"),indent=1)
        json.dump(attachable(m),open(f"{bp}/attachables/{NS}_{m['id']}.attachable.json","w"),indent=1)
        icon=Image.open(f"{jm}/textures/item/{m['tex']}.png").resize((32,32),Image.NEAREST); icon.save(f"{bp}/textures/items/{NS}_{m['id']}.png")
    # fake icon for the barrier-based table item
    shutil.copy(f"{bp}/textures/items/{NS}_construction_table.png",f"{bp}/textures/items/{NS}_construction_table_item.png")
    json.dump({"format_version":"1.8.0","name":"animation.eng404.propeller_spin","animations":{"animation.eng404.propeller_spin":{"loop":True,"animation_length":1,
        "bones":{"prop":{"rotation":[0,0,"math.mod(q.life_time * 1200, 360)"]}}}}},open(f"{bp}/animations/{NS}_propeller.animation.json","w"),indent=1)
    names=["plane_two_seat","plane_propeller","construction_table","construction_table_item"]
    json.dump({"resource_pack_name":"404eng","texture_name":"atlas.items","texture_data":{f"{NS}_{n}":{"textures":f"textures/items/{NS}_{n}"} for n in names}},open(f"{bp}/textures/item_texture.json","w"),indent=1)
    h,mo,rp=str(uuid.uuid4()),str(uuid.uuid4()),None
    json.dump({"format_version":2,"header":{"name":"404 Engineering (Bedrock)","description":"Models for 404 Engineering","uuid":h,"version":[1,0,0],"min_engine_version":[1,21,0]},
               "modules":[{"type":"resources","uuid":mo,"version":[1,0,0]}]},open(f"{bp}/manifest.json","w"),indent=1)
    json.dump({"pack":{"description":"404 Engineering 1.0","pack_format":75,"min_format":75,"max_format":99}},open(f"{jp}/pack.mcmeta","w"),indent=1)
    def mk(n,base,icon,disp): return {"type":"definition","model":f"{NS}:{n}","bedrock_identifier":f"{NS}:{icon}","display_name":disp,"bedrock_options":{"icon":f"{NS}_{icon}","allow_offhand":True}}
    maps={"format_version":2,"items":{"minecraft:paper":[mk("plane_two_seat","","plane_two_seat","Двухместный самолёт"),mk("plane_propeller","","plane_propeller","Пропеллер"),mk("construction_table","","construction_table","Стол конструкций")],
          "minecraft:barrier":[mk("construction_table","","construction_table_item","Стол конструкций")]}}
    os.makedirs(f"{out}/geyser",exist_ok=True); json.dump(maps,open(f"{out}/geyser/eng404_items.json","w"),indent=1,ensure_ascii=False)
    def zipdir(src,dst):
        with zipfile.ZipFile(dst,"w",zipfile.ZIP_DEFLATED) as z:
            for r,_,fs in os.walk(src):
                for f in fs: z.write(os.path.join(r,f),os.path.relpath(os.path.join(r,f),src))
    zipdir(jp,f"{out}/404Engineering_Java_ResourcePack.zip"); zipdir(bp,f"{out}/404Engineering_Bedrock.mcpack")
    print("ok")
if __name__=="__main__": main(sys.argv[1] if len(sys.argv)>1 else "out")
