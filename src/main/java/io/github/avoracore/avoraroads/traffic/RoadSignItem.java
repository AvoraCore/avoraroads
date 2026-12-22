// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.traffic;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Places the chosen sign; use in the air opens {@link RoadSignMenu}. */
public class RoadSignItem extends BlockItem {
    public RoadSignItem(Block block, Item.Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide()) {
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new RoadSignMenu(id, p, hand), Component.translatable("gui.avoraroads.signs")));
        }
        return InteractionResultHolder.success(player.getItemInHand(hand));
    }

    @Override
    public Component getName(ItemStack stack) {
        return name(RoadSignBlock.selected(stack));
    }

    public static Component name(RoadSign sign) {
        return Component.translatable("sign.avoraroads.name", sign.number, Component.translatable("sign.avoraroads." + sign.getSerializedName()));
    }
}
