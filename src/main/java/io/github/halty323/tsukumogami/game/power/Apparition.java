package io.github.halty323.tsukumogami.game.power;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.game.LookFile;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.ModEntities;
import io.github.halty323.tsukumogami.game.ModItems;
import io.github.halty323.tsukumogami.game.SpiritItems;
import java.util.Random;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** The picture of an item in the world: a tool that flies, or a spirit outside of its gear. Nobody can touch it, and it's never saved. */
public class Apparition extends Entity {
    public enum Pose {
        /** Hovers and looks at everybody. */
        FLOATING,
        /** Turns like a thrown axe. */
        SPINNING,
        /** Lies in the air, with its head in front. */
        RIDDEN
    }

    private static final EntityDataAccessor<ItemStack> ITEM = SynchedEntityData.defineId(Apparition.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Integer> POSE = SynchedEntityData.defineId(Apparition.class, EntityDataSerializers.INT);
    /** When nobody has needed it for this long, it's a leftover. */
    private static final int LEFTOVER_TICKS = 100;

    private static final int STEPS = 2;

    private int ticksAlone;

    public Apparition(EntityType<? extends Apparition> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public static Apparition appear(ServerLevel level, Vec3 place, ItemStack item, Pose pose) {
        var apparition = new Apparition(ModEntities.APPARITION.get(), level);
        apparition.show(item, pose);
        apparition.setPos(place);
        level.addFreshEntity(apparition);
        return apparition;
    }

    protected final void show(ItemStack item, Pose pose) {
        entityData.set(ITEM, item.copy());
        entityData.set(POSE, pose.ordinal());
    }

    public ItemStack item() {
        return entityData.get(ITEM);
    }

    public Pose shownPose() {
        return Pose.values()[entityData.get(POSE)];
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ITEM, ItemStack.EMPTY);
        builder.define(POSE, 0);
    }

    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, STEPS);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && ++ticksAlone > LEFTOVER_TICKS) discard();
    }

    /** Whoever brought it here still needs it. */
    public final void stay() {
        ticksAlone = 0;
    }

    /** Also stays. */
    public final void moveTo(Vec3 place) {
        setPos(place);
        stay();
    }

    /** What a spirit looks like without its gear: the old object that spirits of its kind come from, with its own face. */
    public static ItemStack itemOf(Spirit spirit) {
        var item = new ItemStack(ModItems.of(spirit.kind()).get());
        SpiritItems.setSpirit(item, spirit);
        // The same one looks the same every time.
        item.set(ModComponents.BODY_LOOK.get(), LookFile.book().randomBody(BodyType.of(spirit.kind()), new Random(spirit.id().hashCode())));
        return item;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
