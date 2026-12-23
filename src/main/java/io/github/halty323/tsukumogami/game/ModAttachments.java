package io.github.halty323.tsukumogami.game;

import com.mojang.serialization.Codec;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.MischiefScheduler;
import io.github.halty323.tsukumogami.core.MischiefState;
import io.github.halty323.tsukumogami.core.Notes;
import io.github.halty323.tsukumogami.game.growth.GrowthTracker;
import io.github.halty323.tsukumogami.game.growth.WaterfallRitual;
import io.github.halty323.tsukumogami.game.upgrade.Dreams;
import io.github.halty323.tsukumogami.game.upgrade.ToolUpgrades;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Extra data stored on players. */
public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Tsukumogami.ID);

    /** The mischief timers, shared by all of the player's spirits. */
    public static final Supplier<AttachmentType<MischiefState>> MISCHIEF = ATTACHMENTS.register("mischief",
            () -> AttachmentType.builder(() -> MischiefScheduler.fresh(ServerConfig.timings(), RandomGenerator.getDefault()))
                    .serialize(Codecs.MISCHIEF)
                    .copyOnDeath()
                    .build());

    /** Where each carried spirit's current trip started. */
    static final Supplier<AttachmentType<Map<UUID, GlobalPos>>> TRIP_STARTS = ATTACHMENTS.register("trip_starts",
            () -> AttachmentType.<Map<UUID, GlobalPos>>builder(() -> Map.of())
                    .serialize(Codec.unboundedMap(UUIDUtil.STRING_CODEC, GlobalPos.CODEC).fieldOf("starts"))
                    .build());

    /** Game time of the last hit. Not saved. */
    public static final Supplier<AttachmentType<Long>> LAST_HURT = ATTACHMENTS.register("last_hurt",
            () -> AttachmentType.builder(() -> -1_000_000L).build());

    /** An arrow that a spirit has swept aside can't hit anyone any more. Not saved. */
    public static final Supplier<AttachmentType<Boolean>> SWEPT_ASIDE = ATTACHMENTS.register("swept_aside",
            () -> AttachmentType.builder(() -> false).build());

    /** What makes gear grow. Not saved. */
    public static final Supplier<AttachmentType<GrowthTracker.Activity>> ACTIVITY = ATTACHMENTS.register("activity",
            () -> AttachmentType.builder(() -> new GrowthTracker.Activity()).build());

    /** Which spirits have asked for a night beside the bed. Not saved. */
    public static final Supplier<AttachmentType<Dreams.Nights>> NIGHTS = ATTACHMENTS.register("nights",
            () -> AttachmentType.builder(() -> new Dreams.Nights()).build());

    /** What the upgrades in the player's tools are doing. Not saved. */
    public static final Supplier<AttachmentType<ToolUpgrades.Clockwork>> CLOCKWORK = ATTACHMENTS.register("clockwork",
            () -> AttachmentType.builder(() -> new ToolUpgrades.Clockwork()).build());

    /** What the player's notebook knows. */
    public static final Supplier<AttachmentType<Notes>> NOTES = ATTACHMENTS.register("notes",
            () -> AttachmentType.builder(() -> Notes.EMPTY)
                    .serialize(Codecs.NOTES)
                    .copyOnDeath()
                    .sync((holder, player) -> holder == player, ByteBufCodecs.fromCodecTrusted(Codecs.NOTES.codec()))
                    .build());

    /** How long the player's spirits have been under a waterfall. Not saved. */
    public static final Supplier<AttachmentType<WaterfallRitual.Washing>> WASHING = ATTACHMENTS.register("washing",
            () -> AttachmentType.builder(() -> new WaterfallRitual.Washing()).build());

    /** How far each ritual is, in seconds or tales, by the id of the spirit. The player's notebook shows it. Not saved. */
    public static final Supplier<AttachmentType<Map<UUID, Integer>>> RITUAL_PROGRESS = ATTACHMENTS.register("ritual_progress",
            () -> AttachmentType.<Map<UUID, Integer>>builder(() -> Map.of())
                    .sync((holder, player) -> holder == player,
                            ByteBufCodecs.map(HashMap::new, UUIDUtil.STREAM_CODEC, ByteBufCodecs.VAR_INT))
                    .build());

    /** Lines that will be said soon. Not saved. */
    public static final Supplier<AttachmentType<List<Speech.Pending>>> SPEECH = ATTACHMENTS.register("speech",
            () -> AttachmentType.<List<Speech.Pending>>builder(() -> new ArrayList<>()).build());

    private ModAttachments() {}
}
