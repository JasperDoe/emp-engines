#!/usr/bin/env python3
"""
Builds the Research Table's tree (EXP Research) from the research chapter of tools/questgen/book.json.

The chapter with a "research" block is the source of truth, edited in the quest editor like any chapter:

    "research": {"category": "research", "title": "Research", "order": 0}

Every quest in it becomes one research node in pack/kubejs/data/emp_engines/expresearch/research/<key>.json:
  title, icon      the quest's title and icon
  description      the first line of the quest description (colour codes removed)
  x, y             the quest's position, one table cell per 2.5 quest-map units, shifted so the tree starts at 0,0
  parents          the quest's dependencies inside the chapter
  xp               the "xp" tasks (levels), added up
  samples          the "item" tasks. The first one is the item you show (kept); the others are used up.
                   A task can say "keep": true / false to choose for itself.
  stages           emp_engines:<key>, granted to the team when researched (ticks the quest)
  locks            emp_engines:lock_<key>, when the quest has an "unlocks" list: the Chapters stage whose file
                   (written by build_stages.py) locks those items. Granted with the research, and to everyone while
                   /expresearch unlock all is on.

In the quest book those quests then tick themselves: build_quests.py swaps their tasks for one "gamestage" task
on the node's stage. build_quests.build() runs this too, so saving in the quest editor rebuilds both.
Nodes of this category whose quest was removed are deleted.
"""
import json, os, re

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
NS = "emp_engines"
RDIR = os.path.join(ROOT, "pack", "kubejs", "data", NS, "expresearch")
CELL = 2.5
CODES = re.compile(r"&[0-9a-fk-or]")


def research_chapter(book):
    for ch in book["chapters"]:
        if ch.get("research"):
            return ch
    return None


def stage(key):
    return f"{NS}:{key}"


def lock_stage(key):
    return f"{NS}:lock_{key}"


def first_line(desc):
    lines = desc if isinstance(desc, list) else [desc or ""]
    for ln in lines:
        ln = CODES.sub("", ln).strip()
        if ln:
            return ln
    return ""


def samples(q):
    out, first = [], True
    for t in q["tasks"]:
        if t["type"] != "item":
            continue
        out.append({"item": t["item"], "count": int(t.get("count", 1)), "keep": bool(t.get("keep", first))})
        first = False
    return out


def nodes(book):
    ch = research_chapter(book)
    if not ch:
        return None, {}
    cat = ch["research"].get("category", "research")
    keys = {q["key"] for q in ch["quests"]}
    x0 = min(q["x"] for q in ch["quests"])
    y0 = min(q["y"] for q in ch["quests"])
    out = {}
    for q in ch["quests"]:
        items = [t["item"] for t in q["tasks"] if t["type"] == "item"]
        out[q["key"]] = {
            "category": f"{NS}:{cat}",
            "title": q["title"],
            "description": first_line(q.get("description")),
            "icon": q.get("icon") or (items[0] if items else ch.get("icon") or "minecraft:book"),
            "x": round((q["x"] - x0) / CELL),
            "y": round((q["y"] - y0) / CELL),
            "parents": [stage(d) for d in q.get("dependencies", []) if d in keys],
            "xp": sum(int(t["value"]) for t in q["tasks"] if t["type"] == "xp"),
            "samples": samples(q),
            "stages": [stage(q["key"])],
        }
        if q.get("unlocks"):
            out[q["key"]]["locks"] = [lock_stage(q["key"])]
    return ch, out


def build(book):
    ch, ns = nodes(book)
    if ch is None:
        return "no research chapter"
    info = ch["research"]
    cat = info.get("category", "research")
    os.makedirs(os.path.join(RDIR, "research"), exist_ok=True)
    os.makedirs(os.path.join(RDIR, "category"), exist_ok=True)
    with open(os.path.join(RDIR, "category", cat + ".json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump({"title": info.get("title", ch["title"]), "icon": ch.get("icon") or "minecraft:book",
                   "order": int(info.get("order", 0))}, f, indent=2)
        f.write("\n")
    # drop nodes of this tab whose quest is gone
    for fn in os.listdir(os.path.join(RDIR, "research")):
        path = os.path.join(RDIR, "research", fn)
        if not fn.endswith(".json") or fn[:-5] in ns:
            continue
        try:
            with open(path, encoding="utf-8") as f:
                old = json.load(f)
        except ValueError:
            continue
        if isinstance(old, dict) and old.get("category") == f"{NS}:{cat}":
            os.remove(path)
    for key, node in ns.items():
        with open(os.path.join(RDIR, "research", key + ".json"), "w", encoding="utf-8", newline="\n") as f:
            json.dump(node, f, indent=2, ensure_ascii=False)
            f.write("\n")
    msg = f"{len(ns)} research nodes"
    print("Wrote " + msg)
    return msg


if __name__ == "__main__":
    import build_quests
    build(build_quests.load_book())
