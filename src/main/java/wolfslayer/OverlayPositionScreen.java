package wolfslayer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

final class OverlayPositionScreen extends Screen {
    @FunctionalInterface
    interface Preview {
        void draw(GuiGraphicsExtractor graphics, Minecraft client, float x, float y, int width, int height);
    }

    @FunctionalInterface
    interface Confirm {
        void save(float x, float y);
    }

    private final Screen parent;
    private final Preview preview;
    private final Confirm confirm;
    private float x;
    private float y;
    private boolean moving;

    OverlayPositionScreen(Screen parent, String title, float x, float y, Preview preview, Confirm confirm) {
        super(Component.literal(title));
        this.parent = parent;
        this.x = x;
        this.y = y;
        this.preview = preview;
        this.confirm = confirm;
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.literal("Appliquer"), ignored -> {
            confirm.save(x, y);
            onClose();
        }).bounds(width / 2 - 104, height - 27, 100, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), ignored -> onClose())
            .bounds(width / 2 + 4, height - 27, 100, 20).build());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        if (event.button() != 0 || event.y() < 33 || event.y() >= height - 30) return false;
        moving = true;
        movePreview(event.x(), event.y());
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (!moving) return super.mouseDragged(event, deltaX, deltaY);
        movePreview(event.x(), event.y());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        boolean wasMoving = moving;
        moving = false;
        return wasMoving || super.mouseReleased(event);
    }

    private void movePreview(double mouseX, double mouseY) {
        x = Math.clamp((float) (mouseX / width), 0, 1);
        y = Math.clamp((float) (mouseY / height), 0, 1);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        preview.draw(graphics, minecraft, x, y, width, height);
        graphics.centeredText(font, getTitle(), width / 2, 8, 0xFFFFFFFF);
        graphics.centeredText(font, "Clique ou fais glisser pour placer le message.", width / 2, 21, 0xFFD8D8D8);
    }

    @Override
    public void onClose() { minecraft.gui.setScreen(parent); }
}
