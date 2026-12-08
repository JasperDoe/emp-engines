package dev.empengines.tieredfoundry;

import net.neoforged.neoforge.common.ModConfigSpec;

/** serverconfig/tieredfoundry-server.toml (per world). Sent to clients, so the screen and EMI show the same numbers. */
public final class Config {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    static { B.comment("Heat, in degrees. A foundry melts a material once it reaches that material's melting point, and both",
            "melts it faster and yields more ore the further its heat sits above that point.").push("heat"); }

    public static final ModConfigSpec.IntValue CAP_T1 = B.comment("The hottest a vanilla brick foundry can reach (with max fans).").defineInRange("brickMax", 1600, 100, 5000);
    public static final ModConfigSpec.IntValue CAP_T2 = B.comment("The hottest a fire brick foundry can reach (with max fans).").defineInRange("fireBrickMax", 2000, 100, 5000);
    public static final ModConfigSpec.IntValue LAVA_HEAT = B.comment("Base heat lava heaters reach (before fans).").defineInRange("lavaHeat", 1600, 100, 5000);
    public static final ModConfigSpec.IntValue LAVA_KEEP = B.comment("Seconds lava heaters keep burning after there's nothing left to melt or alloy (as a solid fuel item burns out).").defineInRange("lavaKeepBurning", 20, 0, 3600);
    public static final ModConfigSpec.IntValue LAVA_USE = B.comment("mB of lava each lit lava heater burns per second.").defineInRange("lavaPerSecond", 10, 0, 1000);
    public static final ModConfigSpec.DoubleValue FAN_HEAT_BONUS = B.comment("Each fan blowing in raises the reachable heat by this fraction of the heater's base (capped at fanHeatCap fans).").defineInRange("fanHeatBonus", 0.2, 0.0, 2.0);
    public static final ModConfigSpec.IntValue FAN_HEAT_CAP = B.comment("The most fans that count toward heat.").defineInRange("fanHeatCap", 3, 0, 16);
    public static final ModConfigSpec.DoubleValue WARM_RATE = B.comment("Degrees per second the foundry warms when it has enough heaters.").defineInRange("warmPerSecond", 40.0, 1.0, 1000.0);
    public static final ModConfigSpec.DoubleValue COOL_RATE = B.comment("Degrees per second it cools.").defineInRange("coolPerSecond", 20.0, 1.0, 1000.0);
    public static final ModConfigSpec.IntValue FLOOR_PER_HEATER = B.comment("The floor is all heaters; fuel and lava use go up by one heater's worth per this many heaters.").defineInRange("floorPerHeater", 9, 1, 49);
    public static final ModConfigSpec.DoubleValue FIRE_BRICK_LOSS = B.comment("Heat loss of a fire brick foundry, as a fraction of a clay brick one.").defineInRange("fireBrickHeatLoss", 0.6, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue FAN_LOSS = B.comment("Each fan blowing in divides heat loss by (1 + this × fans).").defineInRange("fanHeatLossCut", 0.4, 0.0, 10.0);

    static { B.pop(); B.comment("Melting speed and ore yield. Any ore melted in a foundry or melter yields oreBaseYield at its melting",
            "point; every heatStep degrees above it adds yieldPerStep (up to maxYield) and speedPerStep to melting speed (no cap).").push("melting"); }

    public static final ModConfigSpec.DoubleValue MELT_BASE = B.comment("Seconds an item takes to melt at exactly its melting point.").defineInRange("baseSeconds", 30.0, 0.5, 600.0);
    public static final ModConfigSpec.IntValue HEAT_STEP = B.comment("Degrees above the melting point per speed/yield step.").defineInRange("heatStep", 100, 10, 2000);
    public static final ModConfigSpec.DoubleValue SPEED_PER_STEP = B.comment("Added melting speed per heatStep above the melting point (uncapped).").defineInRange("speedPerStep", 0.2, 0.0, 10.0);
    public static final ModConfigSpec.DoubleValue ORE_BASE = B.comment("Ore yield at exactly an ore's melting point.").defineInRange("oreBaseYield", 1.5, 1.0, 8.0);
    public static final ModConfigSpec.DoubleValue PROD_PER_STEP = B.comment("Added ore yield per heatStep above the melting point: 1.5x at the melting point, 2x 500 degrees above it.").defineInRange("yieldPerStep", 0.1, 0.0, 10.0);
    public static final ModConfigSpec.DoubleValue MAX_PROD = B.comment("Most ore yield heat alone can reach (before additives).").defineInRange("maxYield", 2.0, 1.0, 8.0);
    public static final ModConfigSpec.DoubleValue ADDITIVE_MULT = B.comment("Crushed calcite thrown into the foundry multiplies ore yield by this while charges last.").defineInRange("additiveMultiplier", 1.5, 1.0, 8.0);
    public static final ModConfigSpec.DoubleValue ADDITIVE_CAP = B.comment("Most ore yield reachable with heat and additives together.").defineInRange("additiveMaxYield", 2.5, 1.0, 16.0);
    public static final ModConfigSpec.IntValue ADDITIVE_CHARGES = B.comment("Ore melts one crushed calcite boosts before it's used up.").defineInRange("additiveCharges", 8, 1, 1000);
    public static final ModConfigSpec.IntValue SLOTS = B.comment("Most items a foundry holds (one per interior block up to this).").defineInRange("maxSlots", 63, 9, 63);
    public static final ModConfigSpec.IntValue MB_PER_BLOCK = B.comment("Molten capacity per interior block, in mB.").defineInRange("mbPerBlock", 1000, 100, 100000);

    static { B.pop(); B.comment("Melter: a one-block foundry on top of a solid fuel heater. It melts like a brick foundry with no fans",
            "(same recipes, heat and ore yield), only slower and smaller. It can't alloy, and its fuel only burns while there's",
            "something to melt.").push("melter"); }

    public static final ModConfigSpec.DoubleValue MELTER_SPEED = B.comment("Melting speed, as a fraction of a foundry's at the same heat.").defineInRange("speedMultiplier", 0.5, 0.05, 10.0);
    public static final ModConfigSpec.IntValue MELTER_SLOTS = B.comment("Items it holds at once.").defineInRange("slots", 3, 1, 15);
    public static final ModConfigSpec.IntValue MELTER_CAPACITY = B.comment("Molten capacity, in mB.").defineInRange("capacityMb", 1000, 100, 100000);

    static { B.pop(); B.comment("Pouring and casting.").push("casting"); }

    public static final ModConfigSpec.IntValue TAP_RATE = B.comment("mB a tap pours per tick.").defineInRange("tapPerTick", 20, 1, 1000);

    static { B.pop(); B.comment("Foundry Agitator: a column of agitator layers in the middle of the inside, turned from above by Create",
            "rotation. A foundry only alloys while its agitator turns. The agitator is the largest odd square that fits the",
            "inside (1x1, 3x3 or 5x5) and needs as many layers as it is wide, or the full inside height if the foundry is lower.").push("agitator"); }

    public static final ModConfigSpec.IntValue AGITATOR_MIN_RPM = B.comment("Slowest RPM that still mixes.").defineInRange("minRpm", 16, 1, 256);
    public static final ModConfigSpec.IntValue ALLOY_BATCHES = B.comment("Alloy batches mixed every half second by a 3x3 agitator at 256 RPM. Scales with RPM and",
            "with the agitator's width (a 1x1 mixes a third as much, a 5x5 five thirds); never below one batch.").defineInRange("batchesAt256", 10, 1, 1000);
    public static final ModConfigSpec.DoubleValue STRESS_1 = B.comment("Stress impact (SU per RPM) of each 1x1 agitator layer.").defineInRange("stress1x1", 4.0, 0.0, 1024.0);
    public static final ModConfigSpec.DoubleValue STRESS_3 = B.comment("Stress impact (SU per RPM) of each 3x3 agitator layer.").defineInRange("stress3x3", 8.0, 0.0, 1024.0);
    public static final ModConfigSpec.DoubleValue STRESS_5 = B.comment("Stress impact (SU per RPM) of each 5x5 agitator layer.").defineInRange("stress5x5", 16.0, 0.0, 1024.0);

    static { B.pop(); B.comment("Base heat each solid fuel reaches before fans, in a foundry or a melter. Every solid fuel defaults to 1000,",
            "so any of them melts the base metals (iron, gold, copper, zinc, lead, silver); fans then multiply up to the tier's cap.").push("fuel"); }

    public static final ModConfigSpec.IntValue FUEL_COAL = B.comment("Coal and coal block.").defineInRange("coalHeat", 1000, 100, 5000);
    public static final ModConfigSpec.IntValue FUEL_CHARCOAL = B.comment("Charcoal.").defineInRange("charcoalHeat", 1000, 100, 5000);
    public static final ModConfigSpec.IntValue FUEL_BLAZE = B.comment("Blaze rod.").defineInRange("blazeRodHeat", 1000, 100, 5000);
    public static final ModConfigSpec.IntValue FUEL_OTHER = B.comment("Any other furnace fuel.").defineInRange("otherFuelHeat", 1000, 100, 5000);

    static { B.pop(); }

    public static final ModConfigSpec SPEC = B.build();

    /** A value that is safe to read before the world's config has loaded (EMI can ask early). */
    public static double safe(ModConfigSpec.DoubleValue v) {
        try { return v.get(); } catch (IllegalStateException e) { return v.getDefault(); }
    }

    public static int safe(ModConfigSpec.IntValue v) {
        try { return v.get(); } catch (IllegalStateException e) { return v.getDefault(); }
    }

    /** Ore-yield multiplier at {@code heat} for a material that melts at {@code meltTemp}: {@code oreBaseYield} at the
     * melting point, +{@code yieldPerStep} per {@code heatStep} above it, up to {@code maxYield}. */
    public static double yieldAt(float heat, int meltTemp) {
        return yieldAt(heat, meltTemp, safe(ORE_BASE), safe(PROD_PER_STEP), safe(HEAT_STEP), safe(MAX_PROD));
    }

    public static double yieldAt(float heat, int meltTemp, double base, double perStep, int step, double max) {
        if (heat < meltTemp) return 1.0;
        int steps = (int) Math.floor((heat - meltTemp) / (double) Math.max(1, step));
        return Math.min(Math.max(base, max), base + perStep * steps);
    }

    /** Melting-speed multiplier at {@code heat}: 1x at the melting point, +{@code speedPerStep} per {@code heatStep}
     * above it, with no cap. */
    public static double speedAt(float heat, int meltTemp) {
        if (heat < meltTemp) return 0.0;
        int steps = (int) Math.floor((heat - meltTemp) / (double) Math.max(1, HEAT_STEP.get()));
        return 1.0 + SPEED_PER_STEP.get() * steps;
    }

    private Config() {}
}
