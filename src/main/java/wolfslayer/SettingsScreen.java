package wolfslayer;

import java.io.IOException;
import java.util.EnumMap;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;

final class SettingsScreen extends Screen {
    private final Screen parent;
    private final EnumMap<Settings.Feature, Button> buttons = new EnumMap<>(Settings.Feature.class);
    private String saveError = "";

    SettingsScreen(Screen screen) {
        super(Component.literal("Wolf Slayer Possession"));
        this.parent = screen;
    }

    protected void init() {
        this.buttons.clear();
        int i = this.width < 390 && this.height >= 220 ? 1 : 2;
        int j = Math.min(232, (this.width - 24 - (i - 1) * 8) / i);
        int k = i * j + (i - 1) * 8;
        int l = (this.width - k) / 2;
        Settings.Feature[] asettings$feature = Settings.Feature.values();
        int i1 = Math.max(19, Math.min(24, (this.height - 76) / ((asettings$feature.length + i - 1) / i)));

        for (int j1 = 0; j1 < asettings$feature.length; j1++) {
            Settings.Feature settings$feature = asettings$feature[j1];
            Button button = Button.builder(label(settings$feature), button1 -> this.change(settings$feature))
                .bounds(l + j1 % i * (j + 8), 36 + j1 / i * i1, j, 18)
                .build();
            button.setTooltip(Tooltip.create(Component.literal(settings$feature.help)));
            this.buttons.put(settings$feature, (Button)this.addRenderableWidget(button));
        }

        this.addRenderableWidget(
            Button.builder(Component.translatable("gui.done"), button1 -> this.onClose()).bounds((this.width - 120) / 2, this.height - 33, 120, 20).build()
        );
        this.refresh();
    }

    private void change(Settings.Feature settings$feature) {
        try {
            Settings.toggle(settings$feature);
            Tracker.settingsChanged(settings$feature);
            this.saveError = "";
        } catch (IOException | SecurityException ioexception) {
            this.saveError = "Impossible d’enregistrer la configuration.";
            LoggerFactory.getLogger("WolfSlayerPossession").warn("Could not save settings", ioexception);
        }

        this.refresh();
    }

    private void refresh() {
        this.buttons.forEach((settings$feature, button) -> {
            button.setMessage(label(settings$feature));
            button.active = settings$feature == Settings.Feature.TRACKING || Settings.enabled(Settings.Feature.TRACKING);
        });
    }

    private static Component label(Settings.Feature settings$feature) {
        return Component.literal(settings$feature.title + " : " + (Settings.enabled(settings$feature) ? "Oui" : "Non"));
    }

    public void extractRenderState(GuiGraphicsExtractor guigraphicsextractor, int i, int j, float f) {
        super.extractRenderState(guigraphicsextractor, i, j, f);
        guigraphicsextractor.centeredText(this.font, this.getTitle(), this.width / 2, 14, -1);
        if (!this.saveError.isEmpty()) {
            guigraphicsextractor.centeredText(this.font, this.saveError, this.width / 2, this.height - 49, -34953);
        }
    }

    public void onClose() {
        this.minecraft.gui.setScreen(this.parent);
    }
}
