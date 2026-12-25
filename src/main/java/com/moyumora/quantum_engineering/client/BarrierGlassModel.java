package com.moyumora.quantum_engineering.client;

import com.moyumora.quantum_engineering.registry.ModBlocks;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.List;

/** Same-color glass shares edges. A missing diagonal leaves a concave corner. */
public final class BarrierGlassModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Integer> NEIGHBORS = new ModelProperty<>();
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final ModelData[] DATA = new ModelData[64];
    private static final int[][] DIAGONAL = new int[6][6];
    private static final List<Corner> CORNERS = new ArrayList<>(12);
    private static final FaceAxes[] AXES = new FaceAxes[6];
    private final List<List<BakedQuad>> faces = new ArrayList<>(6 * 256);

    private record Corner(Direction a, Direction b, int edges, int bit) {}

    static {
        for (int mask = 0; mask < DATA.length; mask++) DATA[mask] = ModelData.of(NEIGHBORS, mask);
        for (var a : DIRECTIONS) {
            Direction right = a.getAxis().isVertical() ? Direction.EAST : a.getCounterClockWise();
            Direction down = a == Direction.UP ? Direction.SOUTH : a == Direction.DOWN ? Direction.NORTH : Direction.DOWN;
            AXES[a.ordinal()] = new FaceAxes(a, right, down);
            for (var b : DIRECTIONS) {
                if (a.ordinal() >= b.ordinal() || a.getAxis() == b.getAxis()) continue;
                int bit = 1 << (6 + CORNERS.size());
                DIAGONAL[a.ordinal()][b.ordinal()] = DIAGONAL[b.ordinal()][a.ordinal()] = bit;
                CORNERS.add(new Corner(a, b, edge(a) | edge(b), bit));
            }
        }
    }

    private static int edge(Direction d) { return 1 << d.ordinal(); }

    public static void register(ModelEvent.ModifyBakingResult event) {
        wrap(event, ModBlocks.BARRIER_GLASS.getId());
        ModBlocks.COLORED_GLASS.values().forEach(glass -> wrap(event, glass.getId()));
    }

    private static void wrap(ModelEvent.ModifyBakingResult event, ResourceLocation id) {
        var material = new Material(InventoryMenu.BLOCK_ATLAS, id.withPrefix("block/connected/"));
        event.getModels().computeIfPresent(new ModelResourceLocation(id, ""),
                (key, original) -> new BarrierGlassModel(original, event.getTextureGetter().apply(material)));
    }

    private BarrierGlassModel(BakedModel original, TextureAtlasSprite atlas) {
        super(original);
        var bakery = new FaceBakery();
        for (var face : AXES) {
            for (int key = 0; key < 256; key++) {
                int tile = key & 15, corners = key >> 4;
                // Only 47 of the 256 patterns can occur. Bake them once per resource reload.
                int horizontal = tile & 3;
                int possible = ((tile & 4) != 0 ? horizontal : 0) | ((tile & 8) != 0 ? horizontal << 2 : 0);
                if ((corners & ~possible) != 0) {
                    faces.add(List.of());
                    continue;
                }
                var parts = new ArrayList<BakedQuad>();
                int top = (corners & 3) == 0 ? 0 : 1;
                int bottom = (corners & 12) == 0 ? 16 : 15;
                parts.add(face.bake(bakery, atlas, tile, 0, top, 16, bottom));
                if (top == 1) face.strip(parts, bakery, atlas, tile, corners, 0);
                if (bottom == 15) face.strip(parts, bakery, atlas, tile, corners >> 2, 15);
                faces.add(List.copyOf(parts));
            }
        }
    }

    private record FaceAxes(Direction side, Direction right, Direction down) {
        int key(int mask) {
            Direction left = right.getOpposite(), up = down.getOpposite();
            return present(mask, edge(left)) | present(mask, edge(right)) << 1
                    | present(mask, edge(up)) << 2 | present(mask, edge(down)) << 3
                    | missing(mask, left, up) << 4 | missing(mask, right, up) << 5
                    | missing(mask, left, down) << 6 | missing(mask, right, down) << 7;
        }

        private static int present(int mask, int bit) { return (mask & bit) == 0 ? 0 : 1; }
        private static int missing(int mask, Direction a, Direction b) {
            return present(mask, DIAGONAL[a.ordinal()][b.ordinal()]);
        }

        void strip(List<BakedQuad> parts, FaceBakery bakery, TextureAtlasSprite atlas, int tile, int corners, int y) {
            int left = corners & 1, end = (corners & 2) == 0 ? 16 : 15;
            if (left == 1) corner(parts, bakery, atlas, 0, y);
            parts.add(bake(bakery, atlas, tile, left, y, end, y + 1));
            if (end == 15) corner(parts, bakery, atlas, 15, y);
        }

        // The isolated tile has three dark pixels at a convex corner. At a concave
        // corner only the tip stays dark; continue each light stripe from its own edge.
        private void corner(List<BakedQuad> parts, FaceBakery bakery, TextureAtlasSprite atlas, int x, int y) {
            int dx = x == 0 ? 1 : -1, dy = y == 0 ? 1 : -1;
            for (int i = 0; i < 2; i++) {
                for (int j = 0; j < 2; j++) {
                    float px = x + (dx > 0 ? i : 1 - i) * 0.5f;
                    float py = y + (dy > 0 ? j : 1 - j) * 0.5f;
                    float u = px + (i == 0 && j == 1 ? dx : 0);
                    float v = py + (j == 0 && i == 1 ? dy : 0);
                    parts.add(bake(bakery, atlas, 0, px, py, px + 0.5f, py + 0.5f, u, v));
                }
            }
        }

        private Vector3f point(float x, float y) {
            return new Vector3f(8).fma(8, side.step()).fma(x - 8, right.step()).fma(y - 8, down.step());
        }

        BakedQuad bake(FaceBakery bakery, TextureAtlasSprite atlas, int tile, int x, int y, int x2, int y2) {
            return bake(bakery, atlas, tile, x, y, x2, y2, x, y);
        }

        private BakedQuad bake(FaceBakery bakery, TextureAtlasSprite atlas, int tile,
                               float x, float y, float x2, float y2, float sourceX, float sourceY) {
            // Each tile has a 32px center and a 16px gutter on all sides for mipmaps.
            float u = (tile % 4) * 4 + 1 + sourceX / 8, v = (tile / 4) * 4 + 1 + sourceY / 8;
            var uv = new BlockFaceUV(new float[]{u, v, u + (x2 - x) / 8, v + (y2 - y) / 8}, 0);
            var face = new BlockElementFace(side, -1, "#glass", uv);
            var a = point(x, y);
            var b = point(x2, y2);
            return bakery.bakeQuad(new Vector3f(a).min(b), a.max(b), face, atlas,
                    side, BlockModelRotation.X0_Y0, null, true);
        }
    }

    @Override public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        int mask = 0;
        for (var d : DIRECTIONS) {
            if (level.getBlockState(pos.relative(d)).is(state.getBlock())) mask |= edge(d);
        }
        if (mask != 63 && Integer.bitCount(mask) >= 2) {
            for (var c : CORNERS) {
                if ((mask & c.edges) == c.edges && !level.getBlockState(pos.relative(c.a).relative(c.b)).is(state.getBlock())) {
                    mask |= c.bit;
                }
            }
        }
        if (data == ModelData.EMPTY && mask < DATA.length) return DATA[mask];
        return data.derive().with(NEIGHBORS, mask).build();
    }

    @Override public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random,
                                              ModelData data, RenderType layer) {
        Integer mask = data.get(NEIGHBORS);
        if (mask == null) return super.getQuads(state, side, random, data, layer);
        if (side == null || (mask & edge(side)) != 0) return List.of();
        return faces.get(256 * side.ordinal() + AXES[side.ordinal()].key(mask));
    }
}
