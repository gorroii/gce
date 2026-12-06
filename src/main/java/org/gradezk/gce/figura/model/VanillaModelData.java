package org.gradezk.gce.figura.model;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Vector3f;

import java.util.EnumMap;
import java.util.Map;

/** Snapshot of the vanilla player model part transforms for the current frame. */
public final class VanillaModelData {

    public final Map<ParentType, PartData> partMap = new EnumMap<>(ParentType.class);

    public VanillaModelData() {
        for (ParentType type : ParentType.values()) {
            if (type.hasVanillaPart) {
                partMap.put(type, new PartData());
            }
        }
    }

    public void update(EntityModel<?> model) {
        if (!(model instanceof PlayerModel<?> playerModel)) {
            return;
        }
        update(ParentType.Head, playerModel.head);
        update(ParentType.Body, playerModel.body);
        update(ParentType.LeftArm, playerModel.leftArm);
        update(ParentType.RightArm, playerModel.rightArm);
        update(ParentType.LeftLeg, playerModel.leftLeg);
        update(ParentType.RightLeg, playerModel.rightLeg);
    }

    private void update(ParentType type, ModelPart part) {
        PartData data = partMap.get(type);
        if (data != null && part != null) {
            data.updateFromPart(part);
        }
    }

    public static final class PartData {
        public final Vector3f pos = new Vector3f();
        public final Vector3f rot = new Vector3f();
        public final Vector3f scale = new Vector3f(1, 1, 1);
        public boolean visible = false;

        /** Union of the vanilla cubes in this part's local space. */
        public boolean hasBounds = false;
        public float minX, minY, minZ, maxX, maxY, maxZ;

        private void updateFromPart(ModelPart part) {
            this.pos.set(part.x, part.y, -part.z);
            this.rot.set(
                    (float) Math.toDegrees(-part.xRot),
                    (float) Math.toDegrees(-part.yRot),
                    (float) Math.toDegrees(part.zRot));
            this.scale.set(part.xScale, part.yScale, part.zScale);
            this.visible = part.visible;

            final float[] bounds = {
                    Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY,
                    Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY
            };
            part.visit(new PoseStack(), (pose, name, index, cube) -> {
                bounds[0] = Math.min(bounds[0], cube.minX);
                bounds[1] = Math.min(bounds[1], cube.minY);
                bounds[2] = Math.min(bounds[2], cube.minZ);
                bounds[3] = Math.max(bounds[3], cube.maxX);
                bounds[4] = Math.max(bounds[4], cube.maxY);
                bounds[5] = Math.max(bounds[5], cube.maxZ);
            });
            if (bounds[0] != Float.POSITIVE_INFINITY) {
                this.hasBounds = true;
                this.minX = bounds[0];
                this.minY = bounds[1];
                this.minZ = bounds[2];
                this.maxX = bounds[3];
                this.maxY = bounds[4];
                this.maxZ = bounds[5];
            }
        }
    }
}
