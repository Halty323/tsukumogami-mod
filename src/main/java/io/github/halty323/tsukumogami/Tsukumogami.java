package io.github.halty323.tsukumogami;

import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.ModEffects;
import io.github.halty323.tsukumogami.game.ModEntities;
import io.github.halty323.tsukumogami.game.ModItems;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.book.Steps;
import io.github.halty323.tsukumogami.game.gear.GearItems;
import io.github.halty323.tsukumogami.game.growth.GrowthItems;
import io.github.halty323.tsukumogami.game.machine.MachineItems;
import io.github.halty323.tsukumogami.game.kakuriyo.CityBlocks;
import io.github.halty323.tsukumogami.game.ruin.RuinBlocks;
import io.github.halty323.tsukumogami.game.shrine.Shrines;
import io.github.halty323.tsukumogami.game.terror.BurntOut;
import io.github.halty323.tsukumogami.game.upgrade.UpgradeItems;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

/** Where the mod starts. Everything it adds to the game is registered here. */
@Mod(Tsukumogami.ID)
public final class Tsukumogami {
    public static final String ID = "tsukumogami";

    public Tsukumogami(IEventBus modBus, ModContainer container) {
        ModItems.ITEMS.register(modBus);
        GearItems.register(modBus);
        Shrines.register(modBus);
        GrowthItems.register(modBus);
        UpgradeItems.register(modBus);
        RuinBlocks.register(modBus);
        CityBlocks.register(modBus);
        BurntOut.register(modBus);
        MachineItems.register(modBus);
        ModComponents.COMPONENTS.register(modBus);
        ModAttachments.ATTACHMENTS.register(modBus);
        ModEffects.EFFECTS.register(modBus);
        ModEntities.ENTITIES.register(modBus);
        ModEntities.DATA.register(modBus);
        Steps.TRIGGERS.register(modBus);
        container.registerConfig(ModConfig.Type.SYNCED, ServerConfig.SPEC);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }
}
