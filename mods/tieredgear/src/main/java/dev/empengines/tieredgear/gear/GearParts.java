package dev.empengines.tieredgear.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/** The three parts of a piece of gear, as material ids. */
public record GearParts(ResourceLocation head, ResourceLocation handle, ResourceLocation binding) {
    public static final Codec<GearParts> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("head").forGetter(GearParts::head),
            ResourceLocation.CODEC.fieldOf("handle").forGetter(GearParts::handle),
            ResourceLocation.CODEC.fieldOf("binding").forGetter(GearParts::binding)
    ).apply(i, GearParts::new));
    public static final StreamCodec<ByteBuf, GearParts> STREAM = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, GearParts::head,
            ResourceLocation.STREAM_CODEC, GearParts::handle,
            ResourceLocation.STREAM_CODEC, GearParts::binding,
            GearParts::new);

    public ResourceLocation get(PartType.Slot slot) {
        return switch (slot) {
            case HEAD -> head;
            case HANDLE -> handle;
            case BINDING -> binding;
        };
    }

    public GearParts with(PartType.Slot slot, ResourceLocation material) {
        return switch (slot) {
            case HEAD -> new GearParts(material, handle, binding);
            case HANDLE -> new GearParts(head, material, binding);
            case BINDING -> new GearParts(head, handle, material);
        };
    }
}
