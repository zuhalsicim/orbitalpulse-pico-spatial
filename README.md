# ORBITAL PULSE — 3D Volumetric AI Mission Lab for PICO OS 6 Spatial SDK

> **Built for [Build with AI — PICO Space Program](https://pico-space-program.devpost.com/) (`$66,000` Cash Pool)**
> Built with **PICO Spatial SDK 6.3.4 (Kotlin + Jetpack Compose Spatial UI)** and **`@picoxr/pico-cli` v1.0.1**.
> Competing in: **Best Native Spatial SDK Track**, **Best Use of Frontier Models**, and **Best Use of Agentic Workflow**.

**ORBITAL PULSE** turns a PICO OS 6 `960×960×960dp` Volumetric Window Container (`pico.spatial.windowcontainer.style = 2`) into a real-time 3D PBR astrodynamics holographic tabletop and Frontier-AI Flight Director:

- **Live 3D Volumetric PBR Hologram (`HomeVolume.kt`):**
  - Renders procedural 3D spheres (`MeshResource.createSphere`), glowing orbital tracks & Saturn's tilted ring (`MeshResource.createTorus`), PBR planetary materials (`PhysicallyBasedMaterial.create()`), and a live spacecraft transfer probe (`MeshResource.createCone`) inside a native PICO `SpatialView`.
  - Toggle seamlessly between our **Solar System (Sol + 6 planets)** and the real **NASA TRAPPIST-1 Exoplanet System (M8V red dwarf + 6 resonant worlds including habitable-zone 1d/1e/1f/1g)**.
- **Real Analytical Astrodynamics (`OrbitalPhysics.kt`):**
  - Computes exact **Vis-Viva Hohmann elliptical transfers** ($\Delta v_1$, $\Delta v_2$, total $\Delta v$ in km/s, transfer duration in days, launch phase angle in degrees) and **Tsiolkovsky propellant mass fraction** across **Methalox Chemical (380s Isp)**, **Nuclear Thermal (900s Isp)**, and **Hall-Effect Electric (2400s Isp)**.
  - Live 3D spacecraft probe traces the analytical Hohmann half-ellipse from origin orbit to target orbit in real time.
- **Frontier AI Flight Director (`FrontierMissionDirector.kt`):**
  - Connects via HTTPS to any OpenAI-compatible Frontier Model endpoint (BYOK) returning structured JSON flight directives that **live-mutate the 3D Spatial volume** (switching star systems, selecting origin/target worlds, propulsion, time warp, and displaying flight brief + risk advisory).
  - Includes a deterministic grounded astrodynamics planner so judges get instant, scientifically exact mission plans even offline with zero API key.
- **Contract-Driven Spatial Accessibility (`AccessibilityComponent` + `setAccessibilityActions`):**
  - Every 3D planet entity and the transfer probe expose semantic labels, live AU/gravity/temperature values, and `onClick` spatial actions compatible with `pico-cli interact` and `pico-cli accessibility`.

## Build & Verify Locally (`@picoxr/pico-cli`)

```powershell
# 1. Verify unit tests (4/4 JUnit PASS: Earth->Mars 5.59 km/s / 258.9d, TRAPPIST-1, Frontier JSON parser) & compile APK
.\gradlew.bat testDebugUnitTest assembleDebug

# 2. Boot PICO OS 6.3.1 Emulator & install APK via pico-cli
pico-cli emulator start --avd Pico_Emulator_6_3
pico-cli app install .\app\build\outputs\apk\debug\app-debug.apk
pico-cli app launch com.zuhalsicim.orbitalpulse
```

## License
MIT License — see [LICENSE](LICENSE).

## Live Submission & Demo Links (PICO Space Program)

- **Devpost Entry:** https://devpost.com/software/orbital-pulse-spatial-ai-astrodynamics-lab
- **Demo Walkthrough (YouTube):** https://www.youtube.com/watch?v=L-i8J0KkfGA
- **Spatial SDK Verification:** Targets PICO OS 6 Spatial SDK (`6.3.4`, `com.pico.spatial.*` volumetric `960x960x960dp` tabletop) with offline deterministic Hohmann Δv & Tsiolkovsky propulsion fallback.
