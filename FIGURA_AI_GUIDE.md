# AI guide: Figura models, layers and physics

This file is for an AI (or a human in a hurry) editing the Figura subsystem.
Read it before touching `org.gradezk.gce.figura.*`. It lists the invariants that
keep the renderer and physics stable.

## What exists now

* The default-layer list ships **empty**; the old tail is a CountryRPG race
  layer now.
* Female sheets get a built-in body layer (`figura/body/boobs.bbmodel`) whose
  texture follows the skin tone.
* That layer supports procedural sizing from the `BODY` tab's `CHEST` slider
  (female only): the Y/Z extents of `boobs`, `bigger_boobs` and
  `maximum_boobs` define the ramp, the top edge stays anchored, and a clip
  plane just inside the torso back hides any poke-through without touching
  UVs. See `client/BoobSizing.java`.
* Content mods can add race/species layers through `api/figura/FiguraLayerRegistry`.
* Default layers are loaded from the mod jar, not from disk.
* Physics presets are named and extensible (`standard`, `boob`, `tail`, `hair`,
  `skirt`, `cape`).
* Textures are automatically split between cutout and translucent rendering.
* `/gcefigura defaults on|off` toggles the bundled layers.

## Do not break these rules

1. **Never share a `FiguraAvatar` instance between players.** Animation and
   physics update mutable state. `FiguraBuiltinModels.loadLayers()` creates a
   fresh avatar per player on purpose.
2. **Texture sets are immutable after load and may be shared.** The loader
   caches textures per bundled resource; do not mutate `FiguraTextureSet` or
   `FiguraTexture` at render time.
3. **Only the base model may hide the vanilla player.** `hideVanilla` is true
   only when a `script.lua` calls `vanilla_model.PLAYER:setVisible(false)`.
   Defaults and overlays must never hide the body.
4. **Physics mutates the model tree.** `PhysBoneManager.scan()` forces bone
   rotations to `(0, 90, 0)` and hides collider parts. Do not re-scan a tree
   that is already being rendered every frame.
5. **A layer with no `PhysBone*` names is inert.** Do not make every group with
   a common name (`Tail`, `Hair`) a bone implicitly; opt in with a sidecar.
6. **Legacy names are frozen.** `PhysBone*` always means the standard preset and
   `PhysBoob*` the boob preset. Named presets are selected only through the
   sidecar `preset` field so rope/breast models keep working.
6. **Keep Blockbench pixel units.** The renderer divides by 16 at the root.
   Do not convert model coordinates to blocks inside parts.
7. **Do not add a stencil pass for body clipping.** The 1.21 main framebuffer
   has only a depth texture. `FiguraRenderOptions` clips quads geometrically in
   avatar space before submission; reuse it instead of adding a custom shader
   or an offscreen framebuffer.
8. **Advance an avatar once per render frame.** The level pass and GUI previews
   (inventory, editor, tattoo rows) draw the same `FiguraAvatar`. Only the
   first context of a `FiguraRenderState.frame()` may tick animations/physics;
   later contexts re-project the pose through `PhysBoneManager.syncPose` so the
   simulation is not integrated twice with a different transform. Physics uses
   a wall-clock tick (`System.nanoTime`) instead of the paused game tick, and
   GUI previews anchor at the local player's position so the editor's throwaway
   `RemotePlayer` cannot move the simulation to 0,0,0.

## File map

| File | Responsibility |
| --- | --- |
| `parsers/FiguraModelLoader.java` | Parses `.bbmodel` + texture + sidecar. Supports filesystem and classpath models. |
| `parsers/FiguraAvatar.java` | Per-player update/render of one avatar. Chooses cutout vs translucent per texture. |
| `api/figura/FiguraLayerRegistry.java` | Extension point for extra per-player layers (races, horns, tails). |
| `api/editor/BodyTabSections.java` | Extension point for extra BODY-tab sections. |
| `client/FiguraBuiltinModels.java` | List of bundled default models and the enable flag. |
| `client/FiguraPlayerModel.java` | Layer stack for one player: base, defaults, manual overlays, hair, extras. |
| `client/FiguraAvatarRegistry.java` | Per-UUID cache, auto-discovery, hair overrides. |
| `physics/PhysBoneManager.java` | Scans bones/colliders and runs the pendulum simulation (Java fallback + native bridge). |
| `physics/NativePhysicsSolver.java` | Loads the optional Rust JNI library and owns one native state handle. |
| `physics/PhysBonePreset.java` | Named preset registry and preset values. |
| `physics/PhysBone.java` | One simulated bone's runtime state. |
| `mixin/FiguraLivingEntityRendererMixin.java` | Hooks after vanilla `setupAnim`; updates and renders the stack. |

