package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.LookBook;
import io.github.halty323.tsukumogami.core.LookLayer;
import io.github.halty323.tsukumogami.game.LookFile;
import io.github.halty323.tsukumogami.game.SpiritBody;
import io.github.halty323.tsukumogami.game.gear.GearItems;
import java.util.Arrays;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.jspecify.annotations.Nullable;

/** Picks the pictures and colours for a worn piece, so everyone can see its materials and its spirit's eyes. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class WornSpiritArmor implements IClientItemExtensions {
    private static final int HIDDEN = 0;
    private static final int WHITE = 0xFFFFFFFF;

    /** The layers in {@code equipment/spirit_armor.json}. */
    private enum WornLayer {
        PLATES(LookLayer.BODY), LINING(LookLayer.PATTERN), CORDS(LookLayer.FRAME), EYES(LookLayer.EYES), EYE_WHITES(LookLayer.EYES);

        final LookLayer look;

        WornLayer(LookLayer look) {
            this.look = look;
        }

        static WornLayer of(EquipmentClientInfo.Layer layer) {
            var name = layer.textureId().getPath().substring("spirit/".length());
            return Arrays.stream(values()).filter(l -> l.name().equalsIgnoreCase(name)).findFirst().orElseThrow();
        }
    }

    @SubscribeEvent
    static void register(RegisterClientExtensionsEvent event) {
        var armor = new WornSpiritArmor();
        for (var type : BodyType.values()) {
            if (type.isArmor()) event.registerItem(armor, GearItems.of(type));
        }
    }

    @Override
    public int getArmorLayerTintColor(ItemStack stack, EquipmentClientInfo.Layer layer, int index, int fallback) {
        var worn = WornLayer.of(layer);
        var now = now(stack);
        return picture(now, stack, worn.look)
                .map(picture -> now.light(worn.look, worn == WornLayer.EYE_WHITES ? WHITE : picture.color()))
                .orElse(HIDDEN);
    }

    @Override
    public @Nullable Identifier getArmorTexture(ItemStack stack, EquipmentClientInfo.LayerType type,
                                                EquipmentClientInfo.Layer layer, Identifier usual) {
        if (type == EquipmentClientInfo.LayerType.HUMANOID_BABY) return texture(LookFile.WORN_BY_BABIES);
        var worn = WornLayer.of(layer);
        var now = now(stack);
        return picture(now, stack, worn.look).map(picture -> texture(worn.look == LookLayer.EYES
                ? LookFile.wornEyesPath(body(stack), picture.name(), now.frame(LookLayer.EYES), worn == WornLayer.EYES)
                : LookFile.wornPicturePath(body(stack), worn.look, picture.name()))).orElse(usual);
    }

    private static Appearance now(ItemStack stack) {
        var level = Minecraft.getInstance().level;
        return Appearance.of(stack, level == null ? 0 : level.getGameTime());
    }

    private static Optional<LookBook.Picture> picture(Appearance now, ItemStack stack, LookLayer layer) {
        return now.pictures(body(stack)).stream().filter(picture -> picture.layer() == layer).findFirst();
    }

    private static BodyType body(ItemStack stack) {
        return ((SpiritBody) stack.getItem()).body();
    }

    private static Identifier texture(String path) {
        return Tsukumogami.id("textures/" + path + ".png");
    }
}
