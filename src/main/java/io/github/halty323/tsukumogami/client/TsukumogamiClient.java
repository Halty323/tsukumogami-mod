package io.github.halty323.tsukumogami.client;

import com.mojang.serialization.MapCodec;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.gear.GearItems;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The part of the mod that only exists where the game is drawn. */
@Mod(value = Tsukumogami.ID, dist = Dist.CLIENT)
public final class TsukumogamiClient {
    private static final DeferredRegister<MapCodec<? extends SpriteSource>> SPRITE_SOURCES =
            DeferredRegister.create(ClientRegistries.SPRITE_SOURCE_TYPE, Tsukumogami.ID);
    private static final DeferredRegister<MapCodec<? extends ItemModel.Unbaked>> ITEM_MODELS =
            DeferredRegister.create(ClientRegistries.ITEM_MODEL_TYPE, Tsukumogami.ID);

    private static final DependentDeferredRegister.MenuScreen SCREENS = DependentDeferredRegister.createMenuScreens(Tsukumogami.ID);

    static {
        SPRITE_SOURCES.register("spirit_sheets", () -> SpiritSheets.CODEC);
        ITEM_MODELS.register("spirit", () -> SpiritModel.Unbaked.CODEC);
        SCREENS.registerScreen(GearItems.BENCH_MENU, CraftsmansBenchScreen::new);
    }

    public TsukumogamiClient(IEventBus modBus) {
        SPRITE_SOURCES.register(modBus);
        ITEM_MODELS.register(modBus);
        SCREENS.register(modBus);
    }
}
