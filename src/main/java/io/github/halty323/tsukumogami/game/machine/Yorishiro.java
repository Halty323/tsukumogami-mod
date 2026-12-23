package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.book.NotebookItem;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.machine.copy.CopyMark;
import io.github.halty323.tsukumogami.game.machine.copy.ReflectionDuel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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

/** A small stand on which a spirit can sit. With a rope around the room, the spirit looks after everything inside. */
public final class Yorishiro extends BaseEntityBlock {
    private static final VoxelShape SHAPE = Shapes.or(Block.box(3, 0, 3, 13, 2, 13), Block.box(6, 2, 6, 10, 9, 10), Block.box(2, 9, 2, 14, 11, 14));

    Yorishiro(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof YorishiroBlockEntity stand)) return InteractionResult.PASS;
        if (CopyMark.isCursed(held) && SpiritItems.spiritOf(stand.item()).filter(spirit -> spirit.kind() == SpiritKind.MIRROR).isPresent()) {
            if (player instanceof ServerPlayer serverPlayer) ReflectionDuel.offer(serverPlayer, stand, held);
            return InteractionResult.SUCCESS;
        }
        if (SpiritItems.spiritOf(held).isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (held.getItem() instanceof NotebookItem) {
            if (player instanceof ServerPlayer serverPlayer) serverPlayer.sendOverlayMessage(Component.translatable("tsukumogami.book.stays"));
            return InteractionResult.FAIL;
        }
        if (!stand.isFree()) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (player instanceof ServerPlayer serverPlayer) stand.seat(serverPlayer, held.split(1));
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof YorishiroBlockEntity stand) {
            if (player.isSecondaryUseActive()) stand.giveSpiritTo(serverPlayer);
            else serverPlayer.openMenu(stand);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new YorishiroBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return createTickerHelper(type, MachineItems.YORISHIRO_ENTITY.get(), (l, pos, s, stand) -> stand.tick());
    }
}
