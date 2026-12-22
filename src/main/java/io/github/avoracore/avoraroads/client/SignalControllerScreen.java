// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import io.github.avoracore.avoraroads.traffic.SignalControllerMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Settings of the signal controller, one row per setting; drawn from rectangles like the machine GUIs. */
public class SignalControllerScreen extends AbstractContainerScreen<SignalControllerMenu> {
    private static final int PANEL = 0xFFC6C6C6;
    private static final int TEXT = 0xFF404040;
    private static final int ROW = 18;
    private static final int TOP = 20;

    public SignalControllerScreen(SignalControllerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 196;
        imageHeight = 150;
    }

    private void button(String label, int id, int x, int y, int w) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id))
                .bounds(leftPos + x, topPos + y, w, 16).build());
    }

    @Override
    protected void init() {
        super.init();
        button("\u21c4", 0, 160, TOP, 28);
        button("\u21c4", 1, 160, TOP + ROW, 28);
        for (int row = 2; row <= 5; row++) {
            int down = 2 * row - 2; // ids 2/3, 4/5, 6/7, 8/9
            button("-", down, 146, TOP + row * ROW, 20);
            button("+", down + 1, 168, TOP + row * ROW, 20);
        }
        button(Component.translatable("gui.avoraroads.controller.scan").getString(), 10, 8, TOP + 6 * ROW + 4, 180);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, PANEL);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int xm, int ym) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, TEXT, false);
        Component[] rows = {
            Component.translatable("gui.avoraroads.controller.axis", Component.translatable(menu.data(0) == 0 ? "gui.avoraroads.controller.axis_ns" : "gui.avoraroads.controller.axis_ew")),
            Component.translatable("gui.avoraroads.controller.mode", Component.translatable(menu.data(1) == 0 ? "gui.avoraroads.controller.timed" : "gui.avoraroads.controller.triggered")),
            Component.translatable("gui.avoraroads.controller.green", menu.data(2)),
            Component.translatable("gui.avoraroads.controller.caution", menu.data(3)),
            Component.translatable("gui.avoraroads.controller.stop", menu.data(4)),
            Component.translatable("gui.avoraroads.controller.radius", menu.data(5)),
        };
        for (int i = 0; i < rows.length; i++) {
            graphics.drawString(font, rows[i], 8, TOP + i * ROW + 4, TEXT, false);
        }
        graphics.drawString(font, Component.translatable("gui.avoraroads.controller.linked", menu.data(6), menu.data(7) + 1), 8, TOP + 7 * ROW + 6, TEXT, false);
    }
}
