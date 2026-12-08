#!/usr/bin/env python3
"""
Recipe viewer and editor for the Empyrean Engines pack, run locally like the quest and research editors.

    python tools/recipeedit/serve.py [--port 8785] [--mods <folder>] [--jar <file.jar>] [--no-browser]

Opens http://127.0.0.1:8785 in your browser. It shows every recipe in the pack the way EMI does (crafting grids,
Create machines with heat, fluids, sequenced assembly, the foundry, Crafts & Additions, New Age, Farmer's Delight
and any other mod's machine) and edits them as datapack overrides in pack/kubejs/data/<ns>/recipe/:

  - Save    writes the recipe to pack/kubejs/data/<ns>/recipe/<path>.json (same id as the mod's recipe, so it
            replaces it; a new id adds a recipe).
  - Remove  writes the 78-byte "neoforge:false" file that switches the mod's recipe off.
  - Revert  deletes our override file, so the mod's own recipe is back.
Every overwritten or deleted file is copied to tools/recipeedit/.backup/<time>/ first.

Where recipes come from, in the order the game applies them:
  1. the mod jars (and the jars bundled inside them), vanilla Minecraft and NeoForge;
  2. pack/kubejs/data (our overrides and removals);
  3. pack/kubejs/server_scripts/*.js: recipes removed by script are marked, and recipes added by script
     (event.shaped(...).id('...') and the like) are shown read-only with their code, since only the script can
     change them.
Files written by our generators (tools/recipes/*.py, tools/foundry/gen.py) are marked: editing them here works,
but the next run of that generator overwrites the edit.

Items and icons come from the quest editor's jar scan (tools/questedit), sharing its cache; the recipe scan is
cached in tools/recipeedit/.cache. Nothing leaves your computer; the server only listens on 127.0.0.1.
In game: /reload after saving.
"""
import argparse, glob, hashlib, http.server, importlib.util, io, json, os, re, shutil, sys, threading, time
import urllib.parse, webbrowser, zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
KUBEJS = os.path.join(ROOT, "pack", "kubejs")
KDATA = os.path.join(KUBEJS, "data")
SCRIPTS = os.path.join(KUBEJS, "server_scripts")
CACHE = os.path.join(HERE, ".cache")
BACKUP = os.path.join(HERE, ".backup")
DEFAULT_NS = "emp_engines"

_spec = importlib.util.spec_from_file_location("questedit_serve", os.path.join(ROOT, "tools", "questedit", "serve.py"))
qe = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(qe)

RECIPE_RE = re.compile(r"^data/([^/]+)/recipes?/(.+)\.json$")
TAG_RE = re.compile(r"^data/([^/]+)/tags/(items?|fluids?)/(.+)\.json$")
RL_RE = re.compile(r"^[a-z0-9_.-]+:[a-z0-9_./-]+$")
OUT_KEYS = ("result", "results", "output", "outputs")
REMOVAL = {"neoforge:conditions": [{"type": "neoforge:false"}]}


def is_removal(d):
    conds = d.get("neoforge:conditions") or d.get("conditions") or []
    return isinstance(conds, list) and any(isinstance(c, dict) and c.get("type") in ("neoforge:false", "forge:false") for c in conds)


def missing_mods(d, mods):
    """Mods a recipe's neoforge:mod_loaded conditions need that aren't in the pack."""
    out = []
    for c in d.get("neoforge:conditions") or []:
        if isinstance(c, dict) and c.get("type") == "neoforge:mod_loaded" and c.get("modid") not in mods:
            out.append(c.get("modid"))
    return out


def ids_in(node, into):
    """Every item / fluid / tag id mentioned in a JSON tree (for search)."""
    if isinstance(node, dict):
        for k, v in node.items():
            if k in ("item", "id", "fluid", "tag", "part", "cast") and isinstance(v, str) and RL_RE.match(v):
                into.add(("#" if k == "tag" else "") + v)
            elif k not in ("type", "neoforge:conditions", "conditions", "sound"):
                ids_in(v, into)
    elif isinstance(node, list):
        for v in node:
            ids_in(v, into)
    elif isinstance(node, str) and RL_RE.match(node):
        into.add(node)   # old style "result": "mod:item"


