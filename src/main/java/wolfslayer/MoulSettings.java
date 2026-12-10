package wolfslayer;

import java.io.IOException;
import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.util.List;
import java.util.ServiceConfigurationError;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.fabricmc.loader.api.FabricLoader;
import io.github.notenoughupdates.moulconfig.Config;
import io.github.notenoughupdates.moulconfig.Social;
import io.github.notenoughupdates.moulconfig.common.MyResourceLocation;
import io.github.notenoughupdates.moulconfig.observer.GetSetter;
import io.github.notenoughupdates.moulconfig.observer.Property;
import io.github.notenoughupdates.moulconfig.annotations.Accordion;
import io.github.notenoughupdates.moulconfig.annotations.Category;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorBoolean;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorButton;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorSlider;
import io.github.notenoughupdates.moulconfig.annotations.ConfigOption;
import io.github.notenoughupdates.moulconfig.common.text.StructuredText;
import io.github.notenoughupdates.moulconfig.gui.CloseEventListener;
import io.github.notenoughupdates.moulconfig.gui.GuiContext;
import io.github.notenoughupdates.moulconfig.gui.GuiElementComponent;
import io.github.notenoughupdates.moulconfig.gui.MoulConfigEditor;
import io.github.notenoughupdates.moulconfig.platform.MoulConfigPlatform;
import io.github.notenoughupdates.moulconfig.platform.MoulConfigScreenComponent;
import io.github.notenoughupdates.moulconfig.processor.BuiltinMoulConfigGuis;
import io.github.notenoughupdates.moulconfig.processor.ConfigProcessorDriver;
import io.github.notenoughupdates.moulconfig.processor.MoulConfigProcessor;
import org.slf4j.LoggerFactory;
import wolfslayer.Settings.Feature;
import wolfslayer.SharedSlayerSettings.Option;

public final class MoulSettings extends Config {
    @Category(name = "general.title", desc = "moul.general_help") public final General general = new General(this);
    @Category(name = "moul.friend", desc = "moul.players_help") public final Friend friend = new Friend(this);
    @Category(name = "slayer.zombie", desc = "moul.family_help") public final Profile zombie = new Profile(this, Slayer.ZOMBIE);
    @Category(name = "slayer.spider", desc = "moul.family_help") public final Profile spider = new Profile(this, Slayer.SPIDER);
    @Category(name = "slayer.wolf", desc = "moul.family_help") public final WolfProfile wolf = new WolfProfile(this);
    @Category(name = "slayer.enderman", desc = "moul.family_help") public final Profile enderman = new Profile(this, Slayer.ENDERMAN);
    @Category(name = "slayer.blaze", desc = "moul.family_help") public final Profile blaze = new Profile(this, Slayer.BLAZE);
    @Category(name = "slayer.vampire", desc = "moul.family_help") public final Profile vampire = new Profile(this, Slayer.VAMPIRE);

    private final List<Profile> profiles = List.of(zombie, spider, wolf, enderman, blaze, vampire);
    private final Screen previous;
    private Screen screen;
    private final List<Social> headerButtons = List.of(new Social() {
        @Override public void onClick() {
            Minecraft.getInstance().gui.setScreen(new LanguageScreen(screen, () -> open(previous)));
        }

        @Override public List<StructuredText> getTooltip() {
            return List.of(MoulConfigPlatform.wrap(Component.literal(I18n.t("language.title"))));
        }

        @Override public MyResourceLocation getIcon() {
            return new MyResourceLocation("wolf_slayer_possession", "textures/gui/language_gear.png");
        }
    });

    private MoulSettings(Screen previous) {
        this.previous = previous;
    }

    static Screen open(Screen previous) {
        if (MenuStyle.isClassic() || !FabricLoader.getInstance().isModLoaded("fabric-language-kotlin")) {
            return new SettingsScreen(previous, Slayer.WOLF);
        }
        try {
            return new MoulSettings(previous).createScreen();
        } catch (LinkageError | RuntimeException | ServiceConfigurationError error) {
            LoggerFactory.getLogger("All-Slayer-Mod").warn("Could not open MoulConfig beta", error);
            return new SettingsScreen(previous, Slayer.WOLF);
        }
    }

    private Screen createScreen() {
        profiles.forEach(Profile::load);
        var processor = new MoulConfigProcessor<MoulSettings>(this) {
            @Override
            public void beginCategory(Object base, Field field, String name, String description) {
                super.beginCategory(base, field, I18n.t(name), I18n.t(description));
            }

            @Override
            public void emitOption(Object base, Field field, ConfigOption option) {
                super.emitOption(base, field, localized(option));
            }

            @Override
            public void beginAccordion(Object base, Field field, ConfigOption option, int id) {
                super.beginAccordion(base, field, localized(option), id);
            }
        };
        BuiltinMoulConfigGuis.addProcessors(processor);
        var driver = new ConfigProcessorDriver(processor);
        driver.checkExpose = false;
        driver.processConfig(this);
        var context = new GuiContext(new GuiElementComponent(new MoulConfigEditor<>(processor)));
        screen = new MoulConfigScreenComponent(Component.literal("All-Slayer-Mod"), context, previous) {
            private boolean reopen;

            @Override
            protected void init() {
                super.init();
                if (reopen) {
                    profiles.forEach(Profile::load);
                    reopen = false;
                }
            }

            @Override
            public void onClose() {
                if (context.onBeforeClose() == CloseEventListener.CloseAction.NO_OBJECTIONS_TO_CLOSE) {
                    Minecraft.getInstance().gui.setScreen(previous);
                }
            }

            @Override
            public void removed() {
                super.removed();
                saveNow();
                reopen = true;
            }
        };
        return screen;
    }

