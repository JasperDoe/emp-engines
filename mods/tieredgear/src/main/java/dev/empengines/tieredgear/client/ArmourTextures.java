package dev.empengines.tieredgear.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import dev.empengines.tieredgear.TieredGear;
import dev.empengines.tieredgear.data.GearMaterial;
import dev.empengines.tieredgear.item.GearArmorItem.Trim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;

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
 * <li>plates stop short so the mail shows: the pixels in assets/tieredgear/armour_trim.json are cleared (chest), or the plates' edges on
 * the other pieces ({@link #trimEdges});</li>
 * <li>a palette recolours a texture: its shades, darkest to lightest, become the palette source's colours in the same
 * order (vanilla iron's shading in copper's colours, our grey mail in vanilla leather's).</li>
 * </ul>
 * Each result is made once and kept until resources reload.
 */
public final class ArmourTextures {

    private static final Map<String, ResourceLocation> CACHE = new HashMap<>();
    private static List<int[]> cuts;

    /** {@code base} trimmed and recoloured (if a palette is given), or {@code base} as it is. */
    public static ResourceLocation get(ResourceLocation base, Trim trim, Optional<GearMaterial.Palette> palette) {
        return get(base, trim, palette, null);
    }

    /** As above; with {@code plates}, {@code base} is the lining under that plate texture and only what the plates' trimmed
     * edges leave open is kept. The two never share a pixel, so it doesn't matter which one is drawn first. */
    public static ResourceLocation get(ResourceLocation base, Trim trim, Optional<GearMaterial.Palette> palette, @Nullable ResourceLocation plates) {
        if (trim == Trim.NONE && palette.isEmpty()) return base;
        String key = base + "|" + trim + "|" + palette.map(p -> p.source() + "#" + p.tint() + "-" + p.trim() + (p.tile() ? "t" : "") + "l" + p.lift()).orElse("") + "|" + plates;
        return CACHE.computeIfAbsent(key, k -> make(base, trim, palette.orElse(null), plates));
    }

    /** An armour trim's sprite without the pixels cut off the plate texture under it. */
    static ResourceLocation trimOverlay(net.minecraft.client.renderer.texture.TextureAtlasSprite sprite, ResourceLocation plates, Trim cut) {
        ResourceLocation name = sprite.contents().name();
        return CACHE.computeIfAbsent("trim|" + name + "|" + cut + "|" + plates, k -> {
            ResourceManager rm = Minecraft.getInstance().getResourceManager();
            NativeImage from = sprite.contents().getOriginalImage(), image = new NativeImage(from.getWidth(), from.getHeight(), false);
            image.copyFrom(from);
            try (NativeImage plate = read(rm, plates)) {
                if (cut == Trim.CHEST) clearCuts(rm, image);
                else if (plate != null && plate.getWidth() == image.getWidth() && plate.getHeight() == image.getHeight()) {
                    boolean[] was = new boolean[plate.getWidth() * plate.getHeight()];
                    for (int i = 0; i < was.length; i++) was[i] = (plate.getPixelRGBA(i % plate.getWidth(), i / plate.getWidth()) >>> 24) != 0;
                    trimEdges(plate, cut == Trim.INNER_EDGES);
                    for (int i = 0; i < was.length; i++) {
                        int x = i % plate.getWidth(), y = i / plate.getWidth();
                        if (was[i] && (plate.getPixelRGBA(x, y) >>> 24) == 0) image.setPixelRGBA(x, y, 0);
                    }
                }
            } catch (Exception e) {
                TieredGear.LOGGER.warn("Tiered Gear: couldn't cut trim {}: {}", name, e.toString());
            }
            ResourceLocation id = TieredGear.id("worn/" + Integer.toHexString(CACHE.size()) + "/" + name.getNamespace() + "/" + name.getPath());
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image));
            return id;
        });
    }

    private static void clearCuts(ResourceManager rm, NativeImage image) {
        if (cuts == null) cuts = readCuts(rm);
        for (int[] c : cuts)
            if (c[0] < image.getWidth() && c[1] < image.getHeight()) image.setPixelRGBA(c[0], c[1], 0);
    }

    /** Brings the darker half of a palette (darkest first) this far (0 to 1) towards its middle colour. */
    static List<Integer> lift(List<Integer> palette, float by) {
        if (by <= 0 || palette.size() < 3) return palette;
        List<Integer> out = new ArrayList<>(palette);
        int middle = palette.size() / 2, m = palette.get(middle);
        for (int i = 0; i < middle; i++) {
            int c = palette.get(i), v = 0xFF000000;
            for (int s = 0; s < 24; s += 8) v |= Math.round(((c >> s) & 0xFF) + (((m >> s) & 0xFF) - ((c >> s) & 0xFF)) * by) << s;
            out.set(i, v);
        }
        return out;
    }

    private static ResourceLocation make(ResourceLocation base, Trim trim, GearMaterial.Palette palette, @Nullable ResourceLocation plates) {
        Minecraft mc = Minecraft.getInstance();
        ResourceManager rm = mc.getResourceManager();
        try {
            NativeImage image = read(rm, base);
            if (image == null) return base;
            boolean tiled = palette != null && palette.tile();
            // a tiled lining is cut to its plates before the pattern goes on, so the rows run on through filled pixels;
            // others are cut once coloured (their colours go by rank over the whole texture)
            if (tiled && plates != null) openEdges(rm, image, plates, trim);
            if (plates == null && (trim == Trim.OUTER_EDGES || trim == Trim.INNER_EDGES)) trimEdges(image, trim == Trim.INNER_EDGES);
            else if (trim == Trim.CHEST) clearCuts(rm, image);
            if (palette != null) {
                NativeImage source = read(rm, palette.source());
                if (source != null) {
                    if (tiled) tile(image, source);
                    else recolour(image, lift(shades(source, palette.tint(), palette.trim()), palette.lift()));
                    source.close();
                }
            }
            if (!tiled && plates != null) openEdges(rm, image, plates, trim);
            ResourceLocation id = TieredGear.id("worn/" + Integer.toHexString(CACHE.size()) + "/" + base.getNamespace() + "/" + base.getPath());
            mc.getTextureManager().register(id, new DynamicTexture(image));
            return id;
        } catch (Exception e) {
            TieredGear.LOGGER.warn("Tiered Gear: couldn't make worn texture from {}: {}", base, e.toString());
            return base;
        }
    }

    /**
     * Takes the plates' edge off so the lining under them shows: the lowest pixel of the helmet's sides and back and the
     * top row of the boots, or on the inner layer the leggings from just above the boots down. Works on any plate
     * texture in vanilla's 64x32 layout.
     */
    private static void trimEdges(NativeImage image, boolean inner) {
        if (image.getWidth() != 64 || image.getHeight() != 32) return;
        if (inner) {
            for (int x = 0; x < 16; x++)
                for (int y = 24; y < 32; y++) image.setPixelRGBA(x, y, 0);
            return;
        }
        for (int x = 0; x < 32; x++) {
            if (x >= 8 && x < 16) continue;   // the face
            for (int y = 15; y > 8; y--)
                if ((image.getPixelRGBA(x, y) >>> 24) != 0) {
                    image.setPixelRGBA(x, y, 0);
                    break;
                }
        }
        for (int x = 0; x < 16; x++)
            for (int y = 20; y < 32; y++)
                if ((image.getPixelRGBA(x, y) >>> 24) != 0) {
                    image.setPixelRGBA(x, y, 0);
                    break;
                }
    }

    private static void openEdges(ResourceManager rm, NativeImage lining, ResourceLocation plates, Trim trim) throws java.io.IOException {
        try (NativeImage plate = read(rm, plates)) {
            if (plate != null) openEdges(lining, plate, trim == Trim.INNER_EDGES);
        }
    }

    /** Keeps the lining only where the plates, once trimmed, are open; a trimmed pixel the lining doesn't reach takes the one above. */
    private static void openEdges(NativeImage lining, NativeImage plate, boolean inner) {
        if (lining.getWidth() != plate.getWidth() || lining.getHeight() != plate.getHeight()) return;
        boolean[][] was = new boolean[plate.getWidth()][plate.getHeight()];
        for (int x = 0; x < plate.getWidth(); x++)
            for (int y = 0; y < plate.getHeight(); y++) was[x][y] = (plate.getPixelRGBA(x, y) >>> 24) != 0;
        trimEdges(plate, inner);
        for (int x = 0; x < plate.getWidth(); x++) {
            int above = 0;
            for (int y = 0; y < plate.getHeight(); y++) {
                int p = lining.getPixelRGBA(x, y);
                boolean covered = (plate.getPixelRGBA(x, y) >>> 24) != 0;
                if ((p >>> 24) != 0) above = p;
                else if (was[x][y] && !covered) lining.setPixelRGBA(x, y, above);
                if (covered) lining.setPixelRGBA(x, y, 0);
            }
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

    /**
     * The source texture repeated over the image's own shape. The image's shading is nearly flattened (its bright
     * highlights read as metal) and the near-black outline (icons) becomes a soft grey one.
     */
    static void tile(NativeImage image, NativeImage source) {
        int max = 1;
        for (int x = 0; x < image.getWidth(); x++)
            for (int y = 0; y < image.getHeight(); y++) {
                int p = image.getPixelRGBA(x, y);
                if ((p >>> 24) != 0) max = Math.max(max, lum(p));
            }
        for (int x = 0; x < image.getWidth(); x++)
            for (int y = 0; y < image.getHeight(); y++) {
                int p = image.getPixelRGBA(x, y);
                if ((p >>> 24) == 0) continue;
                float l = lum(p) / (float) max;
                float shade = l < 0.45F ? 0.25F + 0.7F * l : 0.85F + 0.15F * l;
                int s = source.getPixelRGBA(x % source.getWidth(), y % source.getHeight());
                int r = channel(s & 0xFF, shade), g = channel((s >> 8) & 0xFF, shade), b = channel((s >> 16) & 0xFF, shade);
                image.setPixelRGBA(x, y, (p & 0xFF000000) | (b << 16) | (g << 8) | r);
            }
    }

    private static int channel(int c, float shade) {
        return Math.clamp((int) (c * shade), 0, 255);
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
