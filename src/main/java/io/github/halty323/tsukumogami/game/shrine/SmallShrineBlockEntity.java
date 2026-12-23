package io.github.halty323.tsukumogami.game.shrine;

import io.github.halty323.tsukumogami.game.growth.Rituals;
import io.github.halty323.tsukumogami.game.growth.ShrineRitual;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** The seat of one spirit item, and the ritual that goes on with it. */
public final class SmallShrineBlockEntity extends SeatBlockEntity {
    private final ShrineRitual ritual = new ShrineRitual();

    SmallShrineBlockEntity(BlockPos pos, BlockState state) {
        super(Shrines.SMALL_SHRINE_ENTITY.get(), pos, state);
    }

    @Override
    public void setItem(ItemStack newItem) {
        if (level instanceof ServerLevel serverLevel) ritual.stop(serverLevel);
        super.setItem(newItem);
    }

    /** Runs 20 times per second on the server. */
    public void tick() {
        if (!item().isEmpty() && level instanceof ServerLevel serverLevel) Rituals.tickShrine(serverLevel, this, ritual);
    }

    /** Something happened that belongs to a ritual with the item on this shrine. */
    public void withRitual(Consumer<ShrineRitual> change) {
        change.accept(ritual);
    }

    /** Only so that the block beside it in this package can call it. */
    @Override
    protected ItemStack takeItem() {
        return super.takeItem();
    }
}
