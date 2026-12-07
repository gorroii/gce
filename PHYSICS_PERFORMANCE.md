# Physics performance: current cost and how to reach 0.050 ms

This note is about the physbone solver used by `figura.physics.*`, the Rust
`rust/gce_physics` backend, and what it would take to simulate hundreds of tails
inside a 0.050 ms frame budget.

## Current measured cost

Single-bone microbenchmark (same machine, Java 21, release Rust, one thread):

| Workload | Java reference | Rust native | Speedup |
| --- | ---: | ---: | ---: |
| 1 collider, 2 nodes | 2371 ns | 1694 ns | 1.4x |
| 20 colliders, 4 nodes | 12580 ns | 4355 ns | 2.9x |

The native number includes the JNI call, packing `float[64]` and unpacking the
result. It is **per bone per frame**, because the tree is simulated parent before
child: a child's world matrix depends on the parent's solved pitch/yaw.

The bundled tail has 4 bones, 6 generated body colliders, `nodeDensity = 1` and
world collision enabled. A rough 300-tail budget with the current architecture:

* 1,200 bones x ~1.7-2.5 us = **2.0-3.0 ms** just for native solve calls.
* 300 x Java `updateTree`/`applyChildren`/`collectWorldBoxes` = several
  **milliseconds more**, dominated by JOML allocations and block lookups.
* 300 native `setFrame` calls copy colliders and world boxes every frame.

So 300 tails will land in the **6-20 ms** range, not 0.050 ms. The stress command
was added to measure the real number:

```
/gcefigura stress 30 300
```

The F3 screen shows both the local player's physics time and the stress total.
It now also shows how many block collision queries the shared world snapshot
performed during the current tick.

## Implemented in this pass (no visual/solver change)

These are the cheap, behaviour-preserving items from the issue. They do not
touch the solver math or the render path.

* **One shared world snapshot per tick.** `WorldCollisionCache` tracks the union
  of all avatar volumes, scans it once as a background budgeted rebuild (a few
  thousand blocks per frame, never a single spike), and installs the resulting
  array in Rust once via `NativePhysicsSolver.setSharedWorld`. Every avatar then
  costs only a bounds check. An earlier attempt scanned a region per avatar and
  copied the box list into every native state; that was slower than the original
  and is gone. Avatars outside the snapshot (or a scene too large to share)
  fall back to their own tight snapshot. F3 reports
  `GCE world: N blocks/tick, R scans, shared|per-avatar`.
* **Spatial grid for world boxes in Rust.** The shared list is indexed in a
  uniform grid, so a bone only visits boxes in the cells its sweep overlaps
  instead of every box in the snapshot. `cargo test` compares the grid
  broadphase against a brute-force scan and requires bit-identical results.
* **No per-frame allocations in the transform hot path.** `PartCustomization`,
  `FiguraModelPart.applyVanillaTransforms`, `updateTree`, `applyChildren`,
  `updateColliderBox` and the Java fallback solver now reuse scratch
  matrices/vectors instead of allocating. The maths is bit-identical to the
  previous implementations (verified with a standalone JOML comparison of
  `recalculate`, `applyVanillaTransforms`, `applyChildren` and the split
  constant/two-matrix form of `applyChildren`).
* **Trig calls removed from the per-frame path.** `applyChildren` used to build
  ~11 matrices per child every frame (~16 sin/cos calls). The part that depends
  only on pivots/rotations is now cached per child (rebuilt only when an
  animation changes it), so a frame computes just `T(parentPivot) *
  Rz(yaw) * Rx(pitch) * constant`. `PartCustomization.recalculate` also caches
  its rotation matrix and normal scale by input values, which matters for body
  colliders that are recalculated three times per frame.
* **Only physics-relevant parts are traversed.** `updateTree` skips subtrees
  that contain neither a bone nor a collider. The render pass still builds its
  own pose stack for every part, so nothing drawn changes.
