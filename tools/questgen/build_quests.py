#!/usr/bin/env python3
"""
Builds the Empyrean Engines quest book (FTB Quests) from tools/questgen/book.json.

book.json is the source: edit it with the visual editor (python tools/questedit/serve.py)
or by hand, then run this. The book is a guide and tutorial: no costs. Rewards are a little XP per quest
({"type": "xp", "xp": N}) and the few Sigils of Socketing listed as item rewards (sigils come only from quests
and blood moons).
Research is done separately (the research bench); each age chapter opens when the player
has learned that age, through a "gamestage" task that ticks itself when Chapters grants it.

    python tools/questgen/build_quests.py [--check items.json]

Quest and task IDs are derived from stable keys, so re-running keeps progress (don't rename
a key once players have done the quest). This overwrites config/ftbquests/quests, so edits
made in game with the FTB Quests editor are lost unless they're copied into book.json.
"""
import hashlib, json, os, shutil, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build_research  # noqa: E402

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
QDIR = os.path.join(ROOT, "pack", "config", "ftbquests", "quests")
BOOK = os.path.join(os.path.dirname(os.path.abspath(__file__)), "book.json")

# --------------------------------------------------------------------------
# SNBT writer
# --------------------------------------------------------------------------
class L(int):
    """long"""
class D(float):
    """double"""

def _key(k):
    return k if all(c.isalnum() or c in "_-+." for c in k) else json.dumps(k)

def snbt(v, ind=0):
    t = "\t"
    if isinstance(v, bool):
        return "true" if v else "false"
    if isinstance(v, L):
        return f"{int(v)}L"
    if isinstance(v, float):
        return f"{float(v)}d"
    if isinstance(v, int):
        return str(v)
    if isinstance(v, str):
        return json.dumps(v, ensure_ascii=False)
    if isinstance(v, list):
        if not v:
            return "[ ]"
        return "[\n" + "\n".join(t * (ind + 1) + snbt(x, ind + 1) for x in v) + "\n" + t * ind + "]"
    if isinstance(v, dict):
        if not v:
            return "{ }"
        inner = "\n".join(t * (ind + 1) + f"{_key(k)}: " + snbt(v[k], ind + 1) for k in sorted(v))
        return "{\n" + inner + "\n" + t * ind + "}"
    raise TypeError(type(v))

def qid(key):
    # FTB Quests ids are signed longs: one with the top bit set reads as negative and the game
    # re-rolls it on load (chapters then lose their lang title, quests their dependency lines)
    n = int(hashlib.sha1(("skybound:" + key).encode()).hexdigest()[:16], 16) & 0x7FFFFFFFFFFFFFFF
    return f"{n:016X}" if n > 1 else qid(key + "_")

# --------------------------------------------------------------------------
# book.json -> FTB Quests data
# --------------------------------------------------------------------------
def load_book(path=BOOK):
    with open(path, encoding="utf-8") as f:
        return json.load(f)

def task_data(t):
    ty = t["type"]
    if ty == "item":
        d = {"type": "item", "item": {"id": t["item"], "count": 1}}
        if int(t.get("count", 1)) != 1:
            d["count"] = L(int(t["count"]))
        return d
    if ty == "checkmark":
        return {"type": "checkmark"}
    if ty == "structure":
        return {"type": "structure", "structure": t["structure"]}
    if ty == "dimension":
        return {"type": "dimension", "dimension": t["dimension"]}
    if ty == "gamestage":
        return {"type": "gamestage", "stage": t["stage"], "team_stage": bool(t.get("team_stage", False))}
    if ty == "xp":   # experience: "value" levels (or points with "points": true), taken when the quest is submitted
        return {"type": "xp", "value": L(int(t["value"])), "points": bool(t.get("points", False))}
    if ty == "advancement":
        return {"type": "advancement", "advancement": t["advancement"], "criterion": t.get("criterion", "")}
    raise ValueError("unknown task type " + ty)

def quest_data(q):
    d = {"x": D(q["x"]), "y": D(q["y"])}
    if q.get("icon"): d["icon"] = {"id": q["icon"], "count": 1}
    if q.get("shape"): d["shape"] = q["shape"]
    if q.get("size") not in (None, 1, 1.0): d["size"] = D(q["size"])
    if q.get("invisible"): d["invisible"] = True
    if q.get("hide_until_deps"): d["hide_until_deps_complete"] = True
    if q.get("optional"): d["optional"] = True
    return d

