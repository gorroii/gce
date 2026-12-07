# Figura model support in GCE

GCE can load native Figura/Blockbench `.bbmodel` avatars directly. The loader,
renderer, animation player and physics simulation are pure Java and live under
`org.gradezk.gce.figura`.

## What is implemented

| Piece | Class | Notes |
| --- | --- | --- |
| Blockbench parsing | `figura.parsers.FiguraModelLoader` | Cubes and meshes, embedded (`data:image/...`) or external textures, Blockbench 4.x/5.x outliner formats |
| Model tree | `figura.model.FiguraModelPart` | Groups + elements, pivots, rotations, scale, per-face UVs/normals |
| Body attachment | `figura.model.ParentType`, `VanillaModelData` | `Head`, `Body`, `LeftArm`, `RightArm`, `LeftLeg`, `RightLeg` follow the vanilla player pose every frame |
| Rendering | `figura.parsers.FiguraAvatar` | Translucent entity rendering, dynamic textures, per-part visibility |
| Animations | `figura.animation.*` | Blockbench keyframes (position/rotation/scale), loop/hold/once, linear/step/bezier-ish |
| Physics | `figura.physics.*` | Port of PhysboneAPI 2.3: `PhysBone*` groups, `BoneEnd*`, `springForce*`, `collider*`, gravity, air resistance, spring force, pendulum + bounce |

The vanilla player model is hidden automatically when the avatar's `script.lua`
contains `vanilla_model.PLAYER:setVisible(false)` (or the armor equivalent). A
model with no `script.lua` (a plain Blockbench export) is treated as an
accessory and never hides the player.

## Bundled default models

Models in `src/main/resources/assets/gce/figura/default/` are loaded from the
mod jar and render on every player **by default**. The list is empty by
default: the old tail moved to CountryRPG as a race layer. They are
accessories: they never hide the vanilla player.

* Add one by dropping a `.bbmodel` there and adding its classpath path to
  `FiguraBuiltinModels.MODELS`.
* Toggle them with `/gcefigura defaults on` / `off`. The setting is stored in
  `config/gce/figura/default_models.properties`.
* See `FIGURA_AI_GUIDE.md` for the full workflow and invariants.

## Layering models

Layers are drawn back-to-front:

1. **Base** model (`/gcefigura load`, or auto-discovered from the player folder).
2. **Bundled defaults** (any model added to `FiguraBuiltinModels`).
3. **Manual overlays** (`/gcefigura add`), in the order they were added.
4. **Editor hair model**, selected by the GCE editor's hair id.
5. **Extra layers** registered by content mods (race tails, horns, …) plus the
   built-in female body layer.

Every `.bbmodel` inside an overlay folder is loaded, so several models can be
stacked at once.

### Female body layer

Female sheets load `assets/gce/figura/body/boobs.bbmodel` as an extra layer.
Its texture is recoloured through the same skin-tone mapping as the player
skin, so it follows the selected skin colour. The model uses the legacy
`physBoob` group, so it also animates as cloth.

Chest size is procedural and driven by three artist references in the same
folder:

```
boobs.bbmodel           size 0.0 (base)
bigger_boobs.bbmodel    size 0.5 (mid reference)
maximum_boobs.bbmodel   size 1.0 (maximum)
```

The references supply only the cube's Y/Z extents. GCE scales the base cube
from its top corner (so the top edge stays put), keeps UVs and texture mapping
untouched, and leaves the authored pivot in place. The droop is a separate
strength: full at size 0, easing to 80% by size 0.5 and holding beyond that.
`/gcefigura boobs rotation <0..2>` scales it (1 = art, 0 = horizontal).

* The `BODY` tab of the character editor has a `CHEST` slider, shown only for
  female sheets.
* `/gcefigura boobs size <0..1>` sets an exact level, `/gcefigura boobs next`
  / `prev` step it.
* A clip plane just inside the torso's back (`z = 2.0` in avatar space, change
  with `/gcefigura boobs clip <maxZ>`) removes every quad that would poke
  through the player. It is applied to the geometry before submission, so it
  works at the maximum size and does not need a stencil buffer (the 1.21 main
  framebuffer has none) or change the UVs.
* `/gcefigura boobs clip on|off` and `/gcefigura boobs reset` are available for
  debugging.

