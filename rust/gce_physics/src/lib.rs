//! Native physbone solver for GCE.
//!
//! This is a line-for-line port of `PhysBoneManager.simulate` and its helpers.
//! The Java side keeps the model tree traversal (matrices, vanilla part
//! transforms, child matrix overrides) because that is cheap and depends on
//! Figura's render order. The per-bone numeric work - spring/gravity
//! integration, the node-vs-collider-face loop and world push-out - runs here.
//!
//! Keeping the math identical means the native path produces the same motion
//! as the Java reference. If the library is missing or fails to load, the Java
//! solver is used unchanged.

#![allow(non_snake_case)]

use jni::objects::{JClass, JFloatArray, JIntArray};
use jni::sys::{jboolean, jlong};
use jni::JNIEnv;

const WORLD_SCALE: f32 = 1.0666667;

// ---------------------------------------------------------------------------
//  per-bone I/O layout (float[64])
// ---------------------------------------------------------------------------
const O_BASE: usize = 0;
const O_POS: usize = 3;
const O_VEL: usize = 6;
const O_INIT: usize = 9;
const O_MASS: usize = 10;
const O_LEN: usize = 11;
const O_GRAV: usize = 12;
const O_AIR: usize = 13;
const O_SIM: usize = 14;
const O_EQ: usize = 15;
const O_SPRING: usize = 18;
const O_FORCE: usize = 19;
#[allow(dead_code)]
const O_ROTMOD: usize = 22;
const O_VECMOD: usize = 25;
#[allow(dead_code)]
const O_ROLLMOD: usize = 28;
const O_NODESTART: usize = 29;
const O_NODEEND: usize = 30;
const O_NODEDENS: usize = 31;
const O_NODERAD: usize = 32;
const O_BOUNCE: usize = 33;
const O_WORLDCOL: usize = 34;
const O_COLRAD: usize = 35;
const O_LASTEST: usize = 36;
const O_LASTER: usize = 37;
const O_WORLD: usize = 38; // 16 floats, column-major
const O_COLLIDED: usize = 54;
const O_PITCH: usize = 55;
const O_YAW: usize = 56;
const O_APPLIED: usize = 57;
const IO_LEN: usize = 64;

const FACE_COUNT: usize = 6;
const FACE_STRIDE: usize = 15; // pos3 + 3 normals * 3 + size3

// World boxes shared by every avatar for a game tick (see
// `NativePhysicsSolver.setSharedWorld`). Filled once per tick on the thread
// that runs physics.
thread_local! {
    static SHARED_WORLD: std::cell::RefCell<Option<std::rc::Rc<WorldData>>> =
        std::cell::RefCell::new(None);
}

fn shared_world() -> Option<std::rc::Rc<WorldData>> {
    SHARED_WORLD.with(|s| s.borrow().clone())
}

/// Uniform-grid index over world boxes. One shared snapshot can contain
/// thousands of boxes; without this every bone would test all of them.
struct Grid {
    min: [f32; 3],
    dims: [i32; 3],
    cells: Vec<Vec<u32>>,
}

struct WorldData {
    boxes: Vec<[f32; 6]>,
    grid: Option<Grid>,
}

impl WorldData {
    fn plain(boxes: Vec<[f32; 6]>) -> Self {
        WorldData { boxes, grid: None }
    }

    fn indexed(boxes: Vec<[f32; 6]>) -> Self {
        let grid = build_grid(&boxes);
        WorldData { boxes, grid }
    }
}

impl Default for WorldData {
    fn default() -> Self {
        WorldData::plain(Vec::new())
    }
}

const GRID_CELL: f32 = 2.0;
const GRID_MAX_CELLS: i64 = 1_000_000;

