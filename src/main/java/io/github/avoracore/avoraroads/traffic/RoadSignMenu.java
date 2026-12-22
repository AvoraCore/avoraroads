// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.traffic;

import io.github.avoracore.avoraroads.WideButton;
import io.github.avoracore.avoraroads.ModRegistry;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/** Picks which sign the held stack places. Button id = sign ordinal. */
public class RoadSignMenu extends AbstractContainerMenu {
    private static final RoadSign[] SIGNS = RoadSign.values();

    private final InteractionHand hand;
    private final ContainerData data;
    private final WideButton wide = new WideButton();

    /** Client side. */
    public RoadSignMenu(int id) {
        this(id, InteractionHand.MAIN_HAND, new SimpleContainerData(1));
    }

    public RoadSignMenu(int id, Player player, InteractionHand hand) {
        this(id, hand, new ContainerData() {
            @Override
            public int get(int index) {
                return RoadSignBlock.selected(player.getItemInHand(hand)).ordinal();
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return 1;
            }
        });
    }

    private RoadSignMenu(int id, InteractionHand hand, ContainerData data) {
        super(ModRegistry.ROAD_SIGN_MENU.get(), id);
        this.hand = hand;
        this.data = data;
        addDataSlots(data);
    }

    public RoadSign sign() {
        return SIGNS[data.get(0)];
    }

    @Override
    public boolean clickMenuButton(Player player, int sentId) {
        int buttonId = wide.receive(sentId);
        ItemStack stack = player.getItemInHand(hand);
        if (buttonId < 0 || buttonId >= SIGNS.length || !stack.is(ModRegistry.ROAD_SIGN_ITEM.get())) {
            return false;
        }
        RoadSignBlock.select(stack, SIGNS[buttonId]);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.getItemInHand(hand).is(ModRegistry.ROAD_SIGN_ITEM.get());
    }
}
