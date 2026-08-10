package org.gradezk.gce.Client;

/**
 * Client-side flag signalling that the character editor is open.
 * Used by {@link EditorPlayerHandler} to freeze damage and hide the
 * local player while the editor screen is up.
 */
public final class EditorLock {

    public static volatile boolean open = false;
    public static volatile boolean previewRendering = false;

    private EditorLock() {
    }

    public static void open() {
        open = true;
    }

    public static void close() {
        open = false;
    }

    public static boolean isOpen() {
        return open;
    }

    public static void setPreviewRendering(boolean value) {
        previewRendering = value;
    }

    public static boolean isPreviewRendering() {
        return previewRendering;
    }
}
