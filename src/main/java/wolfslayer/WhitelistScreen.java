package wolfslayer;

import java.io.IOException;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;

final class WhitelistScreen extends Screen {
    private final Screen parent;
    private String draft = String.join(", ", Settings.whitelistedPlayers());
    private String error = "";

    WhitelistScreen(Screen parent) {
        super(Component.literal("Liste blanche des joueurs"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int center = width / 2;
        int fieldWidth = Math.min(360, width - 24);
        EditBox names = addRenderableWidget(new EditBox(font, center - fieldWidth / 2, 54, fieldWidth, 20,
            Component.literal("Pseudos Minecraft")));
        names.setMaxLength(Math.max(4096, draft.length()));
        names.setValue(draft);
        names.setResponder(value -> {
            draft = value;
            error = "";
        });
        addRenderableWidget(Button.builder(Component.literal("Enregistrer"), ignored -> save())
            .bounds(center - 104, height - 33, 100, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), ignored -> onClose())
            .bounds(center + 4, height - 33, 100, 20).build());
        setInitialFocus(names);
    }

    private void save() {
        try {
            Settings.setWhitelist(draft);
            onClose();
        } catch (IllegalArgumentException ex) {
            error = "Pseudo invalide (1 à 16 lettres, chiffres ou _).";
        } catch (IOException | SecurityException ex) {
            error = "Impossible d’enregistrer la liste blanche.";
            LoggerFactory.getLogger("WolfSlayerPossession").warn("Could not save player whitelist", ex);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, getTitle(), width / 2, 14, 0xFFFFFFFF);
        graphics.centeredText(font, "Sépare les pseudos par des virgules.", width / 2, 34, 0xFFFFFFFF);
        if (!error.isEmpty()) graphics.centeredText(font, error, width / 2, height - 49, 0xFFFF7777);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
