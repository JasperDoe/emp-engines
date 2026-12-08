// What a player gets the first time they join: the items in STARTER_KIT (give-command item syntax, components
// allowed). Both carry the Soulbound enchantment (emp_engines:soulbound, in #c:soulbound), so YAGM leaves them on
// the player when they die. The atlas holds 64 empty maps (Map Atlases' map_atlases:empty_maps component).
const STARTER_KIT = [
  'ftbquests:book[minecraft:enchantments={levels:{"emp_engines:soulbound":1}}]',
  'map_atlases:atlas[map_atlases:empty_maps={vanilla:64},minecraft:enchantments={levels:{"emp_engines:soulbound":1}}]'
]
const STARTER_KIT_FLAG = 'emp_engines_starter_kit'

PlayerEvents.loggedIn(event => {
  const player = event.player
  if (player.persistentData.getBoolean(STARTER_KIT_FLAG)) return
  player.persistentData.putBoolean(STARTER_KIT_FLAG, true)
  STARTER_KIT.forEach(item => event.server.runCommandSilent(`give ${player.username} ${item}`))
})
