// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.machine;

import io.github.avoracore.avoraroads.ModRegistry;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * One menu for every machine. Slots and buttons come from {@link MachineKind}; progress, tank and
 * the machine's setting reach the client through vanilla {@link ContainerData} sync.
 */
public class MachineMenu extends AbstractContainerMenu {
    public final MachineKind kind;
    private final Container container;
    private final ContainerData data;

    /** Client side: empty stand-ins, filled by the server's sync packets. */
    public MachineMenu(int id, Inventory inventory, MachineKind kind) {
        this(id, inventory, new SimpleContainer(kind.slots.length), new SimpleContainerData(MachineBlockEntity.DATA_COUNT), kind);
    }

    public MachineMenu(int id, Inventory inventory, Container container, ContainerData data, MachineKind kind) {
        super(ModRegistry.MENUS.get(kind).get(), id);
        this.kind = kind;
        this.container = container;
        this.data = data;
        for (int i = 0; i < kind.slots.length; i++) {
            final boolean output = i >= kind.firstOutput;
            addSlot(new Slot(container, i, kind.slots[i][0], kind.slots[i][1]) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return !output && container.canPlaceItem(getContainerSlot(), stack);
                }
            });
        }
        for (int slot = 0; slot < 36; slot++) { // hotbar first, then the three rows above it
            addSlot(new Slot(inventory, slot, 8 + slot % 9 * 18, slot < 9 ? 142 : 66 + slot / 9 * 18));
        }
        addDataSlots(data);
    }

    public int data(int index) {
        return data.get(index);
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (buttonId < 0 || buttonId >= kind.buttons.length) {
            return false;
        }
        if (container instanceof MachineBlockEntity be) {
            be.onButton(buttonId);
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        Slot slot = slots.get(slotIndex);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int machineSlots = kind.slots.length;
        boolean moved = slotIndex < machineSlots
                ? moveItemStackTo(stack, machineSlots, slots.size(), true)
                : moveItemStackTo(stack, 0, kind.firstOutput, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }
}
