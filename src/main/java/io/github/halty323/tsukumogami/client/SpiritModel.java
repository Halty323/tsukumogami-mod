package io.github.halty323.tsukumogami.client;

import com.google.common.base.Suppliers;
import com.mojang.math.Transformation;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Look;
import io.github.halty323.tsukumogami.core.LookAnimation;
import io.github.halty323.tsukumogami.core.LookBook;
import io.github.halty323.tsukumogami.core.LookLayer;
import io.github.halty323.tsukumogami.core.MoodLevel;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.LookFile;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.SpiritItems;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.cuboid.ItemModelGenerator;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.model.ComposedModelState;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/** Draws a spirit item: the look of the item, and on top of it the face of its spirit. */
final class SpiritModel implements ItemModel {
    /** @param name as in {@link LookBook.Picture#name()} */
    private record Sheet(LookLayer layer, String name) {}

    private static final int WHITE = 0xFFFFFFFF;
    private static final float DARK = 0.5F;

    private final BodyType type;
    private final Map<Sheet, List<ItemQuads>> frames;
    private final ModelRenderProperties properties;
    private final Matrix4fc transformation;
    private final Supplier<Vector3fc[]> size;

    private SpiritModel(BodyType type, Map<Sheet, List<ItemQuads>> frames, ModelRenderProperties properties,
                        Matrix4fc transformation, List<BakedQuad> anyBody) {
        this.type = type;
        this.frames = frames;
        this.properties = properties;
        this.transformation = transformation;
        this.size = Suppliers.memoize(() -> CuboidItemModelWrapper.computeExtents(anyBody));
    }

    @Override
    public void update(ItemStackRenderState output, ItemStack stack, ItemModelResolver resolver,
                       ItemDisplayContext context, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        var spirit = SpiritItems.spiritOf(stack);
        var bodyLook = stack.getOrDefault(ModComponents.BODY_LOOK.get(), Look.EMPTY);
        var face = spirit.map(Spirit::face).orElse(Look.EMPTY);
        var mood = MoodLevel.of(spirit.map(Spirit::mood).orElse(0));
        long ownTiming = spirit.map(s -> s.id().hashCode()).orElse(0);
        long time = level == null ? 0 : level.getGameTime();
        var expression = stack.get(ModComponents.EXPRESSION.get());
        if (expression != null && !expression.lastsAt(time)) expression = null;
        boolean asleep = SpiritItems.isAsleep(stack);
        boolean uncanny = expression != null && expression.isUncannyAt(time);

        // The inventory keeps a finished drawing for each identity, so everything that changes the drawing is part of it.
        output.appendModelIdentityElement(this);
        output.appendModelIdentityElement(uncanny);
        for (var picture : LookFile.book().pictures(type, bodyLook, face)) {
            int frame = asleep ? LookAnimation.sleepingFrame(picture.layer()) : expression == null
                    ? LookAnimation.frame(picture.layer(), mood, time, ownTiming)
                    : LookAnimation.frame(picture.layer(), expression, time);
            var layer = output.newLayer();
            layer.setQuads(frames.get(new Sheet(picture.layer(), picture.name())).get(frame));
            // The item goes dark around the uncanny face.
            float light = uncanny && !picture.layer().bySpirit() ? DARK : 1;
            // Minecraft looks up the colour of a quad by its depth.
            var colors = layer.tintLayers();
            while (colors.size() < depth(picture.layer(), SpiritSheets.Row.TINTED)) colors.add(WHITE);
            colors.add(ARGB.scaleRGB(ARGB.opaque(picture.color()), light));
            colors.add(ARGB.scaleRGB(WHITE, light));
            layer.setLocalTransform(transformation);
            properties.applyToLayer(layer, context);
            // Only the body counts for the size. Moved faces would make a dropped item float higher.
            if (picture.layer() == LookLayer.BODY) layer.setExtents(size);
            output.appendModelIdentityElement(picture);
            output.appendModelIdentityElement(frame);
            if (stack.hasFoil()) {
                layer.setFoilType(ItemStackRenderState.FoilType.STANDARD);
                output.appendModelIdentityElement(ItemStackRenderState.FoilType.STANDARD);
                output.setAnimated();
            }
        }
    }

