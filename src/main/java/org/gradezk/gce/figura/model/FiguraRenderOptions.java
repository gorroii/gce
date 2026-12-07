package org.gradezk.gce.figura.model;

import org.jetbrains.annotations.Nullable;
import org.joml.Vector4f;

/**
 * Optional render-time adjustments for one Figura layer.
 *
 * <p>{@code clipPlane} is a half-space in avatar space (Blockbench pixels),
 * stored as {@code (normalX, normalY, normalZ, d)}. A fragment is kept when
 * {@code normal · position - d >= 0}. Quads are clipped geometrically before
 * they are emitted, so the cut is exact and no custom shader or stencil buffer
 * is needed (the vanilla main framebuffer has no stencil attachment).</p>
 */
public record FiguraRenderOptions(@Nullable Vector4f clipPlane) {

    public static final FiguraRenderOptions NONE = new FiguraRenderOptions(null);
}