```
/gcefigura boobs
/gcefigura boobs size <0..1>
/gcefigura boobs next | prev
/gcefigura boobs rotation <0..2>
/gcefigura boobs clip <maxZ> | clip on | clip off
/gcefigura boobs reset
/gcefigura boobs save
```

Sizing is per-player, client-side and persisted in
`config/gce/figura/boobs.json`.

### Extra layers (races/species)

`org.gradezk.gce.api.figura.FiguraLayerRegistry` lets a content mod return
layers per player:

```java
FiguraLayerRegistry.register((player, editor) -> {
    if (editor.getTrait("mymod:race", "human").equals("oni")) {
        return List.of(new FiguraLayerRegistry.LayerSpec(
                "mymod:horns",
                "assets/mymod/figura/horns/oni/horn_1.bbmodel",
                MyMod.class, // class loader that can see the resource
                true,        // skin-tinted
                110));       // draw order
    }
    return List.of();
});
```

`skinTinted` converts the model texture to luminance once and multiplies it by
the current skin colour every frame, so horns and body pieces match a custom
skin tone without reloading the model while the slider moves.

### Hair layers

When the character editor's hair id is `N`, GCE automatically looks for a 3D
hair model in these places (first match per root, all matches are stacked):

```
<config>/gce/figura/hair/hair<N>.bbmodel     <- simplest
<config>/gce/figura/hair/<N>.bbmodel
<config>/gce/figura/hair/<N>/**/*.bbmodel
<base model folder>/hair<N>.bbmodel
<base model folder parent>/hair<N>.bbmodel
<game dir>/hair<N>.bbmodel
<OS Downloads>/hair<N>.bbmodel               <- e.g. Downloads/hair1.bbmodel
```

So dropping `hair1.bbmodel` next to the base model, next to its folder, or in
`Downloads` is enough — no command required. Empty results are re-scanned every
~1.5 s, so adding a file while the game is running also works.

A hair id can also ship inside the mod jar as
`assets/gce/figura/hair/hair<N>.bbmodel` plus an optional
`hair<N>.physics.json`. The bundled layer is used only when no filesystem model
matches that id, so a player can still override it. `hair1` is the Physbone API
Example; its sidecar recreates the Lua-authored `HairPhysics` bone and the
`setNodeDensity(0)` calls without executing Lua.

### Hair colour

The editor's hair colour is applied as a tint to every loaded layer (base,
overlays and hair models). The tint only affects parts whose **name** or
**texture/material name** contains `hair`, excluding materials containing `band`
(so e.g. `Hairband.png` keeps its own colours).

## Loading a model

Avatars are ordinary Figura folders, e.g.:

```
coding_/
  avatar.json
  avatar.png
  model.bbmodel      <- this is what GCE reads
  script.lua
  physBoneAPI.lua
```

GCE ignores the Lua scripts and implements the behaviour (including PhysboneAPI
auto-generation) in Java.

### In game

```
/gcefigura load <folder|.bbmodel path>     # replace the base model
/gcefigura add <folder|.bbmodel path>      # stack an overlay model
/gcefigura clearoverlays                   # remove manual overlays
/gcefigura hairmodel <id> <path>           # render <path> when editor hair == id
/gcefigura hairclear <id>                  # remove explicit hair model paths
/gcefigura hair                            # show current hair id / colour / folder
/gcefigura debug                           # show base/hair layers currently loaded
/gcefigura defaults                        # show bundled default layers
/gcefigura defaults on|off                  # toggle bundled default layers
/gcefigura boobs                            # interactive chest-layer tuning
/gcefigura clear                           # clear base + overlays
/gcefigura reload                          # re-read all model folders
/gcefigura list
```

`<path>` may be absolute, for example:

```
/gcefigura load C:\Users\gorro\Downloads\coding_
```

or a folder name relative to the avatar directory.

### Automatic loading

Put a folder named after your Minecraft username (or your UUID) in:

```
<game dir>/config/gce/figura/<player name>/
```

It will be loaded the first time that player is rendered. In the dev run this
is `run/config/gce/figura/`.

## Physics notes

The model is scanned exactly like PhysboneAPI 2.3's `events.entity_init`
handler:

* Every group whose name starts with `PhysBone`/`physBone` becomes a simulated
  bone (`PhysBoob`/`physBoob` uses the boob preset).