def problems(book):
    """Things that would break the book: returned as a list of messages (empty = fine)."""
    out, keys = [], {}
    files = set()
    groups = {g["key"] for g in book.get("groups", [])}
    for ch in book["chapters"]:
        if ch["file"] in files: out.append(f"two chapters use the file name '{ch['file']}'")
        files.add(ch["file"])
        if ch.get("group") and ch["group"] not in groups: out.append(f"chapter '{ch['title']}' is in unknown group '{ch['group']}'")
        for q in ch["quests"]:
            if q["key"] in keys: out.append(f"quest key '{q['key']}' is used twice ({keys[q['key']]} and {ch['file']})")
            keys[q["key"]] = ch["file"]
            if not q.get("tasks"): out.append(f"quest '{q['key']}' has no tasks")
    for ch in book["chapters"]:
        for ln in ch.get("links", []):
            if ln["quest"] not in keys: out.append(f"link '{ln['key']}' in {ch['file']} points at missing quest '{ln['quest']}'")
        for q in ch["quests"]:
            for dep in q.get("dependencies", []):
                if dep not in keys: out.append(f"quest '{q['key']}' depends on missing quest '{dep}'")
                if dep == q["key"]: out.append(f"quest '{q['key']}' depends on itself")
        if ch.get("opens_with") and ch["opens_with"] not in keys:
            out.append(f"chapter '{ch['title']}' opens with missing research '{ch['opens_with']}'")
    return out

def links(ch, keys):
    """Quest links: a copy of a quest from another chapter, shown here and completed when that quest is. In book.json:
    "links": [{"key": "...", "quest": "<quest key>", "x": 0, "y": 0, "shape": "diamond", "size": 1.5}]"""
    out = []
    for ln in ch.get("links", []):
        d = {"id": qid("link:" + ln["key"]), "linked_quest": keys[ln["quest"]], "x": D(ln["x"]), "y": D(ln["y"])}
        if ln.get("shape"): d["shape"] = ln["shape"]
        if ln.get("size") not in (None, 1, 1.0): d["size"] = D(ln["size"])
        out.append(d)
    return out

