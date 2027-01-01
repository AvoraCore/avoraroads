// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.marking;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

/**
 * The part of a line that lies on one block, at any angle: a convex piece of the pattern's texture.
 * {@code corners} holds two numbers per corner, place in the block and place in the texture, each {@code a << 16 | b} in 1/{@link #UNIT}.
 * Corners run north-west, south-west, south-east, north-east, as in an upward face.
 */
public record Patch(Marking.Pattern pattern, Marking.Color color, List<Integer> corners) {
    public static final int UNIT = 4096;
    public static final Codec<Patch> CODEC = RecordCodecBuilder.create(i -> i.group(
            Marking.Pattern.CODEC.fieldOf("pattern").forGetter(Patch::pattern),
            Marking.Color.CODEC.fieldOf("color").forGetter(Patch::color),
            Codec.INT_STREAM.xmap(s -> s.boxed().toList(), l -> l.stream().mapToInt(Integer::intValue)).validate(Patch::check)
                    .fieldOf("corners").forGetter(Patch::corners)).apply(i, Patch::new));

    private static DataResult<List<Integer>> check(List<Integer> corners) {
        return corners.size() >= 6 && corners.size() <= 32 && corners.size() % 2 == 0 ? DataResult.success(corners) : DataResult.error(() -> "Not a patch: " + corners);
    }

    public int size() {
        return corners.size() / 2;
    }

    /** {@code value} 0: x, 1: z, 2: u, 3: v; all 0..1. */
    public float get(int corner, int value) {
        int pair = corners.get(2 * corner + value / 2);
        return (value % 2 == 0 ? pair >> 16 : pair & 0xFFFF) / (float) UNIT;
    }
}
