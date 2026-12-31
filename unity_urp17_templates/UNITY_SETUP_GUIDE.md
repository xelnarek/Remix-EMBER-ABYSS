# EMBER ABYSS — Przewodnik Konfiguracji Unity 6 (URP 17 Render Graph)

Ten katalog zawiera **szablony referencyjne C# i HLSL** gotowe do wklejenia do repozytorium `xelnarek/FPS-uninty-` (Unity 6 / URP 17+). Nie są one kompilowane w aplikacji Android w tym środowisku.

---

## 1. Układ assetów w projekcie Unity 6

- `Assets/Scripts/Rendering/EmberQualityPreset.cs` — `ScriptableObject` presetów (`PcHigh`, `PcUltra4K`, `AndroidMediumGles3`, `AndroidHighVulkan`, `AndroidUltraFlagship`).
- `Assets/Scripts/Rendering/EmberGraphicsConfigurator.cs` — auto-detekcja sprzętu, `STP / TAA / SMAA`, `HDROutputSettings` (HDR10/PQ + ACES SDR fallback), strażnik termiczny `90–120 FPS` na Androidzie.
- `Assets/Scripts/Rendering/EmberShockwaveRenderFeature.cs` — natywny pass URP 17 (`RecordRenderGraph` + `AddBlitPass`), **pomijany w grafie gdy efekt nieaktywny**.
- `Assets/Scripts/Rendering/EmberLightShaftsRenderFeature.cs` — natywny pass `AddRasterRenderPass` dla smug światła w Katedrze.
- `Assets/Shaders/EmberMaterialCommon.hlsl` — wspólny `CBUFFER_START(UnityPerMaterial)` dla wszystkich passów (**100% SRP Batcher**).
- `Assets/Shaders/EmberAbyssFloor.shader`, `EmberEnemyPBR.shader`, `EmberShockwavePost.shader`.

---

## 2. Konfiguracja `UniversalRendererData`

### PC (`Forward+` — DX11 / DX12)
1. **Rendering Path:** `Forward+`.
2. **Depth Priming Mode:** `Auto` (lub `Forced` przy gęstej Katedrze).
3. **Dodane Renderer Features:**
   - `Screen Space Ambient Occlusion` (Medium na `PcHigh`, High na `PcUltra4K`).
   - `Decal` (`DBuffer`, bufor kołowy osmaleń / kręgów elit / pieczęci ULT).
   - `EmberLightShaftsRenderFeature` (`BeforeRenderingTransparents`, warstwa `LightShafts`).
   - `EmberShockwaveRenderFeature` (`BeforeRenderingPostProcessing`, materiał z `Hidden/EmberAbyss/ShockwavePost`).
4. **HDR Output:** włącz w `Player Settings → Windows → Use HDR Display` oraz `Allow HDR` na `URP Asset` (`64-bit FP16`).

### Android (`Forward` — Vulkan / GLES3)
1. **Rendering Path:** `Forward` (bez narzutu klastrowania na TBDR).
2. **Intermediate Texture:** `Auto` (unikaj wymuszania `Always`, aby nie psuć pamięci *on-chip tile*).
3. **Dodane Renderer Features:**
   - `EmberLightShaftsRenderFeature` (włączone).
   - `EmberShockwaveRenderFeature` (włączone — 0 kosztu w spoczynku).
   - **Brak `CopyColor` / `GrabPass`**.
   - **Decals:** wyłącz kosztowny `DBuffer` na `Medium/GLES3`, użyj lekkich *mesh decals* lub *Screen Space*.
4. **Color Buffer Precision:** `32-bit (R11G11B10)` na `Medium/High`, `64-bit (FP16)` na `Ultra (Flagship 90–120 FPS)`.

---

## 3. Polityka tekstur i VFX

| Platforma | Kompresja | Rozdzielczość | Anizotropia | Cząsteczki |
| --- | --- | --- | --- | --- |
| **Windows (High / Ultra)** | `BC7` | `1K–2K` + Detail Normal | `8× / 16×` | `VFX Graph` |
| **Android (Vulkan / GLES3)** | `ASTC 6x6 / ETC2` | `512–1024 px` + Detail Normal | `4× / 8×` | `Particle System (GPU Instanced)` |

- Włącz **Mipmap Streaming** dla tekstur środowiskowych, zachowaj ostre **Detail Normal Maps** (`sRGB = OFF`, `Texture Type = Normal map`).
- Wygeneruj **Shader Variant Collection (SVC)** i uruchom `WarmUp()` podczas ekranu ładowania menu 3D, aby wyeliminować przycięcia przy pierwszym Dzwonie lub ULT.

---

## 4. Checklista weryfikacji w Unity Editor

1. **Inspector materiałów:** upewnij się, że dla `EmberAbyss/FloorPBR` i `EmberAbyss/EnemyPBR` widnieje **`SRP Batcher: compatible`**.
2. **Frame Debugger:** potwierdź brak `MaterialPropertyBlock` na wrogach i scalenie draw calli w `SRPBatch`.
3. **Render Graph Viewer (`Window → Analysis → Render Graph Viewer`):**
   - brak niepotrzebnego `CopyColor` w walce bez aktywnego Dzwonu/ULT;
   - `Ember Bell/ULT Shockwave` pojawia się **wyłącznie** podczas impulsu;
   - na Androidzie `Ember Cathedral Light Shafts` scala się z głównym `RenderPass`.
4. **Wizualnie:** włącz `EmberShockwaveRenderFeature.GrayscaleAudit = true` i sprawdź czytelność sylwetek `Squid`/`Spider`/`Oracle` oraz pocisków w skali szarości.
5. **Instalator Windows (Inno Setup) i Android APK:** nie modyfikuj `keystore` Androida; pakowanie `.exe` wykonaj poza Unity Editor przez `ISCC.exe` w GitHub Actions z zachowaniem zapisów `EMBER1.` przy aktualizacji nadpisującej.
