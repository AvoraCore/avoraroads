// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import io.github.avoracore.avoraroads.block.LayeredBlock;
import io.github.avoracore.avoraroads.block.SidewalkBlock;
import io.github.avoracore.avoraroads.marking.MarkingBlockEntity;
import io.github.avoracore.avoraroads.planner.RoadBuilder;
import io.github.avoracore.avoraroads.planner.RoadPlan;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.model.data.ModelData;
import org.jspecify.annotations.Nullable;

/** Draws the planned road with the models of the blocks it will consist of. Nothing is placed in the world. */
final class RoadPreview {
    /** Farther away only the edges of the road are shown. */
    private static final int DETAIL = 96;
    /** The mesh is made again after the player has moved this far. */
    private static final int MOVED = 16;
    /**
     * The preview is drawn this much smaller and nearer, which looks the same but puts it in front of the ground that the road will
     * cut away. Things in the nearer half of the view still cover it.
     */
    private static final float NEARER = 0.5F;

    private record Quad(float x, float y, float z, BakedQuad quad, QuadInstance light) {}

    private static @Nullable RoadPlan plan;
    private static BlockPos origin = BlockPos.ZERO;
    private static Map<ChunkSectionLayer, List<Quad>> mesh = Map.of();
    private static Planned planned = new Planned(Map.of(), Map.of(), Map.of(), null);
    private static int built;
    private static long checked;

    private RoadPreview() {}

    /** The world with the planned blocks in it and nothing above them; {@code tops} is the height of the road by column. */
    private record Planned(Map<BlockPos, BlockState> blocks, Map<BlockPos, ModelData> looks, Map<Long, Integer> tops, ClientLevel level) implements BlockAndTintGetter {
        @Override
        public BlockState getBlockState(BlockPos pos) {
            BlockState state = blocks.get(pos);
            if (state != null) {
                return state;
            }
            Integer top = tops.get(ChunkPos.pack(pos.getX(), pos.getZ()));
            return top != null && pos.getY() > top ? Blocks.AIR.defaultBlockState() : level.getBlockState(pos);
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
            return blocks.containsKey(pos) ? null : level.getBlockEntity(pos);
        }

        @Override
        public ModelData getModelData(BlockPos pos) {
            ModelData data = looks.get(pos);
            return data != null ? data : blocks.containsKey(pos) ? ModelData.EMPTY : level.getModelData(pos);
        }

        @Override
        public CardinalLighting cardinalLighting() {
            return level.cardinalLighting();
        }

        @Override
        public int getBlockTint(BlockPos pos, ColorResolver color) {
            return level.getBlockTint(pos, color);
        }

        @Override
        public LevelLightEngine getLightEngine() {
            return level.getLightEngine();
        }

        /** Inside a hill it is still dark, but the road will lie under the open sky. Lamps of the world shine as they are. */
        @Override
        public int getBrightness(LightLayer layer, BlockPos pos) {
            return layer == LightLayer.SKY ? 15 : level.getBrightness(layer, pos);
        }

        @Override
        public int getHeight() {
            return level.getHeight();
        }

        @Override
        public int getMinY() {
            return level.getMinY();
        }

        /** Does the real world already have this block? After building there is nothing left to preview. */
        boolean isBuilt(BlockPos pos) {
            ModelData now = level.getModelData(pos);
            ModelData then = looks.getOrDefault(pos, ModelData.EMPTY);
            return level.getBlockState(pos) == blocks.get(pos) && Objects.equals(now.get(MarkingBlockEntity.PATCHES), then.get(MarkingBlockEntity.PATCHES))
                    && Objects.equals(now.get(MarkingBlockEntity.COVERS), then.get(MarkingBlockEntity.COVERS));
        }

        int countBuilt() {
            return (int) blocks.keySet().stream().filter(this::isBuilt).count();
        }
    }

