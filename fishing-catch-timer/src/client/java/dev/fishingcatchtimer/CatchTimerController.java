package dev.fishingcatchtimer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.player.Player;
import net.minecraft.util.Util;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Owns the local fishing state machine; it never changes server-side fishing mechanics. */
public final class CatchTimerController {
    public enum State { WAITING, APPROACHING, READY, BITING, CANCELLED }

    private static State state = State.WAITING;
    private static UUID trackedBobber;
    private static long countdownStartedAt;
    private static long countdownEndsAt;
    private static long stateUntil;
    private static long lastTickAt;
    private static final Set<Double> firedWarnings = new HashSet<>();

    private CatchTimerController() {}

    public static void tick(Minecraft client) {
        long now = Util.getMillis();
        lastTickAt = now;
        if (client.player == null || client.level == null) {
            clear();
            return;
        }

        FishingHook hook = findLocalBobber(client);
        if (hook == null) {
            if (trackedBobber != null) {
                if (state == State.BITING) {
                    stateUntil = now + 1100;
                    // Keep the confirmed bite on screen briefly after the server removes the hook.
                } else {
                    state = State.CANCELLED;
                    stateUntil = now + 900;
                }
                trackedBobber = null;
            } else if ((state == State.CANCELLED || state == State.BITING || state == State.READY) && now >= stateUntil) {
                state = State.WAITING;
                firedWarnings.clear();
            }
            return;
        }

        ensureTracked(hook, now);
        boolean biting = hook.getEntityData().get(FishingHookAccessor.fishingcatchtimer$getDataBiting());
        if (biting) {
            if (state != State.BITING) {
                state = State.BITING;
                stateUntil = now + 1500;
                playBite(client.player);
            } else {
                stateUntil = now + 1500;
            }
            return;
        }

        if (state == State.BITING) {
            if (now >= stateUntil) {
                state = State.WAITING;
                firedWarnings.clear();
            }
            return;
        }

        if (state == State.APPROACHING) {
            double remaining = Math.max(0.0, (countdownEndsAt - now) / 1000.0);
            for (double warning : FishingCatchTimerClient.config().warningSeconds) {
                if (remaining <= warning && firedWarnings.add(warning)) {
                    playWarning(client.player, warning);
                }
            }
            if (now >= countdownEndsAt) {
                state = State.READY;
                stateUntil = now + 1500;
                playReady(client.player);
            }
        } else if (state == State.READY && now >= stateUntil) {
            state = State.WAITING;
            firedWarnings.clear();
        } else if (state == State.CANCELLED && now >= stateUntil) {
            state = State.WAITING;
        }
    }

    /** Called by the ClientLevel mixin for minecraft:fishing particles only. */
    public static void onFishingParticle(ClientLevel level, double x, double y, double z) {
        Minecraft client = Minecraft.getInstance();
        if (client.level != level || client.player == null) return;

        FishingHook hook = findLocalBobber(client);
        if (hook == null) return;

        long now = Util.getMillis();
        ensureTracked(hook, now);
        double dx = hook.getX() - x;
        double dy = hook.getY() - y;
        double dz = hook.getZ() - z;
        double radius = FishingCatchTimerClient.config().particleRadius;
        if (dx * dx + dy * dy + dz * dz > radius * radius) return;

        if (state == State.WAITING || state == State.CANCELLED) {
            state = State.APPROACHING;
            countdownStartedAt = now;
            countdownEndsAt = now + Math.round(FishingCatchTimerClient.config().biteWindowSeconds * 1000.0);
            firedWarnings.clear();
            playStart(client.player);
        }
    }

    public static boolean shouldRender() {
        if (state == State.CANCELLED || state == State.BITING || state == State.READY) return lastTickAt <= stateUntil;
        return trackedBobber != null;
    }

    public static String statusLabel() {
        return switch (state) {
            case WAITING -> "WAITING FOR FISH";
            case APPROACHING -> "FISH APPROACHING";
            case READY -> "BITE WINDOW";
            case BITING -> "BITE DETECTED";
            case CANCELLED -> "CAST RESET";
        };
    }

    public static String timerLabel() {
        if (state == State.APPROACHING) return String.format(java.util.Locale.ROOT, "%.1fs", remainingSeconds());
        return switch (state) {
            case WAITING -> "—";
            case READY -> "0.0s";
            case BITING -> "NOW!";
            case CANCELLED -> "—";
            case APPROACHING -> "";
        };
    }

    public static double remainingSeconds() {
        return Math.max(0.0, (countdownEndsAt - Util.getMillis()) / 1000.0);
    }

    public static double progress() {
        if (state != State.APPROACHING) return 0.0;
        long total = Math.max(1L, countdownEndsAt - countdownStartedAt);
        return Math.max(0.0, Math.min(1.0, 1.0 - (double) (countdownEndsAt - Util.getMillis()) / total));
    }

    public static int accentColor() {
        return switch (state) {
            case WAITING -> 0xFF6E8AA8;
            case APPROACHING -> 0xFF40D6B0;
            case READY -> 0xFFFFC15C;
            case BITING -> 0xFFFF6E70;
            case CANCELLED -> 0xFF8D9AA8;
        };
    }

    private static FishingHook findLocalBobber(Minecraft client) {
        if (client.level == null || client.player == null) return null;
        for (Entity entity : client.level.entitiesForRendering()) {
            if (entity instanceof FishingHook hook && hook.getPlayerOwner() == client.player) return hook;
        }
        return null;
    }

    private static void ensureTracked(FishingHook hook, long now) {
        UUID uuid = hook.getUUID();
        if (!uuid.equals(trackedBobber)) {
            trackedBobber = uuid;
            state = State.WAITING;
            countdownStartedAt = 0L;
            countdownEndsAt = 0L;
            stateUntil = now;
            firedWarnings.clear();
        }
    }

    private static void clear() {
        state = State.WAITING;
        trackedBobber = null;
        countdownStartedAt = 0L;
        countdownEndsAt = 0L;
        stateUntil = 0L;
        firedWarnings.clear();
    }

    private static void playStart(Player player) {
        play(player, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.35f);
    }

    private static void playWarning(Player player, double threshold) {
        play(player, SoundEvents.BELL_RESONATE, threshold < 0.75 ? 1.45f : 1.15f);
    }

    private static void playReady(Player player) {
        play(player, SoundEvents.NOTE_BLOCK_PLING.value(), 1.55f);
    }

    private static void playBite(Player player) {
        play(player, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f);
    }

    private static void play(Player player, net.minecraft.sounds.SoundEvent sound, float pitch) {
        double volume = FishingCatchTimerClient.config().soundVolume;
        if (FishingCatchTimerClient.config().soundAlerts && volume > 0.0) {
            player.playSound(sound, (float) volume, pitch);
        }
    }
}
