package io.github.halty323.tsukumogami.test;

import io.github.halty323.tsukumogami.Tsukumogami;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Registers every test that needs a running game. */
@EventBusSubscriber(modid = Tsukumogami.ID)
final class GameTests {
    private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

    static {
        SpiritItemTest.addTo(TESTS);
        ExpressionsTest.addTo(TESTS);
        MischiefTest.addTo(TESTS);
        MemoryTest.addTo(TESTS);
        PrankTest.addTo(TESTS);
        BenchTest.addTo(TESTS);
        SleepTest.addTo(TESTS);
        PowerTest.addTo(TESTS);
        ArgumentTest.addTo(TESTS);
        ShrineTest.addTo(TESTS);
        TransferShrineTest.addTo(TESTS);
        GrowthGameTest.addTo(TESTS);
        RitualGameTest.addTo(TESTS);
        NotesTest.addTo(TESTS);
        UpgradingMachineTest.addTo(TESTS);
        ToolUpgradeTest.addTo(TESTS);
        InstallingTest.addTo(TESTS);
        ArmorUpgradeTest.addTo(TESTS);
        PowerContextTest.addTo(TESTS);
        ToolTalentTest.addTo(TESTS);
        WeaponTalentTest.addTo(TESTS);
        ArmorTalentTest.addTo(TESTS);
        CallTest.addTo(TESTS);
        HabitTest.addTo(TESTS);
        LivingBookTest.addTo(TESTS);
        StepsTest.addTo(TESTS);
        RuinTest.addTo(TESTS);
        RelicSpotTest.addTo(TESTS);
        WarmHouseTest.addTo(TESTS);
        WritingTest.addTo(TESTS);
        BondsTest.addTo(TESTS);
        DuetGameTest.addTo(TESTS);
        BookMachineTest.addTo(TESTS);
        TataraTest.addTo(TESTS);
        SteelTest.addTo(TESTS);
        PounderTest.addTo(TESTS);
        PlaceTest.addTo(TESTS);
        EmaTest.addTo(TESTS);
        CraneTest.addTo(TESTS);
        MachinePrankTest.addTo(TESTS);
        PaperPeopleTest.addTo(TESTS);
        LanternUmbrellaTest.addTo(TESTS);
        LuteSandalsTest.addTo(TESTS);
        MirrorTest.addTo(TESTS);
        CopyTest.addTo(TESTS);
        ReflectionDuelTest.addTo(TESTS);
        FollowerGameTest.addTo(TESTS);
        KakuriyoGameTest.addTo(TESTS);
        CityGameTest.addTo(TESTS);
        TakenAwayGameTest.addTo(TESTS);
    }

    /** Most tests are over at once. Some wait until lava has flowed. */
    private static final int MOST_TICKS = 400;

    /** Which tests to run, for {@code -Pgametests=…}. */
    private static final String WANTED = System.getProperty("tsukumogami.gametests", ".*");

    private GameTests() {}

    @SubscribeEvent
    static void registerFunctions(RegisterEvent event) {
        TESTS.forEach((name, test) -> event.register(Registries.TEST_FUNCTION, id(name), () -> test));
    }

    @SubscribeEvent
    static void registerTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(id("default"));
        for (var name : TESTS.keySet()) {
            if (!name.matches(WANTED)) continue;
            var function = ResourceKey.create(Registries.TEST_FUNCTION, id(name));
            event.registerTest(id(name), new FunctionGameTestInstance(function,
                    new TestData<>(environment, Identifier.withDefaultNamespace("empty"), MOST_TICKS, 0, true)));
        }
    }

    private static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath(Tsukumogami.ID, name);
    }

    /** Runs a test with a player, who leaves again afterwards. */
    static Consumer<GameTestHelper> withPlayer(PlayerTest test) {
        return helper -> {
            @SuppressWarnings("removal")
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            try {
                player.getInventory().clearContent();
                player.setGameMode(GameType.SURVIVAL); // Creative players don't wear anything out.
                test.run(helper, player);
            } finally {
                helper.getLevel().getServer().getPlayerList().remove(player);
            }
            helper.succeed();
        };
    }

    interface PlayerTest {
        void run(GameTestHelper helper, ServerPlayer player);
    }
}
