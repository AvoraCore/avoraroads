// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.marking;

import io.github.avoracore.avoraroads.ModRegistry;
import io.github.avoracore.avoraroads.block.RoadSurfaceBlock;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Paints markings onto road surfaces.
 * Use on a surface: paint (again: rotate). Sneak + use on a surface: erase.
 * Use in the air: pick pattern and colour ({@link PaintRollerMenu}). Sneak + use in the air: next colour.
 */
public class PaintRollerItem extends Item {
    public PaintRollerItem(Item.Properties properties) {
        super(properties);
    }

    public static Marking.RollerSettings settings(ItemStack stack) {
        return stack.getOrDefault(ModRegistry.ROLLER_SETTINGS.get(), Marking.RollerSettings.DEFAULT);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (!(level.getBlockState(context.getClickedPos()).getBlock() instanceof RoadSurfaceBlock)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        Player player = context.getPlayer();
        boolean done;
        if (player != null && player.isSecondaryUseActive()) {
            done = RoadSurfaceBlock.erase(level, context.getClickedPos());
        } else {
            Marking.RollerSettings s = settings(context.getItemInHand());
            done = RoadSurfaceBlock.paint(level, context.getClickedPos(), s.pattern(), s.color(),
                    RoadSurfaceBlock.rotationFor(context.getHorizontalDirection()));
            if (done && player != null) {
                context.getItemInHand().hurtAndBreak(1, player, LivingEntity.getSlotForHand(context.getHand()));
            }
        }
        return done ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide()) {
            if (!player.isSecondaryUseActive()) {
                player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new PaintRollerMenu(id, p, hand), stack.getHoverName()));
                return InteractionResultHolder.success(player.getItemInHand(hand));
            }
            Marking.RollerSettings s = settings(stack);
            s = new Marking.RollerSettings(s.pattern(), s.color().next());
            stack.set(ModRegistry.ROLLER_SETTINGS.get(), s);
            player.displayClientMessage(describe(s), true);
        }
        return InteractionResultHolder.success(player.getItemInHand(hand));
    }

    public static MutableComponent describe(Marking.RollerSettings s) {
        return Component.translatable("tooltip.avoraroads.roller",
                Component.translatable("marking.avoraroads.pattern." + s.pattern().id),
                Component.translatable("marking.avoraroads.color." + s.color().id));
    }
}
