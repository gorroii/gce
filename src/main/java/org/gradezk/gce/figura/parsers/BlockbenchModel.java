package org.gradezk.gce.figura.parsers;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/**
 * Reflection model for Blockbench's {@code .bbmodel} JSON. Only the fields this
 * loader cares about are declared; everything else is ignored by Gson.
 */
public final class BlockbenchModel {

    public Meta meta;
    public String name;
    public Resolution resolution;
    public Texture[] textures;
    public Element[] elements;
    public GroupElement[] groups;
    public Animation[] animations;

    // Do not reflection-parse the outliner: entries are either strings (element
    // UUIDs) or inline group objects.
    public JsonArray outliner;

    public static final class Meta {
        public String format_version;
        public String model_format;
    }

    public static final class Resolution {
        public int width;
        public int height;
    }

    public static final class Texture {
        public String name;
        public String relative_path;
        public String source;
        public Float width;
        public Float height;
        public Float uv_width;
        public Float uv_height;
    }

    public static final class Element {
        public String name;
        public String type;
        public String uuid;

        public float[] from;
        public float[] to;
        public float[] rotation;
        public float[] origin;
        public float inflate;

        public Boolean visibility;
        public Boolean export;

        public JsonObject faces;
        public JsonObject vertices;
    }

    public static final class GroupElement {
        public String name;
        public String uuid;
        public Boolean visibility;
        public Boolean export;
        public float[] origin;
        public float[] rotation;
        public JsonArray children;
    }

    public static final class CubeFace {
        public float[] uv;
        public float rotation;
        public Integer texture;
    }

    public static final class MeshFace {
        public JsonObject uv;
        public String[] vertices;
        public Integer texture;
    }

    public static final class Animation {
        public String name;
        public String loop;
        public Boolean override;
        public float length;

        public String anim_time_update;
        public String blend_weight;
        public String start_delay;
        public String loop_delay;

        public JsonObject animators;
    }

    public static final class KeyFrame {
        public String channel;
        public String interpolation;
        public float time;
        public JsonArray data_points;
        public float[] bezier_left_value;
        public float[] bezier_right_value;
        public float[] bezier_left_time;
        public float[] bezier_right_time;
    }

    public static final class KeyFrameData {
        public String x;
        public String y;
        public String z;
    }

    private BlockbenchModel() {
    }
}
