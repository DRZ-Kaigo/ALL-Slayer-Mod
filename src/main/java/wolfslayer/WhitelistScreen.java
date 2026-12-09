package wolfslayer;

import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;

final class WhitelistScreen extends Screen {
    private final Screen parent;
    private final LinkedHashMap<String, Set<Slayer>> players = new LinkedHashMap<>(Settings.playerRoster());
    private Slayer family;
    private String draft = "";
    private String error = "";
    private int page;

    WhitelistScreen(Screen parent, Slayer family) {
        super(Component.literal("Liste commune des joueurs"));
        this.parent = parent;
        this.family = family;
    }

    @Override
    protected void init() {
        int center = width / 2;
        int panelWidth = Math.min(256, width - 20);
        int left = center - panelWidth / 2;
        int right = left + panelWidth;
        int rows = Math.max(1, (height - 155) / 22);
        int pages = Math.max(1, (players.size() + rows - 1) / rows);
        page = Math.clamp(page, 0, pages - 1);

        addRenderableWidget(Button.builder(Component.literal("‹"), ignored -> changeFamily(-1))
            .bounds(center - 100, 29, 22, 18).build());
        addRenderableWidget(Button.builder(Component.literal("›"), ignored -> changeFamily(1))
            .bounds(center + 78, 29, 22, 18).build());
        EditBox name = addRenderableWidget(new EditBox(font, left, 52, panelWidth - 68, 20,
            Component.literal("Pseudo Minecraft")));
        name.setMaxLength(32);
        name.setValue(draft);
        name.setResponder(value -> {
            draft = value;
            error = "";
        });
        addRenderableWidget(Button.builder(Component.literal("Ajouter"), ignored -> addPlayer(rows))
            .bounds(right - 64, 52, 64, 20).build());

        var names = new ArrayList<>(players.keySet());
        int first = page * rows;
        for (int i = first; i < Math.min(first + rows, names.size()); i++) {
            String player = names.get(i);
            int y = 77 + (i - first) * 22;
            addRenderableWidget(Checkbox.builder(Component.literal(player), font)
                .pos(left, y + 1).selected(players.get(player).contains(family))
                .onValueChange((checkbox, enabled) -> setEnabled(player, enabled)).build());
            Button remove = Button.builder(Component.literal("✕").withColor(0xFF5555), ignored -> {
                players.remove(player);
                rebuildWidgets();
            }).bounds(right - 20, y, 20, 20).build();
            remove.setTooltip(Tooltip.create(Component.literal("Retirer " + player + " de tous les Slayer")));
            addRenderableWidget(remove);
        }
        if (pages > 1) {
            Button previous = Button.builder(Component.literal("‹"), ignored -> changePage(-1))
                .bounds(center - 75, height - 71, 24, 18).build();
            previous.active = page > 0;
            addRenderableWidget(previous);
            Button next = Button.builder(Component.literal("›"), ignored -> changePage(1))
                .bounds(center + 51, height - 71, 24, 18).build();
            next.active = page + 1 < pages;
            addRenderableWidget(next);
        }
        addRenderableWidget(Button.builder(Component.literal("Enregistrer"), ignored -> save())
            .bounds(center - 104, height - 29, 100, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), ignored -> onClose())
            .bounds(center + 4, height - 29, 100, 20).build());
        setInitialFocus(name);
    }

    private void addPlayer(int rows) {
        String player = Settings.normalizePlayerName(draft);
        if (player.isEmpty()) {
            error = "Pseudo invalide (1 à 16 lettres, chiffres ou _).";
        } else if (players.containsKey(player)) {
            error = "Ce joueur est déjà dans la liste.";
        } else {
            page = players.size() / rows;
            players.put(player, Set.of());
            draft = "";
            error = "";
            rebuildWidgets();
        }
    }

    private void changePage(int offset) {
        page += offset;
        rebuildWidgets();
    }

    private void changeFamily(int offset) {
        Slayer[] families = Slayer.values();
        family = families[Math.floorMod(family.ordinal() + offset, families.length)];
        rebuildWidgets();
    }

    private void setEnabled(String player, boolean enabled) {
        var families = EnumSet.noneOf(Slayer.class);
        families.addAll(players.get(player));
        if (enabled) families.add(family);
        else families.remove(family);
        players.put(player, families);
    }

    private void save() {
        try {
            Settings.setPlayerRoster(players);
            onClose();
        } catch (IOException | SecurityException ex) {
            error = "Impossible d’enregistrer la liste blanche.";
            LoggerFactory.getLogger("WolfSlayerPossession").warn("Could not save player whitelist", ex);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, getTitle(), width / 2, 14, 0xFFFFFFFF);
        graphics.centeredText(font, family.title, width / 2, 34, 0xFFFFFFFF);
        if (!error.isEmpty()) graphics.centeredText(font, error, width / 2, height - 43, 0xFFFF7777);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
