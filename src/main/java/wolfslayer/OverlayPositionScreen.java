package wolfslayer;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

final class OverlayPositionScreen extends Screen {
    @FunctionalInterface
    interface Preview {
        void draw(GuiGraphicsExtractor graphics, Minecraft client, float x, float y, int width, int height);
    }

    @FunctionalInterface
    interface Confirm {
        void save(float x, float y) throws IOException;
    }

    @FunctionalInterface
    interface ConfirmLayout {
        void save(List<Point> positions) throws IOException;
    }

    record Point(float x, float y) {}
    record Overlay(String label, Point position, Preview preview) {}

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
        previewTop = overlays.size() > 1 ? 62 : 36;
        float previewScale = Math.min((width - 20f) / width, (height - previewTop - 46f) / height);
        previewWidth = Math.max(1, Math.round(width * previewScale));
        previewHeight = Math.max(1, Math.round(height * previewScale));
        previewLeft = (width - previewWidth) / 2;
        AbstractWidget canvas = addRenderableWidget(new AbstractWidget(previewLeft, previewTop, previewWidth,
                previewHeight, Component.literal(I18n.t("hud.canvas"))) {
            @Override
            public void onClick(MouseButtonEvent event, boolean doubleClick) {
                place(event.x(), event.y());
            }

            @Override
            protected void onDrag(MouseButtonEvent event, double deltaX, double deltaY) {
                place(event.x(), event.y());
            }

            @Override
            protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
                graphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), 0xA010151B);
            }

            @Override
            protected void updateWidgetNarration(NarrationElementOutput output) {
                defaultButtonNarrationText(output);
            }
        });
        if (overlays.size() > 1) {
            int tabWidth = Math.min(93, (width - 20) / overlays.size());
            int left = width / 2 - tabWidth * overlays.size() / 2;
            for (int i = 0; i < overlays.size(); i++) {
                int index = i;
                selectors.add(addRenderableWidget(Button.builder(Component.empty(), ignored -> {
                    selected = index;
                    refreshSelectors();
                    setFocused(canvas);
                }).bounds(left + i * tabWidth, 37, tabWidth - 4, 20).build()));
            }
            refreshSelectors();
        }
        addRenderableWidget(Button.builder(Component.literal(I18n.t("action.apply")), ignored -> apply())
            .bounds(width / 2 - 104, height - 27, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal(I18n.t("action.cancel")), ignored -> onClose())
            .bounds(width / 2 + 4, height - 27, 100, 20).build());
        setInitialFocus(canvas);
    }

    private void refreshSelectors() {
        for (int i = 0; i < selectors.size(); i++) {
            String label = overlays.get(i).label();
            var button = selectors.get(i);
            button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(label)));
            button.setMessage(Component.literal(font.plainSubstrByWidth(label, button.getWidth() - 8))
                .withColor(i == selected ? 0x83DFCD : 0xFFFFFF));
        }
    }

    private void place(double mouseX, double mouseY) {
        positions.set(selected, new Point(Math.clamp((float) ((mouseX - previewLeft) / previewWidth), 0, 1),
            Math.clamp((float) ((mouseY - previewTop) / previewHeight), 0, 1)));
        error = "";
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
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
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        for (int i = 0; i < overlays.size(); i++) {
            if (i != selected) drawOverlay(i, graphics);
        }
        drawOverlay(selected, graphics);
        graphics.centeredText(font, getTitle(), width / 2, 8, 0xFFFFFFFF);
        graphics.centeredText(font, I18n.t("hud.move_help"), width / 2, 21, 0xFFD8D8D8);
        if (!error.isEmpty()) graphics.centeredText(font, error, width / 2, height - 40, 0xFFFF7777);
    }

    private void drawOverlay(int index, GuiGraphicsExtractor graphics) {
        Point point = positions.get(index);
        var pose = graphics.pose().pushMatrix();
        try {
            pose.translate(previewLeft, previewTop).scale(previewWidth / (float) width, previewHeight / (float) height);
            overlays.get(index).preview().draw(graphics, minecraft, point.x(), point.y(), width, height);
        } finally {
            pose.popMatrix();
        }
    }

    @Override
    public void onClose() { minecraft.gui.setScreen(parent); }
}