    static void render(SubmitCustomGeometryEvent event) {
        Minecraft mc = Minecraft.getInstance();
        RoadPlan now = RoadPlannerClient.plan();
        if (now == null || mc.level == null || !RoadPlannerClient.holding(mc.player)) {
            plan = null;
            mesh = Map.of();
            return;
        }
        boolean moved = !origin.closerThan(mc.player.blockPosition(), MOVED);
        boolean changed = false;
        if (now == plan && !moved && mc.level.getGameTime() - checked >= 10) {
            checked = mc.level.getGameTime();
            changed = planned.countBuilt() != built;
        }
        if (now != plan || moved || changed) {
            plan = now;
            origin = mc.player.blockPosition();
            checked = mc.level.getGameTime();
            prepare(mc.level);
            tessellate(mc);
        }
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.scale(NEARER, NEARER, NEARER);
        pose.translate(origin.getX() - camera.x, origin.getY() - camera.y, origin.getZ() - camera.z);
        mesh.forEach((layer, quads) -> event.getSubmitNodeCollector().submitCustomGeometry(pose, switch (layer) {
            case SOLID -> RenderTypes.solidMovingBlock();
            case CUTOUT -> RenderTypes.cutoutMovingBlock();
            case TRANSLUCENT -> RenderTypes.translucentMovingBlock();
        }, (last, buffer) -> {
            PoseStack at = new PoseStack();
            for (Quad q : quads) {
                at.last().set(last);
                at.translate(q.x, q.y, q.z);
                buffer.putBakedQuad(at.last(), q.quad, q.light);
            }
        }));
        pose.popPose();
    }

    private static void prepare(ClientLevel level) {
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        Map<BlockPos, ModelData> looks = new HashMap<>();
        Map<Long, Integer> tops = new HashMap<>();
        for (RoadPlan.Column c : plan.columns()) {
            if (Math.abs(c.x - origin.getX()) <= DETAIL && Math.abs(c.z - origin.getZ()) <= DETAIL) {
                BlockPos pos = new BlockPos(c.x, c.y(), c.z);
                BlockState ground = RoadBuilder.ground(level, pos, c.height());
                BlockState surface = plan.surface(c, ground);
                if (surface != null) {
                    blocks.put(pos, surface);
                    tops.put(ChunkPos.pack(c.x, c.z), c.y());
                    looks.put(pos, MarkingBlockEntity.modelData(null, c.patches, plan.covers(c, ground)));
                }
            }
        }
        plan.decoration().forEach((pos, state) -> {
            if (Math.abs(pos.getX() - origin.getX()) <= DETAIL && Math.abs(pos.getZ() - origin.getZ()) <= DETAIL) {
                blocks.put(pos, state);
            }
        });
        planned = new Planned(blocks, looks, tops, level);
        blocks.replaceAll((pos, state) -> joined(state, pos));
        built = planned.countBuilt();
    }

    /** What {@code RoadBuilder} gets from neighbour updates. */
    private static BlockState joined(BlockState state, BlockPos pos) {
        if (state.getBlock() instanceof SidewalkBlock) {
            return SidewalkBlock.withConnections(state, planned, pos);
        }
        if (state.getBlock() instanceof FenceBlock fence) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos next = pos.relative(d);
                BlockState neighbour = planned.getBlockState(next);
                state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d),
                        fence.connectsTo(neighbour, neighbour.isFaceSturdy(planned, next, d.getOpposite()), d.getOpposite()));
            }
        }
        return state;
    }

    private static void tessellate(Minecraft mc) {
        Map<ChunkSectionLayer, List<Quad>> result = new EnumMap<>(ChunkSectionLayer.class);
        ModelBlockRenderer renderer = new ModelBlockRenderer(mc.options.ambientOcclusion().get(), true, mc.getBlockColors());
        BlockStateModelSet models = mc.getModelManager().getBlockStateModelSet();
        planned.blocks.forEach((pos, state) -> {
            if (!planned.isBuilt(pos)) {
                renderer.tesselateBlock((x, y, z, quad, light) -> {
                            // The preview shows through the ground, so sides that the ground will cover must go, even if their model never hides them.
                            BlockPos next = pos.relative(quad.direction());
                            if (!(state.getBlock() instanceof LayeredBlock) || quad.direction() == Direction.UP || !planned.getBlockState(next).isSolidRender()) {
                                result.computeIfAbsent(quad.materialInfo().layer(), l -> new ArrayList<>()).add(new Quad(x, y, z, quad, copy(light)));
                            }
                        },
                        pos.getX() - origin.getX(), pos.getY() - origin.getY(), pos.getZ() - origin.getZ(), planned, pos, state, models.get(state), state.getSeed(pos));
            }
        });
        mesh = result;
    }

    /** The renderer uses one instance for all quads. */
    private static QuadInstance copy(QuadInstance from) {
        QuadInstance to = new QuadInstance();
        for (int v = 0; v < 4; v++) {
            to.setColor(v, from.getColor(v));
            to.setLightCoords(v, from.getLightCoords(v));
        }
        return to;
    }
}
