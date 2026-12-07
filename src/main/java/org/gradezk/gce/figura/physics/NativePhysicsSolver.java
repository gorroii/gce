package org.gradezk.gce.figura.physics;

import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.lang.ref.Cleaner;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

/**
 * Thin JNI bridge to the Rust physbone solver.
 *
 * <p>The native library is optional. When it cannot be loaded (no binary for
 * this OS/arch, bad binary, native crash guard, ...) {@link #create()} returns
 * {@code null} and {@link PhysBoneManager} keeps using its Java solver, so the
 * mod always works.</p>
 *
 * <p>One instance owns one native state object (colliders + world snapshot).
 * Instances are tied to a {@link PhysBoneManager} and freed by a
 * {@link Cleaner} when the manager is collected.</p>
 */
public final class NativePhysicsSolver implements AutoCloseable {

    private static final Logger LOGGER = LoggerFactory.getLogger("gce-native-physics");
    private static final Cleaner CLEANER = Cleaner.create();
    private static final boolean AVAILABLE = load();

    /** Length of the per-bone float layout shared with Rust. */
    public static final int IO_LENGTH = 64;

    private long handle;
    private final Cleaner.Cleanable cleanable;

    private NativePhysicsSolver(long handle) {
        this.handle = handle;
        this.cleanable = CLEANER.register(this, new Cleanup(handle));
    }

    public static boolean isAvailable() {
        return AVAILABLE;
    }

    /** Returns a new native solver, or {@code null} when native code is unavailable. */
    public static NativePhysicsSolver create() {
        if (!AVAILABLE) {
            return null;
        }
        try {
            long handle = nativeCreate();
            if (handle == 0L) {
                return null;
            }
            return new NativePhysicsSolver(handle);
        } catch (Throwable t) {
            LOGGER.warn("Could not create native physics state; using the Java solver", t);
            return null;
        }
    }

    /**
     * Uploads the collider faces and the world block boxes used by this frame.
     *
     * @param colliders  six faces per collider, each face packed as
     *                   {@code pos(3), normal0(3), normal1(3), normal2(3), size(3)}
     * @param faceMasks  one bit mask per collider (bit 0 = face N, ...)
     * @param worldBoxes axis-aligned world block boxes, six floats each
     * @param uploadWorld when {@code false}, {@code worldBoxes} is ignored and
     *                    the solver keeps the boxes from the last upload. Block
     *                    shapes only change on a game tick, so this avoids
     *                    re-copying an identical snapshot every render frame.
     */
    public void setFrame(float[] colliders, int[] faceMasks, float[] worldBoxes,
                         boolean uploadWorld) {
        if (handle != 0L) {
            nativeSetFrame(handle, colliders, faceMasks, worldBoxes, uploadWorld);
        }
    }

    /** Solves one bone in place; see the layout constants in {@link PhysBoneManager}. */
    public void solve(float[] io, long blacklistMask) {
        if (handle != 0L) {
            nativeSolve(handle, io, blacklistMask);
        }
    }

    /**
     * Installs one world-box snapshot that every native solver uses until it is
     * replaced. Called once per tick instead of copying the same (potentially
     * huge) box list into every avatar's state.
     */
    public static void setSharedWorld(float[] worldBoxes) {
        if (AVAILABLE) {
            nativeSetSharedWorld(worldBoxes);
        }
    }

    /** Drops the shared world; solvers fall back to their per-avatar boxes. */
    public static void clearSharedWorld() {
        if (AVAILABLE) {
            nativeClearSharedWorld();
        }
    }

    @Override
    public void close() {
        if (handle != 0L) {
            long h = handle;
            handle = 0L;
            cleanable.clean();
            // Defensive: if the cleaner already ran, nativeDestroy saw the same handle.
            LOGGER.debug("Released native physics state {}", h);
        }
    }

    private static final class Cleanup implements Runnable {
        private final long handle;

        private Cleanup(long handle) {
            this.handle = handle;
        }

        @Override
        public void run() {
            try {
                nativeDestroy(handle);
            } catch (Throwable ignored) {
                // Class unloading / shutdown: nothing useful to do.
            }
        }
    }

    // ------------------------------------------------------------------
    //  loading
    // ------------------------------------------------------------------

    private static boolean load() {
        if ("false".equalsIgnoreCase(System.getProperty("gce.nativePhysics"))) {
            LOGGER.info("Native physics disabled by -Dgce.nativePhysics=false");
            return false;
        }
        try {
            System.loadLibrary("gce_physics");
            LOGGER.info("Loaded native physics library from java.library.path");
            return true;
        } catch (Throwable ignored) {
            // Not on the library path; fall through to the bundled copy.
        }

        String classifier = classifier();
        String libName = System.mapLibraryName("gce_physics");
        String resource = "/assets/gce/natives/" + classifier + "/" + libName;
        try (InputStream probe = NativePhysicsSolver.class.getResourceAsStream(resource)) {
            if (probe == null) {
                LOGGER.info("No native physics binary bundled for {}; using the Java solver", classifier);
                return false;
            }
        } catch (Throwable t) {
            LOGGER.warn("Could not probe native physics resource {}", resource, t);
            return false;
        }

        try {
            Path dir = nativesDirectory(classifier);
            Files.createDirectories(dir);
            Path target = dir.resolve(libName);
            try (InputStream in = NativePhysicsSolver.class.getResourceAsStream(resource)) {
                if (in == null) {
                    return false;
                }
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
            System.load(target.toAbsolutePath().toString());
            LOGGER.info("Loaded native physics from {}", target);
            return true;
        } catch (Throwable t) {
            LOGGER.warn("Native physics unavailable for {}; using the Java solver", classifier, t);
            return false;
        }
    }

    private static Path nativesDirectory(String classifier) {
        String override = System.getProperty("gce.natives.dir");
        if (override != null && !override.isBlank()) {
            return Path.of(override, classifier);
        }
        return FMLPaths.CONFIGDIR.get().resolve("gce").resolve("natives").resolve(classifier);
    }

    private static String classifier() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
        String osKey;
        if (os.contains("win")) {
            osKey = "windows";
        } else if (os.contains("mac") || os.contains("darwin")) {
            osKey = "macos";
        } else {
            osKey = "linux";
        }
        String archKey = arch.contains("aarch64") || arch.contains("arm64") ? "aarch64" : "x86_64";
        return osKey + "-" + archKey;
    }

    // ------------------------------------------------------------------
    //  native entry points (Rust: rust/gce_physics/src/lib.rs)
    // ------------------------------------------------------------------

    private static native long nativeCreate();

    private static native void nativeDestroy(long handle);

    private static native void nativeSetFrame(long handle, float[] colliders,
                                              int[] faceMasks, float[] worldBoxes,
                                              boolean uploadWorld);

    private static native void nativeSetSharedWorld(float[] worldBoxes);

    private static native void nativeClearSharedWorld();

    private static native void nativeSolve(long handle, float[] io, long blacklistMask);
}
