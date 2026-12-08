// Curios drops everything in its slots on death (YAGM then puts it in the grave) without checking Soulbound, so an
// atlas worn in the hands slot was lost. This keeps any curio that has an enchantment in #c:soulbound
// (emp_engines:soulbound and any other mod's soulbound), wherever it is worn.
const DropRule = Java.loadClass('top.theillusivec4.curios.api.type.capability.ICurio$DropRule')
const TagKey = Java.loadClass('net.minecraft.tags.TagKey')
const Registries = Java.loadClass('net.minecraft.core.registries.Registries')
const ResourceLocation = Java.loadClass('net.minecraft.resources.ResourceLocation')
const SOULBOUND = TagKey.create(Registries.ENCHANTMENT, ResourceLocation.parse('c:soulbound'))

NativeEvents.onEvent('top.theillusivec4.curios.api.event.DropRulesEvent', event => {
  event.addOverride(stack => stack.getEnchantments().keySet().stream().anyMatch(e => e.is(SOULBOUND)), DropRule.ALWAYS_KEEP)
})
