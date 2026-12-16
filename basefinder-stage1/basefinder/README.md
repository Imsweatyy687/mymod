# BaseFinder (stage 1) for Minecraft 1.21.11

## Build
1. Install JDK 21.
2. In this folder run `./gradlew build` (Windows: `gradlew.bat build`). The first run downloads Minecraft.
3. The jar is `build/libs/basefinder-0.1.0.jar` (not the `-sources` jar, if there is one).

If Gradle cannot resolve a version, check the current values at https://fabricmc.net/develop
and update `gradle.properties`.

## Install
Install Fabric Loader for 1.21.11, then put the jar and Fabric API in the instance's `mods` folder.
Right Shift opens the GUI (rebind under Controls). Click a card for settings, its switch to toggle it.
Configs are saved in `config/basefinder/`.

## SusChunks signals (HUD letters)
- L: underground block light with no emitting block nearby.
- P: blocks that are usually player-placed, including sideways deepslate.
- G: unusually many vines, kelp, bamboo, cane or amethyst clusters compared with the 8 neighbours.
- E: flat air/solid walls exactly on a chunk border.

All are heuristics. Villages, mineshafts, ancient cities and other structures cause false positives.
The default scan range (Y -64 to 30) skips most surface noise.

## Client-side limits
Only chunks and blocks the server sends can be analysed, so range is capped by the server's view distance.
Anti-xray plugins can hide or fake underground blocks, and light data can be stale.
Many servers prohibit mods like this and ban for them; check the rules first.

## Status
Not compiled or tested in game. Remaining: 18 Base Finding modules (stage 2), 18 Visuals modules (stage 3).
New modules: extend `Module`, then register in `ModuleManager.init()`.
