package dev.fishingcatchtimer;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Lightweight, client-only settings screen. Press O in-game to open it. */
public final class FishingCatchTimerScreen extends Screen {
    private final Screen parent;

    public FishingCatchTimerScreen(Screen parent) {
        super(Component.literal("Fishing Catch Timer"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        CatchTimerConfig config = FishingCatchTimerClient.config();
        int contentWidth = Math.min(340, this.width - 24);
        int left = (this.width - contentWidth) / 2;
        int top = Math.max(48, (this.height - 260) / 2 + 24);
        int rowY = top + 34;
        int rowHeight = 23;
        int gap = 4;

        addOption(left, rowY, contentWidth, rowHeight, "Bite window: " + format(config.biteWindowSeconds) + " s  · click to cycle", () -> {
            config.biteWindowSeconds = config.biteWindowSeconds >= 8.0 ? 0.5 : Math.min(8.0, config.biteWindowSeconds + 0.25);
            refresh();
        });
        rowY += rowHeight + gap;

        addOption(left, rowY, contentWidth, rowHeight, "Warnings: " + warningLabel(config.warningSeconds), () -> {
            config.warningSeconds = nextWarningProfile(config.warningSeconds, config.biteWindowSeconds);
            refresh();
        });
        rowY += rowHeight + gap;

        addOption(left, rowY, contentWidth, rowHeight, "Visual HUD: " + onOff(config.visualAlerts), () -> {
            config.visualAlerts = !config.visualAlerts;
            refresh();
        });
        rowY += rowHeight + gap;

        addOption(left, rowY, contentWidth, rowHeight, "Sound alerts: " + onOff(config.soundAlerts), () -> {
            config.soundAlerts = !config.soundAlerts;
            refresh();
        });
        rowY += rowHeight + gap;

        addOption(left, rowY, contentWidth, rowHeight, "Sound volume: " + Math.round(config.soundVolume * 100) + "%", () -> {
            config.soundVolume = config.soundVolume >= 1.0 ? 0.0 : Math.min(1.0, config.soundVolume + 0.25);
            refresh();
        });
        rowY += rowHeight + gap;

        addOption(left, rowY, contentWidth, rowHeight, "HUD position: " + anchorLabel(config.hudAnchor), () -> {
            config.hudAnchor = switch (config.hudAnchor) {
                case "top_left" -> "top_right";
                case "top_right" -> "bottom_right";
                case "bottom_right" -> "bottom_left";
                default -> "top_left";
            };
            refresh();
        });
        rowY += rowHeight + gap;

        addOption(left, rowY, contentWidth, rowHeight, "HUD scale: " + format(config.hudScale) + "×", () -> {
            config.hudScale = config.hudScale >= 1.75 ? 0.65 : Math.min(1.75, config.hudScale + 0.1);
            refresh();
        });
        rowY += rowHeight + gap;

        addOption(left, rowY, contentWidth, rowHeight, "Particle detection radius: " + format(config.particleRadius) + " blocks", () -> {
            config.particleRadius = config.particleRadius >= 16.0 ? 2.0 : Math.min(16.0, config.particleRadius + 2.0);
            refresh();
        });
        rowY += rowHeight + gap + 5;

        int half = (contentWidth - 6) / 2;
        addRenderableWidget(Button.builder(Component.literal("Restore defaults"), button -> {
            config.reset();
            refresh();
        }).bounds(left, rowY, half, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), button -> onClose())
                .bounds(left + half + 6, rowY, half, 22).build());
    }

    private void addOption(int x, int y, int width, int height, String label, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), button -> {
            action.run();
            FishingCatchTimerClient.config().save();
        }).bounds(x, y, width, height).build());
    }

    private void refresh() {
        FishingCatchTimerClient.config().save();
        this.minecraft.gui.setScreen(new FishingCatchTimerScreen(parent));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        String title = "FISHING CATCH TIMER";
        String subtitle = "Fine-tune the particle countdown for your server and latency";
        graphics.text(this.font, title, (this.width - this.font.width(title)) / 2, 18, 0xFFECF4FC, true);
        graphics.text(this.font, subtitle, (this.width - this.font.width(subtitle)) / 2, 32, 0xFF91A7BC, false);
        String footer = "Press O to reopen  ·  settings save to config/fishingcatchtimer.json";
        graphics.text(this.font, footer, (this.width - this.font.width(footer)) / 2, this.height - 24, 0xFF7E93A8, false);
    }

    @Override
    public void onClose() {
        FishingCatchTimerClient.config().save();
        this.minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static String onOff(boolean value) {
        return value ? "ON" : "OFF";
    }

    private static String format(double value) {
        return String.format(java.util.Locale.ROOT, "%.2f", value).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    private static String anchorLabel(String value) {
        return switch (value) {
            case "top_left" -> "Top left";
            case "bottom_left" -> "Bottom left";
            case "bottom_right" -> "Bottom right";
            default -> "Top right";
        };
    }

    private static String warningLabel(List<Double> warningSeconds) {
        if (warningSeconds == null || warningSeconds.isEmpty()) return "Off";
        return String.join(" · ", warningSeconds.stream().map(FishingCatchTimerScreen::format).map(s -> s + "s").toList());
    }

    private static List<Double> nextWarningProfile(List<Double> current, double biteWindow) {
        double first = Math.max(0.25, Math.min(1.5, Math.floor((biteWindow - 0.25) * 4.0) / 4.0));
        double finalPoint = Math.min(0.5, first - 0.25);
        List<Double> twoStep = finalPoint >= 0.25 ? List.of(first, finalPoint) : List.of(first);
        double singlePoint = Math.max(0.25, Math.min(1.0, Math.floor((biteWindow - 0.25) * 4.0) / 4.0));
        List<List<Double>> profiles = new ArrayList<>();
        profiles.add(twoStep);
        List<Double> singleStep = List.of(singlePoint);
        if (!profiles.contains(singleStep)) profiles.add(singleStep);
        profiles.add(List.of());

        for (int i = 0; i < profiles.size(); i++) {
            if (profiles.get(i).equals(current)) {
                return new ArrayList<>(profiles.get((i + 1) % profiles.size()));
            }
        }
        return new ArrayList<>(profiles.get(0));
    }
}