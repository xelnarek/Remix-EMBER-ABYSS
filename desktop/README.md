# Remix EMBER ABYSS — Windows Hybrid 0.3.0

This standalone desktop module is the experimental native Windows port of Remix,
not the Unity game. Original Android source, Gradle configuration and saves are
not changed. Kotlin game simulation and OpenGL rendering are adapted to GLFW/LWJGL.
No APK, Android SDK, emulator, Firebase credentials, or external runtime download
is needed to **run** a packaged ZIP.

## Build and run (Windows x64)

Use PowerShell with a Windows x64 JDK 17+ (including jpackage).
From this directory:

    .\Build.ps1 -JdkHome 'C:\path\to\jdk-17' -Package -Smoke

The build resolves explicitly SHA-256-pinned jars from Maven Central, first reusing
the local Gradle cache and optional -SeedDirectory. With all deps cached use
-NoNetwork. The script compiles sources from scratch into a unique build directory,
runs 18 pure desktop checks and, with -Smoke -Package, launches the resulting
native EXE with an isolated smoke-test profile. A compatible OpenGL 3.3-capable
GPU/driver is required. The output shows the ZIP location and SHA-256.
For a JDK distribution with no jmods, supply -RuntimeImage with a working
Windows x64 Java runtime image; the packaged runtime is then bundled as provided.
The normal profile remains separate from Android and the Unity FPS.

Unzip **the entire directory** and double-click EmberAbyssAIStudio.exe.
Use WASD, mouse, LMB, RMB (ALT), Space (jump), Shift (dash), E (ultimate),
B (bell). F6 changes resolution, F7 sensitivity, F9 optional air momentum,
F11 fullscreen. F5 opens options from menu or pause; F8 opens the hero card in the menu. The hero card links to the Ash Workshop for nine existing permanent upgrades. Options support persistent aim assist, auto-attack, blur, depth of field, HDR rendering, adaptive resolution, FOV, and reduced shake. Menu buttons support mouse; arrows and Enter still work.

## Verified baseline

See HYBRID-STATE.md for the delivered 0.2.0 test results and known limitations.
This module is a desktop fork of the exact source at Android main 7fbe9a0;
later Android changes require deliberate integration. Android-only voice and
gyro adapters are omitted; full Compose UI parity and manual interaction,
monitor/ultrawide validation remain follow-up tasks.

### Desktop 0.4 navigation
Use the mouse or Tab / Up / Down / Enter; Escape returns. The home menu offers campaign selection, survival, class dossier, permanent upgrade forge, settings and confirmed exit. Locked missions remain inaccessible until the profile earns them. Settings include quality, fullscreen/resolution, mouse sensitivity and momentum; session-only display/momentum switches are not persisted.

### Desktop 0.5 arsenal
Menu > Bohater / Build > Arsenał / Runy. Select your weapon, inspect base statistics and alternate cooldown, and forge an available rune using Odłamki only when you can afford it. Synergie is an actual catalog of conditional in-run perk combinations. The new Kompas Eteru and Klepsydra Szronu share Android weapon IDs and run rules.
