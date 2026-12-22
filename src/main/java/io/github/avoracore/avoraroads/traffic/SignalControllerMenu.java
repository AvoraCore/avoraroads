// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.traffic;

import io.github.avoracore.avoraroads.ModRegistry;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Settings menu of the signal controller: no slots, settings synced as ContainerData, changes via buttons. */
public class SignalControllerMenu extends AbstractContainerMenu {
    private final @Nullable SignalControllerBlockEntity controller;
    private final ContainerData data;

    /** Client side. */
    public SignalControllerMenu(int id) {
        this(id, null, new SimpleContainerData(SignalControllerBlockEntity.DATA_COUNT));
    }

    public SignalControllerMenu(int id, @Nullable SignalControllerBlockEntity controller, ContainerData data) {
        super(ModRegistry.SIGNAL_CONTROLLER_MENU.get(), id);
        this.controller = controller;
        this.data = data;
        addDataSlots(data);
    }

    public int data(int index) {
        return data.get(index);
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (buttonId < 0 || buttonId >= SignalControllerBlockEntity.BUTTONS) {
            return false;
        }
        if (controller != null) {
            controller.onButton(buttonId);
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return controller == null || !controller.isRemoved()
                && player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(controller.getBlockPos())) <= 64.0;
    }
}