## Render order

```
base avatar (may hide vanilla body)
  -> bundled defaults
  -> manual overlays (/gcefigura add)
  -> editor hair layers
  -> extra layers sorted by LayerSpec.order (female body, race tail/horns)
```

All layers use the same pose stack and `VanillaModelData`. A layer whose groups
are named `Body`, `Head`, `LeftArm`, ... follows the vanilla part transforms via
`ParentType`.

## Add a bundled default model

1. Put the exported model in
   `src/main/resources/assets/gce/figura/default/<name>.bbmodel`.
   Embed the texture in the `.bbmodel` (Blockbench "Embed Texture") so no
   external path is needed. External `texture.relative_path` also works from
   the same resource directory.
2. Optional physics: add `<name>.physics.json` next to it (schema below).
3. Add the classpath path to `FiguraBuiltinModels.MODELS`:
   ```java
   "assets/gce/figura/default/your_model.bbmodel"
   ```
4. Build with `gradlew processResources` and confirm the file exists under
   `build/resources/main/assets/gce/figura/default/`.

The list order is the draw order. A default layer is created once per player.
Addons can append a layer at runtime with
`FiguraBuiltinModels.register("assets/yourmod/path.bbmodel")`.

Bundled hair layers follow the same idea but are selected by editor hair id:
`assets/gce/figura/hair/hair<N>.bbmodel` (+ optional
`hair<N>.physics.json`). They are a fallback: a filesystem model for the same
id (see `FiguraPlayerModel.loadHairLayers`) wins, so players can override them.

## Add an extra (race/species) layer

Register a `FiguraLayerRegistry.Provider` during client setup. It is asked every
frame, so it can react to editor traits:

```java
FiguraLayerRegistry.register((player, editor) -> List.of(
        new FiguraLayerRegistry.LayerSpec(
                "mymod:horns",
                "assets/mymod/figura/horns/horn_1.bbmodel",
                MyMod.class,       // resource class loader
                true,              // skin-tinted
                110)));            // draw order
```

`FiguraModelLoader.loadResource(path, owner, tint)` reads the model and its
sidecar through the owner's class loader. A skin-tinted layer is desaturated once
and multiplied by the live skin colour at render time, so slider changes do not
reload the model. Tint mode/path changes reload the layer automatically.
`BodyTabSections.register(...)` adds a matching selector to the BODY tab.

## Add a physics preset

1. Add a factory method in `PhysBonePreset`, e.g.
   ```java
   public static PhysBonePreset wing() { ... }
   ```
2. Register it in the static block:
   ```java
   register("wing", PhysBonePreset::wing);
   ```
3. Use it from a sidecar (`"preset": "wing"`). Do not add new magic group-name
   prefixes: `PhysBone*` and `PhysBoob*` are reserved for compatibility.

Preset values are copied into each `PhysBone` by `applyPreset`; the sidecar
`set` block can override any field afterwards.

`airResistance` and `simSpeed` control how quickly the tail loses energy and
how far it travels per frame. Increasing air resistance or lowering sim speed
makes it calmer. The tail preset uses `airResistance = 2.6`, `simSpeed = 0.72`;
the bundled sidecar adds extra damping to the last segment so the tip does not
flop.

`bodyCollision` (default false) adds invisible collider boxes for the vanilla
player torso, head, arms and legs. Their size/pivot is rebuilt every frame from
the real vanilla `ModelPart` cubes, so they follow the actual limbs (including
slim/wide skins) instead of using fixed guesses.

