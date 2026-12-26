package io.github.halty323.tsukumogami.game.terror;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Expression;
import io.github.halty323.tsukumogami.core.Follower;
import io.github.halty323.tsukumogami.core.Follower.Ending;
import io.github.halty323.tsukumogami.core.Follower.Event;
import io.github.halty323.tsukumogami.core.Follower.Walker;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Memory;
import io.github.halty323.tsukumogami.core.OwnBack;
import io.github.halty323.tsukumogami.core.Ritual;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.Trail;
import io.github.halty323.tsukumogami.game.Expressions;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.book.LivingBook;
import io.github.halty323.tsukumogami.game.growth.Rituals;
import io.github.halty323.tsukumogami.game.machine.copy.CopyVoice;
import io.github.halty323.tsukumogami.game.net.FollowerNear;
import io.github.halty323.tsukumogami.game.net.ModPayloads;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.random.RandomGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Once in a very long while, somebody walks behind a player in the dark. Only this player sees and hears it. Nothing in the world changes, and
 * nothing is ever lost, whatever the player does.
 */
public final class FollowerScene {
    private static final RandomGenerator RNG = RandomGenerator.getDefault();
    private static final int SECOND = 20;
    /** Players' games don't say when they stop, only that they haven't moved. */
    private static final int TICKS_UNTIL_STANDING = 3;
    private static final double MOVES = 0.01;
    private static final int TICKS_BETWEEN_SILENCE = 5 * SECOND;
    private static final double TOO_CLOSE = 10;
    /** Longer than any walk. */
    private static final int SCARED_TICKS = 100 * SECOND;

    // Afterwards
    private static final int TICKS_UNTIL_RELIEF = 10 * SECOND;
    private static final int TICKS_UNTIL_ALL_IS_LIT = 10 * SECOND;
    private static final int LIT_BEHIND_THE_BLACK = OwnBack.SEEN_TICKS + OwnBack.BLACK_TICKS / 2;
    private static final int KEEPS_QUIET_TICKS = 10 * 60 * SECOND;
    private static final int TICKS_TO_ANSWER = 30;
    private static final int MOOD_GAIN = 10;
    private static final int LIGHT_AHEAD_TICKS = 25;
    private static final double NEAR_A_LIGHT = 4;
    private static final int UNTIL_THE_EVENING = 5 * 60 * SECOND;

    // The steps
    private static final double FAR = 12;
    /** How loud it's at the player's ear, compared with their own steps, which have 0.15. */
    private static final double LOUDNESS_FAR = 0.15;
    private static final double LOUDNESS_NEAR = 0.45;
    /** Heavier than a player. */
    private static final float PITCH = 0.9F;
    /** As far as a sound gets in Minecraft. */
    private static final double HEARING = 16;

    // Room to step aside
    private static final double WIDEST = 3;
    private static final double SMALL_STEP = 0.25;

    private final ServerPlayer player;
    private final ServerLevel level;
    private final Trail trail;
    private final Follower follower;
    private final DarkLights lights;
    private final long start;
    private int time;
    private Vec3 before;
    private int stepsBefore;
    private int ticksStanding;
    private long whispersBackAt = Long.MAX_VALUE;
    private double lastStep;
    private boolean isPassing;
    /** Lights that it walks past in front of the player, and when they come back. */
    private final Map<BlockPos, Integer> lightsAhead = new HashMap<>();
    private @Nullable Ending ending;
    private int ticksSinceEnding;

    private FollowerScene(ServerPlayer player, Trail trail) {
        this.player = player;
        this.trail = trail;
        level = player.level();
        lights = new DarkLights(player);
        follower = new Follower(trail, DarkLights.around(player), this::isClear);
        start = level.getGameTime();
        before = player.position();
        stepsBefore = (int) player.moveDist;
    }

    // Starting and stopping

    private static Optional<FollowerScene> of(Player player) {
        return player.hasData(ModAttachments.FOLLOWED) ? Optional.ofNullable(player.getData(ModAttachments.FOLLOWED).scene) : Optional.empty();
    }

    /** As long as this is true, nobody says anything, and nobody plays a prank. */
    public static boolean isRunning(Player player) {
        return of(player).isPresent();
    }

    /** What has gone out for this player. */
    public static List<BlockPos> lightsOut(ServerPlayer player) {
        return of(player).map(scene -> List.copyOf(scene.lights.out())).orElse(List.of());
    }

