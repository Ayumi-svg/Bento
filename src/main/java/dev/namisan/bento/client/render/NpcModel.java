package dev.namisan.bento.client.render;

import dev.namisan.bento.entity.BentoNpc;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelPart;

/** Villager body that sits properly on chairs. */
public class NpcModel<T extends BentoNpc> extends VillagerModel<T> {
    private final ModelPart rightLeg, leftLeg, body, arms, headPart;

    public NpcModel(ModelPart root) {
        super(root);
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
        body = root.getChild("body");
        arms = root.getChild("arms");
        headPart = root.getChild("head");
    }

    public ModelPart body() { return body; }

    @Override
    public void setupAnim(T e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        super.setupAnim(e, limbSwing, limbAmount, age, yaw, pitch);
        // eating: lift the food to the mouth and chew, in time with the bite sounds (every 8 ticks)
        arms.xRot = -0.75f;
        arms.y = 3.0f;
        if (e instanceof dev.namisan.bento.entity.CustomerEntity c && c.eating()) {
            float bite = (float) Math.abs(Math.sin(age * Math.PI / 8.0));
            arms.xRot = -0.75f - 0.55f * bite;
            arms.y = 3.0f - 1.2f * bite;
            headPart.xRot += 0.18f * bite;
        }
        if (e instanceof dev.namisan.bento.entity.StaffEntity staff) {
            float t = staff.nodAge() + age - e.tickCount;
            if (t>=0 && t<14) {
                float nod = (float)Math.sin(t*Math.PI/7)*(1-t/14);
                headPart.xRot += 0.48f*nod;
                arms.xRot -= 0.23f*nod;
            }
        }
        if (riding) {
            rightLeg.xRot = -1.4137f;
            rightLeg.yRot = 0.1f;
            leftLeg.xRot = -1.4137f;
            leftLeg.yRot = -0.1f;
        } else {
            rightLeg.yRot = 0;
            leftLeg.yRot = 0;
        }
    }
}
