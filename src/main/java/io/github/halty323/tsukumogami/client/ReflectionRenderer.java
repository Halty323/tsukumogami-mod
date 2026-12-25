package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.client.ReflectionLook.Oddity;
import io.github.halty323.tsukumogami.client.ReflectionLook.Skin;
import io.github.halty323.tsukumogami.client.Shapes.Uv;
import io.github.halty323.tsukumogami.game.machine.copy.CursedReflection;
import io.github.halty323.tsukumogami.game.machine.copy.DuelPicture;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.PlayerItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** The reflection in the tall mirror, on its way out, in the fight, in pieces, and on its way back. */
final class ReflectionRenderer extends EntityRenderer<CursedReflection, ReflectionRenderer.State> {
    private static final Identifier SMILE = Tsukumogami.id("textures/entity/reflection_smile.png");
    private static final Identifier FRIGHT = Tsukumogami.id("textures/entity/reflection_fright.png");
    private static final Identifier CRACKS = Tsukumogami.id("textures/entity/reflection_cracks.png");
    private static final int TINT_IN_GLASS = 0xFFB4C6DA;
    /** The reflection in the glass moves this many ticks too late. */
    private static final int LATE = 7;
    private static final int REMEMBERED = 32;
    private static final float SHOWN_CREATURE = 1.5F;
    /** From the side, its shape can be recognized. */
    private static final float SEEN_FROM = 38;
    private static final float MIRROR_ON_STAND = 1.05F;
    private static final float SMALL = 0.12F;
    private static final float SHADOW = 0.5F;

    static final class State extends EntityRenderState {
        final ReflectionLook look = new ReflectionLook();
        final MirrorPane.State glass = new MirrorPane.State();
        final Vector3f stand = new Vector3f();
        float yaw;
        @Nullable EntityRenderState creature;
        @Nullable EntityRenderer<Entity, EntityRenderState> creatureRenderer;
        float creatureSize;
    }

    /** What it still knows about the player, and who died for it. */
    private static final class Memory {
        final float[] yaws = new float[REMEMBERED];
        final float[] pitches = new float[REMEMBERED];
        final boolean[] crouched = new boolean[REMEMBERED];
        long last = Long.MIN_VALUE;
        final Map<String, @Nullable Entity> creatures = new HashMap<>();
        float seenOfScene;
    }

    private final Map<CursedReflection, Memory> memories = new WeakHashMap<>();
    private final Figure wide;
    private final Figure slim;

