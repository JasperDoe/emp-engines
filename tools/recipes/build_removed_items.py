#!/usr/bin/env python3
"""
Writes item tag #emp_engines:removed_items (pack/kubejs/data/emp_engines/tags/item/removed_items.json): items taken
out of the pack. kubejs/server_scripts/removed_items.js removes every recipe that makes or uses them, and the tag is
in #c:hidden_from_recipe_viewers so EMI doesn't show them.

What goes in (edit the lists below and re-run):
  UNUSED_FROM   mods whose items matching the pattern are removed unless the pack uses them. "Used" means the id is
                named in the quest book (tools/questgen/book.json) or anywhere in pack/kubejs (other than this tag).
                An incomplete_<x> item stays when <x> does.
  REMOVE        items removed outright.

Item ids come from the quest editor's jar scan (tools/questedit/.cache/items.json; run the quest editor once to make it).

    py -3 tools/recipes/build_removed_items.py
"""
import json, os, re

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
OUT = os.path.join(ROOT, "pack", "kubejs", "data", "emp_engines", "tags", "item", "removed_items.json")
ITEMS = os.path.join(ROOT, "tools", "questedit", ".cache", "items.json")
BOOK = os.path.join(ROOT, "tools", "questgen", "book.json")
KUBEJS = os.path.join(ROOT, "pack", "kubejs")

# Many More Mechanisms: only the mechanisms the pack uses stay; its rubbers go (Create Polymer's rubber is the pack's)
UNUSED_FROM = [
    ("createmechanisms", r"mechanism$|rubber$"),
]

REMOVE = [
    # Silent Gear machines the foundry and Create already cover (its alloy forge and recrystallizer are off in
    # build_recipe_overrides.py); sheet metal only came from the press
    "silentgear:metal_press", "silentgear:crude_mixer", "silentgear:super_mixer", "silentgear:sheet_metal",
    # no elytras: flight is by ship
    "minecraft:elytra", "silentgear:elytra", "silentgear:elytra_wings", "silentgear:elytra_blueprint",
    "silentgear:elytra_template", "estrogen:moth_elytra",
]


def used_ids():
    """Every namespaced id written in the quest book or the pack's KubeJS files (this tag excluded)."""
    text = []
    with open(BOOK, encoding="utf-8") as f:
        text.append(f.read())
    for d, _, files in os.walk(KUBEJS):
        for fn in files:
            p = os.path.join(d, fn)
            if os.path.abspath(p) == os.path.abspath(OUT) or not fn.endswith((".json", ".js")):
                continue
            with open(p, encoding="utf-8", errors="replace") as f:
                text.append(f.read())
    return set(re.findall(r"[a-z0-9_.-]+:[a-z0-9_./-]+", "\n".join(text)))


def main():
    with open(ITEMS, encoding="utf-8") as f:
        items = [i["id"] for i in json.load(f)["items"]]
    used = used_ids()
    out = []
    for mod, pattern in UNUSED_FROM:
        for i in items:
            ns, path = i.split(":", 1)
            if ns != mod or not re.search(pattern, path):
                continue
            base = f"{ns}:{path[len('incomplete_'):]}" if path.startswith("incomplete_") else i
            if i not in used and base not in used:
                out.append(i)
    out += [i for i in REMOVE if i not in out]
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "w", encoding="utf-8", newline="\n") as f:
        json.dump({"values": [{"id": i, "required": False} for i in sorted(out)]}, f, indent=2)
        f.write("\n")
    print(f"{len(out)} removed items")


if __name__ == "__main__":
    main()
