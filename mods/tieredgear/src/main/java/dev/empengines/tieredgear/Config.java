package dev.empengines.tieredgear;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

public final class Config {
    public static final ModConfigSpec SERVER_SPEC;
    public static final ModConfigSpec CLIENT_SPEC;

    // server
    public static final ModConfigSpec.DoubleValue XP_BLOCK;
    public static final ModConfigSpec.DoubleValue XP_ORE;
    public static final ModConfigSpec.DoubleValue XP_DAMAGE;
    public static final ModConfigSpec.DoubleValue XP_SCALE;
    public static final ModConfigSpec.IntValue MAX_LEVEL;
    public static final ModConfigSpec.DoubleValue STAT_BONUS;
    public static final ModConfigSpec.DoubleValue REPAIR_PER_ITEM;
    public static final ModConfigSpec.IntValue LAST_STAND_COOLDOWN;
    public static final ModConfigSpec.IntValue CONVERT_INTERVAL;
    public static final ModConfigSpec.IntValue HAMMER_RADIUS;
    public static final ModConfigSpec.IntValue EXCAVATOR_RADIUS;
    public static final ModConfigSpec.DoubleValue HAMMER_SPEED;
    public static final ModConfigSpec.DoubleValue EXCAVATOR_SPEED;
    public static final ModConfigSpec.DoubleValue SAW_SPEED;
    public static final ModConfigSpec.IntValue AREA_DURABILITY;
    public static final ModConfigSpec.IntValue SAW_MAX_LOGS;
    public static final ModConfigSpec.BooleanValue AREA_SNEAK_SINGLE;
    public static final ModConfigSpec.DoubleValue CINDER_BURN_SECONDS;
    public static final ModConfigSpec.IntValue AZURE_PER_LEVEL;
    public static final ModConfigSpec.IntValue AZURE_MAX_LEVEL;
    public static final ModConfigSpec.IntValue AZURE_BLOCK_WEIGHT;
    public static final ModConfigSpec.IntValue RINGING_GLOW_TICKS;
    public static final ModConfigSpec.IntValue RENDING_TICKS;
    public static final ModConfigSpec.DoubleValue CRUSHING_ARMOUR_CAP;
    public static final ModConfigSpec.IntValue ECLIPSE_DARK_LIGHT;
    public static final ModConfigSpec.DoubleValue NON_SPARKING_EXPLOSION;
    public static final ModConfigSpec.DoubleValue JINGLING_VISIBILITY;
    public static final ModConfigSpec.IntValue JINGLING_STEP_TICKS;
    public static final ModConfigSpec.DoubleValue MOLTEN_FIRE_SECONDS;
    public static final ModConfigSpec.DoubleValue HEAVY_GRAVITY;
    public static final ModConfigSpec.IntValue STATIC_CHARGE_TICKS;
    public static final ModConfigSpec.DoubleValue STATIC_RADIUS;
    public static final ModConfigSpec.IntValue STATIC_TARGETS;

    // client
    public static final ModConfigSpec.BooleanValue ALT_HINT;
    public static final ModConfigSpec.BooleanValue ARMOUR_BOLTS;

