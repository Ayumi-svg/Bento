package dev.namisan.bento.client.render;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Chunky 3D bits that make staff readable from across the room: a cashier cap and a waiter bow tie. */
public final class StaffExtrasModel {
    public final ModelPart cap, bowtie;

    public StaffExtrasModel(ModelPart root) {
        cap = root.getChild("cap");
        bowtie = root.getChild("bowtie");
    }

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        // cap sits on the head (head box spans y -10..0, x/z -4..4)
        root.addOrReplaceChild("cap", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4.5f, -12.0f, -4.5f, 9, 3, 9)      // crown
                .texOffs(0, 12).addBox(-4.5f, -10.0f, -8.5f, 9, 1, 4),    // brim, forward
                PartPose.ZERO);
        // bow tie sits on the chest, just above the crossed arms
        root.addOrReplaceChild("bowtie", CubeListBuilder.create()
                .texOffs(0, 20).addBox(-4.0f, 0.2f, -4.4f, 3, 3, 1)
                .texOffs(8, 20).addBox(-1.0f, 0.7f, -4.8f, 2, 2, 1)
                .texOffs(16, 20).addBox(1.0f, 0.2f, -4.4f, 3, 3, 1),
                PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32);
    }
}
