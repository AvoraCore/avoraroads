// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.traffic;

import net.minecraft.world.InteractionHand;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** Sign on a pole. Speed limit and route signs carry a number; right-click raises it, sneaking lowers it. */
public class PoleSignBlock extends PoleMountedBlock implements EntityBlock {
    public enum Kind {
        STOP("sign_stop", "Stop Sign", "Stoppschild", 0, 0, 0, 0F),
        DO_NOT_ENTER("sign_donotenter", "Do Not Enter Sign", "Verbot der Einfahrt", 0, 0, 0, 0F),
        SPEED_LIMIT("sign_speedlimit", "Speed Limit Sign", "Tempolimit-Schild", 50, 10, 130, 0.5F),
        ROUTE("sign_route", "Route Sign", "Routenschild", 1, 1, 999, 0.5F);

        public final String id;
        public final String nameEn;
        public final String nameDe;
        public final int defaultValue;
        public final int step;
        public final int max;
        /** Height of the text centre in blocks; 0 = no text. */
        public final float textY;

        Kind(String id, String nameEn, String nameDe, int defaultValue, int step, int max, float textY) {
            this.id = id;
            this.nameEn = nameEn;
            this.nameDe = nameDe;
            this.defaultValue = defaultValue;
            this.step = step;
            this.max = max;
            this.textY = textY;
        }

        public boolean hasText() {
            return step > 0;
        }

        /** Next value, wrapping at both ends. */
        public int next(int value, boolean down) {
            int v = value + (down ? -step : step);
            return v > max ? step : v < step ? max - max % step : v;
        }
    }

    public final Kind kind;

    public PoleSignBlock(Properties properties, Kind kind) {
        super(properties, 16, 0, 16, 1.5);
        this.kind = kind;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!kind.hasText()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof PoleSignBlockEntity be) {
            be.setValue(kind.next(be.value(), player.isSecondaryUseActive()));
            player.displayClientMessage(Component.literal(String.valueOf(be.value())), true);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return kind.hasText() ? new PoleSignBlockEntity(pos, state) : null;
    }
}
