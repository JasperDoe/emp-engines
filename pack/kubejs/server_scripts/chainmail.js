// Chainmail: the one vanilla armour that stays, as the hand-crafted metal armour before casting (every Tiered Gear
// metal plating is cast). Chains come out in bigger batches, and the four pieces craft from chains in vanilla shapes.
// Inputs are tags, so any mod's chains, iron ingots and iron nuggets work.

const CHAINS_PER_CRAFT = 3   // vanilla makes 1

const CHAINMAIL = {
  'minecraft:chainmail_helmet': ['CCC', 'C C'],
  'minecraft:chainmail_chestplate': ['C C', 'CCC', 'CCC'],
  'minecraft:chainmail_leggings': ['CCC', 'C C', 'C C'],
  'minecraft:chainmail_boots': ['C C', 'C C']
}

ServerEvents.recipes(event => {
  // vanilla chain: nugget / ingot / nugget
  event.remove({ id: 'minecraft:chain' })
  event.shaped(Item.of('minecraft:chain', CHAINS_PER_CRAFT), ['N', 'I', 'N'], {
    N: '#c:nuggets/iron',
    I: '#c:ingots/iron'
  }).id('emp_engines:chain')

  Object.entries(CHAINMAIL).forEach(([item, pattern]) => {
    event.shaped(item, pattern, { C: '#c:chains' }).id('emp_engines:' + item.split(':')[1])
  })
})
