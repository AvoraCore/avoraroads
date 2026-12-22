// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import io.github.avoracore.avoraroads.WideButton;
import io.github.avoracore.avoraroads.AvoraRoads;
import io.github.avoracore.avoraroads.traffic.RoadSign;
import io.github.avoracore.avoraroads.traffic.RoadSignItem;
import io.github.avoracore.avoraroads.traffic.RoadSignMenu;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** Two rows of group tabs above a grid of sign previews, like {@link PaintRollerScreen}. */
public class RoadSignScreen extends AbstractContainerScreen<RoadSignMenu> {
    private static final int PANEL = 0xFFC6C6C6;
    private static final int TEXT = 0xFF404040;
    private static final int COLUMNS = 14;
    private static final int ROWS = 6;
    private static final int CELL = 22;
    private static final int TABS_PER_ROW = 6;
    private static final int TABS_Y = 16;
    private static final int TOP = 52;
    private static final int NAME_Y = TOP + ROWS * CELL + 3;

    private final List<Swatch> signs = new ArrayList<>();
    private final Map<RoadSign.Category, Button> tabs = new EnumMap<>(RoadSign.Category.class);
    /** Tab the player opened; until then the tab of the current sign. */
    private RoadSign.@Nullable Category opened;

    public RoadSignScreen(RoadSignMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 16 + COLUMNS * CELL;
        imageHeight = NAME_Y + 14;
    }

    @Override
    protected void init() {
        super.init();
        signs.clear();
        int tabWidth = COLUMNS * CELL / TABS_PER_ROW;
        for (RoadSign.Category c : RoadSign.Category.values()) {
            Component name = Component.translatable("sign.avoraroads.category." + c.id);
            Button tab = Button.builder(name, b -> {
                opened = c;
                showTab();
            }).bounds(leftPos + 8 + c.ordinal() % TABS_PER_ROW * tabWidth, topPos + TABS_Y + c.ordinal() / TABS_PER_ROW * 18, tabWidth - 2, 16).build();
            tab.setTooltip(Tooltip.create(name));
            tabs.put(c, addRenderableWidget(tab));
        }
        int[] used = new int[RoadSign.Category.values().length];
        for (RoadSign s : RoadSign.values()) {
            int i = used[s.category.ordinal()]++;
            signs.add(addRenderableWidget(new Swatch(leftPos + 8 + i % COLUMNS * CELL, topPos + TOP + i / COLUMNS * CELL, s)));
        }
        showTab();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        showTab(); // the current sign arrives from the server after init
    }

    private void showTab() {
        RoadSign.Category shown = opened != null ? opened : menu.sign().category;
        tabs.forEach((c, b) -> b.active = c != shown);
        signs.forEach(s -> s.visible = s.sign.category == shown);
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
        graphics.drawString(font, RoadSignItem.name(menu.sign()), 8, NAME_Y, TEXT, false);
    }

    /** Button showing a sign; the current choice has a green frame. */
    private class Swatch extends Button {
        private static final int BACK = 0xFF7E8C98;
        private static final int SELECTED = 0xFF4CAF50;
        private static final int HOVERED = 0xFFFFFFFF;

        private final RoadSign sign;
        private final ResourceLocation texture;

        Swatch(int x, int y, RoadSign sign) {
            super(x, y, CELL - 2, CELL - 2, RoadSignItem.name(sign),
                    b -> WideButton.click(sign.ordinal(), i -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, i)), DEFAULT_NARRATION);
            this.sign = sign;
            this.texture = new ResourceLocation(AvoraRoads.MODID, "textures/block/sign/" + sign.getSerializedName() + ".png");
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float a) {
            int x = getX();
            int y = getY();
            graphics.fill(x, y, x + width, y + height, menu.sign() == sign ? SELECTED : isHoveredOrFocused() ? HOVERED : BACK);
            graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, BACK);
            graphics.blit(texture, x + 1, y + 1, width - 2, height - 2, 0, 0, 1, 1, 1, 1);
        }
    }
}