    /** Waits until the player is on their way. */
    static boolean startWhileWalking(ServerPlayer player) {
        if (player.getKnownMovement().horizontalDistanceSqr() < MOVES * MOVES) return false;
        return start(player).isEmpty();
    }

    /** @return what is missing, or nothing when it starts */
    public static Optional<FittingPlace.Missing> start(ServerPlayer player) {
        var missing = FittingPlace.missing(player);
        if (missing.isPresent()) return missing;
        var followed = player.getData(ModAttachments.FOLLOWED);
        followed.scene = new FollowerScene(player, followed.trail());
        player.getData(ModAttachments.SPEECH).clear();
        Terror.stopMusic(player);
        long now = player.level().getGameTime();
        for (var stack : SpiritItems.awakeCarriedBy(player)) Expressions.scare(stack, now, SCARED_TICKS);
        return Optional.empty();
    }

    static int lightsBehind(ServerPlayer player) {
        var trail = player.getData(ModAttachments.FOLLOWED).trail();
        var walker = new Walker(player.getX(), player.getY(), player.getZ(), player.getYHeadRot(), true, false, false, false);
        return new Follower(trail, DarkLights.around(player), (x, y, z) -> false).lightsBehind(walker);
    }

    /** @return whether somebody walks behind the player */
    static boolean tick(ServerPlayer player) {
        var followed = player.getData(ModAttachments.FOLLOWED);
        if (followed.scene == null) {
            followed.trail().add(player.getX(), player.getY(), player.getZ());
            sayInTheEvening(player);
            return false;
        }
        followed.scene.tick();
        return true;
    }

    /** Ends it at once, without another sound. */
    public static void stop(ServerPlayer player) {
        of(player).ifPresent(FollowerScene::end);
    }

    /** The player's game says that they look at whoever is behind them. */
    public static void isSeen(ServerPlayer player) {
        of(player).ifPresent(scene -> scene.follower.lookedBack().forEach(scene::happen));
    }

    private void end() {
        if (ending == Ending.STEPPED_ASIDE) praise();
        tell(FollowerNear.State.GONE, player.position());
        lights.allComeBack();
        calmDown();
        player.getData(ModAttachments.FOLLOWED).scene = null;
    }

    private void calmDown() {
        for (var stack : SpiritItems.carriedBy(player)) {
            var expression = stack.get(ModComponents.EXPRESSION.get());
            if (expression != null && expression.type() == Expression.Type.SCARED) stack.remove(ModComponents.EXPRESSION.get());
        }
    }

    /** Whoever has to run or fight doesn't need this as well. */
    private boolean isDisturbed() {
        return player.level() != level || player.getData(ModAttachments.LAST_HURT) >= start || !player.gameMode.isSurvival() || player.isPassenger() || FittingPlace.isBusy(player)
                || player.isInWater() || player.isInLava() || player.isFallFlying() || player.position().distanceTo(before) > 8
                || time % 5 == 0 && FittingPlace.isMonsterComing(player, TOO_CLOSE);
    }

    private void tick() {
        if (isDisturbed()) {
            end();
            return;
        }
        time++;
        if (time % TICKS_BETWEEN_SILENCE == 0) Terror.stopMusic(player);
        if (time % SECOND == 0) follower.see(DarkLights.around(player));
        for (var event : follower.tick(walker())) happen(event);
        if (time == whispersBackAt) CopyVoice.whisperBack(player, RNG);
        lightsAhead.forEach((light, until) -> {
            if (time == until) lights.comeBack(light);
        });
        if (ending != null) afterwards(ending);
        before = player.position();
    }

    // The player

    private Walker walker() {
        var here = player.position();
        ticksStanding = here.distanceToSqr(before) > MOVES * MOVES ? 0 : ticksStanding + 1;
        // Minecraft plays the sound of a step each time this number gets to the next whole one.
        int steps = (int) player.moveDist;
        boolean stepped = steps != stepsBefore;
        stepsBefore = steps;
        return new Walker(here.x, here.y, here.z, player.getYHeadRot(), ticksStanding < TICKS_UNTIL_STANDING, player.isShiftKeyDown(), isNarrow(), stepped);
    }

