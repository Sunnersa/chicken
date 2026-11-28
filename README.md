# Adaptive Player Particles - version-independent core

Pure-Java (no Minecraft dependency) engine for the particle swarm seen in the reference videos:
a swarm of small cubes that takes the colors of the player's skin, forms a human / cube / sphere /
boat / swarm shape, morphs smoothly between them and adapts to what the player is doing.

**Status: this is the engine only. It is NOT a Minecraft mod yet** - there is no Fabric project, no
rendering and no networking glue. Nothing in here has been compiled against Minecraft.

## Build and test
    ./build.sh          # compiles with -Xlint:all and runs 93 checks
Last run: 93 passed, 0 failed (Java 21).

## What the reference videos showed -> what is implemented
| Seen in the videos                              | Here |
|-------------------------------------------------|------|
| Particles colored from skin and armor           | `ColorSource`: 64x64 skin incl. second layer; per-part tint for armor |
| "Swarm form" loose cloud                        | `SwarmFormation` |
| "Cube form" / "Disguised: Grass Block / Oak Log"| `CubeFormation`, 16x16 texels per face, textures for top/side/bottom |
| Human silhouette that walks, runs, jumps        | `HumanFormation` + `Pose` (limb swing, lean, crouch, fall, seated) |
| Boat of particles in water                      | `BoatFormation`; auto-selected while swimming |
| Smooth transitions                              | per-particle delayed spring + optional swirl |
| Sphere, custom forms (your spec)                | `SphereFormation`; `FormationRegistry.register(...)` |

## Architecture (package `io.github.adaptiveparticles.core`)
- `AdaptiveParticleSystem` - one per player. `update(dt, PlayerSnapshot)` once per frame, then draw
  `renderCount()` cubes from `renderX/Y/Z/Size/Argb` (positions relative to the player's feet, world axes).
- State lives in the **player-local frame**, so following the player has zero lag by construction; only pose
  and formation changes are smoothed (tested: local state is bit-identical while the player moves/turns).
- `FormationGenerator` / `FormationRegistry` / `FormationCache` - formations are deterministic point sets,
  generated once and shared by all players. Points are sorted feet-to-head so morphs don't cross.
- `StateResolver` + `Pose` - walking, sprinting, jumping, falling, swimming, crouching, riding a boat.
- `ParticleConfig` - density, speed, size, formation (or "auto"), animation speed, colors (texture / solid /
  gradient), 6 individually switchable effects, per-state formation map; `.properties` load/save.
- `ParticleStyle` - 36-byte, validated payload for syncing a player's look to other clients.
- Frame of reference: x = player's left, y = up, z = forward; yaw uses Minecraft's convention (tested).

## Measured here (Java 21, one core, not a game)
- steady-state `update()` and morphs between cached formations: **0 bytes allocated per frame**
- 900 particles: ~75 us/update; 4096 particles: ~350 us/update
- 40 remote players at LOD 0.3: ~0.9 ms/frame total

## What the Fabric adapter must do (not written yet - needs a real 1.21.11 project to verify APIs)
1. Fill `PlayerSnapshot` each frame from the interpolated entity (feet position, body/head yaw, head pitch,
   velocity in blocks/s, onGround, in water, swimming, crouching, sprinting, riding a boat, invisible,
   slim-arms model).
2. Give `ColorSource` the textures: skin as `ArgbTexture` 64x64 ARGB (legacy 64x32 skins must be converted;
   game images are often ABGR so channels must be swapped), block face sprites for disguises, boat planks.
3. Draw `renderCount()` small cubes per player. Distant players: `setDetail(<1)`.
4. Send/receive `ParticleStyle` for multiplayer (clients keep counts/sizes locally).
5. Config screen and key bindings on top of `ParticleConfig`.

## Known limits / assumptions
- Player model scale `0.9375/16` blocks per pixel (`HumanModel.PX`) is my reading of the vanilla renderer; check
  against the real game in the adapter.
- Bottom-face skin orientation is approximate (practically invisible). Armor is a per-part tint, not the real
  armor texture.
- The preview images in `docs/` use a hand-painted placeholder skin, not a real one.
