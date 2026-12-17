package dev.empengines.tieredgear.gear;

/**
 * Every part item. {@code count} is how many material items (or ingots' worth of molten metal) one part takes.
 */
public enum PartType {
    PICKAXE_HEAD("pickaxe_head", Slot.HEAD, 3),
    AXE_HEAD("axe_head", Slot.HEAD, 3),
    SHOVEL_HEAD("shovel_head", Slot.HEAD, 1),
    HOE_HEAD("hoe_head", Slot.HEAD, 2),
    SWORD_BLADE("sword_blade", Slot.HEAD, 2),
    HAMMER_HEAD("hammer_head", Slot.HEAD, 6),
    EXCAVATOR_HEAD("excavator_head", Slot.HEAD, 3),
    SAW_BLADE("saw_blade", Slot.HEAD, 4),
    HANDLE("handle", Slot.HANDLE, 1),
    BINDING("binding", Slot.BINDING, 1),
    HELMET_PLATING("helmet_plating", Slot.HEAD, 5),
    CHESTPLATE_PLATING("chestplate_plating", Slot.HEAD, 8),
    LEGGINGS_PLATING("leggings_plating", Slot.HEAD, 7),
    BOOTS_PLATING("boots_plating", Slot.HEAD, 4),
    RIVETS("rivets", Slot.BINDING, 1),
    KNIFE_BLADE("knife_blade", Slot.HEAD, 1),
    BOW_LIMBS("bow_limbs", Slot.HEAD, 3),
    CROSSBOW_LIMBS("crossbow_limbs", Slot.HEAD, 3),
    BOWSTRING("bowstring", Slot.HANDLE, 1),
    GRIP("grip", Slot.BINDING, 1),
    ARROW_HEAD("arrow_head", Slot.HEAD, 1),
    ARROW_SHAFT("arrow_shaft", Slot.HANDLE, 1),
    FLETCHING("fletching", Slot.BINDING, 1);

    /** Where a part goes on gear. On armour the head slot takes plating, the handle slot the lining, the binding slot rivets. */
    public enum Slot {
        HEAD("head"), HANDLE("handle"), BINDING("binding");
        private final String key;
        Slot(String key) { this.key = key; }
        public String key() { return key; }
        public static Slot byKey(String key) {
            for (Slot s : values()) if (s.key.equals(key)) return s;
            return null;
        }
    }

    private final String id;
    private final Slot slot;
    private final int count;

    PartType(String id, Slot slot, int count) {
        this.id = id;
        this.slot = slot;
        this.count = count;
    }

    public String id() { return id; }
    public Slot slot() { return slot; }
    public int count() { return count; }

    /** Armour plating (any piece). */
    public boolean plating() {
        return this == HELMET_PLATING || this == CHESTPLATE_PLATING || this == LEGGINGS_PLATING || this == BOOTS_PLATING;
    }

    /** An armour part (plating or rivets). */
    public boolean armour() {
        return plating() || this == RIVETS;
    }

    /** Bow or crossbow limbs. */
    public boolean limbs() {
        return this == BOW_LIMBS || this == CROSSBOW_LIMBS;
    }

    public static PartType byId(String id) {
        for (PartType p : values()) if (p.id.equals(id)) return p;
        return null;
    }
}