def summary(d):
    ins, outs = set(), set()
    if not isinstance(d, dict):
        return [], []
    for k, v in d.items():
        if k in OUT_KEYS:
            ids_in(v if not isinstance(v, str) else [v], outs)
        elif k not in ("type", "neoforge:conditions", "conditions", "category", "group", "transitional_item"):
            ids_in(v, ins)
    return sorted(ins - {"minecraft:air"}), sorted(outs)


# --------------------------------------------------------------------------
# Jar scan: recipes and tags (cached)
# --------------------------------------------------------------------------
def data_jars(item_jars):
    jars = list(item_jars)
    # NeoForge's own tags (c:ingots/..., c:plates/...) live in the NeoForge jar.
    for j in sorted(glob.glob(os.path.join(ROOT, "mods", "*", "build", "moddev", "artifacts", "neoforge-*.jar"))):
        if re.search(r"neoforge-[\d.]+\.jar$", j):
            jars.append(j)
            break
    return jars


def scan_jars(jars):
    recipes, tags = {}, {"item": {}, "fluid": {}}
    for spec in qe.expand(jars):
        try:
            z = qe.open_jar(spec)
        except Exception:
            continue
        src = os.path.basename(spec.split("!")[-1])
        with z:
            for n in z.namelist():
                m = RECIPE_RE.match(n)
                if m:
                    try:
                        d = json.loads(z.read(n).decode("utf-8", "replace"))
                    except ValueError:
                        continue
                    if isinstance(d, dict):
                        recipes[f"{m.group(1)}:{m.group(2)}"] = {"json": d, "jar": src}
                    continue
                m = TAG_RE.match(n)
                if m:
                    try:
                        d = json.loads(z.read(n).decode("utf-8", "replace"))
                    except ValueError:
                        continue
                    kind = "item" if m.group(2).startswith("item") else "fluid"
                    tid = f"{m.group(1)}:{m.group(3)}"
                    vals = [v if isinstance(v, str) else v.get("id", "") for v in d.get("values", [])]
                    if d.get("replace"):
                        tags[kind][tid] = vals
                    else:
                        tags[kind].setdefault(tid, []).extend(vals)
    return {"recipes": recipes, "tags": tags}


class JarRecipes:
    def __init__(self, jars):
        self.jars = jars
        self.ready = threading.Event()
        self.data = {"recipes": {}, "tags": {"item": {}, "fluid": {}}}
        self.error = None

    def load(self):
        try:
            os.makedirs(CACHE, exist_ok=True)
            sig = qe.signature(self.jars)
            path = os.path.join(CACHE, "recipes.json")
            if os.path.exists(path):
                with open(path, encoding="utf-8") as f:
                    cached = json.load(f)
                if cached.get("signature") == sig:
                    self.data = cached
                    print(f"{len(self.data['recipes'])} recipes (cached)")
            if self.data.get("signature") != sig:
                t = time.time()
                print(f"Reading recipes from {len(self.jars)} jars...")
                d = scan_jars(self.jars)
                d["signature"] = sig
                with open(path, "w", encoding="utf-8") as f:
                    json.dump(d, f)
                self.data = d
                print(f"  {len(d['recipes'])} recipes in {time.time() - t:.1f}s")
        except Exception as e:
            self.error = str(e)
            print("! Recipe scan failed:", e)
        self.ready.set()