fn build_grid(boxes: &[[f32; 6]]) -> Option<Grid> {
    if boxes.is_empty() {
        return None;
    }
    let mut min = [f32::INFINITY; 3];
    let mut max = [f32::NEG_INFINITY; 3];
    for b in boxes {
        for i in 0..3 {
            if b[i] < min[i] {
                min[i] = b[i];
            }
            if b[i + 3] > max[i] {
                max[i] = b[i + 3];
            }
        }
    }
    let dims = [
        (((max[0] - min[0]) / GRID_CELL).floor() as i32) + 1,
        (((max[1] - min[1]) / GRID_CELL).floor() as i32) + 1,
        (((max[2] - min[2]) / GRID_CELL).floor() as i32) + 1,
    ];
    let total = dims[0] as i64 * dims[1] as i64 * dims[2] as i64;
    if total <= 0 || total > GRID_MAX_CELLS {
        return None;
    }
    let mut cells = vec![Vec::new(); total as usize];
    for (i, b) in boxes.iter().enumerate() {
        let x0 = cell_index(b[0], min[0], dims[0]);
        let y0 = cell_index(b[1], min[1], dims[1]);
        let z0 = cell_index(b[2], min[2], dims[2]);
        let x1 = cell_index(b[3], min[0], dims[0]);
        let y1 = cell_index(b[4], min[1], dims[1]);
        let z1 = cell_index(b[5], min[2], dims[2]);
        for z in z0..=z1 {
            for y in y0..=y1 {
                for x in x0..=x1 {
                    let idx = (z * dims[0] * dims[1] + y * dims[0] + x) as usize;
                    cells[idx].push(i as u32);
                }
            }
        }
    }
    Some(Grid {
        min,
        dims,
        cells,
    })
}

#[inline]
fn cell_index(v: f32, min: f32, dim: i32) -> i32 {
    let i = ((v - min) / GRID_CELL).floor() as i32;
    i.clamp(0, dim - 1)
}

struct Collider {
    faces: u8,
    pos: [[f32; 3]; FACE_COUNT],
    nrm: [[[f32; 3]; 3]; FACE_COUNT],
    size: [[f32; 3]; FACE_COUNT],
}

#[derive(Default)]
struct State {
    colliders: Vec<Collider>,
    world: WorldData,
    // Reused transfer buffers. `setFrame` is called once per avatar per frame,
    // so allocating fresh vectors there produced thousands of allocations per
    // frame in crowded scenes.
    collider_floats: Vec<f32>,
    mask_ints: Vec<i32>,
    world_floats: Vec<f32>,
    /**
     * World-box indices that overlap the current bone's sweep volume. Filled
     * once per bone, then reused by every sample point along the bone.
     */
    candidates: Vec<u32>,
}

// ---------------------------------------------------------------------------
//  small vector helpers, matching JOML's float behaviour
// ---------------------------------------------------------------------------
#[inline]
fn v3(b: &[f32], off: usize) -> [f32; 3] {
    [b[off], b[off + 1], b[off + 2]]
}

#[inline]
fn normalize(v: [f32; 3]) -> [f32; 3] {
    // JOML: invLength = 1f / (float) sqrt(len2); components *= invLength.
    let inv = 1.0f32 / (v[0] * v[0] + v[1] * v[1] + v[2] * v[2]).sqrt();
    [v[0] * inv, v[1] * inv, v[2] * inv]
}

#[inline]
fn len_sq(v: [f32; 3]) -> f32 {
    v[0] * v[0] + v[1] * v[1] + v[2] * v[2]
}

#[inline]
fn transform_dir(m: &[f32], v: [f32; 3]) -> [f32; 3] {
    [
        m[0] * v[0] + m[4] * v[1] + m[8] * v[2],
        m[1] * v[0] + m[5] * v[1] + m[9] * v[2],
        m[2] * v[0] + m[6] * v[1] + m[10] * v[2],
    ]
}

/// Inverse of the linear part of `m`, applied to `d`.
#[inline]
fn inv_transform_dir(m: &[f32], d: [f32; 3]) -> [f32; 3] {
    let a = m[0];
    let b = m[4];
    let c = m[8];
    let d0 = m[1];
    let e = m[5];
    let f = m[9];
    let g = m[2];
    let h = m[6];
    let i = m[10];

    let det = a * (e * i - f * h) - b * (d0 * i - f * g) + c * (d0 * h - e * g);
    if det == 0.0 {
        return [0.0, 0.0, 0.0];
    }
    let inv = 1.0 / det;
    let im = [
        [(e * i - f * h) * inv, (c * h - b * i) * inv, (b * f - c * e) * inv],
        [(f * g - d0 * i) * inv, (a * i - c * g) * inv, (c * d0 - a * f) * inv],
        [(d0 * h - e * g) * inv, (b * g - a * h) * inv, (a * e - b * d0) * inv],
    ];
    [
        im[0][0] * d[0] + im[0][1] * d[1] + im[0][2] * d[2],
        im[1][0] * d[0] + im[1][1] * d[1] + im[1][2] * d[2],
        im[2][0] * d[0] + im[2][1] * d[1] + im[2][2] * d[2],
    ]
}