* A direct child named `BoneEnd*` supplies the bone length, rest direction and
  roll offset.
* A direct child named `springForce*` supplies equilibrium and spring strength.
* Groups named `collider*` become collision volumes.
* Each bone's own rotation is forced to `(0, 90, 0)` and children are driven by
  the pendulum solver, so hair/cloth chains behave like they do in Figura.

If a model has no `PhysBone*` groups this whole system is a no-op.

### Physics presets

Named presets live in `PhysBonePreset` and are selected by name:

```
standard, boob, tail, hair, skirt, cape
```

Presets are selected by the sidecar `preset` field. The legacy group names
`PhysBone*` / `PhysBoob*` are intentionally unchanged so existing rope and
breast models keep their previous behaviour. To add a new preset, add a factory
method to `PhysBonePreset` and `register("name", ...)` it.

### Physics sidecar

A `.bbmodel` can carry `<name>.physics.json` next to it (or in the same
classpath folder for bundled models). It mirrors the PhysboneAPI setters
without executing Lua, and can create bones for groups that are not named
`PhysBone*`:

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

`chain: true` enables chain inference: when a bone has no `BoneEnd` child, the
next group in the chain supplies length and rest direction, a leaf bone uses
its farthest cube, and a `springForce` preset pulls toward that inferred rest
direction. Without it the legacy behaviour is unchanged.

`bodyCollision` adds invisible collider boxes for the vanilla player torso,
head, arms and legs. Their geometry is rebuilt every frame from the real
vanilla `ModelPart` cubes, so they follow the actual limbs (including slim/wide
skins). `worldCollision` makes the tip collide with world block shapes; it
pushes out along the block face while preserving bone length, so the tail bends
around walls instead of snapping inward.

The tail model shipped by CountryRPG uses chain inference, body collision,
world collision, and increased `airResistance` plus extra last-segment damping
so it still sways but reacts much less to running and jumps.

### Native solver

Bones may be simulated by a bundled Rust library (`rust/gce_physics`) instead of
the Java reference code. It computes the same motion; it is faster because the
collider loop and world push-out run natively with no per-frame allocations.

The native library is optional. If it is missing for your OS, fails to load, or
`-Dgce.nativePhysics=false` is set, the Java solver is used automatically. The
Gradle build compiles the Rust crate when Cargo is installed; otherwise the mod
just ships without it. `/gcefigura debug` reports `physics=native` or
`physics=java` for the player being inspected.

## F3 physics debug

With the vanilla F3 screen open, the local player's physics is drawn in world
space: green bone lines, red bones that collided this frame, white tip crosses,
cyan generated player-body colliders and magenta model `collider*` boxes. A blue
line reports the physics calculation time in milliseconds for the last frame.
While the stress test is running, a second blue line reports the total stress
physics time and microseconds per tail.

## Stress test

```
/gcefigura stress <seconds> [count]
/gcefigura stress stop
```

Spawns `count` (default 300) rotating copies of the stress-test tail
(`assets/gce/figura/stress/tail.bbmodel`, not a default layer) in a grid around
the player for the given number of seconds, then deletes them and releases their
physics state. The F3 blue lines show both the local player's and the stress
run's physics cost. See `PHYSICS_PERFORMANCE.md` for the measured budget.

## Rendering notes

Textures are classified while loading. Fully opaque textures render with the
cheaper cutout pass; only textures with semi-transparent pixels use blending.
This avoids layer-sorting artefacts when several models are stacked. Part-level
overrides still win via `PartCustomization.primaryRenderType`.

## Limitations

* Only the base player model is hidden. Armor, cape, elytra and held-item layers
  still render; the relevant `vanilla_model.*` toggles from `script.lua` are not
  executed.
* Lua behaviour (action wheel, events, custom render tasks, particle/sound
  scripts, etc.) is intentionally not executed. This port only covers models,
  animation and PhysboneAPI.
* Bezier keyframes use a smooth approximation rather than exact handle math.
* Textures and avatars are cached per UUID for the session; `/gcefigura reload`
  re-reads folders from disk, including the hair model presence cache.
* Hair tint matches names containing `hair` and sizes are multiplied directly,
  so it works best with light/grayscale hair textures.
* `hairmodel` registrations persist in `config/gce/figura/hair_overrides.properties`.
