package dev.fishingcatchtimer;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class FishingCatchTimerClient implements ClientModInitializer {
    public static final String MOD_ID = "fishingcatchtimer";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static CatchTimerConfig config;
    private static KeyMapping openConfigKey;

    public static CatchTimerConfig config() {
        return config;
    }

    @Override
    public void onInitializeClient() {
        config = CatchTimerConfig.load();

        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath(MOD_ID, "controls")
        );
        openConfigKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.fishingcatchtimer.open_config",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_O,
                category
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openConfigKey.consumeClick()) {
                client.gui.setScreen(new FishingCatchTimerScreen(client.gui.screen()));
            }
            CatchTimerController.tick(client);
        });

        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "catch_timer"),
                FishingCatchTimerClient::renderHud
        );

        LOGGER.info("Fishing Catch Timer initialized. Press O to configure.");
    }

    private static void renderHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        if (config == null || !config.visualAlerts || !CatchTimerController.shouldRender()) return;

        Minecraft client = Minecraft.getInstance();
        double scale = config.hudScale;
        int logicalWidth = 174;
        int logicalHeight = 49;
        int viewportWidth = (int) (graphics.guiWidth() / scale);
        int viewportHeight = (int) (graphics.guiHeight() / scale);
        int margin = 10;

        int x = config.hudAnchor.endsWith("right") ? viewportWidth - logicalWidth - margin : margin;
        int y = config.hudAnchor.startsWith("bottom") ? viewportHeight - logicalHeight - margin : margin;

        String status = CatchTimerController.statusLabel();
        String timer = CatchTimerController.timerLabel();
        int accent = CatchTimerController.accentColor();
        double progress = CatchTimerController.progress();

        graphics.pose().pushMatrix();
        graphics.pose().scale((float) scale, (float) scale);

        // Dark translucent panel, accent edge, and a compact progress rail.
        graphics.fill(x, y, x + logicalWidth, y + logicalHeight, 0xE9111925);
        graphics.fill(x, y, x + 3, y + logicalHeight, accent);
        graphics.fill(x + 10, y + 37, x + logicalWidth - 10, y + 40, 0xFF344354);
        if (progress > 0.0) {
            int railWidth = (int) ((logicalWidth - 20) * Math.max(0.0, Math.min(1.0, progress)));
            graphics.fill(x + 10, y + 37, x + 10 + railWidth, y + 40, accent);
        }

        graphics.text(client.font, "FISHING CATCH TIMER", x + 10, y + 7, 0xFF9DAFC2, false);
        graphics.text(client.font, status, x + 10, y + 22, 0xFFFFFFFF, true);
        graphics.text(client.font, timer, x + logicalWidth - client.font.width(timer) - 11, y + 20, accent, true);

        graphics.pose().popMatrix();
    }
}
