# Remix Hybrid – 0.2.0

Base: https://github.com/xelnarek/Remix-EMBER-ABYSS commit 7fbe9a0f05685f590892d1ee318c6f90245d1e1a. Original Android source and Unity main unchanged. Desktop experimental fork only.

Renderer/meshes/PBR/shaders preserved. Desktop HUD uses 1920x1080 backing texture and aspect-correct hit regions. Raw mouse + focus loss pause/clear, click dispatch on menu/pause/choice/death, fullscreen F11, resolution F6, sensitivity F7. Momentum F9: bounded projection-based air acceleration, existing jump/dash/arena collision preserved. Desktop settings and save profile separate from Unity. Native launcher reused with new compiled JAR.

Verification: 8 pure input/layout/air motion checks passed; Java/Kotlin compile passed; exact extracted ZIP native 500 frames, 5.6500187 s run, 1920x1061 actual framebuffer, 1694420 colored pixels, profile round trip, RTX 2060. Physical interactive UI input, monitor switching, ultrawide native and benchmark not yet manually verified. Pure geometry checks cover 1080p and ultrawide. ZIP SHA256 143E956BCFE82AD569264A7D1CF37AC04CD37DBF640D5E0D0A88881B6178FC27.

Next: test true interactive options, restore full original menu art/3D codex/store/forge, visible damage labels, adapt Unity class/forge/evolution depth only where Remix lacks equivalents; preserve original rendering path and test before integration.

# 0.3.0 — Desktop progression and presentation

Exposes existing simulation damage-number snapshots as projected, bounded combat labels, plus actual run XP progress. Native options screen uses existing persistent settings (F5). Class dossier (F8) shows actual class passive, shield, speed, ultimate and weapon parameters, alongside class mastery. The Ash Workshop uses the existing profile purchase method and nine actual meta-upgrades with visible price/rank and affordability; no balance or save-schema change. Android and original rendering path unchanged. Smoke validates controller dispatch, settings toggle/restore, purchases and insufficient-funds rejection in an isolated test profile.

## 0.4.0 — Desktop menu redesign
- Full-height left navigation over the live native 3D arena, with visible profile summary.
- Campaign mission selector uses existing CampaignStage IDs and profile unlocks; nine missions, no artificial unlocks. Separate Survival launch, exit confirmation.
- Mouse, Tab, Up/Down and Enter use the same dispatch; Escape closes sheets and returns to menu. Pause retains existing stop/resume.
- Class and weapon selection exposed in dossier; forge reachable directly. Options expose quality, fullscreen, resolution, mouse sensitivity, and momentum along with existing switches. Fullscreen/resolution and momentum are session settings.
- No changes to Android, game simulation or renderer source. No Unity or emulator.

## 0.5.0 — Hybrid arsenal
- Desktop ports the Android fantasy weapon catalog/simulation/renderer delta: IDs 10 Kompas Eteru and 11 Klepsydra Szronu; all original IDs 0–9 unchanged. The two weapons have distinct 3D meshes, primary and alternate behaviors; two evolutions and two conditional synergies.
- Clickable 12-weapon loadout selector displays actual base stats and ALT cooldown. Uses existing persistent class/weapon profile; no new unlock cost for baseline weapons. Existing runes use the existing ProfileStore forge transaction and safeguards. Synergy catalog displays actual required pieces and effects, not automatically granted perks.
- Validation includes desktop layout, direct simulation combat rules, native profile/rune transactions and GPU smoke (including campaign).