    private static ConfigOption localized(ConfigOption option) {
        return new ConfigOption() {
            @Override public String name() { return I18n.t(option.name()); }
            @Override public String desc() { return I18n.t(option.desc()); }
            @Override public Class<? extends Annotation> annotationType() { return ConfigOption.class; }
        };
    }

    @Override
    public List<Social> getSocials() { return headerButtons; }

    @Override
    public StructuredText getTitle() {
        String version = FabricLoader.getInstance().getModContainer("wolf_slayer_possession")
            .map(mod -> " v" + mod.getMetadata().getVersion().getFriendlyString()).orElse("");
        return MoulConfigPlatform.wrap(Component.literal("All-Slayer-Mod" + version));
    }

    @Override
    public void saveNow() {
        try {
            saveProfiles();
        } catch (IOException | SecurityException error) {
            var client = Minecraft.getInstance();
            client.gui.hud.getChat().addClientSystemMessage(Component.literal(I18n.t("settings.error")));
            LoggerFactory.getLogger("All-Slayer-Mod").warn("Could not save MoulConfig settings", error);
        }
    }

    private void saveProfiles() throws IOException {
        for (Profile profile : profiles) profile.save();
    }

    private void applyGeneral() {
        try {
            saveProfiles();
            SharedSlayerSettings.applyToAll(general.health, general.cocoon, general.thickness);
            profiles.forEach(Profile::load);
            Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(
                Component.literal(I18n.t("moul.general_applied")));
        } catch (IOException | SecurityException error) {
            Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(
                Component.literal(I18n.t("settings.error")));
            LoggerFactory.getLogger("All-Slayer-Mod").warn("Could not save general settings", error);
        }
    }

    private void switchInterface(boolean classic) {
        if (MenuStyle.isClassic() == classic) return;
        try {
            saveProfiles();
            MenuStyle.setClassic(classic);
            Minecraft.getInstance().gui.setScreen(open(previous));
        } catch (IOException | SecurityException error) {
            Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(
                Component.literal(I18n.t("settings.error")));
            LoggerFactory.getLogger("All-Slayer-Mod").warn("Could not switch settings interface", error);
        }
    }

    private Runnable link(Function<Screen, Screen> factory) {
        return () -> Minecraft.getInstance().gui.setScreen(factory.apply(screen));
    }

    public static final class General {
        @ConfigOption(name = "feature.health", desc = "feature.health_help")
        @ConfigEditorBoolean public boolean health;
        @ConfigOption(name = "cocoon.toggle", desc = "feature.cocoon_help")
        @ConfigEditorBoolean public boolean cocoon;
        @ConfigOption(name = "line.thickness", desc = "line.thickness_help")
        @ConfigEditorSlider(minValue = 1, maxValue = 10, minStep = 1) public int thickness;
        @ConfigOption(name = "general.apply", desc = "general.warning")
        @ConfigEditorButton(buttonText = "✓") public final Runnable apply;
        @ConfigOption(name = "nav.loot", desc = "moul.loot_help")
        @ConfigEditorButton(buttonText = "↗") public final Runnable loot;
        @ConfigOption(name = "nav.hud", desc = "moul.hud_help")
        @ConfigEditorButton(buttonText = "↗") public final Runnable hud;
        @ConfigOption(name = "moul.classic", desc = "moul.classic_help")
        @ConfigEditorBoolean public final Property<Boolean> classic;

        General(MoulSettings owner) {
            apply = owner::applyGeneral;
            loot = owner.link(screen -> new DropSettingsScreen(screen, Slayer.WOLF));
            hud = owner.link(screen -> SettingsScreen.hudLayout(screen, Slayer.WOLF));
            classic = Property.wrap(new GetSetter<Boolean>() {
                @Override public Boolean get() { return MenuStyle.isClassic(); }
                @Override public void set(Boolean value) { owner.switchInterface(value); }
            });
            load();
        }

        void load() {
            health = SharedSlayerSettings.enabled(null, Option.HEALTH, Settings.enabled(Slayer.WOLF, Feature.HEALTH));
            cocoon = SharedSlayerSettings.enabled(null, Option.COCOON, DropAlerts.preference().cocoon());
            thickness = SharedSlayerSettings.thickness(null, Settings.lineThickness(Slayer.WOLF));
        }
    }

    public static final class Friend {
        @ConfigOption(name = "nav.players", desc = "moul.players_help")
        @ConfigEditorButton(buttonText = "↗") public final Runnable players;

