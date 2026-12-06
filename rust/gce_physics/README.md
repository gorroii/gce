# gce_physics

Native physbone solver used by `org.gradezk.gce.figura.physics`.

The Java class `PhysBoneManager` is the reference implementation. This crate is
a direct port of its per-bone numeric work:

* velocity integration (air resistance, spring, custom force, gravity)
* node samples vs. collider faces
* world block push-out
* converting the pendulum direction back to pitch/yaw

The model tree traversal, matrix composition and `applyChildren` stay in Java
because they depend on Figura's parent-first render order.

## Layout

`PhysBoneManager.simulateNative()` packs one bone into a `float[64]`. The offsets
are mirrored by the `O_*` constants in `src/lib.rs`:

| Offset | Field |
| --- | --- |
| 0-2 | `worldBase` |
| 3-5 | `pos` (in/out) |
| 6-8 | `velocity` (in/out) |
| 9 | `initialized` (in/out) |
| 10-37 | preset/config parameters |
| 38-53 | `worldMatrix`, column-major |
| 54 | `collided` (out) |
| 55-56 | `pitch`, `yaw` (out) |
| 57 | `applied` (out; false = Java must not touch children) |

Colliders are uploaded once per frame as six faces per collider:

```
pos(3) normal0(3) normal1(3) normal2(3) size(3)   // 15 floats per face
```

plus one `int` face mask per collider (bit 0 = N, ... bit 5 = D), and world
blocks as six floats (`minX, minY, minZ, maxX, maxY, maxZ`).

## Build

```
cargo build --release
```

The normal Gradle build runs this automatically when Cargo is on `PATH` and
stages the library into the jar under
`assets/gce/natives/<os>-<arch>/`. If Cargo is missing the mod still builds and
uses the Java solver.

Only the host platform is built automatically. To ship more platforms, build
on/for each target and place the library next to the others. Expected names:

| Classifier | Library |
| --- | --- |
| `windows-x86_64` | `gce_physics.dll` |
| `linux-x86_64` / `linux-aarch64` | `libgce_physics.so` |
| `macos-x86_64` / `macos-aarch64` | `libgce_physics.dylib` |

## Rules

* Keep this crate free of rendering/Minecraft dependencies; it must stay a pure
  float math library.
* Any physics behaviour change must be applied to both this crate and
  `PhysBoneManager.simulateJava`. The Java path is the fallback and the reference.
* Do not change the `float[64]` layout without updating both sides.
