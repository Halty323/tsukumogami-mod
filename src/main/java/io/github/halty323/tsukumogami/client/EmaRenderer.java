package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.halty323.tsukumogami.core.machine.Field;
import io.github.halty323.tsukumogami.core.machine.Sentence;
import io.github.halty323.tsukumogami.core.machine.Target;
import io.github.halty323.tsukumogami.game.machine.EmaBlockEntity;
import io.github.halty323.tsukumogami.game.machine.SentenceText;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** Paints on the front of a plaque what the spirit does there, and with what. */
final class EmaRenderer implements BlockEntityRenderer<EmaBlockEntity, EmaRenderer.State> {
    private static final float PIXEL = 1 / 16F;
    /** From the middle of the block to the board, and a bit more, so that nothing flickers. */
    private static final float FRONT = -6.7F * PIXEL;
    private static final float MIDDLE_Y = -0.75F * PIXEL;
    private static final int MOST_ITEMS = 3;
    private static final int VIEW_DISTANCE = 24;
    private static final float TEXT_SIZE = PIXEL / 9;
    private static final int TEXT_WIDTH = 100;
    private static final int MOST_LINES = 2;
    private static final int INK = 0xFF3A2A20;
    private static final int RED = 0xFFB02818;
    /** Items are as flat as paint. */
    private static final float FLAT = 0.02F;

    static final class State extends BlockEntityRenderState {
        @Nullable Identifier action;
        final List<ItemStackRenderState> items = new ArrayList<>();
        boolean isExcept;
        List<FormattedCharSequence> words = List.of();
        Direction facing = Direction.NORTH;
        float turned;
    }

    private final ItemModelResolver models;
    private final Font font;

    EmaRenderer(BlockEntityRendererProvider.Context context) {
        models = context.itemModelResolver();
        font = context.font();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public void extractRenderState(EmaBlockEntity plaque, State state, float partialTicks, Vec3 camera,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(plaque, state, partialTicks, camera, breaking);
        var sentence = plaque.sentence();
        state.action = sentence.map(one -> EmaScreen.picture(one.action()).withPath(path -> "textures/gui/sprites/" + path + ".png")).orElse(null);
        state.items.clear();
        state.words = List.of();
        if (sentence.isEmpty()) return;
        state.facing = plaque.side();
        state.turned = turned(state.facing, camera.subtract(Vec3.atCenterOf(plaque.getBlockPos())));
        write(sentence.get(), state, plaque.getLevel());
    }

    private void write(Sentence sentence, State state, @Nullable Level level) {
        state.isExcept = sentence.target() instanceof Target.Except;
        for (var id : sentence.target().named().stream().limit(MOST_ITEMS).toList()) {
            var item = new ItemStackRenderState();
            models.updateForTopItem(item, BuiltInRegistries.ITEM.getValue(Identifier.parse(id)).getDefaultInstance(), ItemDisplayContext.GUI, level, null, 0);
            state.items.add(item);
        }
        for (var field : sentence.target().fields()) {
            if (field instanceof Field.Choice choice) state.words = font.split(SentenceText.choice(choice.list(), choice.chosen()), TEXT_WIDTH);
        }
    }

    /** What lies flat is written so that you can read it from where you stand. */
    private static float turned(Direction facing, Vec3 toCamera) {
        if (facing.getAxis().isHorizontal()) return 0;
        double angle = Math.toDegrees(Math.atan2(toCamera.x, toCamera.z));
        return Math.round(angle / 90) * 90 * (facing == Direction.UP ? 1 : -1);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.action == null) return;
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        // From here on x goes to the right, y goes up, and z comes out of the board.
        switch (state.facing) {
            case UP -> pose.rotateDegrees(Axis.XP, -90);
            case DOWN -> pose.rotateDegrees(Axis.XP, 90);
            default -> pose.rotateDegrees(Axis.YP, -state.facing.toYRot());
        }
        pose.translate(0, state.facing.getAxis().isVertical() ? 0 : MIDDLE_Y, 0);
        pose.rotateDegrees(Axis.ZP, state.turned);
        pose.translate(0, 0, FRONT);
        if (!state.words.isEmpty()) {
            picture(state, pose, collector, 0, 1.6F, 5.5F);
            for (int i = 0; i < Math.min(MOST_LINES, state.words.size()); i++) text(state, pose, collector, state.words.get(i), 0, -1.9F - i, INK, 1);
        } else if (state.items.isEmpty()) {
            picture(state, pose, collector, 0, 0, 8);
        } else {
            picture(state, pose, collector, -3.4F, 0, 5.5F);
            if (state.isExcept) text(state, pose, collector, FormattedCharSequence.forward("≠", Style.EMPTY), 0.2F, 0.9F, RED, 2);
            items(state, pose, collector, state.isExcept ? 3.6F : 3);
        }
        pose.popPose();
    }

    private static void picture(State state, PoseStack pose, SubmitNodeCollector collector, float x, float y, float size) {
        var corner = new Vector3f(x - size / 2, y - size / 2, 0).mul(PIXEL);
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(state.action), (at, buffer) -> Shapes.quad(at, buffer, corner,
                new Vector3f(size * PIXEL, 0, 0), new Vector3f(0, size * PIXEL, 0), Shapes.Uv.ALL, -1, state.lightCoords));
    }

    /** One large one, or three small ones. */
    private static void items(State state, PoseStack pose, SubmitNodeCollector collector, float x) {
        int count = state.items.size();
        float size = count == 1 ? 5.5F : 4;
        for (int i = 0; i < count; i++) {
            float across = count < 3 || i == 0 ? 0 : i == 1 ? -2 : 2;
            float up = count == 1 ? 0 : i == 0 ? 2.1F : -2.1F;
            pose.pushPose();
            pose.translate((x + across) * PIXEL, up * PIXEL, 0.004F);
            pose.scale(size * PIXEL, size * PIXEL, size * PIXEL * FLAT);
            state.items.get(i).submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }

    private void text(State state, PoseStack pose, SubmitNodeCollector collector, FormattedCharSequence text, float x, float y, int color, float size) {
        pose.pushPose();
        pose.translate(x * PIXEL, y * PIXEL, 0.003F);
        pose.scale(TEXT_SIZE * size, -TEXT_SIZE * size, TEXT_SIZE);
        collector.submitText(pose, -font.width(text) / 2F, 0, text, false, Font.DisplayMode.POLYGON_OFFSET, state.lightCoords, color, 0, 0);
        pose.popPose();
    }
}