    ReflectionRenderer(EntityRendererProvider.Context context) {
        super(context);
        wide = new Figure(context, false);
        slim = new Figure(context, true);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    /** The glass is much larger than the one in front of it. */
    @Override
    protected AABB getBoundingBoxForCulling(CursedReflection reflection, float partialTicks) {
        return super.getBoundingBoxForCulling(reflection, partialTicks).inflate(2);
    }

    @Override
    protected boolean shouldShowName(CursedReflection reflection, double distance) {
        return reflection.isPickable() && !Minecraft.getInstance().gui.hud.isHidden();
    }

    @Override
    protected float getShadowRadius(State state) {
        return state.look.isThere && state.look.inPieces == 0 ? SHADOW * state.look.out : 0;
    }

    @Override
    public void extractRenderState(CursedReflection reflection, State state, float partialTicks) {
        super.extractRenderState(reflection, state, partialTicks);
        var picture = reflection.picture();
        var look = state.look;
        float time = reflection.level().getGameTime() - picture.since() + partialTicks;
        var memory = memories.computeIfAbsent(reflection, key -> new Memory());
        look.reset();
        look.oddities = ReflectionLook.odditiesOf(reflection);
        figure(skinOf(reflection)).extractRenderState(reflection, look, partialTicks);
        look.nameTag = null;
        var creatures = picture.creatures();
        switch (picture.phase()) {
            case SCENE -> {
                memory.seenOfScene = time;
                look.scene(time, creatures.size());
            }
            case FIGHT, DARK -> look.fight(time, picture.phase() == DuelPicture.Phase.FIGHT && memory.seenOfScene < DuelPicture.IS_YOU_AT, reflection, partialTicks);
            case SHATTERS -> look.shatters(time);
            case LEAVES -> look.leaves(time);
        }
        state.yaw = reflection.yBodyRot;
        if (picture.phase() == DuelPicture.Phase.SCENE) copyPlayer(reflection, memory, look, time, partialTicks);
        else moveOddly(reflection, look);
        dress(look);

        look.lightCoords = LightCoordsUtil.pack((int) (LightCoordsUtil.block(state.lightCoords) * look.insideLight), (int) (LightCoordsUtil.sky(state.lightCoords) * look.insideLight));
        var stand = Vec3.atBottomCenterOf(picture.mirror()).add(0, MIRROR_ON_STAND, 0).subtract(reflection.getPosition(partialTicks));
        state.stand.set((float) stand.x, (float) stand.y, (float) stand.z).rotateY(state.yaw * Mth.DEG_TO_RAD);
        var glass = state.glass;
        glass.middle.set(state.stand).lerp(new Vector3f(0, ReflectionLook.GLASS_Y, -ReflectionLook.GLASS_BEHIND), look.glassAway);
        glass.size = look.glass * Mth.lerp(look.glassAway, SMALL, 1);
        glass.time = reflection.tickCount + partialTicks;
        glass.glow = look.glassGlow;
        glass.light = state.lightCoords;
        glass.touches = look.touches.toArray(MirrorPane.Touch[]::new);
        state.creature = null;
        if (look.creature >= 0) becomeCreature(reflection, memory, creatures.get(look.creature), state, partialTicks);
    }

    private static PlayerSkin skinOf(CursedReflection reflection) {
        var profile = reflection.getProfile().partialProfile();
        return original(reflection) instanceof AbstractClientPlayer player ? player.getSkin() : DefaultPlayerSkin.get(profile);
    }

    private static @Nullable Player original(CursedReflection reflection) {
        return reflection.level().getPlayerByUUID(reflection.getProfile().partialProfile().id());
    }

    /** A mirror image does what the player does. This one does it too late, and then no more. */
    private static void copyPlayer(CursedReflection reflection, Memory memory, ReflectionLook look, float time, float partialTicks) {
        float yaw = reflection.yBodyRot;
        look.bodyRot = yaw;
        look.walkAnimationSpeed = 0;
        look.xRot = 0;
        look.yRot = 0;
        var player = original(reflection);
        if (player == null || time >= DuelPicture.HAND_AT) return;
        long now = (long) Math.floor(time);
        if (time < DuelPicture.STOPS_MOVING_AT) {
            for (long tick = Math.max(memory.last + 1, now - REMEMBERED + 1); tick <= now; tick++) {
                int at = (int) Math.floorMod(tick, REMEMBERED);
                memory.yaws[at] = player.getYHeadRot();
                memory.pitches[at] = player.getXRot();
                memory.crouched[at] = player.isCrouching();
            }
            memory.last = now;
        }
        float seen = Math.min(time, DuelPicture.STOPS_MOVING_AT) - LATE;
        int at = (int) Math.floorMod((long) Math.floor(Math.max(seen, 0)), REMEMBERED);
        int next = (at + 1) % REMEMBERED;
        float part = seen < 0 ? 0 : Mth.frac(seen);
        float head = Mth.rotLerp(part, memory.yaws[at], memory.yaws[next]);
        // Afterwards it only looks at you.
        float looks = ReflectionLook.ease(time, DuelPicture.STOPS_MOVING_AT + 3, DuelPicture.STOPS_MOVING_AT + 12);
        look.yRot = Math.clamp(Mth.wrapDegrees(yaw + 180 - head), -75, 75) * (1 - looks);
        look.xRot = Mth.lerp(part, memory.pitches[at], memory.pitches[next]) * (1 - looks);
        look.isCrouching = memory.crouched[at] && looks < 0.5F;
    }

    private static void moveOddly(CursedReflection reflection, ReflectionLook look) {
        if (look.oddities.contains(Oddity.LATE_STEPS)) look.walkAnimationPos = ReflectionLook.late(look.walkAnimationPos);
        var player = Minecraft.getInstance().player;
        if (look.oddities.contains(Oddity.HEAD_STAYS) && player != null) {
            var way = player.position().subtract(reflection.position());
            look.yRot = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90 - look.bodyRot);
        }
    }

