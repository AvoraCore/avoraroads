// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.planner;

import io.github.avoracore.avoraroads.AvoraRoads;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** What the planner asks the server to do. */
public final class RoadPlannerNetwork {
    /**
     * Either a road through points or, with {@code piece}, a junction.
     *
     * @param guessed indices of the points in chunks the player has not loaded; the server puts them on the ground
     */
    public record Build(List<Vec3> points, List<Integer> guessed, RoadPreset preset, Optional<RoadPiece> piece) implements CustomPacketPayload {
        public static final Type<Build> TYPE = new Type<>(Identifier.fromNamespaceAndPath(AvoraRoads.MODID, "build_road"));
        public static final StreamCodec<ByteBuf, Build> STREAM_CODEC = StreamCodec.composite(
                Vec3.STREAM_CODEC.apply(ByteBufCodecs.list(RoadPlan.MAX_POINTS)), Build::points,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(RoadPlan.MAX_POINTS)), Build::guessed,
                RoadPreset.STREAM_CODEC, Build::preset,
                ByteBufCodecs.optional(RoadPiece.STREAM_CODEC), Build::piece, Build::new);

        @Override
        public Type<Build> type() {
            return TYPE;
        }
    }

    public record Undo() implements CustomPacketPayload {
        public static final Type<Undo> TYPE = new Type<>(Identifier.fromNamespaceAndPath(AvoraRoads.MODID, "undo_road"));
        public static final StreamCodec<ByteBuf, Undo> STREAM_CODEC = StreamCodec.unit(new Undo());

        @Override
        public Type<Undo> type() {
            return TYPE;
        }
    }

    private RoadPlannerNetwork() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToServer(Build.TYPE, Build.STREAM_CODEC, (p, ctx) -> RoadBuilder.build((ServerPlayer) ctx.player(), p.points(), p.guessed(), p.preset(), p.piece()))
                .playToServer(Undo.TYPE, Undo.STREAM_CODEC, (p, ctx) -> RoadBuilder.undo((ServerPlayer) ctx.player()));
    }
}
