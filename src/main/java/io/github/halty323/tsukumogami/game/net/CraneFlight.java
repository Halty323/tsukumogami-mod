package io.github.halty323.tsukumogami.game.net;

import io.github.halty323.tsukumogami.Tsukumogami;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * A paper crane takes off, or shrugs because it has found nothing.
 *
 * @param stand whose crane it is
 * @param crane its number there
 * @param item  what it carries
 * @param back  what another one carries the other way at the same time
 * @param ticks how long it flies. 0 for a shrug.
 */
public record CraneFlight(BlockPos stand, int crane, Vec3 from, Vec3 to, ItemStack item, ItemStack back, int ticks) implements CustomPacketPayload {
    public static final Type<CraneFlight> TYPE = new Type<>(Tsukumogami.id("crane_flight"));
    static final StreamCodec<RegistryFriendlyByteBuf, CraneFlight> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, CraneFlight::stand,
            ByteBufCodecs.VAR_INT, CraneFlight::crane,
            Vec3.STREAM_CODEC, CraneFlight::from,
            Vec3.STREAM_CODEC, CraneFlight::to,
            ItemStack.OPTIONAL_STREAM_CODEC, CraneFlight::item,
            ItemStack.OPTIONAL_STREAM_CODEC, CraneFlight::back,
            ByteBufCodecs.VAR_INT, CraneFlight::ticks,
            CraneFlight::new);

    public static CraneFlight shrug(BlockPos stand, int crane, Vec3 at) {
        return new CraneFlight(stand, crane, at, at, ItemStack.EMPTY, ItemStack.EMPTY, 0);
    }

    public boolean isShrug() {
        return ticks == 0;
    }

    @Override
    public Type<CraneFlight> type() {
        return TYPE;
    }
}