`worldCollision` (default false) collides the bone tip with world block shapes.
Hitting a block pushes the tip out along the nearest block face while keeping
the bone length, so the tail slides/bends instead of shortening or snapping.
`collisionRadius` is the probe radius. There is no angle clamp.

## Native Rust solver

The per-bone numeric solve (integration, node-vs-collider-face loop, world
push-out) has a Rust implementation in `rust/gce_physics`. The Java code keeps
the model-tree traversal and matrix math because those depend on Figura's render
order; only the hot numeric part crosses JNI.

* `rust/gce_physics/src/lib.rs` is a direct port of
  `PhysBoneManager.simulate` with no rendering dependencies.
* One JNI call per bone per frame. Colliders and nearby world block boxes are
  uploaded once per frame per avatar, not per bone.
* `PhysBoneManager.uploadNativeFrame()` packs the six faces of every collider
  and a snapshot of nearby block AABBs (`collectWorldBoxes`).
* `PhysBoneManager.simulateNative()` packs one bone into a `float[64]` whose
  offsets match the `O_*` constants in Rust, calls the solver and unpacks
  `pos`, `velocity`, `pitch`, `yaw` and the collision flag.
* The Rust path is verified against the Java path with random bones and a
  collider; both produce the same motion (differences are float-rounding only).

Build: `cargo build --release` in `rust/gce_physics`, or just run the normal
Gradle build. `build.gradle` runs Cargo when available and stages the library
under `assets/gce/natives/<os>-<arch>/`. Supported classifiers today:
`windows-x86_64`, `linux-x86_64`, `linux-aarch64`, `macos-x86_64`,
`macos-aarch64` (only the host is built automatically).

Runtime loading: `NativePhysicsSolver` first tries `java.library.path`, then
extracts the bundled library to `config/gce/natives/<classifier>/`.

Fallbacks, in order:

1. `-Dgce.nativePhysics=false` forces the Java solver.
2. Missing binary for the platform or any load error keeps the Java solver.
3. A native exception disables the backend for that avatar and logs a warning.

The Java solver is the reference implementation. Any change to the physics
algorithm must be made in **both** `simulateJava` and `lib.rs`, or the native
path will diverge from the fallback.

For the measured cost, the 300-tail budget, the Jolt/Rapier findings and the
roadmap to a 0.050 ms frame, see `PHYSICS_PERFORMANCE.md`.

## Sidecar schema (`<name>.physics.json`)

```json
{
  "bones": [
    {
      "part": "Tail",
      "preset": "tail",
      "create": true,
      "chain": true,
      "set": {
        "airResistance": 2.6,
        "simSpeed": 0.72,
        "bodyCollision": 1
      }
    }
  ]
}
```

* `part` must match the **group name** exactly.
* `create: true` makes a bone even when the name has no `PhysBone` prefix.
* `chain: true` opts into chain inference (see below). Off by default so
  legacy rope/breast models are untouched.
* `preset` defaults to `physBone`; see the `PhysBonePreset` registry.
* `set` keys are lower-case setter names (`mass`, `simspeed`, `airresistance`,
  `springforce`, `bodycollision`, `worldcollision`, `collisionradius`,
  `noderadius`, `vecmod`, ...). Unknown keys are ignored.

### Bone length and rest direction

If a bone has a direct child group named `BoneEnd*`, that child supplies length
and rest direction (PhysboneAPI behaviour). Only when `chain: true` is set and
there is no `BoneEnd` child does the manager infer it:

1. the next child **group** (not a cube/mesh) in the chain, or
2. the centre of the farthest child cube for the last segment.

With `chain: true`, `springForce != 0`, and no explicit `springForce*` child,
the inferred rest direction becomes the spring equilibrium. This is what keeps
the tail model from collapsing straight down. Without `chain: true` the old
PhysboneAPI behaviour is preserved exactly.

## Physics naming conventions

