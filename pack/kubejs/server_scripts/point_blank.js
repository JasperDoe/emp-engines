// Vic's Point Blank in the pack (data: tools/guns/build_guns.py).
// Gun metal is a foundry alloy (iron + copper, Tiered Foundry), so Point Blank's own gun metal mesh route is
// removed: anything that makes the mesh, and anything made from it. The mesh is hidden in EMI
// (#c:hidden_from_recipe_viewers).
ServerEvents.recipes(event => {
  event.remove({ output: 'pointblank:gunmetal_mesh' })
  event.remove({ input: 'pointblank:gunmetal_mesh' })
})
