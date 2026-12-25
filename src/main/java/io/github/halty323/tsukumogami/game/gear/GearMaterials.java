package io.github.halty323.tsukumogami.game.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.core.GearMaterial;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.JsonFile;
import java.util.Map;
import java.util.Optional;

/** Reads the materials for gear from {@code tsukumogami/gear_materials.json}. */
public final class GearMaterials {
    private static final Codec<GearMaterial.ToolNumbers> TOOL = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("durability").forGetter(GearMaterial.ToolNumbers::durability),
            Codec.FLOAT.fieldOf("speed").forGetter(GearMaterial.ToolNumbers::speed),
            Codec.FLOAT.fieldOf("damage").forGetter(GearMaterial.ToolNumbers::damage),
            Codec.FLOAT.fieldOf("axe_damage").forGetter(GearMaterial.ToolNumbers::axeDamage),
            Codec.FLOAT.fieldOf("axe_speed").forGetter(GearMaterial.ToolNumbers::axeSpeed),
            Codec.INT.fieldOf("enchantability").forGetter(GearMaterial.ToolNumbers::enchantability)
    ).apply(i, GearMaterial.ToolNumbers::new));

    private static final Codec<GearMaterial.ArmorNumbers> ARMOR = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("durability").forGetter(GearMaterial.ArmorNumbers::durability),
            Codec.unboundedMap(Codecs.BODY_TYPE, Codec.INT).fieldOf("points").forGetter(GearMaterial.ArmorNumbers::points),
            Codec.FLOAT.fieldOf("toughness").forGetter(GearMaterial.ArmorNumbers::toughness),
            Codec.INT.fieldOf("enchantability").forGetter(GearMaterial.ArmorNumbers::enchantability)
    ).apply(i, GearMaterial.ArmorNumbers::new));

    private static final Codec<GearMaterial.Main> MAIN = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("like_minecrafts").forGetter(GearMaterial.Main::likeMinecrafts),
            TOOL.fieldOf("tool").forGetter(GearMaterial.Main::tool),
            ARMOR.fieldOf("armor").forGetter(GearMaterial.Main::armor)
    ).apply(i, GearMaterial.Main::new));

    private static final Codec<GearMaterial.Effect> EFFECT = RecordCodecBuilder.create(i -> i.group(
            Codec.FLOAT.optionalFieldOf("durability", 1F).forGetter(GearMaterial.Effect::durability),
            Codec.FLOAT.optionalFieldOf("mining_speed", 1F).forGetter(GearMaterial.Effect::miningSpeed),
            Codec.FLOAT.optionalFieldOf("damage", 0F).forGetter(GearMaterial.Effect::damage),
            Codec.FLOAT.optionalFieldOf("knockback_resistance", 0F).forGetter(GearMaterial.Effect::knockbackResistance),
            Codec.FLOAT.optionalFieldOf("fall_damage", 0F).forGetter(GearMaterial.Effect::fallDamage),
            Codec.FLOAT.optionalFieldOf("move_speed", 0F).forGetter(GearMaterial.Effect::moveSpeed),
            Codec.INT.optionalFieldOf("repair_every_ticks", 0).forGetter(GearMaterial.Effect::repairEveryTicks)
    ).apply(i, GearMaterial.Effect::new));

    private static final Codec<GearMaterial> MATERIAL = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("item").forGetter(GearMaterial::item),
            Codec.STRING.optionalFieldOf("returns").forGetter(material -> Optional.of(material.returns())),
            JsonFile.COLOR.fieldOf("color").forGetter(GearMaterial::color),
            Codec.BOOL.optionalFieldOf("grained", false).forGetter(GearMaterial::grained),
            MAIN.optionalFieldOf("main").forGetter(GearMaterial::main),
            EFFECT.optionalFieldOf("handle").forGetter(GearMaterial::handle),
            EFFECT.optionalFieldOf("lining").forGetter(GearMaterial::lining),
            EFFECT.optionalFieldOf("binding").forGetter(GearMaterial::binding)
    ).apply(i, (item, returns, color, grained, main, handle, lining, binding) ->
            new GearMaterial(item, returns.orElse(item), color, grained, main, handle, lining, binding)));

    private static final class Loaded {
        static final Map<String, GearMaterial> VALUE =
                JsonFile.read("/tsukumogami/gear_materials.json", Codec.unboundedMap(Codec.STRING, MATERIAL));
    }

    private GearMaterials() {}

    /** All materials by name, in the order of the file. */
    public static Map<String, GearMaterial> all() {
        return Loaded.VALUE;
    }
}
