package org.gradezk.gce.Client.UI.editor;

import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import net.minecraft.resources.ResourceLocation;
import org.gradezk.gce.gcemod;

/**
 * Central asset table for the editor. Every surface is an image supplied by
 * the artist; nothing here is generated in code. Missing files simply render
 * as the usual missing texture until the art is dropped in.
 */
public final class EditorTextures {

    private static final String ROOT = "textures/gui/editor/";

    public static final ResourceLocation HEADER = tex("header_bg");
    public static final ResourceLocation PANEL = tex("panel_frame");
    public static final ResourceLocation RAIL = tex("rail_bg");
    public static final ResourceLocation SUMMARY = tex("summary_bg");
    public static final ResourceLocation STAGE = tex("stage_backdrop");
    public static final ResourceLocation DIVIDER = tex("divider");

    public static final ResourceLocation TAB_NORMAL = tex("tab_normal");
    public static final ResourceLocation TAB_HOVER = tex("tab_hover");
    public static final ResourceLocation TAB_SELECTED = tex("tab_selected");

    public static final ResourceLocation BUTTON_NORMAL = tex("button_normal");
    public static final ResourceLocation BUTTON_HOVER = tex("button_hover");
    public static final ResourceLocation BUTTON_PRESSED = tex("button_pressed");
    public static final ResourceLocation BUTTON_DISABLED = tex("button_disabled");

    public static final ResourceLocation CHECK_ON = tex("check_on");
    public static final ResourceLocation CHECK_OFF = tex("check_off");
    public static final ResourceLocation SWATCH_FRAME = tex("swatch_frame");
    public static final ResourceLocation SWATCH_FILL = tex("swatch_fill");
    public static final ResourceLocation SELECTED_FRAME = tex("selected_frame");

    public static final ResourceLocation ICON_BODY = tex("icon_body");
    public static final ResourceLocation ICON_RACE = tex("icon_race");
    public static final ResourceLocation ICON_HAIR = tex("icon_hair");
    public static final ResourceLocation ICON_TATTOOS = tex("icon_tattoos");
    public static final ResourceLocation MEDALLION = tex("medallion");
    public static final ResourceLocation ICON_MALE = tex("icon_male");
    public static final ResourceLocation ICON_FEMALE = tex("icon_female");
    public static final ResourceLocation ICON_ACCEPT = tex("icon_accept");

    public static final ResourceLocation SCROLL_TRACK = tex("scroll_track");
    public static final ResourceLocation SCROLL_THUMB = tex("scroll_thumb");
    public static final ResourceLocation SKIN_RAMP = tex("skin_tone_ramp");
    public static final ResourceLocation SLIDER_MARKER = tex("slider_marker");

    private EditorTextures() {
    }

    public static ResourceLocation tex(String name) {
        return ResourceLocation.fromNamespaceAndPath(gcemod.MODID, ROOT + name + ".png");
    }

    public static IGuiTexture image(ResourceLocation location) {
        return SpriteTexture.of(location);
    }

    /** Same as {@link #image} but keeps the concrete type for tinting. */
    public static SpriteTexture sprite(ResourceLocation location) {
        return SpriteTexture.of(location);
    }

    public static IGuiTexture nineSlice(ResourceLocation location, int border) {
        return SpriteTexture.of(location).setBorder(border);
    }

    public static IGuiTexture panel() {
        return nineSlice(PANEL, 14);
    }

    public static IGuiTexture rail() {
        return nineSlice(RAIL, 12);
    }

    public static IGuiTexture summary() {
        return nineSlice(SUMMARY, 12);
    }

    public static IGuiTexture tab(boolean selected) {
        return nineSlice(selected ? TAB_SELECTED : TAB_NORMAL, 8);
    }

    public static IGuiTexture tabHover() {
        return nineSlice(TAB_HOVER, 8);
    }

    public static IGuiTexture button(boolean selected) {
        return nineSlice(selected ? BUTTON_HOVER : BUTTON_NORMAL, 8);
    }
}
