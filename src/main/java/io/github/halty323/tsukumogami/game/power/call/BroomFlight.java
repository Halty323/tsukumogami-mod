package io.github.halty323.tsukumogami.game.power.call;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Look;
import io.github.halty323.tsukumogami.core.LookLayer;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModEntities;
import io.github.halty323.tsukumogami.game.power.Apparition;
import io.github.halty323.tsukumogami.game.power.SafePlace;
import java.util.HashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;

/** A broom carries the player through the air, and lands by itself. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class BroomFlight extends RunningCall {
    private static final int SECOND = 20;
    /** From the highest mountain, that takes a while. After that, the player falls softly. */
    public static final int LONGEST_LANDING = 40 * SECOND;
    private static final int SOFT_TICKS = 60 * SECOND;
    private static final int HOME_RADIUS = 5;

    private final BroomRide broom;
    private int landing;
    /** The last place with ground below, for those who fly over the void. */
    private BlockPos lastGround;

    BroomFlight(ServerPlayer player, Caller caller) {
        this(player, caller, caller.amount() * SECOND);
    }

    /** @param ticks until it lands */
    public BroomFlight(ServerPlayer player, Caller caller, int ticks) {
        super(player, caller, ticks + LONGEST_LANDING, false);
        lastGround = player.blockPosition();
        player.stopRiding();
        broom = new BroomRide(level(), player, ridden(caller.spirit()));
        level().addFreshEntity(broom);
        player.startRiding(broom, true, true);
        level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1, 0.6F);
    }

    /** Without its wisp, which would burn right in the rider's face. */
    public static ItemStack ridden(Spirit spirit) {
        var parts = new HashMap<>(spirit.face().parts());
        parts.remove(LookLayer.WISP);
        return Apparition.itemOf(spirit.withFace(new Look(parts)));
    }

    /** Standing up, because somebody who crawls through a hole can't fly there. */
    public static boolean hasRoom(ServerPlayer player) {
        return player.level().noCollision(player, ModEntities.BROOM_RIDE.get().getDimensions().makeBoundingBox(player.position()));
    }

    @Override
    protected boolean act() {
        if (player.getVehicle() != broom) return false;
        broom.stay();
        level().sendParticles(ParticleTypes.CLOUD, broom.getX(), broom.getY() + 0.4, broom.getZ(), 1, 0.1, 0.1, 0.1, 0.01);
        boolean overGround = level().getHeight(Heightmap.Types.MOTION_BLOCKING, broom.getBlockX(), broom.getBlockZ()) > level().getMinY();
        if (overGround) lastGround = broom.blockPosition();
        if (ticksLeft > LONGEST_LANDING) return true;
        if (!broom.isLanding()) {
            broom.land();
            if (!overGround) goBack();
        }
        return ++landing < 5 || !broom.onGround();
    }

    /** Nothing to land on. So the broom takes the player back to where there was something. */
    private void goBack() {
        level().getChunkAt(lastGround);
        int top = level().getHeight(Heightmap.Types.MOTION_BLOCKING, lastGround.getX(), lastGround.getZ());
        var place = SafePlace.near(level(), new BlockPos(lastGround.getX(), top, lastGround.getZ()), HOME_RADIUS).orElse(lastGround);
        player.stopRiding();
        player.teleportTo(place.getX() + 0.5, place.getY(), place.getZ() + 0.5);
    }

    @Override
    public void end() {
        super.end();
        if (player.getVehicle() == broom) player.stopRiding();
        broom.discard();
        player.resetFallDistance();
        if (player.isAlive()) player.setData(ModAttachments.LANDS_SOFTLY_UNTIL, level().getGameTime() + SOFT_TICKS);
    }

    /** The first landing after the flight. Also when the gear is suddenly gone. */
    @SubscribeEvent
    static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.level().getGameTime() < player.getData(ModAttachments.LANDS_SOFTLY_UNTIL)) event.setCanceled(true);
        player.removeData(ModAttachments.LANDS_SOFTLY_UNTIL);
    }
}
