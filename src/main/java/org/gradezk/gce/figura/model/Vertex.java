package org.gradezk.gce.figura.model;

import org.joml.Vector3f;

/** A single model vertex in Blockbench pixel space. */
public final class Vertex {

    public final float x, y, z;
    public final float u, v;
    public final float nx, ny, nz;

    public Vertex(float x, float y, float z, float u, float v, float nx, float ny, float nz) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.u = u;
        this.v = v;
        this.nx = nx;
        this.ny = ny;
        this.nz = nz;
    }

    public Vector3f getPos() {
        return new Vector3f(x, y, z);
    }

    public Vector3f getNormal() {
        return new Vector3f(nx, ny, nz);
    }

    public Vertex withNormal(Vector3f normal) {
        return new Vertex(x, y, z, u, v, normal.x, normal.y, normal.z);
    }

    public Vertex copy() {
        return new Vertex(x, y, z, u, v, nx, ny, nz);
    }
}
