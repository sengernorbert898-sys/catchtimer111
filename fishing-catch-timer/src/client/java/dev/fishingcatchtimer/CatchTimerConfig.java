package dev.fishingcatchtimer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Persistent client-side settings. The JSON shape is shared with the web configurator. */
public final class CatchTimerConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("fishingcatchtimer.json");

    public double biteWindowSeconds = 2.5;
    public List<Double> warningSeconds = new ArrayList<>(List.of(1.5, 0.5));
    public boolean visualAlerts = true;
    public boolean soundAlerts = true;
    public double soundVolume = 0.75;
    public String hudAnchor = "top_right";
    public double hudScale = 1.0;
    public double particleRadius = 7.0;

    public static CatchTimerConfig load() {
        CatchTimerConfig config = new CatchTimerConfig();
        if (Files.isRegularFile(FILE)) {
            try (Reader reader = Files.newBufferedReader(FILE)) {
                CatchTimerConfig loaded = GSON.fromJson(reader, CatchTimerConfig.class);
                if (loaded != null) config = loaded;
            } catch (Exception exception) {
                FishingCatchTimerClient.LOGGER.error("Could not read fishingcatchtimer.json; using defaults", exception);
            }
        }
        config.sanitize();
        config.save();
        return config;
    }

    public void save() {
        sanitize();
        try {
            Files.createDirectories(FILE.getParent());
            try (Writer writer = Files.newBufferedWriter(FILE)) {
                GSON.toJson(this, writer);
            }
        } catch (Exception exception) {
            FishingCatchTimerClient.LOGGER.error("Could not save fishingcatchtimer.json", exception);
        }
    }

    public void reset() {
        CatchTimerConfig defaults = new CatchTimerConfig();
        biteWindowSeconds = defaults.biteWindowSeconds;
        warningSeconds = new ArrayList<>(defaults.warningSeconds);
        visualAlerts = defaults.visualAlerts;
        soundAlerts = defaults.soundAlerts;
        soundVolume = defaults.soundVolume;
        hudAnchor = defaults.hudAnchor;
        hudScale = defaults.hudScale;
        particleRadius = defaults.particleRadius;
        save();
    }

    private void sanitize() {
        biteWindowSeconds = clamp(biteWindowSeconds, 0.5, 8.0, 2.5);
        soundVolume = clamp(soundVolume, 0.0, 1.0, 0.75);
        hudScale = clamp(hudScale, 0.65, 1.75, 1.0);
        particleRadius = clamp(particleRadius, 2.0, 16.0, 7.0);

        if (hudAnchor == null || !List.of("top_left", "top_right", "bottom_left", "bottom_right").contains(hudAnchor)) {
            hudAnchor = "top_right";
        }

        List<Double> cleaned = new ArrayList<>();
        if (warningSeconds != null) {
            for (Double warning : warningSeconds) {
                if (warning != null && Double.isFinite(warning) && warning > 0.0 && warning < biteWindowSeconds) {
                    cleaned.add(Math.min(7.5, warning));
                }
            }
        }
        cleaned.sort(Comparator.reverseOrder());
        warningSeconds = cleaned.stream().distinct().limit(2).toList();
        // Keep a mutable copy because the in-game screen cycles warning profiles.
        warningSeconds = new ArrayList<>(warningSeconds);
    }

    private static double clamp(double value, double min, double max, double fallback) {
        if (!Double.isFinite(value)) return fallback;
        return Math.max(min, Math.min(max, value));
    }
}
