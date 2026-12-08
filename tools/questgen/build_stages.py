#!/usr/bin/env python3
"""
Generates the research stage locks (Chapters): one per research node from the "unlocks" lists in the research
chapter of tools/questgen/book.json (edited in the quest editor), plus the hand-made stages in
tools/questgen/stages.json (obsidian key, End access; a stage with "off": true there is written empty), then locks everything crafted only from locked items as well.
/expresearch unlock all lifts every research lock in game, /expresearch lock all puts them back.

    python tools/questgen/build_stages.py <mods folder> [<mods folder> ...]

For every recipe in the mod jars (and their bundled jars), an item is locked to the
lowest tier at which ALL of one of its recipes' ingredients are unlocked. So the
andesite alloy block (made only from andesite alloy) is locked to the Andesite Age,
while an item that also has a recipe from free ingredients stays free.

- Vanilla (minecraft:) items are never locked.
- Fluid ingredients are ignored, so a recipe made only from fluids counts as free.
- An item tag counts as locked only if every member we can see is locked.
  Vanilla and NeoForge tags aren't in the mod jars, so a tag they extend is treated
  by its modded members only.

Writes pack/kubejs/data/emp_engines/chapters/stages/*.json and stages-report.txt.
With "gates_off": true at the top of stages.json, every stage file is written empty (nothing locked,
no dimension blocked); the seeds are kept, and the report still shows what each stage would lock.
"""
import io, json, os, re, sys, zipfile
from collections import defaultdict

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
SDIR = os.path.join(ROOT, "pack", "kubejs", "data", "emp_engines", "chapters", "stages")

# --------------------------------------------------------------------------
# Research tiers -> Chapters stages
# Locked items can still be held, used and traded; only crafting is locked
# and the recipes are hidden in JEI until the player has the stage.
# --------------------------------------------------------------------------
LOCK = {"preventCraft": True, "hideInJei": True, "preventPickup": False,
        "dropFromInventory": False, "preventTransfer": False}

# The stage seeds live in tools/questgen/stages.json (edited with tools/researchedit):
#   "order": lock stages from first to last. An item that needs inputs from several goes in the latest one.
#   "stages": { name: {"kind": "lock", "items": [...], "tags": [...], "namespaces": [...], "except": [...]}
#               or {"kind": "dimension", "dimensions": [...]} }
#   items: locked materials, everything crafted from them is locked too; tags: the same for every modded
#   member of a tag; namespaces: whole mods; except: items this stage never locks (the spread stops there).
STAGES_JSON = os.path.join(os.path.dirname(os.path.abspath(__file__)), "stages.json")


def load_stages(path=STAGES_JSON):
    with open(path, encoding="utf-8") as f:
        cfg = json.load(f)
    stages = cfg.get("stages", {})
    order = [n for n in cfg.get("order", []) if n in stages] + [n for n in stages if n not in cfg.get("order", [])]
    return order, stages


# --------------------------------------------------------------------------
# Jar scanning
# --------------------------------------------------------------------------
RECIPE_RE = re.compile(r"^data/([^/]+)/recipes?/(.+)\.json$")
TAG_RE = re.compile(r"^data/([^/]+)/tags/items?/(.+)\.json$")
LANG_RE = re.compile(r"^assets/([^/]+)/lang/en_us\.json$")
MODID_RE = re.compile(r'modId\s*=\s*"([^"]+)"')

def scan_zip(zf, out):
    for name in zf.namelist():
        if name.endswith(".jar"):
            try:
                with zipfile.ZipFile(io.BytesIO(zf.read(name))) as inner:
                    scan_zip(inner, out)
            except zipfile.BadZipFile:
                pass
            continue
        if name.endswith("mods.toml"):
            out["mods"].update(MODID_RE.findall(zf.read(name).decode("utf-8", "replace")))
            continue
        m = RECIPE_RE.match(name)
        if m:
            try:
                out["recipes"].append((f"{m[1]}:{m[2]}", json.loads(zf.read(name))))
            except Exception:
                pass
            continue
        m = TAG_RE.match(name)
        if m:
            try:
                out["tags"][f"{m[1]}:{m[2]}"].append(json.loads(zf.read(name)))
            except Exception:
                pass
            continue
        m = LANG_RE.match(name)
        if m:
            try:
                for k in json.loads(zf.read(name)):
                    p = k.split(".")
                    if len(p) == 3 and p[0] in ("item", "block"):
                        out["items"].add(f"{p[1]}:{p[2]}")
            except Exception:
                pass

