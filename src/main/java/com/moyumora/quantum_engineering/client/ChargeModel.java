package com.moyumora.quantum_engineering.client;

import com.moyumora.quantum_engineering.block.ProbabilityTransferBlock;
import com.moyumora.quantum_engineering.block.RandomAcceleratorBlock;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.List;

/** Replace the charge display at bake time, retaining the original face orientation in all 24 poses. */
public final class ChargeModel extends BakedModelWrapper<BakedModel> {
    private final Direction top;
    private final List<BakedQuad> meter;

    public static void register(ModelEvent.ModifyBakingResult event) {
        wrap(event, ModBlocks.TRANSFER.get());
        wrap(event, ModBlocks.ACCELERATOR.get());
    }

    private static void wrap(ModelEvent.ModifyBakingResult event, Block block) {
        var id = BuiltInRegistries.BLOCK.getKey(block).withPrefix("block/");
        var topName = id.getPath() + "_top";
        var random = RandomSource.create(0);
        boolean transfer = block instanceof ProbabilityTransferBlock;
        for (var state : block.getStateDefinition().getPossibleStates()) {
            if (transfer && !state.getValue(ProbabilityTransferBlock.QUANTIZING)) continue;
            int charge = state.getValue(transfer ? ProbabilityTransferBlock.CHARGE : RandomAcceleratorBlock.CHARGE);
            if (!transfer && charge == 0) continue;
            var texture = id.withSuffix("_charge_" + charge
                            + (transfer && state.getValue(ProbabilityTransferBlock.POWERED) ? "_on" : ""));
            var sprite = event.getTextureGetter().apply(new Material(InventoryMenu.BLOCK_ATLAS, texture));
            event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state), (key, model) -> {
                for (var face : Direction.values()) {
                    var quads = model.getQuads(state, face, random, ModelData.EMPTY, null);
                    if (quads.size() == 1 && quads.getFirst().getSprite().contents().name().getPath().startsWith(topName)) {
                        return new ChargeModel(model, face, quads.getFirst(), sprite);
                    }
                }
                return model;
            });
        }
    }

    private ChargeModel(BakedModel model, Direction face, BakedQuad quad, TextureAtlasSprite sprite) {
        super(model);
        top = face;
        var old = quad.getSprite();
        int[] vertices = quad.getVertices().clone();
        for (int i = 4; i < vertices.length; i += vertices.length / 4) {
            vertices[i] = Float.floatToRawIntBits(sprite.getU(old.getUOffset(Float.intBitsToFloat(vertices[i]))));
            vertices[i + 1] = Float.floatToRawIntBits(sprite.getV(old.getVOffset(Float.intBitsToFloat(vertices[i + 1]))));
        }
        meter = List.of(new BakedQuad(vertices, quad.getTintIndex(), face, sprite, quad.isShade(), quad.hasAmbientOcclusion()));
    }

    @Override public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType layer) {
        return side == top ? meter : super.getQuads(state, side, random, data, layer);
    }
}