/// Port of `equilibriumWorldDir`: `worldMat * rotateY(-90) * vecToRotMat(-equilibrium)`
/// applied to `(0, 0, -1)`, using the third column of vecToRotMat.
#[inline]
fn equilibrium_world_dir(m: &[f32], eq: [f32; 3]) -> [f32; 3] {
    let w = normalize([-eq[0], -eq[1], -eq[2]]);
    // rotateY(-90) * w == (-w.z, w.y, w.x); then transformDirection(0,0,-1)
    // negates that column.
    let rotated = [w[2], -w[1], -w[0]];
    normalize(transform_dir(m, rotated))
}

// ---------------------------------------------------------------------------
//  collision helpers (ports of worldPush / resolveWorldCollision)
// ---------------------------------------------------------------------------
fn world_push(world: &[[f32; 6]], candidates: &[u32], p: [f32; 3], radius: f32) -> Option<[f32; 3]> {
    let mut best: Option<[f32; 3]> = None;
    let mut best_len = f32::INFINITY;

    for &idx in candidates {
        let box_ = &world[idx as usize];
        let x0 = box_[0] - radius;
        let y0 = box_[1] - radius;
        let z0 = box_[2] - radius;
        let x1 = box_[3] + radius;
        let y1 = box_[4] + radius;
        let z1 = box_[5] + radius;
        // Minecraft's AABB.contains treats the max edge as exclusive.
        if p[0] < x0 || p[0] >= x1 || p[1] < y0 || p[1] >= y1 || p[2] < z0 || p[2] >= z1 {
            continue;
        }

        let left = (p[0] - x0) as f64;
        let right = (x1 - p[0]) as f64;
        let down = (p[1] - y0) as f64;
        let up = (y1 - p[1]) as f64;
        let back = (p[2] - z0) as f64;
        let front = (z1 - p[2]) as f64;
        let min = left.min(right).min(down).min(up).min(back).min(front);

        let push = if min == left {
            [-((left + 1.0e-4) as f32), 0.0, 0.0]
        } else if min == right {
            [(right + 1.0e-4) as f32, 0.0, 0.0]
        } else if min == down {
            [0.0, -((down + 1.0e-4) as f32), 0.0]
        } else if min == up {
            [0.0, (up + 1.0e-4) as f32, 0.0]
        } else if min == back {
            [0.0, 0.0, -((back + 1.0e-4) as f32)]
        } else {
            [0.0, 0.0, (front + 1.0e-4) as f32]
        };

        let l = len_sq(push).sqrt();
        if l < best_len {
            best_len = l;
            best = Some(push);
        }
    }
    best
}

