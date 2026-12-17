package dev.empengines.tieredgear.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** A piece of gear's level and the XP it has towards the next one. */
public record GearLevel(int level, int xp) {
    public static final GearLevel NONE = new GearLevel(0, 0);
    public static final Codec<GearLevel> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("level").forGetter(GearLevel::level),
            Codec.INT.fieldOf("xp").forGetter(GearLevel::xp)
    ).apply(i, GearLevel::new));
    public static final StreamCodec<ByteBuf, GearLevel> STREAM = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, GearLevel::level,
            ByteBufCodecs.VAR_INT, GearLevel::xp,
            GearLevel::new);

    /** Levels 1, 4 and 7 each raise base stats. */
    public int statLevels() {
        return count(1);
    }

    /** Levels 2, 5 and 8 each raise every attribute by one level. */
    public int attributeLevels() {
        return count(2);
    }

    /** Levels 3, 6 and 9 each add a gem socket. */
    public int socketLevels() {
        return count(3);
    }

    private int count(int start) {
        int n = 0;
        for (int l = start; l <= level; l += 3) n++;
        return n;
    }
}
