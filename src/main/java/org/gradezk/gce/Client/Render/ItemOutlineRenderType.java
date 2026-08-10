package org.gradezk.gce.Client.Render;

import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;

/**
 * Render types for the two-pass item-glow effect driven by {@link DisplayBarOutlineRenderer}
 * at the AFTER_LEVEL stage.
 * <p>
 * Pass 1 ({@link #silhouette()}): draws the item's opaque sprite pixels as a solid-white mask
 * into an offscreen {@code RenderTarget} using the same world matrices as the item pass, so the
 * mask lands exactly on the item's screen silhouette.
 * <p>
 * Pass 2 ({@link #glow()}): draws a fullscreen quad over the main target, sampling the
 * silhouette mask, blurring it and painting a soft golden halo (gce_item_glow shader) that hugs
 * the clothing's shape and fades outwards - like the Glowing effect. The item itself is never
 * tinted because the shader discards pixels inside the mask.
 */
public final class ItemOutlineRenderType {

    private static ShaderInstance silhouetteShader;
    private static ShaderInstance glowShader;

    private static final RenderType SILHOUETTE = RenderType.create(
            "gce_item_silhouette",
            DefaultVertexFormat.NEW_ENTITY,
            VertexFormat.Mode.QUADS,
            32768,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderType.ShaderStateShard(() -> silhouetteShader))
                    .setTextureState(RenderType.BLOCK_SHEET_MIPPED)
                    .setTransparencyState(RenderType.NO_TRANSPARENCY)
                    .setCullState(RenderType.NO_CULL)
                    .setDepthTestState(RenderType.NO_DEPTH_TEST)
                    .setWriteMaskState(RenderType.COLOR_WRITE)
                    .createCompositeState(false));

    private static final RenderType GLOW = RenderType.create(
            "gce_item_glow",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            32768,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderType.ShaderStateShard(() -> glowShader))
                    .setTextureState(RenderType.NO_TEXTURE)
                    .setTransparencyState(RenderType.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderType.NO_CULL)
                    .setDepthTestState(RenderType.NO_DEPTH_TEST)
                    .setWriteMaskState(RenderType.COLOR_WRITE)
                    .createCompositeState(false));

    private ItemOutlineRenderType() {
    }

    public static RenderType silhouette() {
        return SILHOUETTE;
    }

    public static RenderType glow() {
        return GLOW;
    }

    /** Tells the glow shader the silhouette target's size so the blur samples whole texels. */
    public static void setGlowUniforms(float width, float height) {
        if (glowShader != null) {
            Uniform inSize = glowShader.getUniform("InSize");
            if (inSize != null) {
                inSize.set(width, height);
            }
        }
    }

    public static void initSilhouette(ShaderInstance shader) {
        silhouetteShader = shader;
    }

    public static void initGlow(ShaderInstance shader) {
        glowShader = shader;
    }
}
