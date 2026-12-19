package dev.elementmagic;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record CastPayload(int slot) implements CustomPayload {
    public static final CustomPayload.Id<CastPayload> ID =
            new CustomPayload.Id<>(Identifier.of(ElementMagic.MOD_ID, "cast"));
    public static final PacketCodec<RegistryByteBuf, CastPayload> CODEC =
            PacketCodec.tuple(PacketCodecs.INTEGER, CastPayload::slot, CastPayload::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