* **Precomputed collider blacklist masks.** The old code rebuilt a bit mask by
  doing a `HashSet<String>` lookup per collider per bone per frame.
* **Rust buffer reuse.** `setFrame` no longer allocates `vec![...]` for the
  collider/mask/world transfer buffers on every avatar every frame.
* **World snapshot upload only when it changes.** With the shared snapshot the
  Java side passes a flag so Rust keeps its previous boxes for the other render
  frames of the same game tick, instead of re-copying an identical array.
* **World collision broadphase.** `resolve_world_collision` pre-filters the world
  boxes to those overlapping the bone's sweep AABB once per bone (instead of
  testing every box at every sample point), and uses the grid above. `cargo test`
  contains a brute-force equivalence test.

Still open (needs the bigger boundary change): one JNI `solve` per bone. Batching
it requires moving part-tree composition (`updateTree` + `applyChildren`) into
Rust, because a child bone's world matrix depends on the parent's pitch/yaw
solved in the same frame. That is the next large win, followed by
sleeping/distance LOD.

## Why 0.050 ms is hard

0.050 ms = **50 us for all tails**.

* 300 tails = **167 ns per tail**
* 4 bones per tail = **42 ns per bone**

42 ns is less than a single JNI boundary crossing on this machine. The current
`float[64]` transfer alone is a large fraction of the 1.7 us measurement.
Therefore 0.050 ms is impossible without **batching** and removing the per-bone
Java/native boundary.

## Where the time actually goes

1. **One JNI call per bone.** 1,200 calls per frame. Each call copies 256 bytes
   in, runs the solve, and copies 256 bytes out.
2. **Tree/matrix work stays in Java.** `updateTree` allocates a `Matrix4f` per
   part; `applyChildren` allocates several matrices and vectors per child. For
   300 tails this is thousands of short-lived objects per frame.
3. **Colliders are rebuilt and copied per avatar per frame.** Body colliders
   follow vanilla limbs and change every frame, so they cannot simply be cached
   forever, but they can be packed once for all avatars.
4. **World collision queries per avatar.** Each avatar snapshots ~27 blocks and
   calls `getCollisionShape` for them. 300 avatars = ~8,100 block queries per
   frame on the render thread.
5. **No broadphase.** The node loop is `nodes x colliders x faces`. For six body
   colliders that is small, but for large models it grows quickly.
6. **Everything is serial.** 300 tails are independent, yet they are simulated
   in one loop on the render thread.

## What Jolt and Rapier do (and what to copy)

The sources were checked with DeepWiki and GitHub code search.

### Jolt Physics

* Jobs: `PhysicsSystem::Update(float, int, TempAllocator*, JobSystem*)` schedules
  collision, integration, island and constraint work through a `JobSystem`.
* SIMD `Vec3`/`Vec4` plus scalar/vector code paths.
* Lock-free broadphase, batched active-body tests (16 at a time), pair queues.
* Simulation islands, sleeping, and warm-started sequential impulses.
* A caller-provided `TempAllocator` for per-step scratch data.
* Jolt's own multicore article shows 4.9x at 8 threads (5.7x with SMT), then
  scaling flattens around 16 cores due to memory bandwidth/atomics.

### Rapier

* Constraint solving is **SIMD-batched** (`SimdReal`, `SIMD_WIDTH`, default 4
  contacts per instruction, `simd8` widens to 8).
* Optional `parallel` feature uses Rayon for broadphase, narrowphase and solver.
* Staged island solver: constraints are colored so same-color constraints touch
  disjoint bodies, then packed into SIMD chunks.
* Islands sleep as a unit; joint builders and chunk layouts are cached across
  steps.
* Default 4 solver iterations; joint warmstarting is opt-in.

### What transfers to physbones

Physbones are not rigid bodies. Jolt/Rapier would add bodies, colliders, joints,
contact manifolds, island building and solver iterations. For 1,200 tiny chains,
that fixed overhead is larger than a custom pendulum solver. The useful ideas
are architectural:

