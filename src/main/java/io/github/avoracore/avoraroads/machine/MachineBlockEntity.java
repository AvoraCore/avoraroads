// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.machine;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.Container;
import io.github.avoracore.avoraroads.block.Nbt;
import io.github.avoracore.avoraroads.ModRegistry;
import io.github.avoracore.avoraroads.block.LayeredBlock;
import io.github.avoracore.avoraroads.block.Surface;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Shared block entity of all machines; behaviour switches on {@link MachineKind}. */
public class MachineBlockEntity extends BaseContainerBlockEntity {
    public static final int TANK_CAPACITY = 4000;
    public static final int BUCKET = 1000;
    public static final int TAR_PER_COAL = 250;
    public static final int TAR_PER_ASPHALT = 25;
    /** Decorations per iron ingot in the decor workbench. */
    public static final int WORKBENCH_YIELD = 2;
    /** Synced to the open menu: 0 progress, 1 max progress, 2 tank (mB), 3 value (target height / selection). */
    public static final int DATA_COUNT = 4;

    public final MachineKind kind;
    private NonNullList<ItemStack> items;
    private int progress;
    private int tank;
    private int value;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> progress;
                case 1 -> maxProgress();
                case 2 -> tank;
                default -> value;
            };
        }

        @Override
        public void set(int index, int v) {
            switch (index) {
                case 0 -> progress = v;
                case 2 -> tank = v;
                case 3 -> value = v;
                default -> {}
            }
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public MachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.MACHINE_BE.get(), pos, state);
        this.kind = ((MachineBlock) state.getBlock()).kind;
        this.items = NonNullList.withSize(kind.slots.length, ItemStack.EMPTY);
        this.value = kind == MachineKind.COMPACTOR ? LayeredBlock.MAX_HEIGHT : 0;
    }

    public int tank() {
        return tank;
    }

    public int value() {
        return value;
    }

    private int maxProgress() {
        return switch (kind) {
            case TAR_STILL -> 100;
            case ROAD_FACTORY -> 60;
            case COMPACTOR -> 40;
            case DECOR_WORKBENCH -> 0;
        };
    }

    /** Marks the chunk as changed only when items or tar moved, not for every step of the progress bar. */
    public void serverTick() {
        boolean changed = switch (kind) {
            case TAR_STILL -> tickStill();
            case ROAD_FACTORY -> tickFactory();
            case COMPACTOR -> tickCompactor();
            case DECOR_WORKBENCH -> false;
        };
        if (changed) {
            setChanged();
        }
    }

    private boolean tickStill() {
        boolean changed = false;
        if (tank >= BUCKET && items.get(1).is(Items.BUCKET) && items.get(2).isEmpty()) {
            items.get(1).shrink(1);
            items.set(2, new ItemStack(ModRegistry.TAR_BUCKET.get()));
            tank -= BUCKET;
            changed = true;
        }
        if (items.get(0).is(ItemTags.COALS) && tank + TAR_PER_COAL <= TANK_CAPACITY) {
            if (++progress >= maxProgress()) {
                items.get(0).shrink(1);
                tank += TAR_PER_COAL;
                progress = 0;
                return true;
            }
            return changed;
        }
        return reset() || changed;
    }

    private boolean tickFactory() {
        boolean changed = false;
        if (items.get(0).is(ModRegistry.TAR_BUCKET.get()) && tank + BUCKET <= TANK_CAPACITY && fits(3, new ItemStack(Items.BUCKET))) {
            items.set(0, ItemStack.EMPTY);
            insert(3, new ItemStack(Items.BUCKET));
            tank += BUCKET;
            changed = true;
        }
        ItemStack material = items.get(1);
        ItemStack out = ItemStack.EMPTY;
        int tar = 0;
        Surface surface = surfaceOf(material);
        if (material.is(Items.GRAVEL)) {
            out = fragments(Surface.ASPHALT, LayeredBlock.MAX_HEIGHT); // one full block, a bit cheaper than the hand recipe
            tar = TAR_PER_ASPHALT;
        } else if (surface != null) {
            out = fragments(surface, LayeredBlock.itemHeight(material));
        }
        if (!out.isEmpty() && tank >= tar && fits(2, out)) {
            if (++progress >= maxProgress()) {
                material.shrink(1);
                tank -= tar;
                insert(2, out);
                progress = 0;
                return true;
            }
            return changed;
        }
        return reset() || changed;
    }

    private boolean tickCompactor() {
        ItemStack in = items.get(0);
        Surface surface = ModRegistry.SURFACE.get(in);
        if (in.is(ModRegistry.ROAD_FRAGMENT.get()) && surface != null && in.getCount() >= value) {
            ItemStack out = surfaceItem(surface, value);
            if (fits(1, out)) {
                if (++progress >= maxProgress()) {
                    in.shrink(value);
                    insert(1, out);
                    progress = 0;
                    return true;
                }
                return false;
            }
        }
        return reset();
    }

    /** Button press from the open menu (already validated as this machine's menu). */
    public void onButton(int id) {
        switch (kind) {
            case COMPACTOR -> value = Mth.clamp(value + (id == 0 ? -1 : 1), 1, LayeredBlock.MAX_HEIGHT);
            case DECOR_WORKBENCH -> {
                int n = ModRegistry.WORKBENCH_DECO.size();
                if (id == 0 || id == 1) {
                    value = Math.floorMod(value + (id == 0 ? -1 : 1), n);
                } else if (items.get(0).is(Items.IRON_INGOT)) {
                    ItemStack out = new ItemStack(ModRegistry.WORKBENCH_DECO.get(Math.floorMod(value, n)).get(), WORKBENCH_YIELD);
                    if (fits(1, out)) {
                        items.get(0).shrink(1);
                        insert(1, out);
                    }
                }
            }
            default -> {}
        }
        setChanged();
    }

    private boolean reset() {
        if (progress == 0) {
            return false;
        }
        progress = 0;
        return true;
    }

    private boolean fits(int slot, ItemStack stack) {
        ItemStack current = items.get(slot);
        return current.isEmpty()
                || ItemStack.isSameItemSameTags(current, stack) && current.getCount() + stack.getCount() <= current.getMaxStackSize();
    }

    private void insert(int slot, ItemStack stack) {
        if (items.get(slot).isEmpty()) {
            items.set(slot, stack.copy());
        } else {
            items.get(slot).grow(stack.getCount());
        }
    }

    public static ItemStack fragments(Surface surface, int count) {
        ItemStack stack = new ItemStack(ModRegistry.ROAD_FRAGMENT.get(), count);
        ModRegistry.SURFACE.set(stack, surface);
        return stack;
    }

    /** A surface item; full height carries no tag so it stacks with normal blocks. */
    public static ItemStack surfaceItem(Surface surface, int height) {
        ItemStack stack = new ItemStack(ModRegistry.SURFACE_ITEMS.get(surface).get());
        if (height < LayeredBlock.MAX_HEIGHT) {
            ModRegistry.HEIGHT.set(stack, height);
        }
        return stack;
    }

    private static @Nullable Surface surfaceOf(ItemStack stack) {
        for (Surface s : Surface.values()) {
            if (stack.is(ModRegistry.SURFACE_ITEMS.get(s).get())) {
                return s;
            }
        }
        return null;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot >= kind.firstOutput) {
            return false;
        }
        return switch (kind) {
            case TAR_STILL -> slot == 0 ? stack.is(ItemTags.COALS) : stack.is(Items.BUCKET);
            case ROAD_FACTORY -> slot == 0 ? stack.is(ModRegistry.TAR_BUCKET.get()) : stack.is(Items.GRAVEL) || surfaceOf(stack) != null;
            case COMPACTOR -> stack.is(ModRegistry.ROAD_FRAGMENT.get());
            case DECOR_WORKBENCH -> stack.is(Items.IRON_INGOT);
        };
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.avoraroads." + kind.id);
    }

    @Override
    public boolean isEmpty() {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        ItemStack taken = ContainerHelper.removeItem(items, slot, count);
        if (!taken.isEmpty()) {
            setChanged();
        }
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        if (stack.getCount() > getMaxStackSize()) {
            stack.setCount(getMaxStackSize());
        }
        setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        items.clear();
    }

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return new MachineMenu(containerId, inventory, this, data, kind);
    }

    @Override
    protected void saveAdditional(CompoundTag output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items);
        output.putInt("progress", progress);
        output.putInt("tank", tank);
        output.putInt("value", value);
    }

    @Override
    public void load(CompoundTag input) {
        super.load(input);
        items = NonNullList.withSize(kind.slots.length, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, items);
        progress = Nbt.getIntOr(input, "progress", 0);
        tank = Nbt.getIntOr(input, "tank", 0);
        value = Nbt.getIntOr(input, "value", value);
    }
}
