package io.github.halty323.tsukumogami.client;

import static io.github.halty323.tsukumogami.client.Slices.at;

import io.github.halty323.tsukumogami.Tsukumogami;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Somebody who is too tall and too thin, with a long black hood over their face. They don't breathe, and they don't move, except for their head.
 * {@code tools/textures/draw_kakuriyo.py} draws them.
 */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
public final class HoodedModel extends EntityModel<HoodedModel.State> {
    public static final class State extends EntityRenderState {
        public float bodyRot;
        /** How far they have turned their head, in degrees. */
        public float headRot;
        /** On their knees, on the floor. */
        public boolean sits;
    }

    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Tsukumogami.id("hooded"), "main");
    public static final Identifier TEXTURE = Tsukumogami.id("textures/entity/hooded.png");
    private static final int SIZE = 128;
    private static final float FLOOR = 24;
    private static final float ROBE_HEIGHT = 37;
    private static final Slices ROBE = new Slices(32, 16);
    private static final Slices HOOD = new Slices(92, 16);
    /** They always hold their head like that. */
    private static final float TILT = 9 * Mth.DEG_TO_RAD;
    private static final float NOD = 5 * Mth.DEG_TO_RAD;
    /** How far somebody sinks down when they sit on their heels. */
    private static final float SITTING = 10;

    private final ModelPart head;
    private final ModelPart robe;
    private final ModelPart rightArm;
    private final ModelPart leftArm;

    public HoodedModel(ModelPart root) {
        super(root);
        head = root.getChild("head");
        robe = root.getChild("robe");
        rightArm = root.getChild("right_arm");
        leftArm = root.getChild("left_arm");
    }

    @SubscribeEvent
    static void register(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(LAYER, HoodedModel::create);
    }

    private static LayerDefinition create() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        // It stands on the floor and lies there a little.
        root.addOrReplaceChild("robe", ROBE.of(at(-ROBE_HEIGHT, 3.5F, 3.5F, 0), at(-34, 6, 4, 0), at(-31, 7.5F, 4.5F, 0), at(-20, 6, 4.5F, 0), at(-12, 7, 5.5F, 0),
                at(-4, 10, 8, 0.5F), at(-1, 13, 11, 1), at(0, 15, 13, 1.5F)), PartPose.offset(0, FLOOR, 0));
        var head = root.addOrReplaceChild("head", HOOD.of(at(-10, 2, 2, 0.8F), at(-9, 4, 4, 0.4F), at(-7.5F, 5.5F, 6, 0), at(-2, 5.5F, 6.4F, 0), at(1, 5, 5.5F, 0),
                at(4, 6.5F, 5.5F, 0), at(7, 9.5F, 5.8F, 0)), PartPose.offsetAndRotation(0, -14, -0.5F, NOD, 0, TILT));
        // However they hold their head, the cloth hangs straight down.
        veil(head, "veil", 0, 0, -3.3F);
        veil(head, "back", 20, 2, 3);
        arm(root, "right_arm", -1);
        arm(root, "left_arm", 1);
        return LayerDefinition.create(mesh, SIZE, SIZE);
    }

    private static void veil(PartDefinition head, String name, int column, float y, float z) {
        head.addOrReplaceChild(name, CubeListBuilder.create().texOffs(column, 104).addBox(-3.5F, 0, 0, 7, 20, 0), PartPose.offsetAndRotation(0, y, z, -NOD, 0, -TILT));
    }

    private static void arm(PartDefinition root, String name, int side) {
        var arm = root.addOrReplaceChild(name, ROBE.of(at(-1, 1.5F, 2, 0), at(1, 2, 2.6F, 0), at(10, 2, 2.8F, 0), at(18, 2.6F, 5, 0.6F)),
                PartPose.offsetAndRotation(side * 4, -9, 0, Mth.DEG_TO_RAD, 0, -side * 2 * Mth.DEG_TO_RAD));
        var hand = arm.addOrReplaceChild("hand", CubeListBuilder.create().texOffs(64, 60).addBox(-0.75F, 0, -1.5F, 1.5F, 3.5F, 3),
                PartPose.offsetAndRotation(0, 16.5F, 0, -3 * Mth.DEG_TO_RAD, 0, 0));
        for (int i = 0; i < 4; i++) finger(hand, "finger_" + i, 3.3F, -1.15F + 0.77F * i, i == 0 || i == 3 ? 5.9F : 7, 4 * i - 6, side * 4);
        finger(hand, "thumb", 0.8F, -1.3F, 3.5F, -15, side * 4);
    }

    /** Both parts of it are as long as a whole one should be. */
    private static void finger(PartDefinition hand, String name, float y, float z, float length, float spread, float curl) {
        var finger = hand.addOrReplaceChild(name, CubeListBuilder.create().texOffs(76, 60).addBox(-0.4F, 0, -0.35F, 0.8F, length, 0.7F),
                PartPose.offsetAndRotation(0, y, z, spread * Mth.DEG_TO_RAD, 0, 0.4F * curl * Mth.DEG_TO_RAD));
        finger.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(76, 60 + (int) length).addBox(-0.3F, 0, -0.3F, 0.6F, length, 0.6F),
                PartPose.offsetAndRotation(0, length - 0.1F, 0, 0, 0, curl * Mth.DEG_TO_RAD));
    }

    @Override
    public void setupAnim(State state) {
        super.setupAnim(state);
        head.yRot += state.headRot * Mth.DEG_TO_RAD;
        if (!state.sits) return;
        for (var each : new ModelPart[] {head, rightArm, leftArm}) each.y += SITTING;
        robe.yScale = 1 - SITTING / ROBE_HEIGHT;
        robe.zScale = 1.3F;
    }
}
