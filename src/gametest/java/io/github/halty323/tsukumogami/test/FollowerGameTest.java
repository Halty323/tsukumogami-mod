package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.GameTests.withPlayer;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Expression;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Memory;
import io.github.halty323.tsukumogami.core.MemoryType;
import io.github.halty323.tsukumogami.core.MischiefKind;
import io.github.halty323.tsukumogami.core.MischiefState;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.Mischief;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.prank.Pranks;
import io.github.halty323.tsukumogami.game.terror.FittingPlace.Missing;
import io.github.halty323.tsukumogami.game.terror.FollowerScene;
import io.github.halty323.tsukumogami.game.terror.Terror;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Somebody walks behind the player. How the steps go is tested in {@code FollowerTest}. */
final class FollowerGameTest {
    private static final int SECOND = 20;
    private static final float NORTH = 180;
    private static final long NIGHT = 18_000;
    private static final int LENGTH = 32;
    private static final int WIDTH = 4;
    private static final double SPEED = 0.15;

    private FollowerGameTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("follower_changes_no_block", atNight(FollowerGameTest::changesNoBlock));
        tests.put("follower_lights_come_back", atNight(FollowerGameTest::lightsComeBack));
        tests.put("follower_ends_when_disturbed", atNight(FollowerGameTest::endsWhenDisturbed));
        tests.put("follower_shows_what_somebody_has_built", atNight(FollowerGameTest::showsWhatSomebodyHasBuilt));
        tests.put("follower_waits_for_a_fitting_place", atNight(FollowerGameTest::waitsForAFittingPlace));
        tests.put("follower_forgets_after_an_hour", atNight(FollowerGameTest::forgetsAfterAnHour));
        tests.put("follower_never_starts_near_monsters", atNight(FollowerGameTest::neverStartsNearMonsters));
        tests.put("follower_only_one_player_gets_it", atNight(FollowerGameTest::onlyOnePlayerGetsIt));
        tests.put("follower_nobody_else_talks", atNight(FollowerGameTest::nobodyElseTalks));
        tests.put("follower_the_oldest_whispers", atNight(FollowerGameTest::theOldestWhispers));
        tests.put("follower_mood_rises_after_stepping_aside", atNight(FollowerGameTest::moodRisesAfterSteppingAside));
        tests.put("follower_costs_nothing", atNight(FollowerGameTest::costsNothing));
        tests.put("follower_switch_is_respected", atNight(FollowerGameTest::switchIsRespected));
        tests.put("follower_stare_still_happens", atNight(FollowerGameTest::stareStillHappens));
        tests.put("follower_looking_back_ends_it", atNight(FollowerGameTest::lookingBackEndsIt));
        tests.put("follower_is_seen_by_the_camera", atNight(FollowerGameTest::theGameSeesItFirst));
        tests.put("follower_nobody_wants_to_talk_about_it", atNight(FollowerGameTest::nobodyWantsToTalkAboutIt));
    }

    /** A wide way with a light every five blocks, high up in the air, where nobody else is. */
    private static final class Walk {
        final GameTestHelper helper;
        final ServerPlayer player;
        final ServerLevel level;
        final BlockPos middle;
        final Map<BlockPos, BlockState> built = new HashMap<>();
        double x = 0.5;
        double z = LENGTH - 2;
        float view = NORTH;

        Walk(GameTestHelper helper, ServerPlayer player) {
            this.helper = helper;
            this.player = player;
            level = helper.getLevel();
            middle = helper.absolutePos(new BlockPos(0, 100, 0));
            ChunkPos.rangeClosed(ChunkPos.containing(middle), 3).forEach(chunk -> level.getChunk(chunk.x(), chunk.z()));
            var lights = List.of(Blocks.TORCH.defaultBlockState(), Blocks.LANTERN.defaultBlockState(),
                    Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.LIT, true), Blocks.SOUL_TORCH.defaultBlockState());
            for (int z = -LENGTH; z <= LENGTH; z++) {
                for (int x = -WIDTH; x <= WIDTH; x++) build(x, -1, z, Blocks.STONE.defaultBlockState());
                if (z % 5 == 0) build(-2, 0, z, lights.get(Math.floorMod(z / 5, lights.size())));
            }
            player.getInventory().setItem(0, Stage.talented(BodyType.PICKAXE,
                    SpiritKind.LANTERN, 0));
            player.setData(ModAttachments.MISCHIEF, new MischiefState(90_000, 90_000, 90_000, 90_000));
        }

        private void build(int x, int y, int z, BlockState state) {
            var pos = middle.offset(x, y, z);
            level.setBlock(pos, state, 2 | 16);
            built.put(pos, state);
        }

        void clear() {
            for (var pos : built.keySet()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16 | 32);
            level.getEntitiesOfClass(Mob.class, new AABB(middle).inflate(LENGTH + 30)).forEach(Mob::discard);
        }

        Vec3 place() {
            return Vec3.atLowerCornerOf(middle).add(x, 0, z);
        }

        void tick() {
            ((ServerLevelData) level.getLevelData()).setGameTime(level.getGameTime() + 1);
            stand(player, place());
        }

        private void stand(ServerPlayer who, Vec3 at) {
            who.setPos(at);
            who.setOnGround(true);
            who.setYRot(view);
            who.setYHeadRot(view);
            who.doTick();
            who.setPos(at);
            who.setOnGround(true);
        }

        Walk stand(int ticks) {
            for (int i = 0; i < ticks; i++) tick();
            return this;
        }

        Walk north(int ticks) {
            for (int i = 0; i < ticks; i++) {
                z -= SPEED;
                tick();
            }
            return this;
        }

        /** Far enough, so that it can begin. */
        Walk begin() {
            north(100);
            helper.assertValueEqual(FollowerScene.start(player), Optional.empty(), "what is missing");
            return this;
        }

        Walk stepAside() {
            for (int i = 0; i < 9; i++) {
                x += 0.2;
                tick();
            }
            return this;
        }

        <T extends Packet<?>> List<T> received(Class<T> type) {
            return received(player, type);
        }

        <T extends Packet<?>> List<T> received(ServerPlayer who, Class<T> type) {
            var channel = (EmbeddedChannel) who.connection.getConnection().channel();
            return channel.outboundMessages().stream().filter(type::isInstance).map(type::cast).toList();
        }

        /** Where the player sees something else than what is there. */
        List<BlockPos> wrong() {
            var seen = new HashMap<BlockPos, BlockState>();
            for (var update : received(ClientboundBlockUpdatePacket.class)) seen.put(update.getPos(), update.getBlockState());
            return seen.entrySet().stream().filter(entry -> level.getBlockState(entry.getKey()) != entry.getValue()).map(Map.Entry::getKey).toList();
        }

        List<String> chat() {
            var lines = new ArrayList<String>();
            for (var message : received(ClientboundSystemChatPacket.class)) if (!message.overlay()) lines.add(message.content().getString());
            return lines;
        }

        List<ClientboundSoundPacket> steps(ServerPlayer who) {
            return received(who, ClientboundSoundPacket.class).stream()
                    .filter(sound -> sound.getSound().value().location().getPath().equals("block.stone.step")).toList();
        }

        List<String> lines(LineUse use) {
            var found = new ArrayList<String>();
            for (var stack : SpiritItems.carriedBy(player)) {
                var spirit = spirit(stack);
                found.addAll(Speech.linesFor(player, spirit.kind()).all(use, spirit));
            }
            return found;
        }

        boolean hasHeard(LineUse use) {
            return chat().stream().anyMatch(said -> lines(use).stream().anyMatch(said::endsWith));
        }

        void isOver(String how) {
            helper.assertFalse(FollowerScene.isRunning(player), "it goes on after: " + how);
            helper.assertValueEqual(wrong(), List.of(), "lights that are still out after: " + how);
            helper.assertTrue(SpiritItems.carriedBy(player).stream().noneMatch(stack -> stack.has(ModComponents.EXPRESSION.get())), "somebody is still scared after: " + how);
        }
    }

    private static Spirit spirit(ItemStack stack) {
        return SpiritItems.spiritOf(stack).orElseThrow();
    }

    private static Consumer<GameTestHelper> atNight(Consumer<Walk> test) {
        return withPlayer((helper, player) -> {
            var level = helper.getLevel();
            var clock = level.dimensionType().defaultClock().orElseThrow();
            long gameTime = level.getGameTime();
            long before = level.getDefaultClockTime();
            player.setGameMode(GameType.SURVIVAL);
            player.connection.markClientLoaded();
            player.getFoodData().setFoodLevel(10); // Nobody heals in between.
            var walk = new Walk(helper, player);
            try {
                level.clockManager().setTotalTicks(clock, NIGHT);
                level.environmentAttributes().invalidateTickCache();
                level.updateSkyBrightness();
                test.accept(walk);
            } finally {
                FollowerScene.stop(player);
                walk.clear();
                level.clockManager().setTotalTicks(clock, before);
                level.environmentAttributes().invalidateTickCache();
                level.updateSkyBrightness();
                ((ServerLevelData) level.getLevelData()).setGameTime(gameTime);
            }
        });
    }

    // What it looks like

    private static void changesNoBlock(Walk walk) {
        walk.begin().north(8 * SECOND);
        walk.helper.assertTrue(walk.wrong().size() >= 3, "only " + walk.wrong().size() + " lights are out");
        walk.helper.assertValueEqual(walk.wrong().size(), FollowerScene.lightsOut(walk.player).size(), "lights that are out");
        for (var pos : walk.wrong()) walk.helper.assertTrue(pos.getZ() > walk.player.getZ() - 1.1, (pos.getZ() - walk.player.getZ()) + " blocks from the player");
        walk.built.forEach((pos, state) -> walk.helper.assertValueEqual(walk.level.getBlockState(pos), state, "block at " + pos));
    }

    private static void lightsComeBack(Walk walk) {
        walk.begin().north(6 * SECOND).stepAside().stand(20 * SECOND);
        walk.isOver("stepping aside");
        walk.x = 0.5;
        walk.z = LENGTH - 2;
        walk.begin().stand(60 * SECOND);
        walk.isOver("walking on");
        walk.z = LENGTH - 2;
        walk.begin().north(7 * SECOND).view += 180;
        walk.stand(6 * SECOND);
        walk.isOver("looking back");
    }

    private static void endsWhenDisturbed(Walk walk) {
        var player = walk.player;
        var disturbances = new LinkedHashMap<String, Runnable>();
        disturbances.put("a hit", () -> player.setData(ModAttachments.LAST_HURT, walk.level.getGameTime()));
        disturbances.put("a monster", () -> {
            var zombie = walk.helper.spawn(EntityTypes.ZOMBIE, new BlockPos(0, 100, 0));
            zombie.setNoAi(true);
            zombie.setPos(walk.place().add(3, 0, -5));
        });
        disturbances.put("water", () -> {
            for (int side = 0; side < 2; side++) walk.level.setBlock(BlockPos.containing(walk.place()).above(side), Blocks.WATER.defaultBlockState(), 2 | 16);
        });
        disturbances.put("a ritual", () -> player.setData(ModAttachments.RITUAL_PROGRESS, Map.of(UUID.randomUUID(), 1)));
        disturbances.put("creative mode", () -> player.setGameMode(GameType.CREATIVE));
        disturbances.put("spectator mode", () -> player.setGameMode(GameType.SPECTATOR));
        disturbances.put("a teleport", () -> walk.z -= 12);
        disturbances.put("leaving", () -> NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(player)));
        disturbances.put("death", () -> {
            player.setHealth(0);
            player.die(player.damageSources().generic());
            player.setHealth(20);
        });
        disturbances.forEach((name, happens) -> {
            walk.x = 0.5;
            walk.z = LENGTH - 2;
            walk.begin().stand(5 * SECOND);
            walk.helper.assertTrue(walk.wrong().size() >= 3, "nothing went out before: " + name);
            happens.run();
            walk.stand(6);
            walk.isOver(name);
            player.setGameMode(GameType.SURVIVAL);
            player.setData(ModAttachments.LAST_HURT, -1_000_000L);
            player.removeData(ModAttachments.RITUAL_PROGRESS);
            walk.level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(40)).forEach(Mob::discard);
            for (int side = 0; side < 2; side++) walk.level.setBlock(BlockPos.containing(walk.place()).above(side), Blocks.AIR.defaultBlockState(), 2 | 16);
        });
    }

    private static void showsWhatSomebodyHasBuilt(Walk walk) {
        walk.begin().stand(5 * SECOND);
        var dark = FollowerScene.lightsOut(walk.player).getFirst();
        walk.level.setBlock(dark, Blocks.GLASS.defaultBlockState(), Block.UPDATE_ALL);
        walk.stand(60 * SECOND);
        walk.isOver("walking on");
        var last = walk.received(ClientboundBlockUpdatePacket.class).stream().filter(update -> update.getPos().equals(dark)).toList().getLast();
        walk.helper.assertTrue(last.getBlockState().is(Blocks.GLASS), "the player sees " + last.getBlockState());
        walk.level.setBlock(dark, walk.built.get(dark), 2 | 16);
    }

    // When it happens

    private static void strike(Walk walk) {
        walk.player.setData(ModAttachments.WAITING_TERROR, Optional.of(new Terror.Waiting(Terror.Kind.FOLLOWER, 72_000)));
    }

    private static void waitsForAFittingPlace(Walk walk) {
        var player = walk.player;
        strike(walk);
        player.setKnownMovement(new Vec3(0, 0, -SPEED));
        walk.north(40);
        walk.helper.assertFalse(FollowerScene.isRunning(player), "started after a few steps");
        walk.helper.assertValueEqual(FollowerScene.start(player), Optional.of(Missing.TOO_SHORT_A_WALK), "what is missing");
        player.setHealth(5);
        walk.north(60);
        walk.helper.assertFalse(FollowerScene.isRunning(player), "started in danger");
        player.setHealth(20);
        player.setKnownMovement(Vec3.ZERO);
        walk.stand(SECOND);
        walk.helper.assertFalse(FollowerScene.isRunning(player), "started while the player stands still");
        player.setKnownMovement(new Vec3(0, 0, -SPEED));
        walk.north(SECOND);
        walk.helper.assertTrue(FollowerScene.isRunning(player), "didn't start: " + FollowerScene.start(player));
        walk.helper.assertValueEqual(player.getData(ModAttachments.WAITING_TERROR), Optional.empty(), "what still waits");
    }

    private static void forgetsAfterAnHour(Walk walk) {
        var player = walk.player;
        player.setData(ModAttachments.WAITING_TERROR, Optional.of(new Terror.Waiting(Terror.Kind.FOLLOWER, 30)));
        player.setHealth(5);
        walk.stand(25);
        walk.helper.assertTrue(player.getData(ModAttachments.WAITING_TERROR).isPresent(), "forgotten too early");
        walk.stand(5);
        walk.helper.assertValueEqual(player.getData(ModAttachments.WAITING_TERROR), Optional.empty(), "what still waits");
    }

    private static void neverStartsNearMonsters(Walk walk) {
        walk.north(100);
        var zombie = walk.helper.spawn(EntityTypes.ZOMBIE, new BlockPos(0, 100, 0));
        zombie.setNoAi(true);
        zombie.setPos(walk.place().add(0, 0, -20));
        walk.helper.assertValueEqual(FollowerScene.start(walk.player), Optional.of(Missing.MONSTERS), "what is missing");
        zombie.discard();
        walk.level.clockManager().setTotalTicks(walk.level.dimensionType().defaultClock().orElseThrow(), 6_000);
        walk.level.environmentAttributes().invalidateTickCache();
        walk.level.updateSkyBrightness();
        // How dark it is under a roof is only known after the light engine has had its time, so here it's the open sky.
        walk.helper.assertValueEqual(FollowerScene.start(walk.player), Optional.of(Missing.TOO_BRIGHT), "what is missing at noon");
    }

    private static void switchIsRespected(Walk walk) {
        var player = walk.player;
        ServerConfig.followerSwitch().set(false);
        try {
            walk.north(100);
            walk.helper.assertValueEqual(FollowerScene.start(player), Optional.of(Missing.SWITCHED_OFF), "what is missing");
            for (int seed = 0; seed < 50; seed++) {
                Terror.strike(player, 1, new Random(seed));
                walk.helper.assertValueEqual(player.getData(ModAttachments.WAITING_TERROR), Optional.empty(), "with one spirit");
                Terror.strike(player, 2, new Random(seed));
                walk.helper.assertValueEqual(player.getData(ModAttachments.WAITING_TERROR).orElseThrow().kind(), Terror.Kind.STARE, "with two");
                player.setData(ModAttachments.WAITING_TERROR, Optional.empty());
            }
        } finally {
            ServerConfig.followerSwitch().set(true);
        }
    }

    private static void stareStillHappens(Walk walk) {
        var player = walk.player;
        int stares = 0;
        for (int seed = 0; seed < 600; seed++) {
            Terror.strike(player, 2, new Random(seed * 7919L));
            if (player.getData(ModAttachments.WAITING_TERROR).orElseThrow().kind() == Terror.Kind.STARE) stares++;
            Terror.strike(player, 1, new Random(seed));
            walk.helper.assertValueEqual(player.getData(ModAttachments.WAITING_TERROR).orElseThrow().kind(), Terror.Kind.FOLLOWER, "with one spirit");
        }
        walk.helper.assertTrue(stares > 140 && stares < 260, stares + " of 600 are a stare");
        player.setData(ModAttachments.WAITING_TERROR, Optional.of(new Terror.Waiting(Terror.Kind.STARE, 100)));
        walk.stand(20);
        walk.helper.assertTrue(player.getData(ModAttachments.WAITING_TERROR).isPresent(), "one spirit stared alone");
        player.getInventory().setItem(1, SpiritItemTest.lantern());
        walk.stand(20);
        walk.helper.assertValueEqual(player.getData(ModAttachments.WAITING_TERROR), Optional.empty(), "what still waits");
        walk.helper.assertValueEqual(player.getInventory().getItem(1).get(ModComponents.EXPRESSION.get()).type(), Expression.Type.UNCANNY, "face");
    }

    // Who notices it

    private static void onlyOnePlayerGetsIt(Walk walk) {
        @SuppressWarnings("removal")
        ServerPlayer friend = walk.helper.makeMockServerPlayerInLevel();
        try {
            friend.setGameMode(GameType.SURVIVAL);
            friend.getInventory().setItem(0, SpiritItemTest.lantern());
            friend.setPos(walk.place());
            walk.begin();
            for (int i = 0; i < 8 * SECOND; i++) {
                walk.north(1);
                walk.stand(friend, walk.place().add(1, 0, 0));
            }
            walk.helper.assertFalse(walk.steps(walk.player).isEmpty(), "the player hears nothing");
            walk.helper.assertValueEqual(walk.steps(friend), List.of(), "what the friend hears");
            walk.helper.assertFalse(FollowerScene.isRunning(friend), "it follows the friend, too");
            walk.helper.assertTrue(walk.received(friend, ClientboundBlockUpdatePacket.class).stream()
                    .allMatch(update -> update.getBlockState() == walk.level.getBlockState(update.getPos())), "the friend sees it");
            walk.helper.assertFalse(friend.getInventory().getItem(0).has(ModComponents.EXPRESSION.get()), "the friend's spirit is scared");
        } finally {
            walk.level.getServer().getPlayerList().remove(friend);
        }
    }

    private static void nobodyElseTalks(Walk walk) {
        var player = walk.player;
        player.getInventory().setItem(1, SpiritItemTest.lantern());
        var spirit = spirit(player.getInventory().getItem(1));
        walk.north(100);
        Speech.sayLater(player, spirit, "from before", 10);
        player.setData(ModAttachments.MISCHIEF, new MischiefState(20, 20, 20, 20));
        walk.helper.assertValueEqual(FollowerScene.start(player), Optional.empty(), "what is missing");
        walk.helper.assertTrue(Pranks.isBadMoment(player), "other things could be announced");
        for (var kind : MischiefKind.values()) walk.helper.assertFalse(Mischief.run(player, kind, new Random(1)), kind + " while it runs");
        walk.north(2 * SECOND);
        Speech.say(player, spirit, "in the middle");
        walk.stand(3 * SECOND - 10);
        walk.helper.assertValueEqual(player.getData(ModAttachments.MISCHIEF), new MischiefState(20, 20, 20, 20), "timers");
        var said = walk.chat();
        walk.helper.assertTrue(said.stream().noneMatch(line -> line.startsWith("<")), "somebody talks: " + said);
        FollowerScene.stop(player);
        walk.stand(1);
        walk.helper.assertTrue(walk.chat().stream().anyMatch(line -> line.endsWith("in the middle")), "it was forgotten: " + walk.chat());
        walk.helper.assertTrue(walk.chat().stream().noneMatch(line -> line.endsWith("from before")), "it's said much too late");
    }

    private static void theOldestWhispers(Walk walk) {
        var player = walk.player;
        var type = MemoryType.LONG_TRIP;
        for (int slot = 1; slot < 4; slot++) {
            var stack = SpiritItemTest.lantern();
            int age = slot;
            SpiritItems.update(stack, one -> one.withName("Spirit" + age)
                    .remember(new Memory(type, "", age == 2 ? 5 : 1_000 + age))
                    .remember(new Memory(type, "", 3_000 - age)));
            player.getInventory().setItem(slot, stack);
        }
        walk.begin().stand(16 * SECOND);
        var whispers = walk.chat().stream().filter(line -> line.contains("whispers to you")).toList();
        walk.helper.assertValueEqual(whispers.size(), 2, "whispers " + whispers);
        walk.helper.assertTrue(whispers.stream().allMatch(line -> line.contains("Spirit2")), "whispers: " + whispers);
        walk.helper.assertTrue(walk.hasHeard(LineUse.DONT_TURN) && walk.hasHeard(LineUse.LET_IT_PASS), "whispers: " + whispers);
        for (var stack : SpiritItems.carriedBy(player)) {
            walk.helper.assertValueEqual(stack.get(ModComponents.EXPRESSION.get()).type(), Expression.Type.SCARED, "face");
        }
    }

    // How it ends

    private static int mood(ServerPlayer player) {
        return spirit(player.getInventory().getItem(0)).mood();
    }

    private static boolean hasAdvancement(ServerPlayer player) {
        var advancement = player.level().getServer().getAdvancements().get(Tsukumogami.id("after_you"));
        return player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    private static void moodRisesAfterSteppingAside(Walk walk) {
        walk.begin().north(6 * SECOND);
        int before = mood(walk.player);
        walk.stepAside().stand(2 * SECOND);
        for (int i = 0; i < 20 * SECOND && mood(walk.player) == before; i++) walk.tick();
        walk.helper.assertValueEqual(mood(walk.player), before + 10, "mood");
        walk.helper.assertValueEqual(walk.wrong(), List.of(), "lights that are still out");
        walk.stand(9 * SECOND);
        walk.helper.assertFalse(walk.hasHeard(LineUse.IT_PASSED) || hasAdvancement(walk.player), "it isn't quiet");
        walk.stand(2 * SECOND);
        walk.helper.assertTrue(hasAdvancement(walk.player), "no advancement");
        walk.helper.assertTrue(walk.hasHeard(LineUse.IT_PASSED), "it says nothing: " + walk.chat());
    }

    private static void costsNothing(Walk walk) {
        var player = walk.player;
        player.giveExperiencePoints(50);
        for (boolean looksBack : List.of(false, true)) {
            walk.z = LENGTH - 2;
            walk.view = NORTH;
            walk.begin();
            int mood = mood(player);
            float health = player.getHealth();
            int experience = player.totalExperience;
            int damage = player.getInventory().getItem(0).getDamageValue();
            walk.stand(8 * SECOND);
            if (looksBack) walk.view += 180;
            walk.stand(50 * SECOND);
            walk.isOver(looksBack ? "looking back" : "walking on");
            // A minute on the way makes every spirit a little happier.
            walk.helper.assertTrue(mood(player) - mood >= 0 && mood(player) - mood <= 1, "mood changed by " + (mood(player) - mood));
            walk.helper.assertValueEqual(player.getHealth(), health, "health");
            walk.helper.assertValueEqual(player.totalExperience, experience, "experience");
            walk.helper.assertValueEqual(player.getInventory().getItem(0).getDamageValue(), damage, "damage of the pickaxe");
            walk.helper.assertFalse(hasAdvancement(player), "an advancement for " + (looksBack ? "looking back" : "walking on"));
        }
        walk.helper.assertFalse(walk.hasHeard(LineUse.IT_PASSED), "somebody is relieved");
    }

    private static void lookingBackEndsIt(Walk walk) {
        walk.begin().north(8 * SECOND);
        int steps = walk.steps(walk.player).size();
        walk.view += 180;
        walk.stand(12);
        walk.helper.assertTrue(FollowerScene.isRunning(walk.player), "it's over at once");
        walk.stand(10);
        walk.helper.assertFalse(walk.wrong().isEmpty(), "the lights are on before it's black");
        walk.stand(2 * SECOND);
        walk.helper.assertValueEqual(walk.wrong(), List.of(), "lights that are still out");
        walk.stand(2 * SECOND);
        walk.isOver("looking back");
        walk.helper.assertTrue(walk.steps(walk.player).size() <= steps + 2, "it walks on");
    }

    /** Their game says so as soon as it's on the screen, also when only the camera looks back. */
    private static void theGameSeesItFirst(Walk walk) {
        walk.begin().stand(3 * SECOND);
        FollowerScene.isSeen(walk.player);
        walk.stand(2 * SECOND);
        walk.helper.assertTrue(FollowerScene.isRunning(walk.player), "it's over before anybody was there");
        walk.north(6 * SECOND);
        int steps = walk.steps(walk.player).size();
        walk.helper.assertTrue(steps > 0, "nobody walks behind the player");
        FollowerScene.isSeen(walk.player);
        walk.north(5 * SECOND);
        walk.isOver("a camera that looks back");
        walk.helper.assertValueEqual(walk.steps(walk.player).size(), steps, "steps");
    }

    private static void nobodyWantsToTalkAboutIt(Walk walk) {
        var player = walk.player;
        var name = spirit(player.getInventory().getItem(0)).name();
        walk.begin().stand(8 * SECOND).view += 180;
        walk.stand(5 * SECOND);
        walk.isOver("looking back");
        walk.stand(5 * SECOND);
        walk.helper.assertFalse(walk.hasHeard(LineUse.NOTHING_HAPPENED), "it talks about it without a question");
        NeoForge.EVENT_BUS.post(new ServerChatEvent(player, "What was that?", Component.literal("What was that?")));
        walk.stand(2 * SECOND);
        walk.helper.assertFalse(walk.hasHeard(LineUse.NOTHING_HAPPENED), "nobody was asked");
        var question = name.toUpperCase(Locale.ROOT) + ", what was that?";
        NeoForge.EVENT_BUS.post(new ServerChatEvent(player, question, Component.literal(question)));
        walk.stand(2 * SECOND);
        walk.helper.assertTrue(walk.hasHeard(LineUse.NOTHING_HAPPENED), "no answer: " + walk.chat());
    }
}
