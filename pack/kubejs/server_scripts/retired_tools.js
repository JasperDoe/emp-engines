// Tools that other mods duplicate, where Tiered Gear's do the job, and vanilla metal armour (Tiered Gear armour is
// plated at the Tinkering Table; #emp_engines:retired_armour is inside this tag): everything in the item tag
// #emp_engines:retired_tools (pack/kubejs/data/emp_engines/tags/item) has no recipe and no smelt-down recipe,
// and is hidden in EMI (the tag is in #c:hidden_from_recipe_viewers). Add or remove items in that tag only.
// Recipes that use a knife or saw take a tag (#c:tools/knife, #createmechanisms:saw which includes #c:tools/saw),
// so Tiered Gear's knife and saw work in them.
ServerEvents.recipes(event => {
  event.remove({ output: '#emp_engines:retired_tools' })
  event.remove({ type: 'minecraft:smelting', input: '#emp_engines:retired_tools' })
  event.remove({ type: 'minecraft:blasting', input: '#emp_engines:retired_tools' })
})
