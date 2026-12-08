// Metal dusts (Empyrean Engines items, tagged #c:dusts/<metal>): an early, lossy route to brass before Alloying.
//   ingot + any hammer (#c:tools/hammer, costs 1 durability) -> 1 dust
//   1 copper dust + 1 zinc dust in a Mechanical Mixer -> 1 brass dust (half what the foundry gives)
//   any dust smelts or blasts back into its ingot
// Inputs are tags, so other mods' dusts and ingots work too. INGOT is only the item each dust smelts into.

const DUST_METALS = {
  copper: { ingot: 'minecraft:copper_ingot', hammer: true },
  zinc:   { ingot: 'create:zinc_ingot',      hammer: true },
  brass:  { ingot: 'create:brass_ingot',     hammer: false }   // brass dust comes from the mixer, not from hammering brass
}

ServerEvents.recipes(event => {
  Object.entries(DUST_METALS).forEach(([metal, m]) => {
    const dust = `emp_engines:${metal}_dust`
    if (m.hammer) {
      event.shapeless(dust, [`#c:ingots/${metal}`, '#c:tools/hammer'])
        .damageIngredient('#c:tools/hammer', 1)
        .id(`emp_engines:dusts/${metal}_dust_by_hammer`)
    }
    event.smelting(m.ingot, `#c:dusts/${metal}`).xp(0.1).id(`emp_engines:dusts/${metal}_ingot_from_dust_smelting`)
    event.blasting(m.ingot, `#c:dusts/${metal}`).xp(0.1).id(`emp_engines:dusts/${metal}_ingot_from_dust_blasting`)
  })

  event.recipes.create.mixing('emp_engines:brass_dust', ['#c:dusts/copper', '#c:dusts/zinc'])
    .id('emp_engines:dusts/brass_dust_mixing')
})