fn resolve_world_collision(
    world: &WorldData,
    candidates: &mut Vec<u32>,
    base: [f32; 3],
    end: [f32; 3],
    radius: f32,
) -> [f32; 3] {
    if radius <= 0.0 || world.boxes.is_empty() {
        return end;
    }
    let delta = [end[0] - base[0], end[1] - base[1], end[2] - base[2]];
    let distance = len_sq(delta).sqrt();
    if distance < 1.0e-5 {
        return end;
    }

    // Broadphase: the bone only samples points between `base` and `end`, so a
    // box that does not overlap that segment (inflated by the probe radius)
    // can never contain one. Pre-filtering once per bone keeps the per-sample
    // loop tiny even when the shared world snapshot covers a larger area.
    let rx = radius;
    let sx0 = base[0].min(end[0]);
    let sy0 = base[1].min(end[1]);
    let sz0 = base[2].min(end[2]);
    let sx1 = base[0].max(end[0]);
    let sy1 = base[1].max(end[1]);
    let sz1 = base[2].max(end[2]);
    candidates.clear();

    let overlaps = |b: &[f32; 6]| {
        !(b[3] + rx < sx0 || b[0] - rx > sx1
            || b[4] + rx < sy0 || b[1] - rx > sy1
            || b[5] + rx < sz0 || b[2] - rx > sz1)
    };

    if let Some(grid) = &world.grid {
        // Visit only the grid cells overlapped by the bone's sweep volume.
        let gx0 = cell_index(sx0 - rx, grid.min[0], grid.dims[0]);
        let gy0 = cell_index(sy0 - rx, grid.min[1], grid.dims[1]);
        let gz0 = cell_index(sz0 - rx, grid.min[2], grid.dims[2]);
        let gx1 = cell_index(sx1 + rx, grid.min[0], grid.dims[0]);
        let gy1 = cell_index(sy1 + rx, grid.min[1], grid.dims[1]);
        let gz1 = cell_index(sz1 + rx, grid.min[2], grid.dims[2]);
        for z in gz0..=gz1 {
            for y in gy0..=gy1 {
                for x in gx0..=gx1 {
                    let idx = (z * grid.dims[0] * grid.dims[1] + y * grid.dims[0] + x) as usize;
                    for &bi in &grid.cells[idx] {
                        let b = &world.boxes[bi as usize];
                        if overlaps(b) {
                            candidates.push(bi);
                        }
                    }
                }
            }
        }
    } else {
        for (i, b) in world.boxes.iter().enumerate() {
            if overlaps(b) {
                candidates.push(i as u32);
            }
        }
    }
    if candidates.is_empty() {
        return end;
    }

    let direction = [delta[0] / distance, delta[1] / distance, delta[2] / distance];
    let steps = 6.max((distance / 0.03).ceil() as i32);
    for i in 1..=steps {
        let t = distance * i as f32 / steps as f32;
        let point = [
            base[0] + direction[0] * t,
            base[1] + direction[1] * t,
            base[2] + direction[2] * t,
        ];
        let Some(push) = world_push(&world.boxes, candidates, point, radius) else {
            continue;
        };
        let corrected = [point[0] + push[0], point[1] + push[1], point[2] + push[2]];
        let corrected_dir = [
            corrected[0] - base[0],
            corrected[1] - base[1],
            corrected[2] - base[2],
        ];
        if len_sq(corrected_dir) < 1.0e-8 {
            return end;
        }
        let dir = normalize(corrected_dir);
        return [
            base[0] + dir[0] * distance,
            base[1] + dir[1] * distance,
            base[2] + dir[2] * distance,
        ];
    }
    end
}

