package dev.empengines.tieredgear.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.empengines.tieredgear.TieredGear;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceMetadata;

/**
 * Atlas sprite source {@code tieredgear:recoloured}: a texture with its shades swapped for a palette texture's (the
 * same recolouring as worn armour, ArmourTextures), made when the atlas is built. Plated armour icons of modded metals
 * use it: vanilla's iron icon in the metal's ingot colours. Nothing is copied into the mod; if the base or the palette
 * is missing (its mod isn't installed), the sprite is simply not made. With {@code "tile": true} the palette texture is
 * laid over the base's shape instead (wool linings: vanilla's iron icons in knitted wool).
 *
 * <pre>{"type": "tieredgear:recoloured", "sprite": "...", "base": "minecraft:item/iron_chestplate",
 *  "palette": "create:item/brass_ingot", "trim": 2}</pre>
 */
public record RecolouredSprite(ResourceLocation sprite, ResourceLocation base, ResourceLocation palette, int trim, boolean tile) implements SpriteSource {
    public static final MapCodec<RecolouredSprite> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            ResourceLocation.CODEC.fieldOf("sprite").forGetter(RecolouredSprite::sprite),
            ResourceLocation.CODEC.fieldOf("base").forGetter(RecolouredSprite::base),
            ResourceLocation.CODEC.fieldOf("palette").forGetter(RecolouredSprite::palette),
            Codec.INT.optionalFieldOf("trim", 0).forGetter(RecolouredSprite::trim),
            Codec.BOOL.optionalFieldOf("tile", false).forGetter(RecolouredSprite::tile)
    ).apply(i, RecolouredSprite::new));
    public static final SpriteSourceType TYPE = new SpriteSourceType(CODEC);

    @Override
    public void run(ResourceManager rm, Output out) {
        ResourceLocation baseFile = TEXTURE_ID_CONVERTER.idToFile(base), paletteFile = TEXTURE_ID_CONVERTER.idToFile(palette);
        if (rm.getResource(baseFile).isEmpty() || rm.getResource(paletteFile).isEmpty()) return;
        out.add(sprite, loader -> {
            try (NativeImage pal = ArmourTextures.read(rm, paletteFile)) {
                NativeImage image = ArmourTextures.read(rm, baseFile);
                if (tile) ArmourTextures.tile(image, pal);
                else ArmourTextures.recolour(image, ArmourTextures.shades(pal, 0xFFFFFF, trim));
                return new SpriteContents(sprite, new FrameSize(image.getWidth(), image.getHeight()), image, ResourceMetadata.EMPTY);
            } catch (Exception e) {
                TieredGear.LOGGER.warn("Tiered Gear: couldn't recolour {} with {}: {}", base, palette, e.toString());
                return null;
            }
        });
    }

    @Override
    public SpriteSourceType type() {
        return TYPE;
    }
}
