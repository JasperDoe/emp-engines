package dev.empengines.tieredgear.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import dev.empengines.tieredgear.TieredGear;
import dev.empengines.tieredgear.data.GearMaterial;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Worn armour textures made in memory from the game's own (vanilla textures are read, never copied into the mod):
 * <ul>
 * <li>plates stop short so the mail shows: the pixels in assets/tieredgear/armour_trim.json are cleared (body layer);</li>
 * <li>a palette recolours a texture: its shades, darkest to lightest, become the palette source's colours in the same
 * order (vanilla iron's shading in copper's colours, our grey mail in vanilla leather's).</li>
 * </ul>
 * Each result is made once and kept until resources reload.
 */
public final class ArmourTextures {

    private static final Map<String, ResourceLocation> CACHE = new HashMap<>();
    private static List<int[]> cuts;

    /** {@code base} trimmed (if {@code trim}) and recoloured (if a palette is given), or {@code base} as it is. */
    public static ResourceLocation get(ResourceLocation base, boolean trim, Optional<GearMaterial.Palette> palette) {
        if (!trim && palette.isEmpty()) return base;
        String key = base + "|" + trim + "|" + palette.map(p -> p.source() + "#" + p.tint() + "-" + p.trim()).orElse("");
        return CACHE.computeIfAbsent(key, k -> make(base, trim, palette.orElse(null)));
    }

    private static ResourceLocation make(ResourceLocation base, boolean trim, GearMaterial.Palette palette) {
        Minecraft mc = Minecraft.getInstance();
        ResourceManager rm = mc.getResourceManager();
        try {
            NativeImage image = read(rm, base);
            if (image == null) return base;
            if (trim) {
                if (cuts == null) cuts = readCuts(rm);
                for (int[] c : cuts)
                    if (c[0] < image.getWidth() && c[1] < image.getHeight()) image.setPixelRGBA(c[0], c[1], 0);
            }
            if (palette != null) {
                NativeImage source = read(rm, palette.source());
                if (source != null) {
                    recolour(image, shades(source, palette.tint(), palette.trim()));
                    source.close();
                }
            }
            ResourceLocation id = TieredGear.id("worn/" + Integer.toHexString(CACHE.size()) + "/" + base.getNamespace() + "/" + base.getPath());
            mc.getTextureManager().register(id, new DynamicTexture(image));
            return id;
        } catch (Exception e) {
            TieredGear.LOGGER.warn("Tiered Gear: couldn't make worn texture from {}: {}", base, e.toString());
            return base;
        }
    }

    static NativeImage read(ResourceManager rm, ResourceLocation id) throws java.io.IOException {
        Optional<Resource> res = rm.getResource(id);
        if (res.isEmpty()) return null;
        try (InputStream in = res.get().open()) {
            return NativeImage.read(in);
        }
    }

    /** NativeImage pixels are ABGR. */
    private static int lum(int abgr) {
        int r = abgr & 0xFF, g = (abgr >> 8) & 0xFF, b = (abgr >> 16) & 0xFF;
        return r * 299 + g * 587 + b * 114;
    }

    /** The source's opaque colours (tinted as vanilla tints leather), darkest first, without the {@code trim} darkest and lightest. */
    static List<Integer> shades(NativeImage src, int tintRgb, int trim) {
        int tr = (tintRgb >> 16) & 0xFF, tg = (tintRgb >> 8) & 0xFF, tb = tintRgb & 0xFF;
        LinkedHashSet<Integer> set = new LinkedHashSet<>();
        for (int x = 0; x < src.getWidth(); x++)
            for (int y = 0; y < src.getHeight(); y++) {
                int p = src.getPixelRGBA(x, y);
                if ((p >>> 24) < 128) continue;
                int r = (p & 0xFF) * tr / 255, g = ((p >> 8) & 0xFF) * tg / 255, b = ((p >> 16) & 0xFF) * tb / 255;
                set.add(0xFF000000 | (b << 16) | (g << 8) | r);
            }
        List<Integer> out = new ArrayList<>(set);
        out.sort(Comparator.comparingInt(ArmourTextures::lum));
        return out.size() > 2 * trim ? out.subList(trim, out.size() - trim) : out;
    }

    /** Each of the image's shades, by rank darkest to lightest, becomes the palette colour at the same rank. */
    static void recolour(NativeImage image, List<Integer> palette) {
        if (palette.isEmpty()) return;
        LinkedHashSet<Integer> set = new LinkedHashSet<>();
        for (int x = 0; x < image.getWidth(); x++)
            for (int y = 0; y < image.getHeight(); y++) {
                int p = image.getPixelRGBA(x, y);
                if ((p >>> 24) != 0) set.add(p | 0xFF000000);
            }
        List<Integer> own = new ArrayList<>(set);
        own.sort(Comparator.comparingInt(ArmourTextures::lum));
        Map<Integer, Integer> map = new HashMap<>();
        for (int i = 0; i < own.size(); i++) {
            int j = own.size() == 1 ? palette.size() / 2 : Math.round(i * (palette.size() - 1) / (float) (own.size() - 1));
            map.put(own.get(i), palette.get(j) & 0x00FFFFFF);
        }
        for (int x = 0; x < image.getWidth(); x++)
            for (int y = 0; y < image.getHeight(); y++) {
                int p = image.getPixelRGBA(x, y);
                if ((p >>> 24) == 0) continue;
                image.setPixelRGBA(x, y, (p & 0xFF000000) | map.get(p | 0xFF000000));
            }
    }

    private static List<int[]> readCuts(ResourceManager rm) {
        List<int[]> out = new ArrayList<>();
        Optional<Resource> res = rm.getResource(TieredGear.id("armour_trim.json"));
        if (res.isEmpty()) return out;
        try (InputStreamReader r = new InputStreamReader(res.get().open(), StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
            for (JsonElement e : root.getAsJsonObject("layer_1").getAsJsonArray("clear")) {
                JsonArray a = e.getAsJsonArray();
                out.add(new int[] {a.get(0).getAsInt(), a.get(1).getAsInt()});
            }
        } catch (Exception e) {
            TieredGear.LOGGER.warn("Tiered Gear: bad armour_trim.json: {}", e.toString());
        }
        return out;
    }

    /** Resource reload: forget everything made from the old resources. */
    public static void clear() {
        Minecraft mc = Minecraft.getInstance();
        for (ResourceLocation id : CACHE.values()) if (id.getNamespace().equals(TieredGear.MODID)) mc.getTextureManager().release(id);
        CACHE.clear();
        cuts = null;
    }

    private ArmourTextures() {}
}
