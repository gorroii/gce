package org.gradezk.gce.figura.physics;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.lang.ref.WeakReference;
import java.util.Arrays;

/**
 * Per-tick world block collision boxes shared by every simulated avatar.
 *
 * <p>An earlier version scanned a region per avatar (or per group of avatars).
 * That still performed hundreds of thousands of block queries per tick and
 * copied a large float array into every native solver state, which dominated
 * the frame and caused memory pressure at high tail counts.</p>
 *
 * <p>This version tracks the union of all avatar volumes for a tick and scans
 * that union once. The resulting array is installed in the native side once per
 * rebuild, so an avatar costs only a bounds check. Rebuilds are spread over
 * frames with a small block budget so they do not produce a 3-5 ms hitch; the
 * previous snapshot stays active until the new one is complete.</p>
 *
 * <p>Avatars that move outside the current snapshot scan their own tight region
 * for that tick (correct, just slower).</p>
 */
public final class WorldCollisionCache {

    /** Shared empty result; never mutated. */
    static final float[] EMPTY = new float[0];

    /** Same per-region cap the original per-avatar collector used. */
    static final int MAX_VOLUME = 32768;

    /**
     * Cap for the one shared scan. A scene larger than this falls back to
     * per-avatar snapshots instead of scanning one huge box.
     */
    static final int SHARED_MAX_VOLUME = 65536;

    /** Grow the union bounds so avatars stay covered as they move. */
    private static final int INFLATE = 2;

    /** Force a rebuild at least this often so block edits reach the solver. */
    private static final int RESCAN_TICKS = 8;

    /** Blocks scanned per frame while a rebuild is in progress. */
    private static final int FRAME_BUDGET = 8192;

    /**
     * The very first build has no older snapshot to fall back on, so finish it
     * in one go instead of letting every avatar scan its own region for frames.
     */
    private static final int FIRST_BUILD_BUDGET = 200000;

    private static WeakReference<Level> cachedLevel = new WeakReference<>(null);
    private static long cachedTick = Long.MIN_VALUE;

    // Union of every avatar's tight bounds observed during the current tick.
    private static boolean accumulated;
    private static int accMinX, accMinY, accMinZ, accMaxX, accMaxY, accMaxZ;

    // Snapshot handed to every avatar for this tick.
    private static float[] sharedBoxes = EMPTY;
    private static boolean sharedValid;
    private static int shMinX, shMinY, shMinZ, shMaxX, shMaxY, shMaxZ;
    private static long lastBuildTick = Long.MIN_VALUE;

    // In-progress rebuild (spread across frames).
    private static boolean building;
    private static int bMinX, bMinY, bMinZ, bMaxX, bMaxY, bMaxZ;
    private static int cursorX, cursorY, cursorZ;
    private static float[] buildOut = new float[0];
    private static int buildN;
    private static int budget;

    /** Blocks whose collision shape was queried during the current tick. */
    private static long scannedBlocks;
    /** Region scans performed during the current tick. */
    private static long scannedRegions;

    private WorldCollisionCache() {
    }

    /**
     * Called once per render frame, before entity rendering, to give rebuilds a
     * fresh block budget.
     */
    public static void beginFrame() {
        budget = sharedValid ? FRAME_BUDGET : FIRST_BUILD_BUDGET;
    }

    /** True when all avatars use the shared snapshot this tick. */
    public static boolean isSharing() {
        return sharedValid;
    }

    /** Total block collision queries performed this tick (debug HUD). */
    public static long scannedBlocksThisTick() {
        return scannedBlocks;
    }

    /** Snapshot scans performed this tick (debug HUD). */
    public static long regionsThisTick() {
        return scannedRegions;
    }

    /**
     * @return {@code null} when the avatar is covered by the shared snapshot
     *         (the native side already has it), otherwise six floats per box
     *         (min xyz, max xyz) for this avatar's own region. Returned arrays
     *         must not be modified.
     */
    static float[] get(Level level, int minX, int minY, int minZ,
                       int maxX, int maxY, int maxZ) {
        long tick = level.getGameTime();
        Level previous = cachedLevel.get();
        if (level != previous || tick != cachedTick) {
            beginTick(level, previous, tick);
        }

        accumulate(minX, minY, minZ, maxX, maxY, maxZ);
        pumpBuild();

        if (sharedValid
                && minX >= shMinX && minY >= shMinY && minZ >= shMinZ
                && maxX <= shMaxX && maxY <= shMaxY && maxZ <= shMaxZ) {
            return null;
        }

        scannedRegions++;
        return scan(level, minX, minY, minZ, maxX, maxY, maxZ);
    }

    private static void beginTick(Level level, Level previous, long tick) {
        cachedLevel = new WeakReference<>(level);
        cachedTick = tick;
        scannedBlocks = 0L;
        scannedRegions = 0L;

        boolean sameLevel = level == previous;
        boolean hasData = accumulated && sameLevel;
        int x0 = 0, y0 = 0, z0 = 0, x1 = 0, y1 = 0, z1 = 0;
        if (hasData) {
            x0 = accMinX - INFLATE;
            y0 = accMinY - INFLATE;
            z0 = accMinZ - INFLATE;
            x1 = accMaxX + INFLATE;
            y1 = accMaxY + INFLATE;
            z1 = accMaxZ + INFLATE;
        }
        accumulated = false;

        if (!sameLevel) {
            building = false;
            dropShared();
        }

        if (!hasData) {
            return;
        }
        if (building) {
            return; // finish the rebuild that is already running
        }

        boolean rebuild = !sharedValid;
        if (sharedValid) {
            boolean escaped = x0 < shMinX || y0 < shMinY || z0 < shMinZ
                    || x1 > shMaxX || y1 > shMaxY || z1 > shMaxZ;
            rebuild = escaped || tick - lastBuildTick >= RESCAN_TICKS;
        }
        if (!rebuild) {
            return;
        }

        long volume = (long) (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1);
        if (volume <= 0 || volume > SHARED_MAX_VOLUME) {
            dropShared();
            return;
        }

        startBuild(x0, y0, z0, x1, y1, z1);
    }

