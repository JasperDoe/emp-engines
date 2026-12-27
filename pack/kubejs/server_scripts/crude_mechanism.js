// Andesite Mechanism: the first milestone part (Many More Mechanisms' Wooden Mechanism, renamed in
// kubejs/assets/createmechanisms/lang). Andesite machinery and Aeronautics parts take one; those recipes are
// overrides in pack/kubejs/data, written by tools/recipes/build_crude_mechanism.py.

const CRUDE_MECHANISM = 'createmechanisms:wooden_mechanism'
const CRUDE_MECHANISM_INCOMPLETE = 'createmechanisms:incomplete_wooden_mechanism'

ServerEvents.recipes(event => {
  // only our recipes make it
  event.remove({ output: CRUDE_MECHANISM })
  event.remove({ output: CRUDE_MECHANISM_INCOMPLETE })

  // by hand, laid out like a repeater: alloy / gold sheet / saw over three wooden slabs. The saw is any item in
  // #c:tools/saw (Tiered Gear's saw) and takes 1 durability instead of being used up
  event.shaped(CRUDE_MECHANISM, ['AGW', 'SSS'], {
    A: 'create:andesite_alloy',
    G: 'create:golden_sheet',
    W: '#c:tools/saw',
    S: '#minecraft:wooden_slabs'
  }).damageIngredient('#c:tools/saw', 1).id('emp_engines:crude_mechanism')

  // automated: a plank, then an andesite alloy and a gold nugget from deployers (deployers come with the Andesite Age)
  // written as raw JSON: KubeJS reads a '#tag' string in a deploying step as a fluid tag, which deployers reject
  const deploy = ingredient => ({
    type: 'create:deploying',
    ingredients: [{ item: CRUDE_MECHANISM_INCOMPLETE }, ingredient],
    results: [{ id: CRUDE_MECHANISM_INCOMPLETE }]
  })
  event.custom({
    type: 'create:sequenced_assembly',
    ingredient: { tag: 'minecraft:planks' },
    loops: 1,
    results: [{ id: CRUDE_MECHANISM }],
    sequence: [deploy({ item: 'create:andesite_alloy' }), deploy({ tag: 'c:nuggets/gold' })],
    transitional_item: { id: CRUDE_MECHANISM_INCOMPLETE }
  }).id('emp_engines:crude_mechanism_assembly')

  // a gold sheet by hand: two gold ingots hammered flat with a hammer (#c:tools/hammer, costs it 1 durability)
  event.shapeless('create:golden_sheet', ['#c:ingots/gold', '#c:ingots/gold', '#c:tools/hammer'])
    .damageIngredient('#c:tools/hammer', 1)
    .id('emp_engines:golden_sheet_by_hammer')

  // iron and brass sheets the same way: two ingots of the metal, by tag, and any hammer
  const SHEETS = { iron: 'create:iron_sheet', brass: 'create:brass_sheet' }
  Object.keys(SHEETS).forEach(metal => {
    event.shapeless(SHEETS[metal], ['#c:ingots/' + metal, '#c:ingots/' + metal, '#c:tools/hammer'])
      .damageIngredient('#c:tools/hammer', 1)
      .id('emp_engines:' + metal + '_sheet_by_hammer')
  })
})
