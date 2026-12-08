package dev.empengines.tieredfoundry.compat.emi;

import dev.empengines.tieredfoundry.Config;
import dev.empengines.tieredfoundry.block.entity.ControllerBlockEntity.Fuel;

/**
 * The simplest foundry that reaches a temperature, worked out from the server config the client has (heat caps,
 * fuel heats, fan bonus): brick tier, solid fuel or lava, and how many fans. Fewest fans first, then the coolest
 * fuel that does it. Nothing here names a block or item: fuels are the tags in {@link Fuel}.
 *
 * @param tier  1 bricks, 2 fire bricks, 0 hotter than any foundry
 * @param fuel  the fuel class for solid fuel heaters, or null when it takes lava heaters
 * @param fans  fans blowing in at full speed
 */
record Needs(int tier, Fuel fuel, int fans) {
    boolean possible() { return tier > 0; }
    boolean lava() { return possible() && fuel == null; }

    static Needs of(int temp) {
        int cap1 = Config.safe(Config.CAP_T1), cap2 = Config.safe(Config.CAP_T2);
        int tier = temp <= cap1 ? 1 : temp <= cap2 ? 2 : 0;
        if (tier == 0) return new Needs(0, null, 0);
        int maxFans = Config.FAN_HEAT_CAP.get();
        double bonus = Config.FAN_HEAT_BONUS.get();
        for (int t = tier; t <= 2; t++) {
            int cap = t == 1 ? cap1 : cap2;
            for (int fans = 0; fans <= maxFans; fans++) {
                double mult = 1 + bonus * fans;
                Fuel best = null;
                for (Fuel f : Fuel.values()) {   // hottest first, so the last that reaches is the coolest
                    if (Math.min(cap, f.heat() * mult) >= temp) best = f;
                }
                if (best != null) return new Needs(t, best, fans);
                if (t >= 2 && Math.min(cap, Config.safe(Config.LAVA_HEAT) * mult) >= temp) return new Needs(t, null, fans);
            }
        }
        return new Needs(0, null, 0);
    }
}
