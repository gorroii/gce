package org.gradezk.gce.figura.model;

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

        private void updateFromPart(ModelPart part) {
            this.pos.set(part.x, part.y, -part.z);
            this.rot.set(
                    (float) Math.toDegrees(-part.xRot),
                    (float) Math.toDegrees(-part.yRot),
                    (float) Math.toDegrees(part.zRot));
            this.scale.set(part.xScale, part.yScale, part.zScale);
            this.visible = part.visible;
        }
    }
}