    /** The gear comes with the skin, from the boots up. */
    private static void dress(ReflectionLook look) {
        if (look.made == Skin.SILVER || look.made == Skin.IN_PIECES || look.isOnlyArms) {
            undress(look, 0);
        } else if (look.made == Skin.GROWING) {
            undress(look, look.grown);
        }
    }

    private static void undress(ReflectionLook look, float height) {
        if (height < 0.15F) look.feetEquipment = ItemStack.EMPTY;
        if (height < 0.4F) look.legsEquipment = ItemStack.EMPTY;
        if (height < 0.72F) look.chestEquipment = ItemStack.EMPTY;
        if (height < 1) look.headEquipment = ItemStack.EMPTY;
        if (height < 1) look.wornHeadType = null;
        if (height < 1) look.headItem.clear();
        if (height >= 0.55F) return;
        look.rightHandItemState.clear();
        look.leftHandItemState.clear();
        look.rightArmPose = HumanoidModel.ArmPose.EMPTY;
        look.leftArmPose = HumanoidModel.ArmPose.EMPTY;
    }

    @SuppressWarnings("unchecked")
    private void becomeCreature(CursedReflection reflection, Memory memory, String name, State state, float partialTicks) {
        var creature = memory.creatures.computeIfAbsent(name, key -> {
            var type = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.tryParse(key));
            var made = type.map(each -> each.create(reflection.level(), EntitySpawnReason.LOAD)).orElse(null);
            // Nothing in the world is meant by it.
            if (made != null) made.setId(-1);
            return made;
        });
        if (creature == null) {
            state.look.creature = -1;
            return;
        }
        creature.snapTo(reflection.position(), reflection.yBodyRot, 0);
        creature.setYHeadRot(reflection.yBodyRot);
        creature.setYBodyRot(reflection.yBodyRot);
        creature.yRotO = reflection.yBodyRot;
        state.creatureRenderer = (EntityRenderer<Entity, EntityRenderState>) (EntityRenderer<?, ?>) entityRenderDispatcher.getRenderer(creature);
        state.creature = state.creatureRenderer.createRenderState(creature, partialTicks);
        state.creature.lightCoords = LightCoordsUtil.FULL_BRIGHT;
        state.creatureSize = Math.min(1.3F, SHOWN_CREATURE / Math.max(0.1F, Math.max(creature.getBbHeight(), creature.getBbWidth())));
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        var look = state.look;
        pose.pushPose();
        pose.rotateDegrees(Axis.YP, -state.yaw);
        MirrorPane.submit(state.glass, pose, collector);
        if (look.isThere) {
            pose.pushPose();
            submitFigure(state, look, pose, collector, camera);
            pose.popPose();
        }
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }

    private void submitFigure(State state, ReflectionLook look, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        // In the glass, or on the way to where it stands.
        pose.translate(0, look.lift, -ReflectionLook.GLASS_BEHIND * (1 - look.out) + 0.045F * (1 - look.out));
        if (look.out < 1) {
            // As long as the glass is still small, so is the picture in it.
            pose.translate(state.glass.middle.x * (1 - look.out), 0, 0);
            float size = look.out == 0 ? Math.min(1, state.glass.size) : 1;
            pose.translate(0, state.glass.middle.y, 0);
            pose.scale(Math.min(1, size * size), size, 1);
            pose.translate(0, -state.glass.middle.y, 0);
        }
        pose.scale(1, 1, look.depth);
        if (look.pitch != 0) {
            pose.translate(0, 1, 0);
            pose.rotateDegrees(Axis.XP, look.pitch);
            pose.translate(0, -1, 0);
        }
        float shaking = look.shakes * 0.02F;
        pose.translate(shaking * Mth.sin(state.ageInTicks * 2.3F), 0, shaking * Mth.sin(state.ageInTicks * 3.1F));
        float wide = 1 / Mth.sqrt(look.stretch);
        pose.scale(wide, look.stretch, wide);
        pose.rotateDegrees(Axis.YP, state.yaw);
        if (state.creature != null && state.creatureRenderer != null) {
            pose.rotateDegrees(Axis.YP, SEEN_FROM);
            pose.scale(state.creatureSize, state.creatureSize, state.creatureSize);
            state.creatureRenderer.submit(state.creature, pose, new SilverCollector(collector, state.ageInTicks, look.glow), camera);
            return;
        }
        figure(look.skin).submit(look, pose, collector, camera);
    }

    private Figure figure(PlayerSkin skin) {
        return skin.model() == PlayerModelType.SLIM ? slim : wide;
    }

    /** The body itself. Minecraft's own renderer for players only takes players. */
    private static final class Figure extends LivingEntityRenderer<CursedReflection, AvatarRenderState, PlayerModel> {
        Figure(EntityRendererProvider.Context context, boolean isSlim) {
            super(context, new ReflectionModel(context.bakeLayer(isSlim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), isSlim), SHADOW);
            addLayer(new HumanoidArmorLayer<>(this, ArmorModelSet.bake(isSlim ? ModelLayers.PLAYER_SLIM_ARMOR : ModelLayers.PLAYER_ARMOR,
                    context.getModelSet(), part -> new ReflectionModel(part, isSlim)), context.getEquipmentRenderer()));
            addLayer(new PlayerItemInHandLayer<>(this));
            addLayer(new CustomHeadLayer<>(this, context.getModelSet(), context.getPlayerSkinRenderCache()));
            addLayer(new WingsLayer<>(this, context.getModelSet(), context.getEquipmentRenderer()));
            addLayer(new SkinLayer(this));
            addLayer(new FaceLayer(this));
        }

        @Override
        public AvatarRenderState createRenderState() {
            return new ReflectionLook();
        }

        @Override
        public void extractRenderState(CursedReflection reflection, AvatarRenderState state, float partialTicks) {
            super.extractRenderState(reflection, state, partialTicks);
            HumanoidMobRenderer.extractHumanoidRenderState(reflection, state, partialTicks, itemModelResolver);
            state.rightArmPose = poseOf(reflection.getItemHeldByArm(HumanoidArm.RIGHT));
            state.leftArmPose = poseOf(reflection.getItemHeldByArm(HumanoidArm.LEFT));
            state.skin = skinOf(reflection);
            var player = original(reflection);
            state.showHat = player == null || player.isModelPartShown(PlayerModelPart.HAT);
            state.showJacket = player == null || player.isModelPartShown(PlayerModelPart.JACKET);
            state.showLeftPants = player == null || player.isModelPartShown(PlayerModelPart.LEFT_PANTS_LEG);
            state.showRightPants = player == null || player.isModelPartShown(PlayerModelPart.RIGHT_PANTS_LEG);
            state.showLeftSleeve = player == null || player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE);
            state.showRightSleeve = player == null || player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE);
        }

        private static HumanoidModel.ArmPose poseOf(ItemStack held) {
            return held.isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
        }

        /** Otherwise its feet would sink into the ground. */
        @Override
        protected void scale(AvatarRenderState state, PoseStack pose) {
            pose.scale(0.9375F, 0.9375F, 0.9375F);
        }

        @Override
        public Identifier getTextureLocation(AvatarRenderState state) {
            return state.skin.body().texturePath();
        }

        @Override
        protected @Nullable RenderType getRenderType(AvatarRenderState state, boolean isVisible, boolean isTransparent, boolean isGlowing) {
            return ((ReflectionLook) state).made == Skin.WHOLE ? super.getRenderType(state, isVisible, isTransparent, isGlowing) : null;
        }

        @Override
        protected int getModelTint(AvatarRenderState state) {
            return ((ReflectionLook) state).out == 0 ? TINT_IN_GLASS : -1;
        }

        @Override
        protected boolean shouldShowName(CursedReflection reflection, double distance) {
            return false;
        }
    }

    /** Silver instead of skin, or some of both, or many small pieces. */
    private static final class SkinLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
        private static final int PIECE = 2;
        private static final float SOLES = 1.5F;
        private static final float GRAVITY = 0.006F;
        /** Where the skin ends, the silver glows. */
        private static final float EDGE = 0.05F;

        SkinLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yaw, float pitch) {
            var look = (ReflectionLook) state;
            var model = getParentModel();
            switch (look.made) {
                case WHOLE -> {
                    if (look.cracked > 0) {
                        int color = ARGB.color(0.1F + 0.32F * look.cracked, 0xFFFFFF);
                        collector.submitModel(model, state, pose, RenderTypes.entityCutoutZOffset(CRACKS), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color, null, 0);
                    }
                }
                case SILVER -> SilverCollector.submitSilver(collector, model, state, pose, LightCoordsUtil.FULL_BRIGHT, state.ageInTicks, look.glow);
                case GROWING -> submitGrowing(pose, collector, light, look, model);
                case IN_PIECES -> submitPieces(pose, collector, light, look, model);
            }
        }

        private static void submitGrowing(PoseStack pose, SubmitNodeCollector collector, int light, ReflectionLook look, PlayerModel model) {
            float time = look.ageInTicks;
            collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(look.skin.body().texturePath()), (at, buffer) -> {
                model.setupAnim(look);
                BodyPixels.forEach(model, 1, piece -> {
                    if (isGrown(piece, look)) piece.draw(at, buffer, piece.skin(), -1, light);
                });
            });
            collector.submitCustomGeometry(pose, RenderTypes.entityCutout(MirrorPane.SILVER), (at, buffer) -> {
                model.setupAnim(look);
                BodyPixels.forEach(model, 1, piece -> {
                    if (!piece.isOuter() && !isGrown(piece, look)) piece.draw(at, buffer, silver(piece, time), -1, LightCoordsUtil.FULL_BRIGHT);
                });
            });
            collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(MirrorPane.SILVER), (at, buffer) -> {
                model.setupAnim(look);
                BodyPixels.forEach(model, 1, piece -> {
                    if (piece.isOuter()) return;
                    float above = look.grown - piece.height();
                    boolean isSilver = !isGrown(piece, look);
                    float strength = Math.max(isSilver ? look.glow : 0, 1 - Math.abs(above) / EDGE);
                    if (strength > 0.02F) piece.draw(at, buffer, silver(piece, time), ARGB.color(Math.min(1, strength), 0xFFFFFF), LightCoordsUtil.FULL_BRIGHT);
                });
            });
        }

        private static boolean isGrown(BodyPixels.Piece piece, ReflectionLook look) {
            return piece.height() + 0.07F * (piece.random(1) - 0.5F) < look.grown;
        }

        /** Every pixel has one colour, and the bands of light wander over all of them. */
        private static Uv silver(BodyPixels.Piece piece, float time) {
            var at = piece.corner();
            float u = 0.35F * at.x() + 0.3F * at.z() + time * 0.012F;
            float v = 0.45F * at.y() + 0.12F * at.x() - time * 0.021F;
            return new Uv(u, v, u + 0.004F, v + 0.004F);
        }

        private static void submitPieces(PoseStack pose, SubmitNodeCollector collector, int light, ReflectionLook look, PlayerModel model) {
            submitSomePieces(pose, collector, RenderTypes.entityTranslucent(look.skin.body().texturePath()), light, look, model, false);
            submitSomePieces(pose, collector, RenderTypes.entityTranslucentEmissive(MirrorPane.SILVER), LightCoordsUtil.FULL_BRIGHT, look, model, true);
        }

        private static void submitSomePieces(PoseStack pose, SubmitNodeCollector collector, RenderType type, int light, ReflectionLook look, PlayerModel model, boolean isSilver) {
            float time = look.inPieces;
            collector.submitCustomGeometry(pose, type, (at, buffer) -> {
                model.setupAnim(look);
                BodyPixels.forEach(model, PIECE, piece -> {
                    if (piece.random(2) < 0.35F != isSilver) return;
                    var flown = fly(piece, time);
                    if (flown != null) flown.draw(at, buffer, isSilver ? silver(piece, look.ageInTicks) : piece.skin(), -1, light);
                });
            });
        }

        private static BodyPixels.@Nullable Piece fly(BodyPixels.Piece piece, float time) {
            float size = 1.15F - ReflectionLook.ease(time, 12 + 8 * piece.random(3), 30);
            if (size <= 0.15F) return null;
            var middle = piece.middle();
            // Away from the middle of its body.
            var way = new Vector3f(middle.x(), 0.55F * (middle.y() - 0.6F), middle.z()).normalize(0.05F + 0.1F * piece.random(4));
            way.add(0.03F * (piece.random(5) - 0.5F), -0.05F * piece.random(6), 0.03F * (piece.random(7) - 0.5F));
            float slower = (1 - (float) Math.pow(0.93, time)) / 0.07F;
            middle.fma(slower, way).add(0, GRAVITY * time * time, 0);
            middle.y = Math.min(middle.y, SOLES - 0.01F * piece.random(8));
            var turn = new Quaternionf().rotateAxis(time * 0.45F * (piece.random(9) - 0.3F), piece.random(10) - 0.5F, piece.random(11) - 0.5F, 0.3F);
            var right = turn.transform(piece.right().mul(size, new Vector3f()));
            var up = turn.transform(piece.up().mul(size, new Vector3f()));
            var corner = middle.fma(-0.5F, right, new Vector3f()).fma(-0.5F, up);
            return new BodyPixels.Piece(corner, right, up, piece.skin(), piece.height(), piece.number(), piece.isOuter());
        }
    }

    /** Eyes too far apart, a smile that goes around the corner, and fear. */
    private static final class FaceLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
        private static final float PIXEL = 1 / 16F;
        private static final float FACE = -4 * PIXEL;
        private static final float IN_FRONT = 0.05F * PIXEL;
        /** The pixels of the face on the skin start here. */
        private static final int SKIN_X = 8;
        private static final int SKIN_Y = 8;
        private static final float SKIN = 64;
        /** The lightest place of the silver. */
        private static final float BRIGHT = 0.53F;
        private static final int EYES_FROM = 3;
        private static final int EYES_TO = 6;
        /** Which column of the real face is shown in each column. */
        private static final int[] APART = {1, 2, 3, 3, 4, 4, 5, 6};

        FaceLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yaw, float pitch) {
            var look = (ReflectionLook) state;
            if (look.made == Skin.SILVER || look.made == Skin.IN_PIECES || look.isOnlyArms || look.made == Skin.GROWING && look.grown < 1) return;
            pose.pushPose();
            var model = getParentModel();
            model.root().translateAndRotate(pose);
            model.head.translateAndRotate(pose);
            boolean isApart = look.oddities.contains(Oddity.EYES_APART) && look.out > 0;
            int tint = look.out == 0 ? TINT_IN_GLASS : -1;
            if (isApart || look.blinksRight > 0 || look.blinksLeft > 0) {
                collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(look.skin.body().texturePath()), (at, buffer) -> {
                    for (int row = EYES_FROM; row < EYES_TO; row++) {
                        for (int column = 0; column < 8; column++) {
                            boolean isClosed = column < 4 ? look.blinksRight > 0 : look.blinksLeft > 0;
                            int shown = isClosed ? column < 4 ? 3 : 4 : isApart ? APART[column] : column;
                            // Behind the ears nothing changes.
                            if (shown == column || isClosed && !isApart && (column == 0 || column == 7)) continue;
                            float u = (SKIN_X + shown) / SKIN;
                            float v = (SKIN_Y + row) / SKIN;
                            pixel(at, buffer, column - 4, row, 1, 1, IN_FRONT, new Uv(u, v, u + 1 / SKIN, v + 1 / SKIN), tint, light);
                        }
                    }
                });
            }
            if (look.smile > 0 && look.fright == 0) {
                collector.submitCustomGeometry(pose, RenderTypes.entityCutout(SMILE), (at, buffer) -> smile(at, buffer, look.smile, light));
            }
            if (look.eyes > 0) {
                int column = isApart ? 0 : 1;
                collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(MirrorPane.SILVER), (at, buffer) -> {
                    var bright = new Uv(BRIGHT, BRIGHT, BRIGHT, BRIGHT);
                    int color = ARGB.color(look.eyes, 0xE8F4FF);
                    if (look.blinksRight == 0) pixel(at, buffer, column - 4, 4, 2, 1, 2 * IN_FRONT, bright, color, LightCoordsUtil.FULL_BRIGHT);
                    if (look.blinksLeft == 0) pixel(at, buffer, 2 - column, 4, 2, 1, 2 * IN_FRONT, bright, color, LightCoordsUtil.FULL_BRIGHT);
                });
            }
            if (look.fright > 0) {
                collector.submitCustomGeometry(pose, RenderTypes.entityCutout(FRIGHT), (at, buffer) -> {
                    float shiver = 0.25F * Mth.sin(look.ageInTicks * 2.7F);
                    var eye = new Uv(0, 0, 0.75F, 0.75F);
                    pixel(at, buffer, -3.6F + shiver, 2.5F, 3.2F, 3.2F, 1.5F * IN_FRONT, eye, -1, light);
                    pixel(at, buffer, 0.4F + shiver, 2.5F, 3.2F, 3.2F, 1.5F * IN_FRONT, eye, -1, light);
                    pixel(at, buffer, -1, 6.1F, 2, 1.7F, 1.5F * IN_FRONT, new Uv(0.13F, 0, 0.4F, 0.1F), -1, light);
                });
            }
            pose.popPose();
        }

        /** Column by column, first in the middle of the face, then around both of its sides. */
        private static void smile(PoseStack.Pose at, VertexConsumer buffer, float part, int light) {
            float wide = 7 * part;
            for (int side = -1; side <= 1; side += 2) {
                for (int column = 0; column < wide; column++) {
                    float from = side > 0 ? column : -column - 1;
                    float u = (from + 8) / 16;
                    var uv = new Uv(u, 0, u + 1 / 16F, 1);
                    float row = 6.35F - 1.9F * (float) Math.pow(column / 7F, 1.6) * part;
                    float high = 1.25F * Math.min(1, part * 2);
                    if (column < 4) {
                        pixel(at, buffer, from, row, 1, high, 2 * IN_FRONT, uv, -1, light);
                    } else {
                        float x = side * (-FACE + 2 * IN_FRONT);
                        float z = FACE + (column - 4 + (side > 0 ? 0 : 1)) * PIXEL;
                        Shapes.quad(at, buffer, new Vector3f(x, (row + high - 8) * PIXEL, z), new Vector3f(0, 0, side * PIXEL), new Vector3f(0, -high * PIXEL, 0), uv, -1, light);
                    }
                }
            }
        }

        /** @param x from the middle of the face to the left edge, seen from the front */
        private static void pixel(PoseStack.Pose at, VertexConsumer buffer, float x, float row, float width, float height, float inFront,
                                  Uv uv, int color, int light) {
            Shapes.quad(at, buffer, new Vector3f(x * PIXEL, (row + height - 8) * PIXEL, FACE - inFront), new Vector3f(width * PIXEL, 0, 0),
                    new Vector3f(0, -height * PIXEL, 0), uv, color, light);
        }
    }
}
