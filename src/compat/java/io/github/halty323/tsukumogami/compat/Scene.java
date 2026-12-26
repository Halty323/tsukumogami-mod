package io.github.halty323.tsukumogami.compat;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import io.github.halty323.tsukumogami.core.Powers;
import io.github.halty323.tsukumogami.game.shrine.SeatBlockEntity;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.slf4j.Logger;

/**
 * Runs the scene file named by {@code -Dtsukumogami.scene=<file>}, one line after the other, in a new flat world. When there's
 * already a world called "compat", it opens that one.
 */
@Mod(value = "tsukumogami_compat", dist = Dist.CLIENT)
@EventBusSubscriber(modid = "tsukumogami_compat", value = Dist.CLIENT)
public final class Scene {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String WORLD = "compat";

    private static final ArrayDeque<String> STEPS = new ArrayDeque<>();
    private static boolean started;
    private static boolean opened;
    private static boolean following;
    private static int linesRead;
    private static int waiting;
    /** With a slow shader pack, ten ticks can pass between two frames. */
    private static final int FRAMES_PER_WAIT = 6;
    private static int framesToWait;

    private static final Map<BlockPos, Boolean> GIZMOS = new HashMap<>();

    private static final Map<String, Integer> LATER = new LinkedHashMap<>();
    private static float turningBy;
    private static int ticksToTurn;

    private static String film;
    private static int framesOfFilm;