# --------------------------------------------------------------------------
# Our side: kubejs data, server scripts, generators
# --------------------------------------------------------------------------
def kubejs_recipes():
    out = {}
    for path in glob.glob(os.path.join(KDATA, "*", "recipe*", "**", "*.json"), recursive=True):
        rel = os.path.relpath(path, KDATA).replace("\\", "/")
        m = re.match(r"^([^/]+)/recipes?/(.+)\.json$", rel)
        if not m:
            continue
        try:
            with open(path, encoding="utf-8") as f:
                d = json.load(f)
        except ValueError as e:
            d = {"_broken": str(e)}
        out[f"{m.group(1)}:{m.group(2)}"] = {"json": d, "file": "pack/kubejs/data/" + rel}
    return out


def kubejs_tags():
    tags = {"item": {}, "fluid": {}}
    for path in glob.glob(os.path.join(KDATA, "*", "tags", "*", "**", "*.json"), recursive=True):
        rel = os.path.relpath(path, KDATA).replace("\\", "/")
        m = re.match(r"^([^/]+)/tags/(items?|fluids?)/(.+)\.json$", rel)
        if not m:
            continue
        try:
            with open(path, encoding="utf-8") as f:
                d = json.load(f)
        except ValueError:
            continue
        kind = "item" if m.group(2).startswith("item") else "fluid"
        vals = [v if isinstance(v, str) else v.get("id", "") for v in d.get("values", [])]
        tags[kind][f"{m.group(1)}:{m.group(3)}"] = (vals, bool(d.get("replace")))
    return tags


CONST_RE = re.compile(r"const\s+([A-Z_][A-Z0-9_]*)\s*=\s*'([^']+)'")
STMT_RE = re.compile(r"(event\.(?:recipes\.[\w.]+|shaped|shapeless|smelting|blasting|smoking|stonecutting|campfireCooking|custom|smithing)\s*\([\s\S]*?\.id\(\s*['\"]([^'\"]+)['\"]\s*\))")
REMOVE_RE = re.compile(r"event\.remove\(\s*\{([^}]*)\}\s*\)")
QUOTED_RE = re.compile(r"['\"]([a-z0-9_.-]+:[a-z0-9_./-]+)['\"]")


def scripts():
    """Recipes added and removed in pack/kubejs/server_scripts (read-only)."""
    added, removed_ids, removed_outputs = {}, {}, {}
    for path in sorted(glob.glob(os.path.join(SCRIPTS, "*.js"))):
        name = os.path.basename(path)
        with open(path, encoding="utf-8") as f:
            src = f.read()
        consts = dict(CONST_RE.findall(src))
        def sub(t):
            return re.sub(r"\b([A-Z_][A-Z0-9_]*)\b", lambda m: f"'{consts[m.group(1)]}'" if m.group(1) in consts else m.group(0), t)
        for code, rid in STMT_RE.findall(src):
            body = sub(code)
            ids = list(dict.fromkeys(i for i in QUOTED_RE.findall(body) if i != rid))
            kind = re.match(r"event\.(?:recipes\.)?([\w.]+)", code).group(1)
            added[rid] = {"script": name, "code": code.strip(), "kind": kind, "ids": ids}
        for body in REMOVE_RE.findall(src):
            body = sub(body)
            for key, val in re.findall(r"(id|output)\s*:\s*'([^']+)'", body):
                (removed_ids if key == "id" else removed_outputs).setdefault(val, name)
        # lists of ids handed to event.remove in a loop (foundry_overrides.js: REMOVED_RECIPES)
        for arr_name, arr in re.findall(r"const\s+(\w*RECIPE\w*)\s*=\s*\[([\s\S]*?)\]", src):
            if re.search(r"\b" + arr_name + r"\b[\s\S]*event\.remove\(\s*\{\s*id", src):
                for rid in QUOTED_RE.findall(arr):
                    removed_ids.setdefault(rid, name)
    return added, removed_ids, removed_outputs


