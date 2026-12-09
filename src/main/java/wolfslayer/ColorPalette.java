package wolfslayer;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

final class ColorPalette {
    private record Preset(String key, int rgb) {}

    private static final List<Preset> PRESETS = List.of(
        new Preset("color.white", 0xFFFFFF), new Preset("color.gray", 0xA8A8A8),
        new Preset("color.black", 0x000000), new Preset("color.red", 0xFF4545),
        new Preset("color.orange", 0xFF9933), new Preset("color.yellow", 0xFFD75E),
        new Preset("color.lime", 0xA6EC46), new Preset("color.green", 0x68F06B),
        new Preset("color.cyan", 0x37E5FA), new Preset("color.blue", 0x5599FF),
        new Preset("color.purple", 0xAA70FF), new Preset("color.pink", 0xFF70CA));

    private ColorPalette() {}

    static List<Button> swatches(EditBox hexField, int left, int y, int width) {
        int gap = 3;
        int buttonWidth = (width - (PRESETS.size() - 1) * gap) / PRESETS.size();
        int usedWidth = PRESETS.size() * (buttonWidth + gap) - gap;
        int x = left + (width - usedWidth) / 2;
        var buttons = new ArrayList<Button>();
        for (Preset preset : PRESETS) {
            String hex = Settings.hexColor(preset.rgb());
            String name = I18n.t(preset.key());
            Button button = Button.builder(Component.literal("■").withColor(preset.rgb()),
                ignored -> hexField.setValue(hex))
                .bounds(x, y, buttonWidth, 19)
                .createNarration(ignored -> Component.literal(name + " " + hex))
                .tooltip(Tooltip.create(Component.literal(name + " · " + hex)))
                .build();
            buttons.add(button);
            x += buttonWidth + gap;
        }
        return buttons;
    }
}
