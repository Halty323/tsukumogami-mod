package io.github.halty323.tsukumogami.client;

import com.mojang.serialization.MapCodec;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.client.city.HoodedRenderer;
import io.github.halty323.tsukumogami.client.city.RollingCupRenderer;
import io.github.halty323.tsukumogami.game.ModEntities;
import io.github.halty323.tsukumogami.game.gear.GearItems;
import io.github.halty323.tsukumogami.game.growth.GrowthItems;
import io.github.halty323.tsukumogami.game.kakuriyo.CityBlocks;
import io.github.halty323.tsukumogami.game.machine.MachineItems;
import io.github.halty323.tsukumogami.game.machine.Pounding;
import io.github.halty323.tsukumogami.game.ruin.RuinBlocks;
import io.github.halty323.tsukumogami.game.shrine.Shrines;
import io.github.halty323.tsukumogami.game.upgrade.UpgradeItems;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The part of the mod that only exists where the game is drawn. */
@Mod(value = Tsukumogami.ID, dist = Dist.CLIENT)
public final class TsukumogamiClient {
    private static final DeferredRegister<MapCodec<? extends SpriteSource>> SPRITE_SOURCES =
            DeferredRegister.create(ClientRegistries.SPRITE_SOURCE_TYPE, Tsukumogami.ID);
    private static final DeferredRegister<MapCodec<? extends ItemModel.Unbaked>> ITEM_MODELS =
            DeferredRegister.create(ClientRegistries.ITEM_MODEL_TYPE, Tsukumogami.ID);

    private static final DependentDeferredRegister.MenuScreen SCREENS = DependentDeferredRegister.createMenuScreens(Tsukumogami.ID);

    private static final DependentDeferredRegister.BlockEntityRenderers BLOCK_RENDERERS =
            DependentDeferredRegister.createBlockEntityRenderers(Tsukumogami.ID);

    private static final DependentDeferredRegister.EntityRenderers ENTITY_RENDERERS =
            DependentDeferredRegister.createEntityRenderers(Tsukumogami.ID);

    static {
        SPRITE_SOURCES.register("spirit_sheets", () -> SpiritSheets.CODEC);
        ITEM_MODELS.register("spirit", () -> SpiritModel.Unbaked.CODEC);
        BLOCK_RENDERERS.registerRenderer(Shrines.SMALL_SHRINE_ENTITY,
                context -> new SeatRenderer<>(context, SeatRenderer.State::new, SeatRenderer.ON_SHRINE));
        BLOCK_RENDERERS.registerRenderer(UpgradeItems.UPGRADING_CORE_ENTITY, CoreRenderer::new);
        BLOCK_RENDERERS.registerRenderer(GrowthItems.TOFU_ENTITY, TofuRenderer::new);
        BLOCK_RENDERERS.registerRenderer(RuinBlocks.RELIC_SPOT_ENTITY, RelicSpotRenderer::new);
        BLOCK_RENDERERS.registerRenderer(MachineItems.TATARA_ENTITY, TataraRenderer::new);
        BLOCK_RENDERERS.registerRenderer(MachineItems.MORTAR_ENTITY, PounderRenderer::new);
        BLOCK_RENDERERS.registerRenderer(MachineItems.YORISHIRO_ENTITY, RopeRenderer::new);
        BLOCK_RENDERERS.registerRenderer(MachineItems.EMA_ENTITY, EmaRenderer::new);
        BLOCK_RENDERERS.registerRenderer(CityBlocks.ROLLING_CUP_ENTITY, RollingCupRenderer::new);
        ENTITY_RENDERERS.registerRenderer(ModEntities.CITY_SEAT, NoopRenderer::new);
        ENTITY_RENDERERS.registerRenderer(ModEntities.HOODED_ONE, HoodedRenderer::new);
        ENTITY_RENDERERS.registerRenderer(ModEntities.APPARITION, ApparitionRenderer::new);
        ENTITY_RENDERERS.registerRenderer(ModEntities.BROOM_RIDE, ApparitionRenderer::new);
        ENTITY_RENDERERS.registerRenderer(ModEntities.RUNAWAY, RunawayRenderer::new);
        ENTITY_RENDERERS.registerRenderer(ModEntities.CURSED_REFLECTION, ReflectionRenderer::new);
        SCREENS.registerScreen(GearItems.BENCH_MENU, CraftsmansBenchScreen::new);
        SCREENS.registerScreen(MachineItems.TATARA_MENU, TataraScreen::new);
        SCREENS.registerScreen(MachineItems.MORTAR_MENU, PounderScreen::new);
        SCREENS.registerScreen(MachineItems.EMA_MENU, EmaScreen::new);
        SCREENS.registerScreen(MachineItems.YORISHIRO_MENU, YorishiroScreen::new);
    }

    public TsukumogamiClient(IEventBus modBus) {
        SPRITE_SOURCES.register(modBus);
        ITEM_MODELS.register(modBus);
        SCREENS.register(modBus);
        BLOCK_RENDERERS.register(modBus);
        ENTITY_RENDERERS.register(modBus);
        NeoForge.EVENT_BUS.addListener(RecipesReceivedEvent.class, event -> Pounding.receive(event.getRecipeMap()));
        modBus.addListener(FMLClientSetupEvent.class, event -> {
            if (ModList.get().isLoaded(EntityCullingSupport.ID)) event.enqueueWork(EntityCullingSupport::register);
        });
    }
}