def generated():
    """Recipe ids our generator scripts write, so the page can warn before a hand edit gets overwritten."""
    gens = {}
    tools = os.path.join(ROOT, "tools", "recipes")
    for path in sorted(glob.glob(os.path.join(tools, "*.py"))):
        with open(path, encoding="utf-8") as f:
            src = f.read()
        rel = "tools/recipes/" + os.path.basename(path)
        for rid in re.findall(r"['\"]([a-z0-9_.-]+:[a-z0-9_./-]+)['\"]", src):
            if "/" in rid or rid.split(":")[0] in ("minecraft", "create", "aeronautics", "simulated", "offroad", "silentgear", "apotheosis", "createaddition"):
                gens.setdefault(rid, rel)
    return gens


# --------------------------------------------------------------------------
# The merged view
# --------------------------------------------------------------------------
class Book:
    def __init__(self, items, jar_recipes):
        self.items, self.jr = items, jar_recipes
        self.lock = threading.Lock()
        self.cache = None

    def invalidate(self):
        with self.lock:
            self.cache = None

    def build(self):
        with self.lock:
            if self.cache:
                return self.cache
            self.jr.ready.wait()
            self.items.ready.wait()
            mods = set(self.items.data.get("mods", {})) | {"minecraft", "neoforge", "c"}
            jar = self.jr.data["recipes"]
            ours = kubejs_recipes()
            added, rm_ids, rm_out = scripts()
            gens = generated()
            hidden = set(self.tags()["item"].get("c:hidden_from_recipe_viewers", []))
            rows, full = [], {}
            for rid in sorted(set(jar) | set(ours) | set(added)):
                row = {"id": rid}
                j, o, s = jar.get(rid), ours.get(rid), added.get(rid)
                if s:
                    row.update(origin="script", script=s["script"], kind=s["kind"], type=f"kubejs:{s['kind']}")
                    row["out"], row["in"] = s["ids"][:1], s["ids"][1:]
                    full[rid] = {"script": s}
                else:
                    eff = (o or j)["json"]
                    row["origin"] = "override" if (o and j) else ("ours" if o else "mod")
                    if j:
                        row["jar"] = j["jar"]
                    if o:
                        row["file"] = o["file"]
                    if o and is_removal(o["json"]):
                        row["status"] = "removed"
                        eff = j["json"] if j else eff
                    elif is_removal(eff):
                        row["status"] = "removed"
                    if "_broken" in eff:
                        row["status"] = "broken"
                    miss = missing_mods(eff, mods)
                    if miss and "status" not in row:
                        row["status"] = "inactive"
                        row["needs"] = miss
                    row["type"] = eff.get("type", "?")
                    row["in"], row["out"] = summary(eff)
                    full[rid] = {"json": eff, "mod": j["json"] if j else None, "ours": o["json"] if o else None}
                if rid in rm_ids and row.get("status") is None:
                    row["status"], row["by"] = "removed", rm_ids[rid]
                elif row.get("status") is None and row["origin"] != "script":
                    for out in row["out"]:
                        if out in rm_out:
                            row["status"], row["by"] = "removed", rm_out[out]
                            break
                if rid in gens:
                    row["gen"] = gens[rid]
                elif rid.startswith("tieredfoundry:"):
                    row["gen"] = "tools/foundry/gen.py"
                if row.get("status") is None and row["out"] and all(x in hidden for x in row["out"]):
                    row["hidden"] = True
                rows.append(row)
            self.cache = {"rows": rows, "full": full}
            return self.cache

    def tags(self):
        self.jr.ready.wait()
        merged = {k: {t: list(v) for t, v in d.items()} for k, d in self.jr.data["tags"].items()}
        for kind, d in kubejs_tags().items():
            for t, (vals, replace) in d.items():
                if replace:
                    merged[kind][t] = list(vals)
                else:
                    merged[kind].setdefault(t, []).extend(vals)
        out = {}
        for kind, d in merged.items():
            res = {}
            def resolve(t, seen):
                if t in res:
                    return res[t]
                if t in seen:
                    return []
                seen.add(t)
                vals = []
                for v in d.get(t, []):
                    if v.startswith("#"):
                        vals += resolve(v[1:], seen)
                    elif v:
                        vals.append(v)
                res[t] = list(dict.fromkeys(vals))
                return res[t]
            for t in d:
                resolve(t, set())
            out[kind] = res
        return out

    def fluids(self):
        """Fluid id -> how to draw it: its still texture, or its bucket."""
        self.items.ready.wait()
        tex = self.items.data.get("textures", {})
        ids = {i["id"] for i in self.items.data.get("items", [])}
        out = {}
        for key in tex:
            ns, path = key.split(":", 1)
            m = re.match(r"^(?:block|fluid|special)/(?:fluid/)?(.+?)(?:_still|/still)$", path)
            if m:
                out.setdefault(f"{ns}:{m.group(1).split('/')[-1]}", {})["tex"] = key
        for i in ids:
            if i.endswith("_bucket"):
                out.setdefault(i[:-7], {})["bucket"] = i
        return out


