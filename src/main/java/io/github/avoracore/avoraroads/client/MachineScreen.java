// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import io.github.avoracore.avoraroads.ModRegistry;
import io.github.avoracore.avoraroads.machine.MachineBlockEntity;
import io.github.avoracore.avoraroads.machine.MachineMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** One screen for all machines, drawn from plain rectangles (no GUI texture). */
public class MachineScreen extends AbstractContainerScreen<MachineMenu> {
    private static final int PANEL = 0xFFC6C6C6;
    private static final int SLOT = 0xFF8B8B8B;
    private static final int SLOT_DARK = 0xFF373737;
    private static final int BAR = 0xFF4CAF50;
    private static final int TAR = 0xFF1E1A16;

    public MachineScreen(MachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void init() {
        super.init();
        String[] labels = menu.kind.buttons;
        for (int i = 0; i < labels.length; i++) {
            final int id = i;
            addRenderableWidget(Button.builder(Component.literal(labels[i]), b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id))
                    .bounds(leftPos + 62 + i * 22, topPos + 56, 20, 14).build());
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, PANEL);
        for (Slot slot : menu.slots) {
            graphics.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, SLOT_DARK);
            graphics.fill(x + slot.x, y + slot.y, x + slot.x + 17, y + slot.y + 17, SLOT);
        }
        int max = menu.data(1);
        if (max > 0) {
            int w = menu.data(0) * 24 / max;
            graphics.fill(x + 80, y + 40, x + 104, y + 46, SLOT_DARK);
            graphics.fill(x + 80, y + 40, x + 80 + w, y + 46, BAR);
        }
        if (menu.kind.hasTank) {
            int h = menu.data(2) * 52 / MachineBlockEntity.TANK_CAPACITY;
            graphics.fill(x + 150, y + 17, x + 166, y + 69, SLOT_DARK);
            graphics.fill(x + 150, y + 69 - h, x + 166, y + 69, TAR);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int xm, int ym) {
        super.renderLabels(graphics, xm, ym);
        Component info = switch (menu.kind) {
            case COMPACTOR -> Component.translatable("gui.avoraroads.target_height", menu.data(3));
            case DECOR_WORKBENCH -> new ItemStack(ModRegistry.WORKBENCH_DECO.get(Math.floorMod(menu.data(3), ModRegistry.WORKBENCH_DECO.size())).get()).getHoverName();
            case TAR_STILL, ROAD_FACTORY -> Component.translatable("gui.avoraroads.tank", menu.data(2), MachineBlockEntity.TANK_CAPACITY);
        };
        graphics.drawString(font, info, imageWidth - 8 - font.width(info), inventoryLabelY, 0xFF404040, false);
    }
}