    private static String timing;
    private static long timingUntil;
    private static long lastFrame;
    private static final List<Long> FRAMES = new ArrayList<>();

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) throws IOException {
        var minecraft = Minecraft.getInstance();
        var file = System.getProperty("tsukumogami.scene");
        if (file == null) return;
        if (!started) {
            if (!(minecraft.gui.screen() instanceof TitleScreen)) return;
            started = true;
            readOn(Path.of(file));
            LOG.info("SCENE backend {}", RenderSystem.getBackendDescription());
            // join <address>. The steps that need the server's own code don't work then.
            if (STEPS.getFirst().startsWith("join ")) join(minecraft, STEPS.remove().substring("join ".length()));
            else if (minecraft.getLevelSource().levelExists(WORLD)) minecraft.createWorldOpenFlows().openWorld(WORLD, () -> {});
            else createWorld(minecraft);
            waiting = 40;
            return;
        }
        if (!opened && minecraft.gui.screen() instanceof BackupConfirmScreen) {
            // Flat worlds count as experimental. This is the button for "I know what I'm doing!".
            xdotool("key", "Tab", "Tab", "Return");
            opened = true;
        }
        if (minecraft.player == null || timing != null) return;
        minecraft.gui.toastManager().clear();
        GIZMOS.forEach((pos, onTop) -> {
            var box = Gizmos.cuboid(pos, GizmoStyle.strokeAndFill(0xFF00FF00, 2, 0x8000FF00));
            if (onTop) box.setAlwaysOnTop();
        });
        for (var line : List.copyOf(LATER.keySet())) {
            if (LATER.merge(line, -1, Integer::sum) > 0) continue;
            LATER.remove(line);
            run(minecraft, line);
        }
        if (ticksToTurn > 0) {
            ticksToTurn--;
            minecraft.player.setYRot(minecraft.player.getYRot() + turningBy);
        }
        if (framesOfFilm > 0) {
            grab(minecraft, "%s-%03d".formatted(film, --framesOfFilm));
            if (framesOfFilm > 0) return;
        }
        if (waiting > 0) {
            waiting--;
            if (waiting == 0 && framesToWait > 0) waiting = 1;
            return;
        }
        if (following && STEPS.isEmpty()) readOn(Path.of(file));
        while (waiting == 0 && timing == null && !STEPS.isEmpty()) run(minecraft, STEPS.remove());
    }

    private static void readOn(Path file) throws IOException {
        var lines = Files.readAllLines(file);
        for (var line : lines.subList(linesRead, lines.size())) {
            if (!line.isBlank() && !line.startsWith("#")) STEPS.add(line.strip());
        }
        linesRead = lines.size();
    }

    private static void join(Minecraft minecraft, String address) {
        ConnectScreen.startConnecting(minecraft.gui.screen(), minecraft, ServerAddress.parseString(address),
                new ServerData("compat", address, ServerData.Type.OTHER), true, null);
    }

    private static void createWorld(Minecraft minecraft) {
        var settings = new LevelSettings(WORLD, GameType.CREATIVE,
                new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false), true, WorldDataConfiguration.DEFAULT);
        minecraft.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(1, false, false),
                WorldPresets::createTestWorldDimensions, minecraft.gui.screen());
    }

    private static void run(Minecraft minecraft, String line) {
        LOG.info("SCENE {}", line);
        var words = Arrays.asList(line.split("\\s+"));
        var rest = line.substring(words.getFirst().length()).strip();
        switch (words.getFirst()) {
            case "join" -> {
                minecraft.disconnect(new TitleScreen(), false);
                join(minecraft, rest);
                waiting = 40;
            }
            case "wait" -> {
                waiting = Integer.parseInt(rest);
                framesToWait = FRAMES_PER_WAIT;
            }
            case "server" -> onServer(minecraft, (level, player) -> level.getServer().getCommands()
                    .performPrefixedCommand(level.getServer().createCommandSourceStack(level), rest));
            case "player" -> minecraft.player.connection.sendCommand(rest);
            case "gametime" -> onServer(minecraft, (level, player) -> {
                ((ServerLevelData) level.getLevelData()).setGameTime(Long.parseLong(rest));
                level.getServer().forceGameTimeSynchronization();
            });
            // item <where> <item>, see SceneItem
            case "item" -> onServer(minecraft, (level, player) ->
                    put(level, player, words.get(1).split("/"), SceneItem.read(words.subList(2, words.size()))));
            case "open" -> onServer(minecraft, (level, player) -> {
                var pos = pos(words.get(1));
                player.openMenu(level.getBlockState(pos).getMenuProvider(level, pos));
            });
            // Puts an item into the open screen.
            case "menu" -> onServer(minecraft, (level, player) -> player.containerMenu.getSlot(Integer.parseInt(words.get(1)))
                    .set(SceneItem.read(words.subList(2, words.size()))));
            // Both act on what the crosshair points at.
            case "attack" -> minecraft.gameMode.attack(minecraft.player, ((EntityHitResult) minecraft.hitResult).getEntity());
            case "use" -> minecraft.gameMode.useItemOn(minecraft.player, InteractionHand.MAIN_HAND, (BlockHitResult) minecraft.hitResult);
            // A box that Minecraft itself draws, to tell its problems from ours: gizmo <x,y,z> <top|normal>
            case "gizmo" -> GIZMOS.put(pos(words.get(1)), words.get(2).equals("top"));
            case "inventory" -> minecraft.gui.setScreen(new InventoryScreen(minecraft.player));
            case "close" -> {
                minecraft.player.closeContainer();
                waiting = 5;
            }
            case "mouse" -> xdotool("mousemove", words.get(1), words.get(2));
            // click [right]
            case "click" -> xdotool("click", rest.equals("right") ? "3" : "1");
            // gui <1 to 4>: the size of the interface
            case "gui" -> {
                minecraft.options.guiScale().set(Integer.parseInt(rest));
                minecraft.resizeGui();
            }
            case "hud" -> minecraft.gui.hud.toggle();
            case "camera" -> minecraft.options.setCameraType(switch (rest) {
                case "back" -> CameraType.THIRD_PERSON_BACK;
                case "front" -> CameraType.THIRD_PERSON_FRONT;
                default -> CameraType.FIRST_PERSON;
            });
            case "shot" -> {
                LOG.info("SCENE time {}", minecraft.level.getGameTime());
                grab(minecraft, rest);
                waiting = 2;
            }
            // film <name> <ticks>: one picture for each tick, numbered backwards. Slow the game down with "server tick rate 5".
            case "film" -> {
                film = words.get(1);
                framesOfFilm = Integer.parseInt(words.get(2));
                waiting = 1;
            }
            // later <ticks> <line>: runs that line then, also in the middle of a film
            case "later" -> LATER.put(rest.substring(words.get(1).length()).strip(), Integer.parseInt(words.get(1)));
            // turn <degrees> <ticks>: to the right, while the next lines go on
            case "turn" -> {
                ticksToTurn = Integer.parseInt(words.get(2));
                turningBy = Float.parseFloat(words.get(1)) / ticksToTurn;
            }
            // look <yaw> <pitch>
            case "look" -> {
                minecraft.player.setYRot(Float.parseFloat(words.get(1)));
                minecraft.player.setXRot(Float.parseFloat(words.get(2)));
            }
            // A key on the keyboard, such as "press n"
            case "press" -> xdotool("key", rest);
            case "hold" -> xdotool("keydown", rest);
            case "release" -> xdotool("keyup", rest);
            // frames <name> <seconds>
            case "frames" -> {
                timing = words.get(1);
                timingUntil = System.nanoTime() + Long.parseLong(words.get(2)) * 1_000_000_000L;
                lastFrame = 0;
                FRAMES.clear();
            }
            // Goes on with the lines that are added to the scene file while the game runs, to play by hand.
            case "follow" -> following = true;
            case "orescan" -> LOG.info("SCENE frames ore scan: median {} ms", scanTime(minecraft));
            case "quit" -> minecraft.stop();
            default -> throw new IllegalArgumentException(line);
        }
    }

    private static void grab(Minecraft minecraft, String name) {
        Screenshot.grab(minecraft.gameDirectory, name + ".png", minecraft.gameRenderer.mainRenderTarget(), 1, message -> {});
    }

    private static void xdotool(String... arguments) {
        var command = new ArrayList<>(List.of("xdotool"));
        command.addAll(List.of(arguments));
        try {
            new ProcessBuilder(command).start();
        } catch (IOException e) {
            LOG.error("SCENE failed", e);
        }
    }

    /** How long our mod takes to look for ores around the player, with the largest radius. */
    private static double scanTime(Minecraft minecraft) {
        try {
            var scan = Class.forName("io.github.halty323.tsukumogami.client.OreGlow")
                    .getDeclaredMethod("scan", Player.class, int.class);
            scan.setAccessible(true);
            var times = new long[400];
            for (int i = 0; i < times.length; i++) {
                long start = System.nanoTime();
                scan.invoke(null, minecraft.player, Powers.oreRadius(3));
                times[i] = System.nanoTime() - start;
            }
            Arrays.sort(times);
            return times[times.length / 2] / 1e6;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private interface ServerStep {
        void run(ServerLevel level, ServerPlayer player);
    }

    private static void onServer(Minecraft minecraft, ServerStep step) {
        var server = minecraft.getSingleplayerServer();
        var id = minecraft.player.getUUID();
        server.execute(() -> {
            try {
                step.run(server.overworld(), server.getPlayerList().getPlayer(id));
            } catch (RuntimeException e) {
                LOG.error("SCENE failed", e);
            }
        });
    }

    /** {@code player/<slot>}, {@code block/<x,y,z>/<slot>}, {@code drop/<x,y,z>} or {@code tag/<entity tag>/<equipment slot>}. */
    private static void put(ServerLevel level, ServerPlayer player, String[] where, ItemStack stack) {
        switch (where[0]) {
            case "player" -> player.getInventory().setItem(Integer.parseInt(where[1]), stack);
            case "worn" -> player.setItemSlot(EquipmentSlot.byName(where[1]), stack);
            case "block" -> {
                var entity = level.getBlockEntity(pos(where[1]));
                if (entity instanceof Container container) container.setItem(Integer.parseInt(where[2]), stack);
                else ((SeatBlockEntity) entity).setItem(stack);
            }
            case "drop" -> {
                var pos = pos(where[1]);
                var drop = new ItemEntity(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, stack, 0, 0, 0);
                drop.setNeverPickUp();
                level.addFreshEntity(drop);
            }
            case "tag" -> {
                for (var entity : level.getEntitiesOfClass(Entity.class,
                        new AABB(player.blockPosition()).inflate(200), e -> e.entityTags().contains(where[1]))) {
                    if (entity instanceof LivingEntity living) living.setItemSlot(EquipmentSlot.byName(where[2]), stack.copy());
                    else if (entity instanceof ItemFrame frame) frame.setItem(stack.copy());
                }
            }
            default -> throw new IllegalArgumentException(where[0]);
        }
    }

    private static BlockPos pos(String text) {
        var numbers = Arrays.stream(text.split(",")).mapToInt(Integer::parseInt).toArray();
        return new BlockPos(numbers[0], numbers[1], numbers[2]);
    }

    @SubscribeEvent
    static void onFrame(RenderFrameEvent.Pre event) {
        framesToWait--;
        if (timing == null) return;
        long now = System.nanoTime();
        if (lastFrame != 0) FRAMES.add(now - lastFrame);
        lastFrame = now;
        if (now < timingUntil) return;
        FRAMES.sort(null);
        LOG.info("SCENE frames {}: {} frames, median {} ms, 95th percentile {} ms", timing, FRAMES.size(),
                FRAMES.get(FRAMES.size() / 2) / 1e6, FRAMES.get(FRAMES.size() * 95 / 100) / 1e6);
        timing = null;
    }
}