* data-oriented/SIMD math
* batching and tight loops
* broadphase/candidate pruning
* sleeping/LOD
* persistent scratch buffers
* job-system parallelism across independent chains

Do **not** port to Jolt/Rapier to reach 0.050 ms. Use their techniques.

## Roadmap to 0.050 ms

Expected gains are for 1,200 bones; measure after each step.

### 1. One native call per frame (not per bone)

Flatten all avatars/bones into SoA buffers:

```
positions[], velocities[], base[], lengths[], params[],
parentIndex[], localMatrix[], colliders[], worldBoxes[]
```

`PhysicsFrame.solve(...)` uploads once, runs the whole tree (or a dependency
ordered list) in Rust, and downloads the results once. This removes ~1,200 JNI
crossings and array copies.

Expected: **2-4x** on the solve path.

### 2. Move the tree/matrix composition into Rust

Pack each bone's local matrix and the `applyChildren` parameters. Rust computes
`world = parentWorld * local`, solves, then builds the child override matrix.
Java only uploads once and reads pitch/yaw back for rendering.

This also removes the `Matrix4f`/`Vector3f` churn from the render thread.

Expected: **2-5x** once the JNI boundary is also gone. This is the largest single
win for many tails.

### 3. SoA + SIMD

The solver is scalar and branch-light. Process 4 or 8 bones/nodes per lane
(`f32x4`/`f32x8`). Collision face tests can be evaluated for 4 nodes at once;
the per-lane masks produce a bitmask of hits.

Expected: **2-4x** on the collision loop.

### 4. Broadphase and candidate pruning

Each tail only collides with its own body colliders and nearby blocks. Build
those pairs once per avatar instead of scanning every collider for every node.
For world blocks, keep a per-section AABB cache updated on block changes rather
than calling `getCollisionShape` 8,100 times per frame.

Expected: **2-10x** on collision-heavy scenes.

### 5. Sleeping and distance LOD

If a tail's max bone speed stays under an epsilon for N frames, skip it and reuse
the last pose. Distant avatars can step at 20-30 Hz and interpolate. The stress
test spins every tail, so it will not sleep; real scenes benefit.

Expected: workload-dependent, often **10x+** in normal gameplay.

### 6. Parallelism

300 tails are independent. Use a persistent worker pool (or Rust Rayon) for the
solve phase. Snapshot world/collider data on the main thread first, then run the
pure solver on workers.

Expected: **4-6x** on 8 cores, limited by memory bandwidth and scheduling. At
0.050 ms the scheduling cost itself is a significant fraction, so keep workers
persistent and batch large chunks.

### 7. Render-only instancing (not physics)

If 300 tails use the **same** motion, solve one and instance the pose 300 times.
This is what makes a demo hit 0.050 ms trivially, but it is not a real
simulation. Only use it for a visual demo, never for gameplay.

## Realistic target

With steps 1-6 on a modern desktop CPU:

| Scene | Realistic physics time |
| --- | ---: |
| 1 tail, 4 bones | ~5-20 us |
| 300 tails, 1,200 bones, one core, batched SIMD | **0.2-0.6 ms** |
| Same, 8 worker threads | **0.05-0.15 ms** |
| Same, with sleeping/LOD in normal gameplay | **<0.05 ms** |

So **0.050 ms for 300 actively moving tails is only realistic with batching +
SIMD + multithreading**, and it is at the edge of the budget. Getting there
requires replacing the current per-bone JNI design, not tuning the existing
solver. On a single thread, 0.2-0.5 ms is the honest target for 300 tails with
the same visual quality.

## What not to do

* **Rapier/Jolt via JNI**: native packaging + rigid-body/joint overhead for a
  problem that is not rigid-body simulation.
* **GPU compute**: a single dispatch is fast, but readback + render-thread sync
  costs more than 0.050 ms for 1,200 bones.
* **Lower solver quality**: fewer iterations or disabling world collision would
  hit the number by changing the visuals, which defeats the requirement.