# --------------------------------------------------------------------------
# Writing
# --------------------------------------------------------------------------
def target(rid):
    if not RL_RE.match(rid) or ".." in rid:
        raise ValueError(f"{rid!r} isn't a recipe id (namespace:path, lowercase)")
    ns, path = rid.split(":", 1)
    return os.path.join(KDATA, ns, "recipe", *path.split("/")) + ".json"


def backup(path, stamp):
    if os.path.exists(path):
        dest = os.path.join(BACKUP, stamp, os.path.relpath(path, KDATA))
        os.makedirs(os.path.dirname(dest), exist_ok=True)
        shutil.copyfile(path, dest)


def write_json(path, d):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    tmp = path + ".tmp"
    with open(tmp, "w", encoding="utf-8", newline="\n") as f:
        json.dump(d, f, indent=2, ensure_ascii=False)
        f.write("\n")
    os.replace(tmp, path)


def unknown_ids(d, known_items, known_fluids, tags):
    bad = set()
    def walk(node, parent=""):
        if isinstance(node, dict):
            for k, v in node.items():
                if k in ("item", "id") and isinstance(v, str):
                    is_fluid = "amount" in node and "count" not in node
                    pool = known_fluids if is_fluid else known_items
                    if v not in pool and v not in known_items and v not in known_fluids and v != "minecraft:air":
                        bad.add(v)
                elif k == "fluid" and isinstance(v, str) and v not in known_fluids:
                    bad.add(v)
                elif k == "tag" and isinstance(v, str) and v not in tags["item"] and v not in tags["fluid"]:
                    bad.add("#" + v)
                elif k not in ("type", "neoforge:conditions", "sound", "tool", "part_type", "gear_type"):
                    walk(v, k)
        elif isinstance(node, list):
            for v in node:
                walk(v, parent)
    walk(d)
    return sorted(bad)


BOOK = None
ITEMS = None


