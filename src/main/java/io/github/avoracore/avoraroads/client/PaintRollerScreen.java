// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import io.github.avoracore.avoraroads.WideButton;
import io.github.avoracore.avoraroads.AvoraRoads;
import io.github.avoracore.avoraroads.marking.Marking;
import io.github.avoracore.avoraroads.marking.PaintRollerMenu;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** One tab per category, a pattern grid with previews in the chosen colour, colour buttons below. */
public class PaintRollerScreen extends AbstractContainerScreen<PaintRollerMenu> {
    private static final int PANEL = 0xFFC6C6C6;
    private static final int TEXT = 0xFF404040;
    private static final int COLUMNS = 10;
    private static final int CELL = 22;
    private static final int TABS_Y = 16;
    private static final int TOP = 36;
    private static final int ROWS = 5;
    private static final int COLOR_Y = TOP + ROWS * CELL + 4;

    private final List<Swatch> patterns = new ArrayList<>();
    private final Map<Marking.Category, Button> tabs = new EnumMap<>(Marking.Category.class);
    /** Tab the player opened; until then the tab of the current pattern. */
    private Marking.@Nullable Category opened;

    public PaintRollerScreen(PaintRollerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 16 + COLUMNS * CELL;
        imageHeight = COLOR_Y + CELL + 6;
    }

    @Override
    protected void init() {
        super.init();
        patterns.clear();
        int tabWidth = COLUMNS * CELL / Marking.Category.values().length;
        for (Marking.Category c : Marking.Category.values()) {
            tabs.put(c, addRenderableWidget(Button.builder(Component.translatable("marking.avoraroads.category." + c.id), b -> {
                opened = c;
                showTab();
            }).bounds(leftPos + 8 + c.ordinal() * tabWidth, topPos + TABS_Y, tabWidth - 2, 16).build()));
        }
        int[] used = new int[Marking.Category.values().length];
        for (Marking.Pattern p : Marking.Pattern.values()) {
            int i = used[p.category.ordinal()]++;
            patterns.add(addRenderableWidget(new Swatch(leftPos + 8 + i % COLUMNS * CELL, topPos + TOP + i / COLUMNS * CELL,
                    Component.translatable("marking.avoraroads.pattern." + p.id), PaintRollerMenu.button(p),
                    p, menu::color, () -> menu.pattern() == p)));
        }
        for (Marking.Color c : Marking.Color.values()) {
            addRenderableWidget(new Swatch(leftPos + 8 + c.ordinal() * CELL, topPos + COLOR_Y,
                    Component.translatable("marking.avoraroads.color." + c.id), PaintRollerMenu.button(c),
                    Marking.Pattern.FULL, () -> c, () -> menu.color() == c));
        }
        showTab();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        showTab(); // the current pattern arrives from the server after init
    }

    private void showTab() {
        Marking.Category shown = opened != null ? opened : menu.pattern().category;
        tabs.forEach((c, b) -> b.active = c != shown);
        patterns.forEach(s -> s.visible = s.pattern.category == shown);
    }

    private static ResourceLocation texture(Marking.Pattern pattern) {
        return new ResourceLocation(AvoraRoads.MODID, "textures/block/marking/" + pattern.id + "_white.png");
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
        graphics.drawString(font, Component.translatable("marking.avoraroads.pattern." + menu.pattern().id),
                16 + Marking.Color.values().length * CELL, COLOR_Y + 6, TEXT, false);
    }

    /** Button showing a marking on asphalt; the current choice has a green frame. */
    private class Swatch extends Button {
        private static final int ASPHALT = 0xFF38383A;
        private static final int SELECTED = 0xFF4CAF50;
        private static final int HOVERED = 0xFFFFFFFF;

        private final Marking.Pattern pattern;
        private final Supplier<Marking.Color> color;
        private final BooleanSupplier selected;

        Swatch(int x, int y, Component name, int id, Marking.Pattern pattern, Supplier<Marking.Color> color, BooleanSupplier selected) {
            super(x, y, CELL - 2, CELL - 2, name, b -> WideButton.click(id, i -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, i)), DEFAULT_NARRATION);
            this.pattern = pattern;
            this.color = color;
            this.selected = selected;
            setTooltip(Tooltip.create(name));
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float a) {
            int x = getX();
            int y = getY();
            graphics.fill(x, y, x + width, y + height, selected.getAsBoolean() ? SELECTED : isHoveredOrFocused() ? HOVERED : ASPHALT);
            graphics.fill(x + 2, y + 2, x + width - 2, y + height - 2, ASPHALT);
            int c = color.get().argb;
            graphics.setColor((c >> 16 & 0xFF) / 255F, (c >> 8 & 0xFF) / 255F, (c & 0xFF) / 255F, 1);
            graphics.blit(texture(pattern), x + 2, y + 2, width - 4, height - 4, 0, 0, 1, 1, 1, 1);
            graphics.setColor(1, 1, 1, 1);
        }
    }
}