    static {
        ModConfigSpec.Builder s = new ModConfigSpec.Builder();
        s.push("levels");
        XP_BLOCK = s.comment("Gear XP for mining a block with the right tool").defineInRange("xpBlock", 1.0, 0, 1000);
        XP_ORE = s.comment("Gear XP for mining an ore (#c:ores)").defineInRange("xpOre", 5.0, 0, 1000);
        XP_DAMAGE = s.comment("Gear XP per point of damage dealt to monsters, or taken from mobs for armour").defineInRange("xpDamage", 1.0, 0, 1000);
        XP_SCALE = s.comment("Multiplies the XP each level needs (100 x (level + 1)^1.5 x this)").defineInRange("xpScale", 1.0, 0.01, 100);
        MAX_LEVEL = s.comment("Highest gear level").defineInRange("maxLevel", 9, 0, 100);
        STAT_BONUS = s.comment("Base stat bonus from each stat level (levels 1, 4 and 7)").defineInRange("statBonus", 0.15, 0, 10);
        s.pop();
        s.push("gear");
        REPAIR_PER_ITEM = s.comment("Share of max durability one repair material restores at the Tinkering Table").defineInRange("repairPerItem", 0.25, 0.01, 1);
        LAST_STAND_COOLDOWN = s.comment("Seconds between Last Stand saves").defineInRange("lastStandCooldown", 1200, 0, 100000);
        CONVERT_INTERVAL = s.comment("Ticks between checks that turn vanilla tools in a player's inventory into Tiered Gear").defineInRange("convertInterval", 20, 1, 1200);
        s.pop();
        s.push("area");
        HAMMER_RADIUS = s.comment("Hammer: blocks broken on each side of the one you mine (1 = 3x3)").defineInRange("hammerRadius", 1, 0, 4);
        EXCAVATOR_RADIUS = s.comment("Excavator: blocks dug on each side of the one you dig (1 = 3x3)").defineInRange("excavatorRadius", 1, 0, 4);
        HAMMER_SPEED = s.comment("Hammer mining speed, as a share of a pickaxe with the same parts").defineInRange("hammerSpeed", 0.4, 0.01, 10);
        EXCAVATOR_SPEED = s.comment("Excavator digging speed, as a share of a shovel with the same parts").defineInRange("excavatorSpeed", 0.4, 0.01, 10);
        SAW_SPEED = s.comment("Saw chopping speed, as a share of an axe with the same parts").defineInRange("sawSpeed", 0.5, 0.01, 10);
        AREA_DURABILITY = s.comment("Durability an area tool loses for each block it breaks").defineInRange("durabilityPerBlock", 1, 0, 100);
        SAW_MAX_LOGS = s.comment("Most logs a saw fells at once (blocks in #tieredgear:saw_fells, connected to the one you cut)").defineInRange("sawMaxLogs", 64, 1, 4096);
        AREA_SNEAK_SINGLE = s.comment("Sneaking with a hammer, excavator or saw breaks only the one block").define("areaSneakSingle", true);
        s.pop();
        s.push("armour");
        NON_SPARKING_EXPLOSION = s.comment("Non-sparking armour: share of explosion damage it takes off (each piece doesn't add; the best one counts)").defineInRange("nonSparkingExplosion", 0.25, 0, 1);
        JINGLING_VISIBILITY = s.comment("Jingling: how much further mobs notice you (1.5 = half as far again)").defineInRange("jinglingVisibility", 1.5, 1, 10);
        JINGLING_STEP_TICKS = s.comment("Jingling: ticks between the vibrations your movement makes while sneaking").defineInRange("jinglingStepTicks", 10, 1, 200);
        MOLTEN_FIRE_SECONDS = s.comment("Molten armour: seconds a mob that hits you burns, per attribute level's value (value x this)").defineInRange("moltenFireSeconds", 20.0, 0, 1000);
        s.pop();
        s.push("traits");
        HEAVY_GRAVITY = s.comment("Heavy: extra gravity while you hold or wear it, so you fall and sink faster (0.25 = a quarter more; the best item counts)").defineInRange("heavyGravity", 0.25, 0, 10);
        STATIC_CHARGE_TICKS = s.comment("Static: ticks of sprinting for a full charge").defineInRange("staticChargeTicks", 60, 1, 6000);
        STATIC_RADIUS = s.comment("Static: blocks the shock jumps from the mob you hit to others").defineInRange("staticRadius", 4.0, 0, 32);
        STATIC_TARGETS = s.comment("Static: most other mobs the shock jumps to").defineInRange("staticTargets", 3, 0, 32);
        RINGING_GLOW_TICKS = s.comment("Ringing: ticks the nearby hostile mobs glow").defineInRange("ringingGlowTicks", 100, 1, 6000);
        RENDING_TICKS = s.comment("Rending: ticks the stripped armour stays off").defineInRange("rendingTicks", 100, 1, 6000);
        CRUSHING_ARMOUR_CAP = s.comment("Crushing on armour: most of the damage it takes off an armoured attacker's hit (0.5 = half)").defineInRange("crushingArmourCap", 0.5, 0, 1);
        ECLIPSE_DARK_LIGHT = s.comment("Eclipse: light level at or below which it counts as dark").defineInRange("eclipseDarkLight", 7, 0, 15);
        s.pop();
        s.push("ores");
        CINDER_BURN_SECONDS = s.comment("Seconds you burn when you pick up an item in #tieredgear:searing (raw cinder iron) without Flame-resistant gear").defineInRange("cinderBurnSeconds", 4.0, 0, 60);
        AZURE_PER_LEVEL = s.comment("Items in #tieredgear:lifting carried for each level of Levitation").defineInRange("azurePerLevel", 8, 1, 6400);
        AZURE_MAX_LEVEL = s.comment("Highest Levitation level carried azure gives (each Heavy level cancels one)").defineInRange("azureMaxLevel", 3, 0, 10);
        AZURE_BLOCK_WEIGHT = s.comment("How many items each one in #tieredgear:lifting_blocks counts as").defineInRange("azureBlockWeight", 9, 1, 64);
        s.pop();
        SERVER_SPEC = s.build();

        ModConfigSpec.Builder c = new ModConfigSpec.Builder();
        ALT_HINT = c.comment("Show 'Hold Alt for details' on Tiered Gear tooltips").define("altHint", true);
        ARMOUR_BOLTS = c.comment("Draw rivet bolts on worn plated armour").define("armourBolts", false);
        CLIENT_SPEC = c.build();
    }

    private Config() {}
}
