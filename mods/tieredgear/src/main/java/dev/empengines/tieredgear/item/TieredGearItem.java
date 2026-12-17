package dev.empengines.tieredgear.item;

import dev.empengines.tieredgear.gear.GearType;

/** Marks the Tiered Gear tool items. Shared behaviour lives in {@link GearItems}. */
public interface TieredGearItem {
    GearType gearType();
}
