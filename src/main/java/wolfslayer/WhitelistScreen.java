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
import net.minecraft.resources.Identifier;
import org.slf4j.LoggerFactory;

final class WhitelistScreen extends Screen {
    private static final int FIRST_ROW = 93;
    private static final int ROW_HEIGHT = 22;
    private static final Slayer[] FAMILIES = Slayer.values();
    private static final Portrait[] PORTRAITS = {
        new Portrait("zombie/zombie", 8, 8, 8, 8, 64, 64),
        new Portrait("spider/spider", 40, 12, 8, 8, 64, 32),
        new Portrait("wolf/wolf", 4, 4, 6, 6, 64, 32),
        new Portrait("enderman/enderman", 8, 8, 8, 8, 64, 32),
        new Portrait("blaze/blaze", 8, 8, 8, 8, 64, 32),
        new Portrait("bat/bat", 2, 2, 4, 3, 32, 32)
    };

    private record Portrait(String texture, int u, int v, int width, int height, int atlasWidth, int atlasHeight) {
        void draw(GuiGraphicsExtractor graphics, int x, int y) {
            blit(graphics, texture, x, y);
            if (texture.equals("enderman/enderman")) blit(graphics, "enderman/enderman_eyes", x, y);
            if (texture.equals("spider/spider")) blit(graphics, "spider/spider_eyes", x, y);
        }

        private void blit(GuiGraphicsExtractor graphics, String path, int x, int y) {
            graphics.blit(Identifier.withDefaultNamespace("textures/entity/" + path + ".png"),
                x, y, x + 17, y + 17, u / (float) atlasWidth, (u + width) / (float) atlasWidth,
                v / (float) atlasHeight, (v + height) / (float) atlasHeight);
        }
    }

    private final Screen parent;
    private final LinkedHashMap<String, Set<Slayer>> players = new LinkedHashMap<>(Settings.playerRoster());
    private int left;
    private int right;
    private int nameWidth;
    private int columnWidth;
    private java.util.List<String> visibleNames = java.util.List.of();
    private String draft = "";
    private String error = "";
    private int page;

    WhitelistScreen(Screen parent) {
        super(Component.literal("Liste commune des joueurs"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int center = width / 2;
        int panelWidth = Math.min(480, width - 16);
        left = center - panelWidth / 2;
        right = left + panelWidth;
        nameWidth = Math.min(108, Math.max(50, panelWidth / 4));
        columnWidth = (panelWidth - nameWidth - 23) / FAMILIES.length;
        int rows = Math.max(1, (height - FIRST_ROW - 70) / ROW_HEIGHT);
        int pages = Math.max(1, (players.size() + rows - 1) / rows);
        page = Math.clamp(page, 0, pages - 1);

        EditBox name = addRenderableWidget(new EditBox(font, left, 33, panelWidth - 68, 20,
            Component.literal("Pseudo Minecraft")));
        name.setMaxLength(32);
        name.setValue(draft);
        name.setResponder(value -> {
            draft = value;
            error = "";
        });
        addRenderableWidget(Button.builder(Component.literal("Ajouter"), ignored -> addPlayer(rows))
            .bounds(right - 64, 33, 64, 20).build());

        var names = new ArrayList<>(players.keySet());
        int first = page * rows;
        visibleNames = names.subList(first, Math.min(first + rows, names.size()));
        for (int i = 0; i < visibleNames.size(); i++) {
            String player = visibleNames.get(i);
            int y = FIRST_ROW + i * ROW_HEIGHT;
            for (Slayer family : FAMILIES) {
                Checkbox box = Checkbox.builder(Component.empty(), font)
                    .pos(0, y + 1).selected(players.get(player).contains(family))
                    .tooltip(Tooltip.create(Component.literal(player + " · " + family.title)))
                    .onValueChange((checkbox, enabled) -> setEnabled(player, family, enabled)).build();
                box.setX(columnCenter(family.ordinal()) - box.getWidth() / 2);
                addRenderableWidget(box);
            }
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

    private int columnCenter(int index) {
        return left + nameWidth + index * columnWidth + columnWidth / 2;
    }

    private void setEnabled(String player, Slayer family, boolean enabled) {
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
        graphics.text(font, "Pseudo", left + 3, 79, 0xFFFFFFFF, true);
        for (int i = 0; i < FAMILIES.length; i++) {
            int center = columnCenter(i);
            PORTRAITS[i].draw(graphics, center - 8, 58);
            String label = font.plainSubstrByWidth(FAMILIES[i].title, columnWidth - 2);
            graphics.centeredText(font, label, center, 79, 0xFFFFFFFF);
        }
        graphics.fill(left, FIRST_ROW - 3, right, FIRST_ROW - 2, 0xFF707070);
        for (int i = 0; i < visibleNames.size(); i++) {
            int y = FIRST_ROW + i * ROW_HEIGHT;
            String display = font.plainSubstrByWidth(visibleNames.get(i), nameWidth - 6);
            graphics.text(font, display, left + 3, y + 6, 0xFFFFFFFF, true);
            graphics.fill(left, y + ROW_HEIGHT - 1, right, y + ROW_HEIGHT, 0x55888888);
        }
        if (!error.isEmpty()) graphics.centeredText(font, error, width / 2, height - 43, 0xFFFF7777);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