class Handler(http.server.BaseHTTPRequestHandler):
    def log_message(self, fmt, *args):
        pass

    def send(self, code, body, ctype="application/json; charset=utf-8", cache=False):
        if isinstance(body, (dict, list)):
            body = json.dumps(body).encode("utf-8")
        elif isinstance(body, str):
            body = body.encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "max-age=86400" if cache else "no-store")
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        url = urllib.parse.urlparse(self.path)
        q = urllib.parse.parse_qs(url.query)
        if url.path in ("/", "/index.html"):
            with open(os.path.join(HERE, "editor.html"), "rb") as f:
                return self.send(200, f.read(), "text/html; charset=utf-8")
        if url.path == "/api/items":
            ITEMS.ready.wait()
            d = ITEMS.data
            return self.send(200, {"items": d["items"], "mods": d["mods"], "jars": len(d["jars"]), "error": ITEMS.error})
        if url.path == "/api/tex":
            ITEMS.ready.wait()
            png = ITEMS.texture(q.get("id", [""])[0])
            if png is None:
                return self.send(404, b"", "image/png")
            return self.send(200, png, "image/png", cache=True)
        if url.path == "/api/recipes":
            b = BOOK.build()
            return self.send(200, {"rows": b["rows"], "error": BOOK.jr.error, "ns": DEFAULT_NS})
        if url.path == "/api/recipe":
            rid = q.get("id", [""])[0]
            full = BOOK.build()["full"].get(rid)
            return self.send(200 if full else 404, full or {"error": "no such recipe"})
        if url.path == "/api/tags":
            return self.send(200, BOOK.tags())
        if url.path == "/api/fluids":
            return self.send(200, BOOK.fluids())
        self.send(404, {"error": "not found"})

    def do_POST(self):
        url = urllib.parse.urlparse(self.path)
        origin = self.headers.get("Origin", "")
        if origin and not re.match(r"^http://(127\.0\.0\.1|localhost):\d+$", origin):
            return self.send(403, {"ok": False, "message": "refused: not from the editor page"})
        try:
            n = int(self.headers.get("Content-Length", "0"))
            req = json.loads(self.rfile.read(n).decode("utf-8"))
            rid = str(req.get("id", ""))
            path = target(rid)
            stamp = time.strftime("%Y%m%d-%H%M%S")
            rel = os.path.relpath(path, ROOT).replace("\\", "/")
            if url.path == "/api/save":
                d = req.get("json")
                if not isinstance(d, dict) or not isinstance(d.get("type"), str):
                    return self.send(400, {"ok": False, "message": "Not saved: the recipe needs a \"type\"."})
                warn = unknown_ids(d, {i["id"] for i in ITEMS.data["items"]}, set(BOOK.fluids()), BOOK.tags())
                backup(path, stamp)
                write_json(path, d)
                msg = f"Saved {rel}. In game: /reload."
            elif url.path == "/api/remove":
                warn = []
                backup(path, stamp)
                write_json(path, REMOVAL)
                msg = f"{rid} switched off ({rel}). In game: /reload."
            elif url.path == "/api/revert":
                warn = []
                if not os.path.exists(path):
                    return self.send(400, {"ok": False, "message": f"{rid} has no override file to remove."})
                backup(path, stamp)
                os.remove(path)
                msg = f"Deleted {rel}; the mod's own recipe is back. In game: /reload."
            else:
                return self.send(404, {"error": "not found"})
            BOOK.invalidate()
            if warn:
                msg += "\nCheck these ids, they aren't in any jar: " + ", ".join(warn)
            return self.send(200, {"ok": True, "message": msg, "warn": warn})
        except ValueError as e:
            return self.send(400, {"ok": False, "message": f"Not saved: {e}"})
        except Exception as e:
            return self.send(500, {"ok": False, "message": f"Save failed: {e}"})


def main():
    global BOOK, ITEMS
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--port", type=int, default=8785)
    ap.add_argument("--mods", action="append", default=[], help="another folder of mod jars to read")
    ap.add_argument("--jar", action="append", default=[], help="another jar to read")
    ap.add_argument("--no-browser", action="store_true")
    a = ap.parse_args()
    jars = qe.find_jars(a.mods, a.jar)
    ITEMS = qe.Index(jars)
    jr = JarRecipes(data_jars(jars))
    BOOK = Book(ITEMS, jr)
    threading.Thread(target=ITEMS.load, daemon=True).start()
    threading.Thread(target=jr.load, daemon=True).start()
    server = None
    for port in range(a.port, a.port + 10):
        try:
            server = http.server.ThreadingHTTPServer(("127.0.0.1", port), Handler)
            break
        except OSError:
            continue
    if server is None:
        sys.exit(f"Couldn't open a port between {a.port} and {a.port + 9}.")
    url = f"http://127.0.0.1:{port}/"
    print(f"Recipe editor: {url}  (Ctrl+C to stop)")
    if not a.no_browser:
        threading.Timer(0.6, lambda: webbrowser.open(url)).start()
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        print("\nStopped.")


if __name__ == "__main__":
    main()
