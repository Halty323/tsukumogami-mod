package io.github.halty323.tsukumogami.game.shrine;

import io.github.halty323.tsukumogami.game.SpiritBody;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.book.NotebookItem;
import io.github.halty323.tsukumogami.game.notes.FortuneDrawing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** A seat for one spirit item. Offerings make the spirit talk about its wishes. */
public final class SmallShrine extends BaseEntityBlock {
    private static final VoxelShape SHAPE = Shapes.or(Block.box(1, 0, 1, 15, 3, 15), Block.box(4, 3, 4, 12, 9, 12), Block.box(2, 9, 2, 14, 11, 14));

    SmallShrine(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof SmallShrineBlockEntity shrine)) return InteractionResult.PASS;
        if (held.getItem() instanceof NotebookItem) {
            if (SpiritItems.spiritOf(held).isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
            if (player instanceof ServerPlayer serverPlayer) serverPlayer.sendOverlayMessage(Component.translatable("tsukumogami.book.stays"));
            return InteractionResult.FAIL;
        }
        if (held.getItem() instanceof SpiritBody) {
            if (!shrine.item().isEmpty()) return InteractionResult.FAIL;
            if (!level.isClientSide()) shrine.setItem(held.split(1));
            return InteractionResult.SUCCESS;
        }
        if (held.is(Items.PAPER)) {
            if (player instanceof ServerPlayer serverPlayer) FortuneDrawing.draw(serverPlayer, shrine, held);
            return InteractionResult.SUCCESS;
        }
        if (held.has(DataComponents.FOOD)) {
            if (SpiritItems.spiritOf(shrine.item()).isEmpty()) return InteractionResult.FAIL;
            if (player instanceof ServerPlayer serverPlayer) Offerings.offer(serverPlayer, shrine, hand);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !(level.getBlockEntity(pos) instanceof SmallShrineBlockEntity shrine)
                || shrine.item().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) player.setItemInHand(InteractionHand.MAIN_HAND, shrine.takeItem());
        return InteractionResult.SUCCESS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SmallShrineBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return createTickerHelper(type, Shrines.SMALL_SHRINE_ENTITY.get(), (l, pos, s, shrine) -> shrine.tick());
    }
}