| Name | Meaning |
| --- | --- |
| `PhysBone*` | Bone with the standard preset (legacy, unchanged) |
| `PhysBoob*` | Boob preset (legacy, unchanged) |
| `BoneEnd*` | Optional length/direction marker (direct child) |
| `springForce*` | Optional equilibrium/strength marker (direct child) |
| `collider*` | Cube becomes a collision volume and is hidden |

New presets are chosen only by the sidecar `preset` field.

## Render types

`FiguraTexture` records whether its pixels are semi-transparent. Opaque
textures render with `entityCutout`; only semi-transparent textures use
`entityTranslucent`. If you add a custom render type, do it per part through
`PartCustomization.primaryRenderType`; children inherit it.

## F3 debug view

Open the vanilla F3 screen to see the local player's physics:

* green line = simulated bone (`worldBase` -> `pos`)
* red line = bone that hit a collider this frame
* white cross = bone tip
* cyan box = generated player body collider
* magenta box = `collider*` box from the model

Collider boxes are drawn from the exact `facePos`/`faceNormals`/`faceSize`
values the solver reads, including its `16 * WORLD_SCALE` conversion. Do not
switch this back to `part.worldMatrix * cubeFrom/cubeTo`: collider faces are
built before the part matrices are refreshed, so that version is one frame off.

Physics does **not** rebuild the player transform by hand. `FiguraLivingEntityRendererMixin`
captures the renderer's live pose at the point where the avatar is drawn, adds
the camera translation to get world space and appends the same compensation
`FiguraAvatar.render` uses (`translate(0,1.5,0)`, `rotateZ(180)`, `scale(1/16)`).
That matrix (`avatarToWorld`) is passed straight to `PhysBoneManager`, so bones
and colliders always use exactly the transform the model was rendered with. This
also covers crouch offsets, `entity.getScale()`, `PlayerRenderer.scale` (0.9375)
and any future renderer changes. Do not replace it with a hand-built
`T(pos) * Ry * S` again: small differences there show up as the whole debug
overlay orbiting a point that is not the player.

Generated body colliders are converted from vanilla model space to avatar space
with **`(-x, 24 - y, z)`** (see `updateBodyColliderGeometry`). Both x and y are
mirrored: vanilla renders through `scale(-1,-1,1)` and the avatar compensation
cancels it with `rotateZ(180)`, so the net avatar space has x negated. Using
`+x` swaps left and right, which makes the leg/arm colliders sit on the opposite
side and swing with the opposite phase from the visible limbs.
* blue text `GCE physics: X ms` = wall-clock time of the last physics
  update (summed over the local player's layers, Java + native)

The renderer is `figura.client.FiguraPhysicsDebugRenderer`. It only runs when
`Minecraft.getDebugOverlay().showDebugScreen()` is true.

## Commands

```
/gcefigura load <path>       replace the base avatar
/gcefigura add <path>        stack a manual overlay
/gcefigura defaults          show bundled default state
/gcefigura defaults on|off   toggle bundled default layers
/gcefigura debug             base/default/overlay/hair counts
/gcefigura stress <s> [n]    spawn n rotating stress tails (default 300) for s seconds
/gcefigura stress stop       remove stress tails immediately
/gcefigura reload            reload everything
```

The stress command creates client-side actors, not server entities: each one
owns a fresh `FiguraAvatar` with its own physics/native state, so the workload is
real per-tail simulation. When the timer ends (or `stress stop` runs) the
avatars are dropped and their native solvers are closed.

Settings live in `config/gce/figura/default_models.properties`.

## Verification checklist

Before calling a model change done:

1. `gradlew compileJava` succeeds.
2. `gradlew processResources` contains the new `.bbmodel` and sidecar.
3. The model opens in Blockbench and its texture is embedded.
4. Group names match the sidecar `part` names exactly.
5. The layer does not set `hideVanilla` (no `script.lua` is the normal case).
6. If physics looks wrong, test both with and without the sidecar: an empty
   sidecar must leave the model static.
7. Check `debug` in game: the default/extra counts match your content and
   hair/overlay counts are unchanged.
8. Physics changes: keep `simulateJava` and `rust/gce_physics/src/lib.rs`
   numerically identical, then run `cargo build --release` and
   `gradlew compileJava`.
