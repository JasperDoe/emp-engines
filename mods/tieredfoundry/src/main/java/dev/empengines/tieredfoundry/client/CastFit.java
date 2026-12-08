package dev.empengines.tieredfoundry.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.empengines.tieredfoundry.TieredFoundry;
import net.minecraft.client.Minecraft;

import java.io.Reader;
import java.util.HashMap;
import java.util.Map;

/**
 * Where each cast's hole sits (assets/tieredfoundry/cast_fit.json, written by tools/art/casts.py): shapes that came
 * within a pixel of the edge are moved to the middle and maybe shrunk, so the cooled item in the cast has to move the
 * same way. Pattern -> {scale, dx, dy}: a part pixel u lands at scale * u + dx (16 px units).
 */
public final class CastFit {
    private static Map<String, float[]> fits;

    private CastFit() {}

    /** The fit for a cast pattern, or null when the hole is where the item's own texture puts it. */
    public static float[] get(String pattern) {
        if (pattern == null) return null;
        if (fits == null) fits = load();
        return fits.get(pattern);
    }

    private static Map<String, float[]> load() {
        Map<String, float[]> out = new HashMap<>();
        try {
            var res = Minecraft.getInstance().getResourceManager().getResource(TieredFoundry.id("cast_fit.json"));
            if (res.isEmpty()) return out;
            try (Reader r = res.get().openAsReader()) {
                JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
                for (Map.Entry<String, JsonElement> e : o.entrySet()) {
                    var a = e.getValue().getAsJsonArray();
                    out.put(e.getKey(), new float[]{a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat()});
                }
            }
        } catch (Exception e) {
            TieredFoundry.LOGGER.warn("Couldn't read cast_fit.json", e);
        }
        return out;
    }
}