def scan(folders):
    out = {"mods": {"minecraft", "neoforge", "c"}, "recipes": [], "tags": defaultdict(list), "items": set()}
    for folder in folders:
        for fn in sorted(os.listdir(folder)):
            if fn.endswith(".jar"):
                with zipfile.ZipFile(os.path.join(folder, fn)) as zf:
                    scan_zip(zf, out)
    return out

# --------------------------------------------------------------------------
# Recipe parsing
# --------------------------------------------------------------------------
RESULT_KEYS = {"result", "results", "output", "outputs"}
SKIP_KEYS = {"type", "pattern", "category", "group", "conditions", "neoforge:conditions",
             "fabric:load_conditions", "transitional_item", "show_notification", "heat_requirement",
             "processing_time", "processingTime", "experience", "cookingtime", "loops", "keepHeldItem"}

def cond_ok(c, mods):
    if not isinstance(c, dict):
        return True
    t = c.get("type", "")
    if t in ("neoforge:mod_loaded", "forge:mod_loaded"):
        return c.get("modid") in mods
    if t in ("neoforge:not", "forge:not"):
        return not cond_ok(c.get("value"), mods)
    if t in ("neoforge:and", "forge:and"):
        return all(cond_ok(x, mods) for x in c.get("values", []))
    if t in ("neoforge:or", "forge:or"):
        return any(cond_ok(x, mods) for x in c.get("values", []))
    return True

def is_ingredient(o):
    return isinstance(o, dict) and any(k in o for k in ("item", "tag", "items", "children", "base", "fluid", "fluid_tag"))

def alts(o):
    """Alternatives of one ingredient slot: ('i', id) / ('t', tag) / None for free or unknown."""
    if isinstance(o, list):
        r = []
        for x in o:
            r += alts(x)
        return r
    if isinstance(o, str):
        return [("t", o[1:])] if o.startswith("#") else [("i", o)]
    if not isinstance(o, dict):
        return [None]
    if "fluid" in o or "fluid_tag" in o or "amount" in o:
        return [None]
    if "item" in o:
        v = o["item"]
        return [("i", v)] if isinstance(v, str) else alts(v)
    if "tag" in o:
        return [("t", o["tag"])]
    if "items" in o:
        return alts(o["items"])
    if "children" in o:
        return alts(o["children"])
    if "base" in o:
        return alts(o["base"])
    return [None]

def slots(o, in_list=False):
    if is_ingredient(o):
        yield alts(o)
    elif isinstance(o, dict):
        for k, v in o.items():
            if k in RESULT_KEYS or k in SKIP_KEYS:
                continue
            if isinstance(v, list):
                for x in v:
                    if isinstance(x, list):
                        a = alts(x)
                        if a:
                            yield a
                    else:
                        yield from slots(x)
            else:
                yield from slots(v)

def outputs(r):
    res = []
    for k in RESULT_KEYS:
        v = r.get(k)
        for x in (v if isinstance(v, list) else [v]):
            if isinstance(x, str):
                res.append(x)
            elif isinstance(x, dict) and "amount" not in x:
                i = x.get("id") or x.get("item")
                if isinstance(i, str):
                    res.append(i)
                elif isinstance(i, dict) and isinstance(i.get("id"), str):
                    res.append(i["id"])
    return res

# --------------------------------------------------------------------------
BOOK = os.path.join(os.path.dirname(os.path.abspath(__file__)), "book.json")


def research_seeds(book_path=BOOK):
    """One lock stage per research node with an "unlocks" list in the research chapter of book.json:
    {"lock_<key>": {"kind": "lock", "items": [...], "tags": [...], "mods": [...], "except": [...], "title": ...,
    "depth": ...}}. An "unlocks" entry is an item id, "#<item tag>" or "@<mod id>" (every item of that mod not already
    locked by an earlier research). A research never locks its own cost items, so they stay visible. Depth is how many research steps
    lie before the node (its longest chain of parents), so deeper research ranks later."""
    if not os.path.exists(book_path):
        return {}
    with open(book_path, encoding="utf-8") as f:
        book = json.load(f)
    ch = next((c for c in book["chapters"] if c.get("research")), None)
    if not ch:
        return {}
    quests = {q["key"]: q for q in ch["quests"]}
    depth = {}
    def d(k, seen=()):
        if k not in depth:
            ps = [p for p in quests[k].get("dependencies", []) if p in quests and p not in seen]
            depth[k] = 1 + max((d(p, seen + (k,)) for p in ps), default=0)
        return depth[k]
    out = {}
    for k, q in quests.items():
        if q.get("unlocks"):
            u = q["unlocks"]
            costs = [t["item"] for t in q.get("tasks", []) if t.get("type") == "item" and isinstance(t.get("item"), str)]
            out["lock_" + k] = {"kind": "lock", "title": q["title"], "depth": d(k),
                                "items": [i for i in u if i[0] not in "#@"],
                                "tags": [i[1:] for i in u if i.startswith("#")],
                                "mods": [i[1:] for i in u if i.startswith("@")],
                                "except": costs}
    return out


