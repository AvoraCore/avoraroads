// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import io.github.avoracore.avoraroads.ModRegistry;
import io.github.avoracore.avoraroads.block.Surface;
import io.github.avoracore.avoraroads.marking.Marking;
import io.github.avoracore.avoraroads.marking.PaintRollerItem;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Lines below the item name: surface of road fragments, layer height, paint roller settings. */
final class Tooltips {
    private Tooltips() {}

    static void append(ItemStack stack, List<Component> lines) {
        int at = Math.min(1, lines.size());
        Marking.RollerSettings roller = stack.is(ModRegistry.PAINT_ROLLER.get()) ? PaintRollerItem.settings(stack) : null;
        if (roller != null) {
            lines.add(at, Component.translatable("tooltip.avoraroads.roller_help").withStyle(ChatFormatting.DARK_GRAY));
            lines.add(at, PaintRollerItem.describe(roller).withStyle(ChatFormatting.GRAY));
        }
        Integer height = ModRegistry.HEIGHT.get(stack);
        if (height != null) {
            lines.add(at, Component.translatable("tooltip.avoraroads.height", height).withStyle(ChatFormatting.GRAY));
        }
        Surface surface = ModRegistry.SURFACE.get(stack);
        if (surface != null) {
            lines.add(at, Component.translatable("block.avoraroads." + surface.id).withStyle(ChatFormatting.GRAY));
        }
    }
}