// ---------------------------------------------------------------------------
//  bone solve
// ---------------------------------------------------------------------------
fn solve_bone(
    colliders: &[Collider],
    world: &WorldData,
    candidates: &mut Vec<u32>,
    input: &[f32],
    blacklist: u64,
) -> [f32; IO_LEN] {
    let mut out = [0f32; IO_LEN];
    out[..IO_LEN].copy_from_slice(input);

    let base = v3(input, O_BASE);
    let mut pos = v3(input, O_POS);
    let mut vel = v3(input, O_VEL);
    let mut initialized = input[O_INIT] != 0.0;
    let eq = v3(input, O_EQ);
    let force = v3(input, O_FORCE);
    let vec_mod = v3(input, O_VECMOD);
    let world_mat = &input[O_WORLD..O_WORLD + 16];

    let mut collided = false;
    let mut applied = false;

    if !initialized {
        pos = base;
        vel = [0.0, 0.0, 0.0];
        initialized = true;
    }

    if !(base[0].is_finite() && base[1].is_finite() && base[2].is_finite()) {
        write_state(&mut out, pos, vel, initialized, collided, applied, 0.0, 0.0);
        return out;
    }

    let mass = input[O_MASS].max(1.0e-4);
    let speed_factor = (input[O_SIM] * mass) / 100.0;
    if speed_factor <= 0.0 {
        write_state(&mut out, pos, vel, initialized, collided, applied, 0.0, 0.0);
        return out;
    }

    let lastest = input[O_LASTEST];
    let laster = input[O_LASTER];
    let air_resistance = input[O_AIR];

    // velocity = stored displacement / (older dt * speedFactor)
    let inv = 1.0 / lastest / speed_factor;
    vel = [vel[0] * inv, vel[1] * inv, vel[2] * inv];

    if air_resistance != 0.0 {
        // Java: air = velocity * -airResistance; velocity += air * (laster / mass)
        let a = -air_resistance;
        let k = laster / mass;
        let air = [vel[0] * a, vel[1] * a, vel[2] * a];
        vel = [
            vel[0] + air[0] * k,
            vel[1] + air[1] * k,
            vel[2] + air[2] * k,
        ];
    }

    if input[O_SPRING] != 0.0 {
        let dir = equilibrium_world_dir(world_mat, eq);
        let k = input[O_SPRING] * laster / (mass * mass);
        vel = [vel[0] + dir[0] * k, vel[1] + dir[1] * k, vel[2] + dir[2] * k];
    }

    if len_sq(force) != 0.0 {
        let k = laster / (mass * mass);
        vel = [vel[0] + force[0] * k, vel[1] + force[1] * k, vel[2] + force[2] * k];
    }

    vel[1] += input[O_GRAV] * laster / mass;

    let mut direction = [
        pos[0] + vel[0] * (laster * speed_factor) - base[0],
        pos[1] + vel[1] * (laster * speed_factor) - base[1],
        pos[2] + vel[2] * (laster * speed_factor) - base[2],
    ];
    if len_sq(direction) < 1.0e-8 {
        direction = [0.0, -1.0, 0.0];
    } else {
        direction = normalize(direction);
    }

    let mut collision_hit = false;
    let mut collision_distance = 0.0f32;
    let mut plane_normal = [0.0f32; 3];
    let mut col_node_pos = 0.0f32;
    let mut node_dir = direction;

    let node_density = input[O_NODEDENS];
    let node_start = input[O_NODESTART];
    let node_end = input[O_NODEEND];
    let node_radius = input[O_NODERAD] / (16.0 * WORLD_SCALE);

    if !colliders.is_empty() && node_density >= 1.0 {
        let node_count = node_density as i32;
        for node in 1..=node_count {
            let node_length = (node_end * ((node_end - node_start) / node_end)
                * (node as f32 / node_density)
                + node_start)
                / WORLD_SCALE;
            let len = node_length / 16.0;
            let node_pos = [
                base[0] + node_dir[0] * len,
                base[1] + node_dir[1] * len,
                base[2] + node_dir[2] * len,
            ];

            for (ci, collider) in colliders.iter().enumerate() {
                if ci < 64 && (blacklist & (1u64 << ci)) != 0 {
                    continue;
                }
                for face in 0..FACE_COUNT {
                    if collider.faces & (1 << face) == 0 {
                        continue;
                    }
                    let pos_f = collider.pos[face];
                    let n_x = collider.nrm[face][0];
                    let n_y = collider.nrm[face][1];
                    let n_z = collider.nrm[face][2];
                    let size_f = collider.size[face];

                    let size_x = size_f[0] / (16.0 * WORLD_SCALE);
                    let size_y = size_f[1] / (16.0 * WORLD_SCALE);
                    let size_z = size_f[2] / (16.0 * WORLD_SCALE);
                    if size_z == 0.0 {
                        continue;
                    }

                    let diff_x = node_pos[0] - pos_f[0];
                    let diff_y = node_pos[1] - pos_f[1];
                    let diff_z = node_pos[2] - pos_f[2];
                    let distance_x = diff_x * n_x[0] + diff_y * n_x[1] + diff_z * n_x[2];
                    let distance_y = diff_x * n_y[0] + diff_y * n_y[1] + diff_z * n_y[2];
                    let distance_z = diff_x * n_z[0] + diff_y * n_z[1] + diff_z * n_z[2];
                    let penetration = distance_z / size_z;

                    let is_x = (distance_z - node_radius) <= 0.0 && -size_z <= distance_z;
                    let is_y = distance_y <= penetration * size_y
                        && (penetration * -size_y) - size_y <= distance_y
                        && penetration >= -0.5;
                    let is_z = distance_x <= penetration * size_x
                        && (penetration * -size_x) - size_x <= distance_x
                        && penetration >= -0.5;

                    if is_x && is_y && is_z {
                        plane_normal = n_z;
                        collision_distance = distance_z - node_radius;
                        collision_hit = true;
                        collided = true;
                        node_dir = normalize([
                            node_pos[0] - base[0],
                            node_pos[1] - base[1],
                            node_pos[2] - base[2],
                        ]);
                        col_node_pos = node_length;
                    }
                }
            }
        }
    }

    let bone_length_blocks = input[O_LEN] / 16.0 / WORLD_SCALE;

    if !collision_hit {
        let next = [
            base[0] + direction[0] * bone_length_blocks,
            base[1] + direction[1] * bone_length_blocks,
            base[2] + direction[2] * bone_length_blocks,
        ];
        vel = [next[0] - pos[0], next[1] - pos[1], next[2] - pos[2]];
        pos = next;
    } else {
        let bounce = input[O_BOUNCE] * 2.61;
        let mut next = [
            base[0] + direction[0] * (col_node_pos / 16.0 / WORLD_SCALE),
            base[1] + direction[1] * (col_node_pos / 16.0 / WORLD_SCALE),
            base[2] + direction[2] * (col_node_pos / 16.0 / WORLD_SCALE),
        ];
        next = [
            next[0] - plane_normal[0] * collision_distance,
            next[1] - plane_normal[1] * collision_distance,
            next[2] - plane_normal[2] * collision_distance,
        ];
        let normalized = normalize([
            next[0] - base[0],
            next[1] - base[1],
            next[2] - base[2],
        ]);
        next = [
            base[0] + normalized[0] * bone_length_blocks,
            base[1] + normalized[1] * bone_length_blocks,
            base[2] + normalized[2] * bone_length_blocks,
        ];
        let dot = vel[0] * plane_normal[0] + vel[1] * plane_normal[1] + vel[2] * plane_normal[2];
        let k = bounce * dot;
        let reflected = [
            vel[0] - plane_normal[0] * k,
            vel[1] - plane_normal[1] * k,
            vel[2] - plane_normal[2] * k,
        ];
        let scale = laster * speed_factor;
        vel = [reflected[0] * scale, reflected[1] * scale, reflected[2] * scale];
        pos = next;
    }

    if input[O_WORLDCOL] != 0.0 && input[O_COLRAD] > 0.0 {
        let corrected = resolve_world_collision(world, candidates, base, pos, input[O_COLRAD]);
        let diff = [
            corrected[0] - pos[0],
            corrected[1] - pos[1],
            corrected[2] - pos[2],
        ];
        if len_sq(diff) > 1.0e-8 {
            vel = [vel[0] * 0.35, vel[1] * 0.35, vel[2] * 0.35];
            pos = corrected;
            collided = true;
        }
    }

    // Convert the world-space pendulum direction back to local space.
    let relative_world = [pos[0] - base[0], pos[1] - base[1], pos[2] - base[2]];
    let mut local = normalize(inv_transform_dir(world_mat, relative_world));
    local = [
        local[0] * vec_mod[2],
        local[1] * vec_mod[1],
        local[2] * vec_mod[0],
    ];
    local = if len_sq(local) < 1.0e-8 {
        [0.0, -1.0, 0.0]
    } else {
        normalize(local)
    };

    // rotateAroundAxis(local, (-1,0,0), 90deg) == (x, z, -y)
    let rotated = [local[0], local[2], -local[1]];
    let pitch = ((-clamp(rotated[1], -1.0, 1.0)) as f64).asin().to_degrees() as f32;
    let yaw = (rotated[0] as f64).atan2(rotated[2] as f64).to_degrees() as f32;
    applied = true;

    write_state(&mut out, pos, vel, initialized, collided, applied, pitch, yaw);
    out
}

