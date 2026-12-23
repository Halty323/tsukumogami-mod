package io.github.halty323.tsukumogami.game.power.duet;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.power.Targets;
import io.github.halty323.tsukumogami.game.power.call.Dance;
import io.github.halty323.tsukumogami.game.power.call.Reflection;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/** Mirror and lute: every monster meets its own reflection, and has to fight it. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class Choir extends RunningDuet {
    static final int BLOCKS = 12;
    private static final int SECONDS = 12;
    private static final int TICKS_BETWEEN_HITS = 16;
    /** Some monsters shoot, and others can only frighten. */
    private static final float LEAST_DAMAGE = 5;
    /** A copy belongs to no raid and nobody, and it doesn't blow up, either. */
    private static final List<String> NOT_COPIED = List.of("UUID", "Passengers", "leash", "ignited", "RaidId", "Wave", AttachmentHolder.ATTACHMENTS_NBT_KEY);

    private record Couple(LivingEntity monster, LivingEntity reflection) {}

    private final Guests guests;
    private final List<Couple> pairs = new ArrayList<>();

    Choir(ServerPlayer player, Partners partners) {
        super(player, partners, longer(partners, SECONDS));
        var monsters = near(player.position(), BLOCKS);
        guests = new Guests(monsters, ticksLeft);
        for (var monster : monsters) pairs.add(new Couple(monster, reflect(monster)));
    }

    /**
     * The same monster again, but it's only a picture: it can't be hurt, does nothing by itself, and leaves nothing behind. No mirror is
     * big enough for a boss, so the player's own reflection fights that one.
     */
    private LivingEntity reflect(LivingEntity monster) {
        var reflection = (Targets.isBoss(monster) ? Optional.<LivingEntity>empty() : copy(monster)).orElseGet(() -> new Reflection(player));
        place(monster, reflection);
        level().addFreshEntity(reflection);
        show(ParticleTypes.END_ROD, reflection.getBoundingBox().getCenter(), 10, 0.3, 0.05);
        return reflection;
    }

    private Optional<LivingEntity> copy(LivingEntity monster) {
        var saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level().registryAccess());
        monster.saveWithoutId(saved);
        var tag = saved.buildResult();
        NOT_COPIED.forEach(tag::remove);
        if (!(monster.getType().create(level(), EntitySpawnReason.TRIGGERED) instanceof LivingEntity reflection)) return Optional.empty();
        reflection.load(TagValueInput.create(ProblemReporter.DISCARDING, level().registryAccess(), tag));
        reflection.setData(ModAttachments.IS_REFLECTION, true);
        reflection.setPermanentlyInvulnerable(true);
        reflection.setSilent(true);
        reflection.setGlowingTag(true);
        reflection.clearFire();
        if (reflection instanceof Mob mob) {
            mob.setNoAi(true);
            mob.setCanPickUpLoot(false);
        }
        return Optional.of(reflection);
    }

    /** They walk around each other. */
    private void place(LivingEntity monster, LivingEntity reflection) {
        double angle = ticksLeft * 0.05 + monster.getId();
        double distance = monster.getBbWidth() + 0.7;
        var place = monster.position().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
        float turn = (float) (Mth.atan2(monster.getZ() - place.z, monster.getX() - place.x) * Mth.RAD_TO_DEG) - 90;
        reflection.snapTo(place, turn, 0);
        reflection.setYHeadRot(turn);
        reflection.setYBodyRot(turn);
    }

    @Override
    protected boolean act() {
        Dance.play(player, ticksLeft);
        pairs.removeIf(pair -> {
            boolean isOver = !pair.monster.isAlive() || !pair.reflection.isAlive();
            if (isOver) leave(pair);
            return isOver;
        });
        for (var pair : pairs) fight(pair);
        return !pairs.isEmpty();
    }

    private void fight(Couple pair) {
        place(pair.monster, pair.reflection);
        pair.monster.lookAt(EntityAnchorArgument.Anchor.EYES, pair.reflection.getEyePosition());
        if (pair.monster instanceof Mob mob) mob.setTarget(null);
        if (pair.monster instanceof Creeper creeper) creeper.setSwellDir(-1);
        if ((ticksLeft + pair.monster.getId()) % TICKS_BETWEEN_HITS != 0) return;
        pair.reflection.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
        pair.monster.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
        var strength = pair.monster.getAttribute(Attributes.ATTACK_DAMAGE);
        hurt(pair.monster, Math.max(LEAST_DAMAGE, strength == null ? 0 : (float) strength.getValue()));
        play(SoundEvents.AMETHYST_BLOCK_CHIME, pair.monster.position(), 0.7F, 0.6F + pair.monster.getId() % 5 * 0.2F);
    }

    private void leave(Couple pair) {
        show(ParticleTypes.END_ROD, pair.reflection.getBoundingBox().getCenter(), 8, 0.3, 0.05);
        pair.reflection.discard();
    }

    @Override
    public void end() {
        super.end();
        pairs.forEach(this::leave);
        guests.release();
    }

    /** Not even by a command. */
    @SubscribeEvent
    static void onDrops(LivingDropsEvent event) {
        if (event.getEntity().hasData(ModAttachments.IS_REFLECTION)) event.setCanceled(true);
    }

    /** Such as into a villager, who would stay. */
    @SubscribeEvent
    static void onConversion(LivingConversionEvent.Pre event) {
        if (event.getEntity().hasData(ModAttachments.IS_REFLECTION)) event.setCanceled(true);
    }

    /** After a crash of the game, one could be left over. */
    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getEntity().hasData(ModAttachments.IS_REFLECTION)) event.setCanceled(true);
    }
}
