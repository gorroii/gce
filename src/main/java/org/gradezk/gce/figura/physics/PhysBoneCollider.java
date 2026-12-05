package org.gradezk.gce.figura.physics;

import org.gradezk.gce.figura.model.FiguraModelPart;
import org.joml.Vector3f;

/** A collision volume generated from a model part named "collider...". */
public final class PhysBoneCollider {

    /** Face order matches the Blockbench face list. */
    public static final int FACE_N = 0;
    public static final int FACE_S = 1;
    public static final int FACE_E = 2;
    public static final int FACE_W = 3;
    public static final int FACE_U = 4;
    public static final int FACE_D = 5;

    public final String id;
    public final FiguraModelPart part;

    /** {@code to - pivot} in model units. */
    public final Vector3f offset = new Vector3f();
    /** {@code to - from} in model units. */
    public final Vector3f size = new Vector3f();
    /** Which faces actually collide (have a texture in the model). */
    public final boolean[] faces = new boolean[6];

    // Rebuilt once per frame in physics space (blocks).
    public final Vector3f[] facePos = new Vector3f[6];
    public final Vector3f[][] faceNormals = new Vector3f[6][3];
    public final Vector3f[] faceSize = new Vector3f[6];

    public PhysBoneCollider(String id, FiguraModelPart part) {
        this.id = id;
        this.part = part;
        for (int i = 0; i < 6; i++) {
            facePos[i] = new Vector3f();
            faceSize[i] = new Vector3f();
            for (int j = 0; j < 3; j++) {
                faceNormals[i][j] = new Vector3f();
            }
        }
    }
}
