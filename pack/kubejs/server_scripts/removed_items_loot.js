// Removed items (#emp_engines:removed_items, see removed_items.js) never drop from chests or mobs.
LootJS.modifiers(event => {
  event.addTableModifier(/.*/).removeLoot('#emp_engines:removed_items')
})
