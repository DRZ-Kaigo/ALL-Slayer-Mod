package wolfslayer;

import java.util.ArrayList;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class DropListScreen extends Screen {
    private final Screen parent;
    private final Map<String, Boolean> drops;
    private int page;
    private int pages;
    private String draft = "";
    private String error = "";

    DropListScreen(Screen parent, Map<String, Boolean> drops) {
        super(Component.literal("Drops à signaler"));
        this.parent = parent;
        this.drops = drops;
    }

    @Override
    protected void init() {
        int w = Math.min(460, width - 20);
        int left = (width - w) / 2;
        int columns = w >= 365 ? 2 : 1;
        int perPage = columns * Math.max(1, (height - 121) / 21);
        var names = new ArrayList<>(drops.keySet());
        pages = Math.max(1, (names.size() + perPage - 1) / perPage);
        page = Math.clamp(page, 0, pages - 1);
        EditBox name = addRenderableWidget(new EditBox(font, left, 33, w - 67, 20,
            Component.literal("Nom du drop en anglais")));
        name.setMaxLength(80);
        name.setValue(draft);
        name.setResponder(value -> { draft = value; error = ""; });
        addRenderableWidget(Button.builder(Component.literal("Ajouter"), ignored -> addDrop(perPage))
            .bounds(left + w - 62, 33, 62, 20).build());
        int first = page * perPage;
        for (int i = first; i < Math.min(first + perPage, names.size()); i++) {
            var item = names.get(i);
            int index = i - first;
            addRenderableWidget(Checkbox.builder(Component.literal(font.plainSubstrByWidth(item, w / columns - 26)), font)
                .pos(left + index % columns * (w / columns), 59 + index / columns * 21)
                .selected(drops.get(item))
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(item)))
                .onValueChange((box, enabled) -> drops.put(item, enabled)).build());
        }
        Button back = addRenderableWidget(Button.builder(Component.literal("‹"), ignored -> changePage(-1))
            .bounds(width / 2 - 78, height - 60, 25, 18).build());
        back.active = page > 0;
        Button next = addRenderableWidget(Button.builder(Component.literal("›"), ignored -> changePage(1))
            .bounds(width / 2 + 53, height - 60, 25, 18).build());
        next.active = page + 1 < pages;
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), ignored -> onClose())
            .bounds(width / 2 - 60, height - 30, 120, 20).build());
    }

    private void addDrop(int perPage) {
        String item = draft.strip();
        if (item.isEmpty()) {
            error = "Entre le nom du drop tel qu’il apparaît dans le chat.";
            return;
        }
        if (drops.keySet().stream().anyMatch(name -> DropAlerts.itemKey(name).equals(DropAlerts.itemKey(item)))) {
            error = "Ce drop est déjà dans la liste.";
            return;
        }
        page = drops.size() / perPage;
        drops.put(item, true);
        draft = "";
        rebuildWidgets();
    }

    private void changePage(int offset) {
        page += offset;
        rebuildWidgets();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, getTitle(), width / 2, 12, 0xFFFFFFFF);
        graphics.centeredText(font, (page + 1) + " / " + pages, width / 2, height - 55, 0xFFFFFFFF);
        if (!error.isEmpty()) graphics.centeredText(font, error, width / 2, 23, 0xFFFF7777);
    }

    @Override
    public void onClose() { minecraft.gui.setScreen(parent); }
}