    /** Whether the player can't get out of the way of somebody who walks in the middle. */
    private boolean isNarrow() {
        var ahead = trail.at(3);
        var behind = trail.at(6);
        var way = new Vec3(ahead.x() - behind.x(), 0, ahead.z() - behind.z()).normalize();
        var side = way.lengthSqr() < 0.5 ? Vec3.directionFromRotation(0, player.getYHeadRot() + 90) : new Vec3(-way.z, 0, way.x);
        return room(side) + room(side.reverse()) < WIDEST;
    }

    /** Stairs, slabs and carpets are in nobody's way. */
    private double room(Vec3 side) {
        var body = player.getBoundingBox().setMinY(player.getY() + 0.6);
        double room = 0;
        while (room < WIDEST && level.noCollision(player, body.move(side.scale(room + SMALL_STEP)))) room += SMALL_STEP;
        return room;
    }

    private boolean isClear(double x, double y, double z) {
        var there = new Vec3(x, y + 1.6, z);
        var hit = level.clip(new ClipContext(player.getEyePosition(), there, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS;
    }

    // What happens

    private void happen(Event event) {
        switch (event) {
            case Event.LightOut light -> lights.goOut(BlockPos.of(light.pos()));
            case Event.Whisper whisper -> whisper(whisper.number());
            case Event.Step step -> {
                step(new Vec3(step.x(), step.y(), step.z()));
                if (!isPassing) tell(FollowerNear.State.BEHIND, whereItStands());
            }
            case Event.Passes passes -> {
                isPassing = true;
                tell(FollowerNear.State.GONE, player.position());
            }
            case Event.Over over -> isOver(over.ending());
        }
    }

    private void whisper(int number) {
        if (number == 1) whispersBackAt = time + CopyVoice.TICKS_TOO_LATE;
        var use = number == 1 ? LineUse.DONT_TURN : LineUse.LET_IT_PASS;
        oldest().ifPresent(spirit -> Speech.linesFor(player, spirit.kind()).pick(use, spirit, RNG)
                .ifPresent(text -> Speech.whisper(player, Speech.nameOf(spirit), Component.literal(text))));
    }

    /** The one that remembers the oldest thing. */
    private Optional<Spirit> oldest() {
        return FittingPlace.whoCouldWhisper(player).stream().map(stack -> SpiritItems.spiritOf(stack).orElseThrow())
                .min(Comparator.comparingLong(spirit -> spirit.memories().stream().mapToLong(Memory::gameTime).min().orElse(Long.MAX_VALUE)));
    }

    private void step(Vec3 wanted) {
        var ground = ground(wanted);
        double far = wanted.distanceTo(player.position());
        if (isPassing && far > lastStep) {
            lights.lightNear(wanted, NEAR_A_LIGHT).filter(light -> !lightsAhead.containsKey(light)).ifPresent(light -> {
                lightsAhead.put(light, time + LIGHT_AHEAD_TICKS);
                lights.goOut(light);
            });
        }
        lastStep = far;
        if (ground.isEmpty()) return;
        var at = ground.get();
        var under = level.getBlockState(BlockPos.containing(at.x, at.y - 0.2, at.z));
        if (isPassing) stirUp(at, under);
        var sounds = under.getSounds(level);
        var heard = LOUDNESS_NEAR + (LOUDNESS_FAR - LOUDNESS_NEAR) * Math.clamp(far / FAR, 0, 1);
        float volume = (float) (heard / Math.max(0.2, 1 - at.distanceTo(player.getEyePosition()) / HEARING));
        sounds.stepSound().ifPresent(sound -> player.connection.send(new ClientboundSoundPacket(sound, SoundSource.PLAYERS, at.x, at.y, at.z,
                Math.min(1, volume) * sounds.volume(), PITCH * sounds.pitch(), RNG.nextLong())));
    }

    /** Now that it's in front of the player, they can see that somebody walks there. */
    private void stirUp(Vec3 at, BlockState ground) {
        if (ground.getRenderShape() == RenderShape.INVISIBLE) return;
        level.sendParticles(player, new BlockParticleOption(ParticleTypes.BLOCK, ground), false, false, at.x, at.y + 0.1, at.z, 8, 0.12, 0.02, 0.12, 0.05);
    }

    private Vec3 whereItStands() {
        var place = follower.place();
        var wanted = new Vec3(place.x(), place.y(), place.z());
        return ground(wanted).orElse(wanted);
    }

    private void tell(FollowerNear.State state, Vec3 place) {
        ModPayloads.send(player, new FollowerNear(state, place));
    }

    /** The floor at this place, or nothing inside a wall. */
    private Optional<Vec3> ground(Vec3 wanted) {
        for (int up = 1; up >= -4; up--) {
            var pos = BlockPos.containing(wanted.x, wanted.y + 0.1 + up, wanted.z);
            if (!level.isLoaded(pos)) return Optional.empty();
            var floor = level.getBlockState(pos).getCollisionShape(level, pos);
            if (floor.isEmpty() || !level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) continue;
            return Optional.of(new Vec3(wanted.x, pos.getY() + floor.max(Direction.Axis.Y), wanted.z));
        }
        return Optional.empty();
    }

    // How it ends

    private void isOver(Ending how) {
        ending = how;
        player.setData(ModAttachments.BOOK_KNOWS_SINCE, Optional.of(level.getGameTime()));
        switch (how) {
            case STEPPED_ASIDE -> {
                lights.allComeBack();
                calmDown();
                for (var stack : SpiritItems.carriedBy(player)) SpiritItems.update(stack, spirit -> spirit.withMood(spirit.mood() + MOOD_GAIN));
            }
            case WALKED_ON -> {
                calmDown();
                tell(FollowerNear.State.GONE, player.position());
            }
            case LOOKED_BACK -> tell(FollowerNear.State.SEEN, whereItStands());
        }
    }

    private void afterwards(Ending how) {
        ticksSinceEnding++;
        switch (how) {
            case STEPPED_ASIDE -> {
                if (ticksSinceEnding < TICKS_UNTIL_RELIEF) return;
                var spirit = oldest();
                end();
                spirit.ifPresent(one -> Speech.sayLine(player, one, LineUse.IT_PASSED, RNG));
            }
            case WALKED_ON -> {
                lights.comeBackUnseen();
                if (lights.out().isEmpty() || ticksSinceEnding > TICKS_UNTIL_ALL_IS_LIT) end();
            }
            case LOOKED_BACK -> {
                if (ticksSinceEnding == LIT_BEHIND_THE_BLACK) {
                    lights.allComeBack();
                    calmDown();
                }
                if (ticksSinceEnding < OwnBack.SEEN_TICKS + OwnBack.BLACK_TICKS + SECOND) return;
                player.getData(ModAttachments.FOLLOWED).keepsQuietUntil = level.getGameTime() + KEEPS_QUIET_TICKS;
                end();
            }
        }
    }

    private void praise() {
        var advancement = level.getServer().getAdvancements().get(Tsukumogami.id("after_you"));
        if (advancement == null) return;
        for (var criterion : advancement.value().criteria().keySet()) player.getAdvancements().award(advancement, criterion);
    }

    /** Somebody asks a spirit by its name what that was. */
    static void isAsked(ServerPlayer player, String text) {
        if (isRunning(player) || !player.hasData(ModAttachments.FOLLOWED)
                || player.level().getGameTime() >= player.getData(ModAttachments.FOLLOWED).keepsQuietUntil) return;
        var asked = text.toLowerCase(Locale.ROOT);
        var named = new ArrayList<Spirit>();
        for (var stack : FittingPlace.whoCouldWhisper(player)) SpiritItems.spiritOf(stack).filter(spirit -> asked.contains(spirit.name().toLowerCase(Locale.ROOT))).ifPresent(named::add);
        named.stream().findFirst().ifPresent(spirit -> Speech.linesFor(player, spirit.kind()).pick(LineUse.NOTHING_HAPPENED, spirit, RNG)
                .ifPresent(answer -> Speech.sayLater(player, spirit, answer, TICKS_TO_ANSWER)));
    }

    /** The living book has noticed something. It doesn't say what. */
    private static void sayInTheEvening(ServerPlayer player) {
        var since = player.getData(ModAttachments.BOOK_KNOWS_SINCE);
        if (since.isEmpty() || player.tickCount % SECOND != 0 || player.level().getGameTime() - since.get() < UNTIL_THE_EVENING
                || !Rituals.isNow(Ritual.TimeOfDay.EVENING, player.level())) return;
        var book = LivingBook.carriedBy(player).filter(stack -> !SpiritItems.isAsleep(stack)).flatMap(SpiritItems::spiritOf);
        if (book.filter(spirit -> spirit.kind() == SpiritKind.BOOK && Speech.sayLine(player, spirit, LineUse.BOOK_KNOWS, RNG)).isEmpty()) return;
        player.setData(ModAttachments.BOOK_KNOWS_SINCE, Optional.empty());
    }
}
