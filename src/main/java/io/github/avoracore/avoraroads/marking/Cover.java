// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.marking;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Part of the top of a surface block that looks like {@code state}. All covers of a block together fill its top, so the edge
 * of a road can run through a block at any angle. {@code corners}: {@code x << 16 | z} in 1/{@link Patch#UNIT}, in the order of a {@link Patch}.
 */
public record Cover(BlockState state, List<Integer> corners) {
    public static final Codec<Cover> CODEC = RecordCodecBuilder.create(i -> i.group(
            BlockState.CODEC.fieldOf("state").forGetter(Cover::state),
            Codec.INT_STREAM.xmap(s -> s.boxed().toList(), l -> l.stream().mapToInt(Integer::intValue)).validate(Cover::check)
                    .fieldOf("corners").forGetter(Cover::corners)).apply(i, Cover::new));

    private static DataResult<List<Integer>> check(List<Integer> corners) {
        return corners.size() >= 3 && corners.size() <= 16 ? DataResult.success(corners) : DataResult.error(() -> "Not a cover: " + corners);
    }

    public float x(int corner) {
        return (corners.get(corner) >> 16) / (float) Patch.UNIT;
    }

    public float z(int corner) {
        return (corners.get(corner) & 0xFFFF) / (float) Patch.UNIT;
    }
}
