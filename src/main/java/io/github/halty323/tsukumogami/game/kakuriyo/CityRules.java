package io.github.halty323.tsukumogami.game.kakuriyo;

import io.github.halty323.tsukumogami.Tsukumogami;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.TriState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/** The palace, the square and the main street always stay the same. Nobody can break or build anything there, except for creative players. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class CityRules {
    /** Such as doors. Everything else is only there to be looked at. */
    private static final TagKey<Block> USABLE = TagKey.create(Registries.BLOCK, Tsukumogami.id("usable_in_kakuriyo"));

    private CityRules() {}

    private static boolean isProtectedFrom(Entity entity) {
        return Kakuriyo.isIn(entity) && !(entity instanceof Player player && player.getAbilities().instabuild);
    }

    @SubscribeEvent
    static void onHitBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (!isProtectedFrom(event.getEntity())) return;
        event.setCanceled(true);
        if (event.getEntity() instanceof ServerPlayer player && !Falling.isRunning(player)) CityTalk.askNotToBreak(player);
    }

    /** For everything that breaks blocks in another way, such as the talents of other tools. */
    @SubscribeEvent
    static void onBreak(BreakBlockEvent event) {
        if (isProtectedFrom(event.getPlayer())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() != null && isProtectedFrom(event.getEntity())) event.setCanceled(true);
    }

    /** Things in the hand can still be eaten or thrown. */
    @SubscribeEvent
    static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!isProtectedFrom(event.getEntity())) return;
        event.setUseItem(TriState.FALSE);
        if (!event.getLevel().getBlockState(event.getPos()).is(USABLE)) event.setUseBlock(TriState.FALSE);
    }

    @SubscribeEvent
    static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getItemStack().getItem() instanceof BucketItem && isProtectedFrom(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onExplosion(ExplosionEvent.Detonate event) {
        if (event.getLevel().dimension().equals(Kakuriyo.LEVEL)) event.getAffectedBlocks().clear();
    }

    @SubscribeEvent
    static void onGriefing(EntityMobGriefingEvent event) {
        if (isProtectedFrom(event.getEntity())) event.setCanGrief(false);
    }
}
