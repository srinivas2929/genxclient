# GenX mods for Minecraft 26.3 (Fabric)

| Mod | Jar | What it does |
|---|---|---|
| **GenX Client** | `genxclient-x.y.z.jar` | Right-Shift mod menu, Edit HUD, GenX pause/title menus, GenX server list (mc.genxworld.in pinned, search, drag-to-reorder), 19 built-in tools |
| **GenX Performance** | `genxperformance-x.y.z.jar` | Smoother gameplay: far-entity culling (players always drawn), particle-storm limiter, background FPS limiter. Works alone or with Sodium & co. |

The GenXClient launcher puts both jars into every Fabric 26.3 profile automatically.

**Built-in tools:** FPS, CPS, Keystrokes, Ping, Coordinates, Armor Status, Potion Effects ·
Reach, Combo, Target HUD, Totem Counter · Fullbright, Zoom, Custom Crosshair, No Hurt Camera ·
Toggle Sprint, Toggle Sneak, Auto GG, Death Coordinates · GenX Performance settings.

## Build
Every push is built by GitHub Actions, which also launches the real Minecraft client on a virtual
screen, opens every GenX screen (screenshots in the `self-test` artifact) and fails if any mixin
doesn't apply. Passing builds are published to the `latest` release.

Evidence from each run is also pushed to branches: `ci-selftest` (game log + in-game screenshots),
`ci-jars` (the built jars) and `ci-api-dump` (Minecraft 26.3 class signatures used for porting).

No Fabric API needed: both mods only require Fabric Loader ≥ 0.17 and Java 25.

Local: JDK 25 + Gradle 9.9+ → `gradle build`.