    private static void startBuild(int minX, int minY, int minZ,
                                   int maxX, int maxY, int maxZ) {
        building = true;
        bMinX = minX;
        bMinY = minY;
        bMinZ = minZ;
        bMaxX = maxX;
        bMaxY = maxY;
        bMaxZ = maxZ;
        cursorX = minX;
        cursorY = minY;
        cursorZ = minZ;
        buildN = 0;
        if (buildOut.length < 6 * 256) {
            buildOut = new float[6 * 256];
        }
        if (budget <= 0) {
            budget = FRAME_BUDGET;
        }
        if (!sharedValid) {
            budget = Math.max(budget, FIRST_BUILD_BUDGET);
        }
    }

    private static void pumpBuild() {
        if (!building) {
            return;
        }
        Level level = cachedLevel.get();
        if (level == null) {
            building = false;
            return;
        }
        while (budget > 0) {
            CURSOR.set(cursorX, cursorY, cursorZ);
            VoxelShape shape = level.getBlockState(CURSOR).getCollisionShape(level, CURSOR);
            if (!shape.isEmpty()) {
                if (buildN + 6 > buildOut.length) {
                    int max = 6 * 8192;
                    if (buildOut.length >= max) {
                        finishBuild();
                        return;
                    }
                    buildOut = Arrays.copyOf(buildOut, Math.min(buildOut.length * 2, max));
                }
                AABB box = shape.bounds().move(CURSOR);
                buildOut[buildN++] = (float) box.minX;
                buildOut[buildN++] = (float) box.minY;
                buildOut[buildN++] = (float) box.minZ;
                buildOut[buildN++] = (float) box.maxX;
                buildOut[buildN++] = (float) box.maxY;
                buildOut[buildN++] = (float) box.maxZ;
            }
            scannedBlocks++;
            budget--;
            if (!advanceCursor()) {
                finishBuild();
                return;
            }
        }
    }

    private static final BlockPos.MutableBlockPos CURSOR = new BlockPos.MutableBlockPos();

    /** @return false when the whole build volume was scanned. */
    private static boolean advanceCursor() {
        if (++cursorX <= bMaxX) {
            return true;
        }
        cursorX = bMinX;
        if (++cursorY <= bMaxY) {
            return true;
        }
        cursorY = bMinY;
        if (++cursorZ <= bMaxZ) {
            return true;
        }
        return false;
    }

    private static void finishBuild() {
        building = false;
        sharedBoxes = buildN == buildOut.length ? buildOut : Arrays.copyOf(buildOut, buildN);
        shMinX = bMinX;
        shMinY = bMinY;
        shMinZ = bMinZ;
        shMaxX = bMaxX;
        shMaxY = bMaxY;
        shMaxZ = bMaxZ;
        sharedValid = true;
        lastBuildTick = cachedTick;
        NativePhysicsSolver.setSharedWorld(sharedBoxes);
    }

    private static void dropShared() {
        if (sharedValid) {
            sharedValid = false;
            NativePhysicsSolver.clearSharedWorld();
        }
        sharedBoxes = EMPTY;
    }

    private static void accumulate(int minX, int minY, int minZ,
                                   int maxX, int maxY, int maxZ) {
        if (!accumulated) {
            accumulated = true;
            accMinX = minX;
            accMinY = minY;
            accMinZ = minZ;
            accMaxX = maxX;
            accMaxY = maxY;
            accMaxZ = maxZ;
            return;
        }
        if (minX < accMinX) accMinX = minX;
        if (minY < accMinY) accMinY = minY;
        if (minZ < accMinZ) accMinZ = minZ;
        if (maxX > accMaxX) accMaxX = maxX;
        if (maxY > accMaxY) accMaxY = maxY;
        if (maxZ > accMaxZ) accMaxZ = maxZ;
    }

    private static float[] scan(Level level, int minX, int minY, int minZ,
                                int maxX, int maxY, int maxZ) {
        scannedBlocks += (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        float[] out = new float[6 * 64];
        int n = 0;
        int maxFloats = 6 * 8192;
        for (BlockPos pos : BlockPos.betweenClosed(minX, minY, minZ, maxX, maxY, maxZ)) {
            VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (shape.isEmpty()) {
                continue;
            }
            if (n + 6 > out.length) {
                if (out.length >= maxFloats) {
                    return Arrays.copyOf(out, n);
                }
                out = Arrays.copyOf(out, Math.min(out.length * 2, maxFloats));
            }
            AABB box = shape.bounds().move(pos);
            out[n++] = (float) box.minX;
            out[n++] = (float) box.minY;
            out[n++] = (float) box.minZ;
            out[n++] = (float) box.maxX;
            out[n++] = (float) box.maxY;
            out[n++] = (float) box.maxZ;
        }
        return n == out.length ? out : Arrays.copyOf(out, n);
    }
}
