# Prestige 5.1.4 — Pure-Java Port (Fabric 1.21.11)

A platform-independent, pure-Java fork of Prestige for Minecraft 1.21.11 (Fabric).
It is built on the open-source **OpenPrestige 4.4.0** pure-Java codebase (commit
`97280eee7c5da283fa98e210fcc4188606aac4f6`) and extended to the full Prestige **5.1.4**
module manifest.

## What was changed

- **148 modules** are registered from `prestige_ui/manifest_live.json`, matching the
  Prestige 5.1.4 module list and category split:
  Combat 42, Misc 27, Movement 12, Visual 25, Mace 14, Spear 9, World 19.
- **27 pure-Java modules added** for 5.1.4 parity:
  Auto Stun Web, Crit Helper, Particles, Anti Fall Damage, Auto Wind Charge,
  Elytra Lunge, Mace Prevent, Ancient Debris Finder, Auto Area Miner, Auto Base Hunt,
  Auto Builder, Auto Dig Down, Auto Path Find, Auto Rtp, Auto Sell, Base Finder,
  Donut Wheel, Farm FPS Optimizer, Region Map, Underground Base Hunt, Waypoints,
  Tunnel ESP, Spawner Esp, Base Esp, Block ESP, Spear Silent Aim, Auto Elytra Fly.
- **Anti Trap** keeps the existing pure-Java implementation and uses the 5.1.4 name.
- **Windows-only native injector removed**: the original `PrestigeNative.dll`,
  `PrestigeLocal.dll`, native JVMTI loader, license/HWID gate and native constant VM are
  not present and never loaded. `Native` methods are no-op Java stubs.
- **ImGui removed**: all `imgui-java` dependencies, the `imgui-java64.dll` native payload
  and the ImGui UI classes were deleted from the build. The jar contains no `.dll`, `.so`,
  `.dylib` or other native libraries.
- **Pure-Java ClickGUI**: `gui/ClickGuiScreen` is rendered with Minecraft's `DrawContext`
  and vanilla text renderer. It supports category browsing, search, module toggles,
  keybind capture, and editing of Bool / Float / Int / Range / Enum / Multi / Color /
  Text / Keybind settings. Open it with **Right Shift**.
- **Pure-Java HUD overlay**: `hud/PureHudOverlay` uses Fabric's `HudRenderCallback` to
  project world markers (waypoints, base/debris/spawner/tunnel/block markers) and render
  the Region Map minimap; Donut Wheel uses a pure-Java `Screen`.
- The 4.4-era module implementations and settings are kept as-is where they already
  existed; the ClassTransform abstraction engine is pure Java (bundled
  `libs/classtransform-bundled.jar`) and uses no native agent.

## Known gaps / honesty notes

- No Windows or Minecraft display runtime was available while building this fork, so
  verification is limited to a clean Gradle build, jar/class/manifest checks and static
  review. In-game behaviour could not be launch-tested here.
- Prestige 5.1.4 is distributed with virtualized/native module logic and encrypted
  setting strings. The 121 modules inherited from OpenPrestige are 4.4-era pure-Java
  implementations with their original settings; the 27 added modules are clean-room
  pure-Java implementations driven by the 5.1.4 names/descriptions/categories, not
  byte-for-byte ports of the 5.1.4 native code. Some 5.1.4-only settings/behaviour may
  therefore differ or be simplified.
- The finder/ESP/waypoint modules use loaded-chunk scanning and Fabric HUD markers rather
  than the original native world renderer.
- Auto Builder builds a simple platform around the player; it does not bundle a
  Litematica schematic loader.

## Build

Requirements: JDK 21 and network access for the first Gradle/Fabric dependency resolve.

```bash
chmod +x gradlew
./gradlew build --no-daemon
```

Output: `build/libs/prestige-0.1.0.jar` (a prebuilt copy is also in `dist/`).

## Install

1. Install Fabric Loader for Minecraft **1.21.11** and **Fabric API**.
2. Drop the jar into `.minecraft/mods/`.
3. Join a world; open the ClickGUI with **Right Shift**.
4. Per-module binds can be set in the module's `...` settings panel.

## Verification performed

- `./gradlew build` → `BUILD SUCCESSFUL`.
- Jar contains 148 manifest modules and all 148 backing module classes.
- Jar contains zero `.dll`, `.so`, `.dylib` or `imgui` classes/natives.
- Only pure-Java entrypoints remain (`Prestige`, `Entry`); Windows helper scripts and
  dev-only command hooks from the old ImGui overlay were removed with it.

## Credits

Based on OpenPrestige 4.4.0 by Skid Solutions; original Prestige client by zPrestige.
See upstream credits: technix, stutheguyy, bynbang / nitrogenoliquido, dario.
