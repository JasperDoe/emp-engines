#!/usr/bin/env python3
"""
Writes item tag #emp_engines:creative_items (pack/kubejs/data/emp_engines/tags/item/creative_items.json): creative-
and debug-only items. The tag is in #c:hidden_from_recipe_viewers so EMI doesn't show them. Nothing else changes:
they can still be given with /give.

What goes in (edit the lists below and re-run):
  ID_PATTERN    items whose id (the part after the colon) matches, from every mod
  NAME_PATTERN  items whose English name matches (catches ones like Create's "Creative Worldshaper")
  OPERATOR      vanilla operator-only items with neither in their id or name
  KEEP          items to leave visible even if they match

Item ids and names come from the quest editor's jar scan (tools/questedit/.cache/items.json; run the quest editor
once to make it), so new mods are covered on the next run.

    py -3 tools/recipes/build_creative_items.py
"""
import json, os, re

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
OUT = os.path.join(ROOT, "pack", "kubejs", "data", "emp_engines", "tags", "item", "creative_items.json")
ITEMS = os.path.join(ROOT, "tools", "questedit", ".cache", "items.json")

ID_PATTERN = r"creative|debug"
NAME_PATTERN = r"\bcreative\b"
OPERATOR = [
    "minecraft:command_block", "minecraft:chain_command_block", "minecraft:repeating_command_block",
    "minecraft:command_block_minecart", "minecraft:structure_block", "minecraft:structure_void", "minecraft:jigsaw",
    "minecraft:barrier", "minecraft:light", "minecraft:knowledge_book",
]
KEEP = []


def main():
    with open(ITEMS, encoding="utf-8") as f:
        items = json.load(f)["items"]
    out = {i["id"] for i in items
           if re.search(ID_PATTERN, i["id"].split(":", 1)[1]) or re.search(NAME_PATTERN, i.get("name") or "", re.I)}
    out |= set(OPERATOR)
    out -= set(KEEP)
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "w", encoding="utf-8", newline="\n") as f:
        json.dump({"values": [{"id": i, "required": False} for i in sorted(out)]}, f, indent=2)
        f.write("\n")
    print(f"{len(out)} creative items")
    for i in sorted(out):
        print("  " + i)


if __name__ == "__main__":
    main()
