# Fishing Catch Timer

A client-side Fabric mod and matching browser configurator for Minecraft Java 26.3.

## What it does

- Watches for `minecraft:fishing` particles near the local player's fishing bobber.
- Starts a configurable estimated countdown when the approach trail is detected.
- Reads the bobber's synchronized `DATA_BITING` flag to distinguish the actual bite from the countdown estimate.
- Shows WAITING, FISH APPROACHING, BITE WINDOW, BITE DETECTED, and CAST RESET HUD states.
- Plays distinct start, warning, ready, and bite sounds.
- Resets when the local bobber disappears or a new cast is detected.
- Saves settings to `config/fishingcatchtimer.json`.
- Includes an in-game settings screen (default key: **O**) and a standalone web configurator with a preview and JSON import/export.

The mod is client-only. It does not alter loot, server state, fishing mechanics, or packet traffic, and it does not need to be installed on a server.

## Requirements

- Minecraft Java **26.3**
- Java **25** for Gradle and the game
- Fabric Loader **0.20.1 or newer**
- Fabric API for Minecraft 26.3

This project uses the current 26.3-era Fabric API shape (including the HUD element registry and key mapping API) and Mojang's current class names. The current Fabric docs show the key mapping category/key registration approach and the `GuiGraphicsExtractor` HUD entrypoint used here.

## Build the mod

From this folder:

```sh
./gradlew build
```

On Windows:

```bat
gradlew.bat build
```

The included `gradlew` and `gradlew.bat` scripts are small bootstrap launchers: on first use they download the official Gradle 9.6 distribution, then run the build. You need an internet connection for the first build so Gradle and the Minecraft/Fabric dependencies can be resolved.

The built mod JAR is written to:

```text
build/libs/fishing-catch-timer-1.0.0.jar
```

To launch the development client:

```sh
./gradlew runClient
```

## Install

1. Build the project, or use a JAR built by your own CI/build machine.
2. Put `fishing-catch-timer-1.0.0.jar` in the `mods` folder of a Minecraft 26.3 Fabric instance.
3. Make sure that instance also has Fabric API installed.
4. Start the game. Press **O** in-world to open the mod settings, or change the key in Options → Controls → Key Binds → Fishing Catch Timer.

The mod writes its active configuration to:

```text
.minecraft/config/fishingcatchtimer.json
```

For mod managers or custom launchers, use the config folder belonging to that specific instance rather than the global `.minecraft` directory.

## Web configurator

Open `web/index.html` in a modern browser. It is self-contained and requires no Node.js, web server, login, or external libraries. (A local server is optional; for example, `python -m http.server 8000 --directory web`.)

The configurator supports:

- Bite-window tuning from 0.5 to 8 seconds.
- Up to two warning thresholds, sorted from highest to lowest.
- Visual and sound alert toggles, volume, HUD anchor/scale, and particle detection radius.
- A simulated HUD countdown with warning tones and cancel/reset behavior.
- JSON import, copy, and download as `fishingcatchtimer.json`.

After downloading, copy the JSON file into the instance's `config` folder. The browser stores the last-used configuration locally in that browser profile. The preview is only a simulation; the in-game mod is what receives the Minecraft particle and bobber events.

## Default configuration

```json
{
  "biteWindowSeconds": 2.5,
  "warningSeconds": [1.5, 0.5],
  "visualAlerts": true,
  "soundAlerts": true,
  "soundVolume": 0.75,
  "hudAnchor": "top_right",
  "hudScale": 1.0,
  "particleRadius": 7.0
}
```

The same file is included at `web/config.default.json`.

## Detection notes and tuning

`minecraft:fishing` is the bubble/trail particle used for an approaching fish. The mod filters those particle events against the position of the local player's own bobber, then starts the estimate. The actual bite indicator comes from the bobber's synced biting flag, so the timer reaching zero is intentionally shown as **BITE WINDOW**, not falsely reported as a confirmed catch.

The bite window is an estimate, not a server guarantee. Different server configurations, latency, fishing enchantments, and custom fishing plugins can change how the cue lines up with the bite. Tune the bite window and particle radius for the server you play on. The standard vanilla particle cue is required; servers that replace or suppress it may not trigger the countdown.

## Development notes

- Main logic: `src/client/java/dev/fishingcatchtimer/CatchTimerController.java`
- Particle observer: `src/client/java/dev/fishingcatchtimer/mixin/ClientLevelParticleMixin.java`
- Synced bite flag accessor: `src/client/java/dev/fishingcatchtimer/FishingHookAccessor.java`
- HUD and key registration: `src/client/java/dev/fishingcatchtimer/FishingCatchTimerClient.java`
- In-game settings: `src/client/java/dev/fishingcatchtimer/FishingCatchTimerScreen.java`
- Configuration schema: `src/client/java/dev/fishingcatchtimer/CatchTimerConfig.java`
- Browser companion: `web/index.html`

## Verification status

The browser configurator and JSON schema can be checked locally without Minecraft. This source bundle was not compiled into a JAR in the creation environment: that environment only had Java 21, while Minecraft 26.3's build/runtime toolchain requires Java 25, and it could not download the Gradle/Minecraft dependencies. Run the build steps above with Java 25 to produce and test the actual game JAR before distributing it.

## License

MIT. See `LICENSE`.
