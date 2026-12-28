package com.moyumora.quantum_engineering.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.item.WrenchItem;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** The handle stays fixed while a mode-specific model rotates about its own center. */
public final class WrenchRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            QuantumEngineering.MODID, "textures/item/wrench.png");
    private static final float HEAD_Y = 19.0F;
    private static final long TURN_MS = 6000;
    private final ModelPart handle;
    private final ModelPart inlays;
    private final ModelPart edges;
    private final ModelPart corners;
    private final ModelPart rod;
    private static final ResourceLocation METAL = ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png");
    private record Edge(Vector3f midpoint, Quaternionf rotation, float scale) {}
    private final List<Edge> tetrahedron = new ArrayList<>(6);
    private final List<Edge> rings = new ArrayList<>(72);
    private final List<Edge> octahedron = new ArrayList<>(12);

    public WrenchRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        MeshDefinition mesh = new MeshDefinition();
        // The four 16x16 swatches are grip, steel, mint trim and luminous crystal.
        var body = CubeListBuilder.create()
                .texOffs(16, 0).addBox(-0.6F, -5, -0.6F, 1.2F, 1.25F, 1.2F)
                .texOffs(0, 16).addBox(-1, -3.75F, -1, 2, 0.65F, 2)
                .texOffs(0, 0).addBox(-0.8F, -2.5F, -0.8F, 1.6F, 8, 1.6F)
                .texOffs(0, 16).addBox(-1, 5.5F, -1, 2, 0.65F, 2)
                .texOffs(16, 0).addBox(-0.75F, 6.15F, -0.75F, 1.5F, 4.35F, 1.5F)
                .texOffs(0, 0).addBox(-1.15F, 10.5F, -1.15F, 2.3F, 0.7F, 2.3F)
                .texOffs(0, 16).addBox(-1.6F, 11.2F, -1.6F, 3.2F, 0.65F, 3.2F)
                .texOffs(16, 0).addBox(-2, 11.85F, -1, 4, 0.85F, 2);
        var glow = CubeListBuilder.create().texOffs(16, 16)
                .addBox(-0.85F, -3.1F, -0.85F, 1.7F, 0.6F, 1.7F)
                .addBox(-0.25F, 6.4F, -0.8F, 0.5F, 3.8F, 1.6F)
                .addBox(-0.8F, 6.4F, -0.25F, 1.6F, 3.8F, 0.5F);
        for (int side : new int[]{-1, 1}) {
            float x = side * 2.35F;
            body.texOffs(0, 0).addBox(x - 0.45F, 12, -0.7F, 0.9F, 1.2F, 1.4F);
            body.texOffs(0, 16).addBox(x - 0.5F, 13.2F, -0.75F, 1, 0.45F, 1.5F);
            glow.addBox(x - 0.3F, 13.65F, -0.4F, 0.6F, 0.55F, 0.8F);
        }

        var rails = CubeListBuilder.create().texOffs(16, 16);
        var joints = CubeListBuilder.create().texOffs(16, 0);
        // Stop the twelve bars at the corner sockets so their faces do not overlap.
        float[] ends = {-2.45F, 2.45F};
        for (float a : ends) {
            for (float b : ends) {
                rails.addBox(-2, a - 0.3F, b - 0.3F, 4, 0.6F, 0.6F);
                rails.addBox(a - 0.3F, -2, b - 0.3F, 0.6F, 4, 0.6F);
                rails.addBox(a - 0.3F, b - 0.3F, -2, 0.6F, 0.6F, 4);
                for (float c : ends) {
                    joints.addBox(a - 0.45F, b - 0.45F, c - 0.45F, 0.9F, 0.9F, 0.9F);
                }
            }
        }
        var root = mesh.getRoot();
        root.addOrReplaceChild("handle", body, PartPose.ZERO);
        root.addOrReplaceChild("inlays", glow, PartPose.ZERO);
        root.addOrReplaceChild("edges", rails, PartPose.ZERO);
        root.addOrReplaceChild("corners", joints, PartPose.ZERO);
        // Both frames use equal-length edges. Opposite octahedron vertices never connect.
        float r = 2.4F;
        buildEdges(tetrahedron, new Vector3f(r, r, r), new Vector3f(-r, -r, r),
                new Vector3f(r, -r, -r), new Vector3f(-r, r, -r));
        float radius = 4.0F;
        buildEdges(octahedron, new Vector3f(radius, 0, 0), new Vector3f(-radius, 0, 0),
                new Vector3f(0, radius, 0), new Vector3f(0, -radius, 0),
                new Vector3f(0, 0, radius), new Vector3f(0, 0, -radius));
        for (int plane = 0; plane < 3; plane++) {
            for (int i = 0; i < 24; i++) {
                buildEdges(rings, ringPoint(plane, i), ringPoint(plane, i + 1));
            }
        }
        root.addOrReplaceChild("rod", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-0.4F, -3.6F, -0.4F, 0.8F, 7.2F, 0.8F), PartPose.ZERO);
        var baked = LayerDefinition.create(mesh, 32, 32).bakeRoot();
        handle = baked.getChild("handle");
        inlays = baked.getChild("inlays");
        edges = baked.getChild("edges");
        corners = baked.getChild("corners");
        rod = baked.getChild("rod");
    }

    private static Vector3f ringPoint(int plane, int index) {
        double angle = Math.PI * index / 12;
        float x = 3.7F * (float) Math.cos(angle), y = 3.7F * (float) Math.sin(angle);
        return switch (plane) {
            case 0 -> new Vector3f(x, y, 0);
            case 1 -> new Vector3f(0, x, y);
            default -> new Vector3f(y, 0, x);
        };
    }

    private static void buildEdges(List<Edge> edges, Vector3f... points) {
        for (int i = 0; i < points.length; i++) {
            for (int j = 0; j < i; j++) {
                var center = new Vector3f(points[i]).add(points[j]).mul(0.5F / 16);
                if (center.lengthSquared() == 0) continue;
                var axis = new Vector3f(points[i]).sub(points[j]);
                float scale = (axis.length() + 0.4F) / 7.2F;
                axis.normalize();
                edges.add(new Edge(center, new Quaternionf().rotationTo(0, 1, 0, axis.x, axis.y, axis.z), scale));
            }
        }
    }

    private void renderFrame(List<Edge> frame, int color, PoseStack pose, MultiBufferSource buffers, int overlay) {
        var metal = buffers.getBuffer(RenderType.entityCutout(METAL));
        for (var edge : frame) {
            pose.pushPose();
            pose.translate(edge.midpoint.x, edge.midpoint.y, edge.midpoint.z);
            pose.mulPose(edge.rotation);
            float width = frame == rings ? .56F : 1F;
            pose.scale(width, edge.scale, width);
            rod.render(pose, metal, LightTexture.FULL_BRIGHT, overlay, color);
            pose.popPose();
        }
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                             MultiBufferSource buffers, int light, int overlay) {
        var vertices = ItemRenderer.getFoilBufferDirect(buffers, RenderType.entityCutout(TEXTURE), false, stack.hasFoil());
        pose.pushPose();
        pose.translate(0.5F, 0, 0.5F);
        handle.render(pose, vertices, light, overlay);
        inlays.render(pose, vertices, LightTexture.FULL_BRIGHT, overlay);

        // A level-independent clock keeps the creative tab and inventory animated too.
        float angle = (Util.getMillis() % TURN_MS) * (360.0F / TURN_MS);
        pose.translate(0, HEAD_Y / 16, 0);
        pose.mulPose(Axis.XP.rotationDegrees(20));
        pose.mulPose(Axis.YP.rotationDegrees(angle));
        pose.mulPose(Axis.ZP.rotationDegrees(14));
        switch (WrenchItem.mode(stack)) {
            case POINTER -> {
                var metal = buffers.getBuffer(RenderType.entityCutout(METAL));
                corners.render(pose, metal, light, overlay, 0xFFB3C1CC);
                edges.render(pose, metal, LightTexture.FULL_BRIGHT, overlay, 0xFFEDF0F4);
            }
            case BREAK -> renderFrame(tetrahedron, 0xFFFF3030, pose, buffers, overlay);
            case ROTATE -> renderFrame(rings, 0xFF50FF96, pose, buffers, overlay);
            case SWITCH -> renderFrame(octahedron, 0xFF2684FF, pose, buffers, overlay);
        }
        pose.popPose();
    }
}
