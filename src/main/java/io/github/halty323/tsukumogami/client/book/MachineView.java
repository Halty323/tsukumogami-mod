package io.github.halty323.tsukumogami.client.book;

import io.github.halty323.tsukumogami.client.FlyingLight;
import io.github.halty323.tsukumogami.client.MachinePicture;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** A machine in the notebook. It turns slowly until somebody drags it. */
final class MachineView extends AbstractWidget {
    private static final float FROM_THE_FRONT = -28;
    private static final float FROM_ABOVE = 22;
    /** All of it can be seen, however it's turned. */
    private static final float ZOOM = 0.92F;
    private static final float LOWEST = -20;
    private static final float HIGHEST = 88;
    private static final float DEGREES_PER_SECOND = 14;

    private Map<BlockPos, BlockState> machine = Map.of();
    private MachinePicture.Size size = MachinePicture.Size.OF_UPGRADING_MACHINES;
    private @Nullable Object shown;
    private float yaw;
    private float pitch;
    private boolean turnsByItself;
    private long lastFrame;

    MachineView(int x, int y, int width, int height) {
        super(x, y, width, height, Component.translatable("tsukumogami.notes.machine"));
    }

    void show(UUID spirit) {
        if (spirit.equals(shown)) return;
        shown = spirit;
        size = MachinePicture.Size.OF_UPGRADING_MACHINES;
        show(MachinePicture.machineOf(spirit));
    }

    /** One of the machines that the living book explains. */
    void show(String bookMachine) {
        if (bookMachine.equals(shown)) return;
        shown = bookMachine;
        var blocks = MachinePicture.machineOf(bookMachine);
        size = MachinePicture.Size.of(blocks);
        show(blocks);
    }

    private void show(Map<BlockPos, BlockState> machine) {
        this.machine = machine;
        yaw = FROM_THE_FRONT;
        pitch = FROM_ABOVE;
        turnsByItself = FlyingLight.hasMovement();
        lastFrame = Util.getMillis();
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
        long now = Util.getMillis();
        if (turnsByItself) yaw += (now - lastFrame) / 1000F * DEGREES_PER_SECOND;
        lastFrame = now;
        MachinePicture.draw(graphics, machine, size, yaw, pitch, ZOOM, getRectangle());
    }

    @Override
    protected void onDrag(MouseButtonEvent event, double dx, double dy) {
        turnsByItself = false;
        yaw += (float) dx * 1.5F;
        pitch = Math.clamp(pitch + (float) dy, LOWEST, HIGHEST);
    }

    @Override
    public void playDownSound(SoundManager sounds) {}

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
