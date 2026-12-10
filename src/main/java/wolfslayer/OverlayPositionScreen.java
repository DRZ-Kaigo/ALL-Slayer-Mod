package wolfslayer;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

final class OverlayPositionScreen extends Screen {
    static final float MIN_SCALE = 0.75f;
    static final float MAX_SCALE = 3f;

    @FunctionalInterface
    interface Preview {
        void draw(GuiGraphicsExtractor graphics, Minecraft client, float x, float y, int width, int height);
    }

    @FunctionalInterface
    interface ScaledPreview {
        void draw(GuiGraphicsExtractor graphics, Minecraft client, float x, float y, float scale, int width, int height);
    }

    @FunctionalInterface
    interface Confirm {
        void save(float x, float y) throws IOException;
    }

    @FunctionalInterface
    interface ConfirmLayout {
        void save(List<Point> positions) throws IOException;
    }

    record Point(float x, float y, float scale) {
        Point(float x, float y) { this(x, y, 0); }
    }
    record Overlay(String label, Point position, ScaledPreview preview) {
        Overlay(String label, Point position, Preview preview) {
            this(label, position, (graphics, client, x, y, scale, width, height) ->
                preview.draw(graphics, client, x, y, width, height));
        }
    }

    private final Screen parent;
    private final List<Overlay> overlays;
    private final List<Point> positions;
    private final List<Button> selectors = new ArrayList<>();
    private final ConfirmLayout confirm;
    private int selected;
    private int previewLeft;
    private int previewTop;
    private int previewWidth;
    private int previewHeight;
    private SizeSlider sizeSlider;
    private boolean draggingPreview;
    private String error = "";

    OverlayPositionScreen(Screen parent, String title, float x, float y, Preview preview, Confirm confirm) {
        this(parent, title, List.of(new Overlay(title, new Point(x, y), preview)),
            points -> confirm.save(points.getFirst().x(), points.getFirst().y()));
    }

    OverlayPositionScreen(Screen parent, String title, List<Overlay> overlays, ConfirmLayout confirm) {
        super(Component.literal(title));
        this.parent = parent;
        this.overlays = List.copyOf(overlays);
        positions = new ArrayList<>(overlays.stream().map(Overlay::position).toList());
        this.confirm = confirm;
    }