    /** Minecraft moves the side walls of each depth out a tiny bit. Otherwise they would flicker through each other. */
    private static int depth(LookLayer layer, SpiritSheets.Row row) {
        return layer.ordinal() * SpiritSheets.Row.values().length + row.ordinal();
    }

    /** @param base the model that says how the item is held */
    record Unbaked(BodyType body, Identifier base) implements ItemModel.Unbaked {
        static final MapCodec<Unbaked> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codecs.BODY_TYPE.fieldOf("body").forGetter(Unbaked::body),
                Identifier.CODEC.fieldOf("base").forGetter(Unbaked::base)
        ).apply(i, Unbaked::new));

        /** The same for front and back: each picture is a little thicker than the one behind it. */
        private static final float THICKER = 0.02F;

        @Override
        public void resolveDependencies(Resolver resolver) {
            resolver.markDependency(base);
        }

        @Override
        public ItemModel bake(BakingContext context, Matrix4fc transformation) {
            var baker = context.blockModelBaker();
            var item = LookFile.book().items().get(body);
            var bodyStyles = item.body().get(LookLayer.BODY).styles();
            var frames = new HashMap<Sheet, List<ItemQuads>>();
            for (var layers : List.of(item.body(), LookFile.book().face())) {
                layers.forEach((layer, options) -> {
                    var offset = item.offsets().getOrDefault(layer, LookBook.Offset.ZERO);
                    for (var picture : options.pictures(bodyStyles)) {
                        frames.put(new Sheet(layer, picture), bakeFrames(baker, layer, picture, offset));
                    }
                });
            }

            var anyBody = frames.get(new Sheet(LookLayer.BODY, bodyStyles.getFirst())).getFirst().all();
            var held = baker.getModel(base);
            var properties = new ModelRenderProperties(held.getTopGuiLight().lightLikeBlock(),
                    material(baker, LookLayer.BODY, bodyStyles.getFirst(), 0, SpiritSheets.Row.TINTED),
                    held.getTopTransforms());
            return new SpiritModel(body, frames, properties, transformation, anyBody);
        }

        private List<ItemQuads> bakeFrames(ModelBaker baker, LookLayer layer, String picture, LookBook.Offset offset) {
            var frames = new ArrayList<ItemQuads>();
            for (int frame = 0; frame < layer.frames(); frame++) {
                var quads = new ArrayList<BakedQuad>();
                for (var row : SpiritSheets.Row.values()) {
                    var material = material(baker, layer, picture, frame, row);
                    if (isEmpty(material.sprite().contents())) continue;
                    int depth = depth(layer, row);
                    var state = new ComposedModelState(BlockModelRotation.IDENTITY, new Transformation(
                            new Vector3f(offset.x() / 16F, -offset.y() / 16F, 0), null,
                            new Vector3f(1, 1, 1 + THICKER * depth), null));
                    quads.addAll(baker.compute(new ItemModelGenerator.ItemLayerKey(material, state, depth)).getAll());
                }
                frames.add(ItemQuads.split(quads));
            }
            return frames;
        }

        private Material.Baked material(ModelBaker baker, LookLayer layer, String picture, int frame, SpiritSheets.Row row) {
            var sprite = SpiritSheets.frame(LookFile.picturePath(body, layer, picture), frame, row);
            return baker.materials().get(new Material(sprite), () -> "spirit " + Codecs.lowerCase(body));
        }

        private static boolean isEmpty(SpriteContents sprite) {
            for (int y = 0; y < sprite.height(); y++) {
                for (int x = 0; x < sprite.width(); x++) {
                    if (!sprite.isTransparent(0, x, y)) return false;
                }
            }
            return true;
        }

        @Override
        public MapCodec<Unbaked> type() {
            return CODEC;
        }
    }
}