        Friend(MoulSettings owner) {
            players = owner.link(WhitelistScreen::new);
        }
    }

    public static class Profile {
        @ConfigOption(name = "feature.tracking", desc = "feature.tracking_help")
        @ConfigEditorBoolean public boolean tracking;
        @ConfigOption(name = "feature.direction", desc = "feature.direction_help")
        @ConfigEditorBoolean public boolean direction;
        @ConfigOption(name = "feature.hud", desc = "feature.hud_help")
        @ConfigEditorBoolean public boolean hud;
        @ConfigOption(name = "feature.health", desc = "feature.health_help")
        @ConfigEditorBoolean public boolean health;
        @ConfigOption(name = "cocoon.toggle", desc = "feature.cocoon_help")
        @ConfigEditorBoolean public boolean cocoon;
        @ConfigOption(name = "feature.mechanics", desc = "feature.mechanics_help")
        @ConfigEditorBoolean public boolean mechanics;
        @ConfigOption(name = "section.combat_options", desc = "mechanic.options_help")
        @ConfigEditorButton(buttonText = "↗") public final Runnable combatOptions;
        @ConfigOption(name = "line.thickness", desc = "line.thickness_help")
        @ConfigEditorSlider(minValue = 1, maxValue = 10, minStep = 1) public int thickness;
        @ConfigOption(name = "target.color", desc = "target.color_help")
        @ConfigEditorButton(buttonText = "↗") public final Runnable targetColor;
        @ConfigOption(name = "health.color", desc = "health.color_help")
        @ConfigEditorButton(buttonText = "↗") public final Runnable healthColor;
        @ConfigOption(name = "nav.loot", desc = "moul.loot_help")
        @ConfigEditorButton(buttonText = "↗") public final Runnable loot;

        final Slayer family;

        Profile(MoulSettings owner, Slayer family) {
            this.family = family;
            combatOptions = owner.link(screen -> new CombatOptionsScreen(screen, family));
            targetColor = owner.link(screen -> new ColorScreen(screen, family, false));
            healthColor = owner.link(screen -> new ColorScreen(screen, family, true));
            loot = owner.link(screen -> new DropSettingsScreen(screen, family));
        }

        void load() {
            tracking = Settings.enabled(family, Feature.TRACKING);
            direction = Settings.enabled(family, Feature.DIRECTION);
            hud = Settings.enabled(family, Feature.HUD);
            health = Settings.enabled(family, Feature.HEALTH);
            cocoon = Settings.enabled(family, Feature.COCOON);
            mechanics = Settings.enabled(family, Feature.MECHANICS);
            thickness = Settings.lineThickness(family);
        }

        void save() throws IOException {
            save(Feature.TRACKING, tracking);
            save(Feature.DIRECTION, direction);
            save(Feature.HUD, hud);
            save(Feature.HEALTH, health);
            save(Feature.COCOON, cocoon);
            save(Feature.MECHANICS, mechanics);
            Settings.setLineThickness(family, thickness);
        }

        void save(Feature feature, boolean enabled) throws IOException {
            if (Settings.enabled(family, feature) == enabled) return;
            Settings.toggle(family, feature);
            if (family == Slayer.WOLF) Tracker.settingsChanged(feature);
            if (feature == Feature.TRACKING) SlayerTracker.settingsChanged(family);
        }
    }

    public static final class WolfProfile extends Profile {
        @ConfigOption(name = "section.possession", desc = "moul.possession_help")
        @Accordion public final Possession possession = new Possession();

        WolfProfile(MoulSettings owner) {
            super(owner, Slayer.WOLF);
        }

        @Override
        void load() {
            super.load();
            possession.highlight = Settings.enabled(family, Feature.HIGHLIGHT);
            possession.name = Settings.enabled(family, Feature.NAME);
            possession.ghost = Settings.enabled(family, Feature.GHOST);
            possession.teleport = Settings.enabled(family, Feature.TELEPORT);
            possession.volley = Settings.enabled(family, Feature.VOLLEY);
        }

        @Override
        void save() throws IOException {
            super.save();
            save(Feature.HIGHLIGHT, possession.highlight);
            save(Feature.NAME, possession.name);
            save(Feature.GHOST, possession.ghost);
            save(Feature.TELEPORT, possession.teleport);
            save(Feature.VOLLEY, possession.volley);
        }
    }

    public static final class Possession {
        @ConfigOption(name = "feature.highlight", desc = "feature.highlight_help")
        @ConfigEditorBoolean public boolean highlight;
        @ConfigOption(name = "feature.name", desc = "feature.name_help")
        @ConfigEditorBoolean public boolean name;
        @ConfigOption(name = "feature.ghost", desc = "feature.ghost_help")
        @ConfigEditorBoolean public boolean ghost;
        @ConfigOption(name = "feature.teleport", desc = "feature.teleport_help")
        @ConfigEditorBoolean public boolean teleport;
        @ConfigOption(name = "feature.volley", desc = "feature.volley_help")
        @ConfigEditorBoolean public boolean volley;
    }
}