    @Override
    protected void init() {
        selectors.clear();
        boolean hasScaling = overlays.stream().anyMatch(overlay -> overlay.position().scale() > 0);
        previewTop = overlays.size() > 1 ? 62 : 36;
        previewLeft = 10;
        previewWidth = Math.max(1, width - 2 * previewLeft);
        previewHeight = Math.max(1, height - previewTop - (hasScaling ? 76 : 53));
        draggingPreview = false;
        if (overlays.size() > 1) {
            int tabWidth = Math.min(93, (width - 20) / overlays.size());
            int left = width / 2 - tabWidth * overlays.size() / 2;
            for (int i = 0; i < overlays.size(); i++) {
                int index = i;
                selectors.add(addRenderableWidget(Button.builder(Component.empty(), ignored -> {
                    selected = index;
                    refreshSelectors();
                    setFocused(null);
                }).bounds(left + i * tabWidth, 37, tabWidth - 4, 20).build()));
            }
        }
        sizeSlider = hasScaling ? addRenderableWidget(new SizeSlider(width / 2 - 100, height - 61)) : null;
        refreshSelectors();
        addRenderableWidget(Button.builder(Component.literal(I18n.t("action.apply")), ignored -> apply())
            .bounds(width / 2 - 104, height - 27, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal(I18n.t("action.cancel")), ignored -> onClose())
            .bounds(width / 2 + 4, height - 27, 100, 20).build());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double x = event.x();
        double y = event.y();
        if (event.button() == 0 && x >= previewLeft && x < previewLeft + previewWidth
                && y >= previewTop && y < previewTop + previewHeight) {
            draggingPreview = true;
            setFocused(null);
            place(x, y);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (!draggingPreview || event.button() != 0) return super.mouseDragged(event, deltaX, deltaY);
        place(event.x(), event.y());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (!draggingPreview || event.button() != 0) return super.mouseReleased(event);
        draggingPreview = false;
        return true;
    }

    private void refreshSelectors() {
        for (int i = 0; i < selectors.size(); i++) {
            String label = overlays.get(i).label();
            var button = selectors.get(i);
            button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(label)));
            button.setMessage(Component.literal(font.plainSubstrByWidth(label, button.getWidth() - 8))
                .withColor(i == selected ? 0x83DFCD : 0xFFFFFF));
        }
        if (sizeSlider != null) sizeSlider.refresh();
    }

    private void place(double mouseX, double mouseY) {
        positions.set(selected, new Point(Math.clamp((float) ((mouseX - previewLeft) / previewWidth), 0, 1),
            Math.clamp((float) ((mouseY - previewTop) / previewHeight), 0, 1), positions.get(selected).scale()));
        error = "";
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (sizeSlider != null && getFocused() == sizeSlider) return super.keyPressed(event);
        Point point = positions.get(selected);
        double x = previewLeft + point.x() * previewWidth;
        double y = previewTop + point.y() * previewHeight;
        switch (event.key()) {
            case GLFW.GLFW_KEY_LEFT -> place(x - 2, y);
            case GLFW.GLFW_KEY_RIGHT -> place(x + 2, y);
            case GLFW.GLFW_KEY_UP -> place(x, y - 2);
            case GLFW.GLFW_KEY_DOWN -> place(x, y + 2);
            default -> { return super.keyPressed(event); }
        }
        return true;
    }

    private void apply() {
        try {
            confirm.save(List.copyOf(positions));
            onClose();
        } catch (IOException | SecurityException ex) {
            error = I18n.t("hud.error");
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(previewLeft, previewTop, previewLeft + previewWidth, previewTop + previewHeight, 0xCC10151B);
        graphics.outline(previewLeft, previewTop, previewWidth, previewHeight, 0xFF526273);
        graphics.nextStratum();
        for (int i = 0; i < overlays.size(); i++) {
            if (i != selected) drawOverlay(i, graphics);
        }
        graphics.nextStratum();
        drawOverlay(selected, graphics);
        Point active = positions.get(selected);
        int markerX = previewLeft + Math.round(active.x() * (previewWidth - 1));
        int markerY = previewTop + Math.round(active.y() * (previewHeight - 1));
        graphics.outline(markerX - 3, markerY - 3, 7, 7, 0xFF83DFCD);
        graphics.nextStratum();
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, getTitle(), width / 2, 8, 0xFFFFFFFF);
        graphics.centeredText(font, I18n.t("hud.move_help"), width / 2, 21, 0xFFD8D8D8);
        int positionY = previewTop + previewHeight + 4;
        graphics.centeredText(font, I18n.t("hud.position_readout", Math.round(active.x() * 100),
            Math.round(active.y() * 100)), width / 2, positionY, 0xFFBDEDE6);
        if (!error.isEmpty()) graphics.centeredText(font, error, width / 2, height - 39, 0xFFFF7777);
    }

    private void drawOverlay(int index, GuiGraphicsExtractor graphics) {
        Point point = positions.get(index);
        float anchorX = (previewLeft + point.x() * previewWidth) / width;
        float anchorY = (previewTop + point.y() * previewHeight) / height;
        overlays.get(index).preview().draw(graphics, minecraft, anchorX, anchorY, point.scale(), width, height);
    }

    private final class SizeSlider extends AbstractSliderButton {
        SizeSlider(int x, int y) {
            super(x, y, 200, 20, Component.empty(), 0);
        }

        void refresh() {
            float scale = positions.get(selected).scale();
            visible = active = scale > 0;
            if (visible) {
                value = (scale - MIN_SCALE) / (MAX_SCALE - MIN_SCALE);
                updateMessage();
            }
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal(I18n.t("hud.text_size", Math.round(positions.get(selected).scale() * 100))));
        }

        @Override
        protected void applyValue() {
            Point point = positions.get(selected);
            float scale = Math.round((MIN_SCALE + value * (MAX_SCALE - MIN_SCALE)) * 20) / 20f;
            positions.set(selected, new Point(point.x(), point.y(), scale));
            error = "";
        }
    }

    @Override
    public void onClose() { minecraft.gui.setScreen(parent); }
}