def build(book=None):
    book = book or load_book()
    bad = problems(book)
    if bad:
        raise ValueError("book.json has problems:\n  " + "\n  ".join(bad))
    chapters = book["chapters"]
    keys = {q["key"]: qid("quest:" + q["key"]) for ch in chapters for q in ch["quests"]}
    lang = {"file.0000000000000001.title": book.get("title", "Quests")}
    groups = []
    for g in book.get("groups", []):
        gid = qid("group:" + g["key"])
        groups.append({"id": gid})
        lang[f"chapter_group.{gid}.title"] = g["title"]

    if os.path.isdir(QDIR):
        shutil.rmtree(QDIR)
    for d in ("chapters", "reward_tables", "lang"):
        os.makedirs(os.path.join(QDIR, d))

    for idx, ch in enumerate(chapters):
        fn = ch["file"]
        cid = qid("chapter:" + fn)
        lang[f"chapter.{cid}.title"] = ch["title"]
        if ch.get("subtitle"):
            lang[f"chapter.{cid}.chapter_subtitle"] = [ch["subtitle"]]
        qs = []
        # "opens_with": "<research quest key>" keeps the whole chapter hidden until the team has that research. The
        # chapter's first quests (no dependency inside the chapter) get a task that ticks with the research and stay
        # invisible until it has; every other quest shows as soon as the quests before it do, so the whole chapter
        # appears at once. The first quests' own tasks still have to be done.
        gate = build_research.stage(ch["opens_with"]) if ch.get("opens_with") else None
        in_chapter = {q["key"] for q in ch["quests"]}
        for q in ch["quests"]:
            d = quest_data(q)
            # "hide_until_deps": true on a chapter hides each quest until the ones it depends on are done
            if ch.get("hide_until_deps") and q.get("dependencies"):
                d["hide_until_deps_complete"] = True
            # "hidden": true keeps a chapter out of the quest book: every quest in it is invisible, and FTB Quests
            # doesn't list a chapter with nothing to show. Its quests still tick (the research chapter keeps working).
            if ch.get("hidden"):
                d["invisible"] = True
            d["id"] = keys[q["key"]]
            if q.get("dependencies"):
                d["dependencies"] = [keys[k] for k in q["dependencies"]]
            d["tasks"] = []
            # the research chapter's quests tick when the team researches them at the Research Table; their item and
            # xp tasks are the research cost, which build_research.py writes into the table
            tasks = [{"type": "gamestage", "stage": build_research.stage(q["key"])}] if ch.get("research") else q["tasks"]
            if gate:
                if not any(dep in in_chapter for dep in q.get("dependencies", [])):
                    if not any(t["type"] == "gamestage" and t.get("stage") == gate for t in tasks):
                        t = task_data({"type": "gamestage", "stage": gate}); t["id"] = qid(f"task:{q['key']}:opens")
                        d["tasks"].append(t)
                    d["invisible"] = True
                    d["invisible_until_tasks"] = 1
                else:
                    d["hide_until_deps_visible"] = True
            for n, t in enumerate(tasks):
                t = task_data(t); t["id"] = qid(f"task:{q['key']}:{n}"); d["tasks"].append(t)
            if q.get("rewards"):
                d["rewards"] = []
                for n, r in enumerate(q["rewards"]):
                    if r.get("type") == "xp":   # experience points, e.g. {"type": "xp", "xp": 25}
                        rd = {"id": qid(f"reward:{q['key']}:{n}"), "type": "xp", "xp": int(r["xp"])}
                    else:
                        rd = {"id": qid(f"reward:{q['key']}:{n}"), "type": "item", "item": {"id": r["item"], "count": int(r.get("count", 1))}}
                    d["rewards"].append(rd)
            qs.append(d)
            lang[f"quest.{d['id']}.title"] = q["title"]
            if q.get("subtitle"):
                lang[f"quest.{d['id']}.quest_subtitle"] = q["subtitle"]
            if q.get("description"):
                lang[f"quest.{d['id']}.quest_desc"] = q["description"]
        chap = {"id": cid, "filename": fn, "group": qid("group:" + ch["group"]) if ch.get("group") else "",
                "icon": {"id": ch.get("icon") or "minecraft:book", "count": 1}, "order_index": idx, "default_quest_shape": "",
                "default_hide_dependency_lines": False, "quest_links": links(ch, keys), "quests": qs}
        with open(os.path.join(QDIR, "chapters", fn + ".snbt"), "w", encoding="utf-8", newline="\n") as f:
            f.write(snbt(chap) + "\n")

    data = {"version": 13, "default_reward_team": False, "default_consume_items": False,
            "default_autoclaim_rewards": "disabled", "default_quest_shape": "circle",
            "default_quest_disable_jei": False, "drop_loot_crates": False, "disable_gui": False,
            "grid_scale": D(0.5), "pause_game": False, "progression_mode": "flexible",
            "lock_message": "", "emergency_items_cooldown": 300}
    with open(os.path.join(QDIR, "data.snbt"), "w", encoding="utf-8", newline="\n") as f:
        f.write(snbt(data) + "\n")
    with open(os.path.join(QDIR, "chapter_groups.snbt"), "w", encoding="utf-8", newline="\n") as f:
        f.write(snbt({"chapter_groups": groups}) + "\n")
    open(os.path.join(QDIR, "reward_tables", ".gitkeep"), "w").close()
    with open(os.path.join(QDIR, "lang", "en_us.snbt"), "w", encoding="utf-8", newline="\n") as f:
        f.write(snbt(lang) + "\n")
    n = sum(len(c["quests"]) for c in chapters)
    msg = f"Wrote {len(chapters)} chapters, {n} quests"
    print(msg)
    msg += ", " + build_research.build(book)
    return msg

def verify_ids(path, book=None):
    book = book or load_book()
    known = set()
    for v in json.load(open(path)).values():
        known.update(i for i, _ in v)
    nss = {i.split(":")[0] for i in known}
    want = set()
    for ch in book["chapters"]:
        if ch.get("icon"): want.add(ch["icon"])
        for q in ch["quests"]:
            want.update(t["item"] for t in q["tasks"] if t["type"] == "item")
            if q.get("icon"):
                want.add(q["icon"])
    bad = sorted(i for i in want if i.split(":")[0] in nss and i not in known)
    print("Unknown item ids:", bad or "none")
    return not bad

if __name__ == "__main__":
    build()
    if "--check" in sys.argv:
        sys.exit(0 if verify_ids(sys.argv[sys.argv.index("--check") + 1]) else 1)