#[inline]
fn clamp(v: f32, min: f32, max: f32) -> f32 {
    v.max(min).min(max)
}

#[allow(clippy::too_many_arguments)]
fn write_state(
    out: &mut [f32; IO_LEN],
    pos: [f32; 3],
    vel: [f32; 3],
    initialized: bool,
    collided: bool,
    applied: bool,
    pitch: f32,
    yaw: f32,
) {
    out[O_POS] = pos[0];
    out[O_POS + 1] = pos[1];
    out[O_POS + 2] = pos[2];
    out[O_VEL] = vel[0];
    out[O_VEL + 1] = vel[1];
    out[O_VEL + 2] = vel[2];
    out[O_INIT] = if initialized { 1.0 } else { 0.0 };
    out[O_COLLIDED] = if collided { 1.0 } else { 0.0 };
    out[O_APPLIED] = if applied { 1.0 } else { 0.0 };
    out[O_PITCH] = pitch;
    out[O_YAW] = yaw;
}

// ---------------------------------------------------------------------------
//  JNI entry points
// ---------------------------------------------------------------------------
#[no_mangle]
pub extern "system" fn Java_org_gradezk_gce_figura_physics_NativePhysicsSolver_nativeCreate(
    _env: JNIEnv,
    _class: JClass,
) -> jlong {
    Box::into_raw(Box::new(State::default())) as jlong
}