def build(folders, data=None, stages_path=STAGES_JSON, quiet=False, book_path=BOOK):
    """Writes the stage files. Returns a summary per stage for the research editor.

    Lock stages come from two places: one per research node with an "unlocks" list (book.json, research chapter),
    and the hand-made ones in stages.json (the obsidian key, End access). An item crafted only from locked items
    is locked too, to the furthest-along stage among its ingredients (research depth first, hand-made stages after
    all research). Each item goes in exactly one stage file."""
    order0, extra = load_stages(stages_path)
    with open(stages_path, encoding="utf-8") as f:
        cfg = json.load(f)
    gates_off = bool(cfg.get("gates_off"))
    retired = cfg.get("retired", [])
    research = research_seeds(book_path)
    STAGES = {**research, **extra}
    ORDER = [n for n in STAGES if STAGES[n].get("kind", "lock") == "lock" and not STAGES[n].get("off")]
    maxd = max([s["depth"] for s in research.values()] or [0])
    KEY = {n: ((STAGES[n]["depth"], n) if "depth" in STAGES[n]
               else (maxd + 1 + (order0.index(n) if n in order0 else len(order0)), n)) for n in ORDER}
    ORDER.sort(key=KEY.get)
    if data is None:
        data = scan(folders)
    mods, items = data["mods"], data["items"]

    # tags -> members (resolved later, recursively)
    tags = defaultdict(set)
    for tag, files in data["tags"].items():
        for f in files:
            for v in f.get("values", []):
                if isinstance(v, dict):
                    v = v.get("id", "")
                tags[tag].add(v)

    recipes = defaultdict(list)  # output -> [ [slot alts], ... ]
    for rid, r in data["recipes"]:
        if not isinstance(r, dict):
            continue
        conds = r.get("neoforge:conditions", []) + (r.get("conditions", []) if isinstance(r.get("conditions"), list) else [])
        if not all(cond_ok(c, mods) for c in conds):
            continue
        outs = outputs(r)
        if not outs:
            continue
        trans = r.get("transitional_item", {})
        trans = trans.get("id") or trans.get("item") if isinstance(trans, dict) else None
        sl = [[a for a in s if a != ("i", trans)] or [None] for s in slots(r)]
        for o in outs:
            recipes[o].append(sl)

    def tag_members(t, seen=()):
        out = set()
        for m in tags.get(t, ()):
            if m.startswith("#"):
                if m[1:] not in seen:
                    out |= tag_members(m[1:], seen + (t,))
            else:
                out.add(m)
        return out

    # items each stage must never lock (stops the spread there)
    excepted = {st: set(STAGES[st].get("except", [])) for st in ORDER}

    # seeds: listed materials, modded members of listed tags, every item of listed mods
    seed, tagged = {}, defaultdict(list)
    for st in ORDER:   # listed items first, so a listed item always stays with the research that lists it
        for i in STAGES[st].get("items", []):
            seed.setdefault(i, st)
    for st in ORDER:
        s = STAGES[st]
        for t in s.get("tags", []):
            for i in sorted(tag_members(t.lstrip("#"))):
                if not i.startswith("minecraft:") and i not in excepted[st] and i not in seed:
                    seed[i] = st
                    tagged[st].append(i)
        for ns in s.get("mods", []):   # research "@mod": listed item by item, so each item keeps a single stage
            for i in sorted(items):
                if i.startswith(ns + ":") and i not in excepted[st] and i not in seed:
                    seed[i] = st
                    tagged[st].append(i)
        for ns in s.get("namespaces", []):
            for i in items:
                if i.startswith(ns + ":") and i not in excepted[st]:
                    seed.setdefault(i, st)
    lock = dict(seed)   # item -> the stage it's locked to

    def earliest(stages):
        """None (free) if any is free, else the least far-along stage."""
        best = None
        for st in stages:
            if st is None:
                return None
            if best is None or KEY[st] < KEY[best]:
                best = st
        return best

    def item_stage(i):
        return None if i.startswith("minecraft:") else lock.get(i)

    def tag_stage(t, seen=()):
        members = tags.get(t)
        if not members:
            return None
        return earliest((None if m[1:] in seen else tag_stage(m[1:], seen + (t,))) if m.startswith("#")
                        else item_stage(m) for m in members)

    def slot_stage(s):
        return earliest(None if a is None else item_stage(a[1]) if a[0] == "i" else tag_stage(a[1]) for a in s)

    def recipe_stage(sl):
        """The furthest-along stage any slot needs (None if every slot is free)."""
        worst = None
        for s in sl:
            st = slot_stage(s)
            if st is not None and (worst is None or KEY[st] > KEY[worst]):
                worst = st
        return worst

    changed, rounds = True, 0
    while changed and rounds < 50:
        changed, rounds = False, rounds + 1
        for out, rs in recipes.items():
            if out in seed or out.startswith("minecraft:"):
                continue
            st = earliest(recipe_stage(sl) for sl in rs)   # the cheapest way to make it decides
            if st is None or out in excepted.get(st, ()):
                continue
            if out not in lock or KEY[st] > KEY[lock[out]]:
                lock[out] = st
                changed = True

    derived = defaultdict(list)
    for i, st in lock.items():
        if i not in seed:
            derived[st].append(i)

    os.makedirs(SDIR, exist_ok=True)
    # this writes the research locks (lock_*), the stages.json stages and removes retired ones; other stage files
    # (the gun classes from tools/guns/build_guns.py) are left alone
    for f in os.listdir(SDIR):
        name = f[:-5]
        if f.endswith(".json") and ((name.startswith("lock_") and name not in STAGES) or name in retired):
            os.remove(os.path.join(SDIR, f))
    report = [f"Scanned {len(data['recipes'])} recipes, {len(items)} items, {len(tags)} item tags", ""]
    if gates_off:
        report[1:1] = ["RESEARCH GATES ARE OFF (\"gates_off\": true in stages.json): the stage files lock nothing.",
                       "What each stage would lock is listed below.", ""]
    summary = {"gates_off": gates_off, "recipes": len(data["recipes"]), "items": len(items), "tags": len(tags), "stages": {}}
    for name in list(ORDER) + [n for n in STAGES if n not in ORDER]:
        s = STAGES[name]
        if s.get("kind") == "dimension":
            out = {"restrictions": {"preventTravel": True}, "dimensions": s.get("dimensions", [])}
            summary["stages"][name] = {"kind": "dimension", "dimensions": s.get("dimensions", [])}
        else:
            ns = s.get("namespaces", [])
            listed = list(s.get("items", [])) + tagged.get(name, [])
            extra_items = sorted(i for i in derived.get(name, []) if i.split(":")[0] not in ns)
            out = {"restrictions": dict(LOCK), "items": listed + extra_items}
            if ns:
                out["namespaces"] = ns
            title = s.get("title", name)
            report.append(f"== {title} ({name}): {len(listed)} listed + {len(extra_items)} crafted from them"
                          + (f", whole mods: {', '.join(ns)}" if ns else ""))
            report += [f"  {i}" for i in extra_items]
            report.append("")
            summary["stages"][name] = {"kind": "lock", "listed": listed, "derived": extra_items, "namespaces": ns,
                                       "mod_items": sorted(i for i in items if i.split(":")[0] in ns)}
        if gates_off or s.get("off"):   # "off": true on a stages.json stage keeps its file empty
            out = ({"restrictions": {"preventTravel": True}, "dimensions": []} if "dimensions" in out
                   else {"restrictions": dict(LOCK), "items": [], "namespaces": []})
        with open(os.path.join(SDIR, name + ".json"), "w", encoding="utf-8", newline="\n") as f:
            json.dump(out, f, indent=2)
            f.write("\n")
    with open(os.path.join(ROOT, "tools", "questgen", "stages-report.txt"), "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(report) + "\n")
    if not quiet:
        print("\n".join(l for l in report if not l.startswith("  ")))
    return summary

if __name__ == "__main__":
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    build(sys.argv[1:])
