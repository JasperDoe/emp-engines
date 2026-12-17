// Items taken out of the pack: item tag #emp_engines:removed_items, written by tools/recipes/build_removed_items.py
// (edit the lists there: unused Many More Mechanisms mechanisms and its rubber, every elytra). Nothing makes or uses them, and the tag is in #c:hidden_from_recipe_viewers so EMI doesn't show them.
const REMOVED_ITEMS = '#emp_engines:removed_items'

ServerEvents.recipes(event => {
  event.remove({ output: REMOVED_ITEMS })
  event.remove({ input: REMOVED_ITEMS })
})

// Structures can place them in item frames (the End ship's elytra): the frame loads empty
const ITEM_FRAMES = ['minecraft:item_frame', 'minecraft:glow_item_frame']
EntityEvents.spawned(event => {
  const entity = event.entity
  if (!ITEM_FRAMES.includes(String(entity.type))) return
  const item = entity.getItem()
  if (!item.isEmpty() && item.hasTag(REMOVED_ITEMS.substring(1))) entity.setItem(Item.of('minecraft:air'))
})