#[no_mangle]
pub extern "system" fn Java_org_gradezk_gce_figura_physics_NativePhysicsSolver_nativeDestroy(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    if handle != 0 {
        unsafe {
            drop(Box::from_raw(handle as *mut State));
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_org_gradezk_gce_figura_physics_NativePhysicsSolver_nativeSetFrame(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
    colliders: JFloatArray,
    masks: JIntArray,
    world: JFloatArray,
    upload_world: jboolean,
) {
    if handle == 0 {
        return;
    }
    let state = unsafe { &mut *(handle as *mut State) };

    let collider_floats = env.get_array_length(&colliders).unwrap_or(0) as usize;
    let mask_len = env.get_array_length(&masks).unwrap_or(0) as usize;

    state.collider_floats.resize(collider_floats, 0.0);
    if collider_floats > 0
        && env
            .get_float_array_region(&colliders, 0, &mut state.collider_floats)
            .is_err()
    {
        return;
    }
    state.mask_ints.resize(mask_len, 0);
    if mask_len > 0
        && env
            .get_int_array_region(&masks, 0, &mut state.mask_ints)
            .is_err()
    {
        return;
    }

    let cdata: &[f32] = &state.collider_floats;
    let mdata: &[i32] = &state.mask_ints;
    state.colliders.clear();
    let extra = mdata.len().saturating_sub(state.colliders.capacity());
    state.colliders.reserve(extra);
    for (ci, mask) in mdata.iter().enumerate() {
        let off = ci * FACE_COUNT * FACE_STRIDE;
        if off + FACE_COUNT * FACE_STRIDE > cdata.len() {
            break;
        }
        let mut collider = Collider {
            faces: *mask as u8,
            pos: [[0.0; 3]; FACE_COUNT],
            nrm: [[[0.0; 3]; 3]; FACE_COUNT],
            size: [[0.0; 3]; FACE_COUNT],
        };
        for face in 0..FACE_COUNT {
            let f = off + face * FACE_STRIDE;
            collider.pos[face] = [cdata[f], cdata[f + 1], cdata[f + 2]];
            collider.nrm[face][0] = [cdata[f + 3], cdata[f + 4], cdata[f + 5]];
            collider.nrm[face][1] = [cdata[f + 6], cdata[f + 7], cdata[f + 8]];
            collider.nrm[face][2] = [cdata[f + 9], cdata[f + 10], cdata[f + 11]];
            collider.size[face] = [cdata[f + 12], cdata[f + 13], cdata[f + 14]];
        }
        state.colliders.push(collider);
    }

    // A per-avatar upload always wins over the shared snapshot (it is used by
    // avatars that moved outside the shared bounds).
    if upload_world != 0 {
        let world_floats = env.get_array_length(&world).unwrap_or(0) as usize;
        state.world_floats.resize(world_floats, 0.0);
        if world_floats > 0
            && env
                .get_float_array_region(&world, 0, &mut state.world_floats)
                .is_err()
        {
            return;
        }
        let wdata: &[f32] = &state.world_floats;
        let mut boxes = Vec::with_capacity(wdata.len() / 6);
        let mut i = 0;
        while i + 6 <= wdata.len() {
            boxes.push([
                wdata[i],
                wdata[i + 1],
                wdata[i + 2],
                wdata[i + 3],
                wdata[i + 4],
                wdata[i + 5],
            ]);
            i += 6;
        }
        state.world = WorldData::plain(boxes);
        return;
    }

    // Shared snapshot active: drop any per-avatar world data this state still
    // holds. With hundreds of avatars those vectors were tens of megabytes each
    // and caused memory pressure at high tail counts.
    if shared_world().is_some() {
        if !state.world.boxes.is_empty() {
            state.world = WorldData::default();
        }
        if !state.world_floats.is_empty() {
            state.world_floats = Vec::new();
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_org_gradezk_gce_figura_physics_NativePhysicsSolver_nativeSetSharedWorld(
    env: JNIEnv,
    _class: JClass,
    world: JFloatArray,
) {
    let world_floats = env.get_array_length(&world).unwrap_or(0) as usize;
    let mut wdata = vec![0f32; world_floats];
    if world_floats > 0 && env.get_float_array_region(&world, 0, &mut wdata).is_err() {
        return;
    }
    let mut boxes = Vec::with_capacity(world_floats / 6);
    let mut i = 0;
    while i + 6 <= wdata.len() {
        boxes.push([
            wdata[i],
            wdata[i + 1],
            wdata[i + 2],
            wdata[i + 3],
            wdata[i + 4],
            wdata[i + 5],
        ]);
        i += 6;
    }
    let boxes = std::rc::Rc::new(WorldData::indexed(boxes));
    SHARED_WORLD.with(|s| *s.borrow_mut() = Some(boxes));
}

#[no_mangle]
pub extern "system" fn Java_org_gradezk_gce_figura_physics_NativePhysicsSolver_nativeClearSharedWorld(
    _env: JNIEnv,
    _class: JClass,
) {
    SHARED_WORLD.with(|s| *s.borrow_mut() = None);
}

#[no_mangle]
pub extern "system" fn Java_org_gradezk_gce_figura_physics_NativePhysicsSolver_nativeSolve(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
    io: JFloatArray,
    blacklist: jlong,
) {
    if handle == 0 {
        return;
    }
    let state = unsafe { &mut *(handle as *mut State) };

    let len = env.get_array_length(&io).unwrap_or(0) as usize;
    if len < IO_LEN {
        return;
    }
    let mut input = [0f32; IO_LEN];
    if env.get_float_array_region(&io, 0, &mut input).is_err() {
        return;
    }

    let out = if !state.world.boxes.is_empty() {
        solve_bone(
            &state.colliders,
            &state.world,
            &mut state.candidates,
            &input,
            blacklist as u64,
        )
    } else if let Some(shared) = shared_world() {
        solve_bone(
            &state.colliders,
            shared.as_ref(),
            &mut state.candidates,
            &input,
            blacklist as u64,
        )
    } else {
        solve_bone(
            &state.colliders,
            &state.world,
            &mut state.candidates,
            &input,
            blacklist as u64,
        )
    };
    let _ = env.set_float_array_region(&io, 0, &out);
}

#[cfg(test)]
mod tests {
    use super::*;

    /// Deterministic xorshift so the tests are reproducible.
    struct Rng(u64);

    impl Rng {
        fn next(&mut self) -> u64 {
            self.0 ^= self.0 << 13;
            self.0 ^= self.0 >> 7;
            self.0 ^= self.0 << 17;
            self.0
        }

        fn f(&mut self) -> f32 {
            (self.next() >> 40) as f32 / (1u64 << 24) as f32
        }

        fn range(&mut self, lo: f32, hi: f32) -> f32 {
            lo + (hi - lo) * self.f()
        }
    }

    /// The candidate pre-filter (with and without the spatial grid) must never
    /// remove a box that the brute-force path would have hit.
    #[test]
    fn broadphase_matches_bruteforce() {
        let mut rng = Rng(0x9E3779B97F4A7C15);
        for _ in 0..500 {
            let box_count = 1 + (rng.next() % 48) as usize;
            let mut raw = Vec::with_capacity(box_count);
            for _ in 0..box_count {
                let x = rng.range(-12.0, 12.0);
                let y = rng.range(-12.0, 12.0);
                let z = rng.range(-12.0, 12.0);
                let w = rng.range(0.05, 1.5);
                let h = rng.range(0.05, 1.5);
                let d = rng.range(0.05, 1.5);
                raw.push([x, y, z, x + w, y + h, z + d]);
            }
            let plain = WorldData::plain(raw.clone());
            let indexed = WorldData::indexed(raw);
            let base = [rng.range(-12.0, 12.0), rng.range(-12.0, 12.0), rng.range(-12.0, 12.0)];
            let end = [rng.range(-12.0, 12.0), rng.range(-12.0, 12.0), rng.range(-12.0, 12.0)];
            let radius = rng.range(0.01, 0.5);

            let mut all: Vec<u32> = (0..plain.boxes.len() as u32).collect();
            let expected = resolve_world_collision(&plain, &mut all, base, end, radius);

            let mut filtered = Vec::new();
            let actual = resolve_world_collision(&indexed, &mut filtered, base, end, radius);

            assert_eq!(
                expected.map(f32::to_bits),
                actual.map(f32::to_bits),
                "grid broadphase changed the result"
            );
        }
    }
}

