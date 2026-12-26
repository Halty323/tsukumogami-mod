package io.github.halty323.tsukumogami.game.kakuriyo;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** In the city, players can sit down on benches. Nobody can see what they really sit on, and it's gone when they stand up. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class CitySeat extends Entity {
    private static final TagKey<Block> SEATS = TagKey.create(Registries.BLOCK, Tsukumogami.id("seats_in_kakuriyo"));
    private static final double FARTHEST = 3;

    /** Where somebody stood before they sat down. */
    private Vec3 before = Vec3.ZERO;

    public CitySeat(EntityType<? extends CitySeat> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    @SubscribeEvent
    static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        var player = event.getEntity();
        if (event.isCanceled() || !Kakuriyo.isIn(player) || event.getHand() != InteractionHand.MAIN_HAND || player.isSecondaryUseActive() || player.isPassenger()
                || !event.getLevel().getBlockState(event.getPos()).is(SEATS) || !event.getPos().closerToCenterThan(player.position(), FARTHEST)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getLevel() instanceof ServerLevel level) sit(level, event.getPos(), player);
    }

    private static void sit(ServerLevel level, BlockPos pos, Entity player) {
        if (!level.getEntitiesOfClass(CitySeat.class, new AABB(pos)).isEmpty()) return;
        var shape = level.getBlockState(pos).getCollisionShape(level, pos);
        var seat = new CitySeat(ModEntities.CITY_SEAT.get(), level);
        // On stairs, that's the lower half.
        double height = shape.isEmpty() ? 0 : Math.min(shape.max(Direction.Axis.Y), 0.5);
        seat.setPos(Vec3.atBottomCenterOf(pos).add(0, height, 0));
        seat.before = player.position();
        level.addFreshEntity(seat);
        player.startRiding(seat);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && !isVehicle()) discard();
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return before;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
