package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.ServerConfig;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The rope that marks a sacred place. Use it on a stand, on the corners of the room, and on the stand again.
 * Each click is a normal use of that block, so other mods can say no.
 */
public final class Shimenawa extends Item {
    Shimenawa(Properties properties) {
        super(properties);
    }

    /** Before the block itself, so that a click on a chest doesn't open it. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        var marks = stack.get(ModComponents.ROPE_MARKS.get());
        boolean onStand = context.getLevel().getBlockEntity(context.getClickedPos()) instanceof YorishiroBlockEntity;
        if (context.getPlayer() == null || marks == null && !onStand) return InteractionResult.PASS;
        if (context.getPlayer() instanceof ServerPlayer player) use(player, player.level(), stack, marks, context.getClickedPos());
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getPlayer() instanceof ServerPlayer player) tell(player, "start_at_stand");
        return InteractionResult.FAIL;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (!player.isSecondaryUseActive() || !stack.has(ModComponents.ROPE_MARKS.get())) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer) rollUp(serverPlayer, stack);
        return InteractionResult.SUCCESS;
    }

    private static void rollUp(ServerPlayer player, ItemStack stack) {
        stack.remove(ModComponents.ROPE_MARKS.get());
        tell(player, "rolled_up");
    }

    private static void use(ServerPlayer player, ServerLevel level, ItemStack stack, RopeMarks marks, BlockPos pos) {
        var stand = level.getBlockEntity(pos) instanceof YorishiroBlockEntity one ? one : null;
        if (stand != null && stand.rope().isPresent()) {
            if (player.isSecondaryUseActive()) takeDown(player, stand);
            else tell(player, "already");
        } else if (marks != null && player.isSecondaryUseActive()) {
            rollUp(player, stack);
        } else if (marks == null) {
            if (stand != null) start(player, stack, stand);
        } else if (marks.stand().equals(GlobalPos.of(level.dimension(), pos)) && stand != null) {
            if (marks.isOnlyTheStand()) tell(player, "corners");
            else if (isPossible(player, marks, marks.box())) hang(player, stack, stand, marks);
        } else {
            grow(player, stack, marks, pos);
        }
    }

    static void takeDown(ServerPlayer player, YorishiroBlockEntity stand) {
        stand.takeRopeDown();
        player.getInventory().placeItemBackInInventory(new ItemStack(MachineItems.SHIMENAWA.get()), Prediction.SERVER_ONLY);
        sound(player, stand.getBlockPos(), 0.7F);
        tell(player, "taken_down");
    }

    private static void start(ServerPlayer player, ItemStack stack, YorishiroBlockEntity stand) {
        var pos = stand.getBlockPos();
        var marks = new RopeMarks(GlobalPos.of(player.level().dimension(), pos), new BoundingBox(pos));
        if (Places.of(player.level()).overlaps(marks.box(), pos)) {
            tell(player, "stand_inside");
            return;
        }
        stack.set(ModComponents.ROPE_MARKS.get(), marks);
        sound(player, pos, 1.2F);
        tell(player, "corners");
    }

    private static void grow(ServerPlayer player, ItemStack stack, RopeMarks marks, BlockPos pos) {
        if (!marks.stand().dimension().equals(player.level().dimension())) {
            tell(player, "far_away");
            return;
        }
        var box = marks.grownTo(pos);
        if (!isPossible(player, marks, box)) return;
        if (!box.equals(marks.box())) sound(player, pos, 1.2F);
        stack.set(ModComponents.ROPE_MARKS.get(), marks.with(box));
        tell(player, "marked", box.getXSpan(), box.getYSpan(), box.getZSpan());
    }

    private static boolean isPossible(ServerPlayer player, RopeMarks marks, BoundingBox box) {
        if (!Place.isSmallEnough(box)) {
            tell(player, "too_large", ServerConfig.widestPlace(), Place.HIGHEST, ServerConfig.widestPlace());
            return false;
        }
        if (Places.of(player.level()).overlaps(box, marks.stand().pos())) {
            tell(player, "overlaps");
            return false;
        }
        return true;
    }

    private static void hang(ServerPlayer player, ItemStack stack, YorishiroBlockEntity stand, RopeMarks marks) {
        stand.hangRope(marks.box());
        stack.remove(ModComponents.ROPE_MARKS.get());
        stack.consume(1, player);
        sound(player, stand.getBlockPos(), 1);
        tell(player, "hung_up");
    }

    private static void sound(ServerPlayer player, BlockPos pos, float pitch) {
        player.level().playSound(null, pos, SoundEvents.LEAD_TIED, SoundSource.BLOCKS, 1, pitch);
    }

    private static void tell(ServerPlayer player, String what, Object... with) {
        player.sendOverlayMessage(Component.translatable("tsukumogami.rope." + what, with));
    }

    @Override
    @SuppressWarnings("deprecation") // Minecraft's own items still use it for tooltips.
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        var use = stack.has(ModComponents.ROPE_MARKS.get()) ? "tsukumogami.rope.tooltip.marking" : "tsukumogami.rope.tooltip";
        lines.accept(Component.translatable(use).withStyle(ChatFormatting.GRAY));
    }
}
