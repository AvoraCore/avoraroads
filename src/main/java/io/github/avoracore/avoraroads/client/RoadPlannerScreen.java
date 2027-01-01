// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import com.mojang.logging.LogUtils;
import io.github.avoracore.avoraroads.ModRegistry;
import io.github.avoracore.avoraroads.block.CurbBlock;
import io.github.avoracore.avoraroads.block.SidewalkBlock;
import io.github.avoracore.avoraroads.block.Surface;
import io.github.avoracore.avoraroads.marking.Marking;
import io.github.avoracore.avoraroads.planner.RoadPiece;
import io.github.avoracore.avoraroads.planner.RoadPlan;
import io.github.avoracore.avoraroads.planner.RoadPreset;
import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Editor for the road planner: presets on the left, settings in tabs on the right, a live top view of the road
 * and the actions below. The middle stays free, so every change shows in the world at once.
 */
public class RoadPlannerScreen extends Screen {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final int PANEL = 0xF2141519;
    private static final int CARD = 0xFF1F2127;
    private static final int CARD_HOT = 0xFF2C2F38;
    private static final int EDGE = 0xFF343842;
    private static final int TEXT = 0xFFECEEF1;
    private static final int DIM = 0xFF8D94A1;
    private static final int ACCENT = 0xFFFFC53D;
    private static final int ON_ACCENT = 0xFF1B1608;
    private static final int DANGER = 0xFFE5484D;
    /** Grass textures are grey; the game tints them. */
    private static final int GRASS = 0xFF7DB85A;

    private static final int RIGHT = 144;
    private static final int PAD = 8;
    private static final int HEADER = 24;
    private static final int TILE = 18;
    private static final int TILES = 7;
    private static final int PIECE = 34;
    private static final int PRESET = 30;
    private static final int FOOT = 62;
    private static final int STRIP = 45;

    /** Junctions, curves and ends have a category of their own: they make no sense along a whole road. */
    private static final List<Marking.Pattern> LINES = Arrays.stream(Marking.Pattern.values()).filter(p -> p.category == Marking.Category.LINES).toList();
    private static final Integer[] DASHES = {0, 3, 4, 6};

    private enum Tab { ROAD, LINES, EDGE, DECO, GROUND, PIECES }

    /** Which of the three lines the lines tab edits. */
    private enum Line { CENTER, LANE, EDGE }

    // Kept while the game runs: the menu reopens where it was left.
    private static Tab tab = Tab.ROAD;
    private static Line line = Line.CENTER;
    private static boolean mapOpen;
    private static RoadPiece.Kind lastPiece = RoadPiece.Kind.ROUNDABOUT;
    /** Own presets instead of the German road types. */
    private static boolean own;

    private @Nullable RoadMap map;
    /** Map without the panels beside it. */
    private boolean wide;
    private @Nullable EditBox length;

    private final Map<String, RoadPreset> presets = new LinkedHashMap<>();
    private RoadPreset preset = RoadPlannerClient.preset;
    private @Nullable EditBox name;
    private Component status = Component.empty();
    /** Preset whose deletion waits for the second click. */
    private String confirmDelete = "";
    private int scroll;
    private int lineScroll;
    private int left;

    public RoadPlannerScreen() {
        super(text("title"));
    }

    /** Hotbar, chat and crosshair would only cover the editor. */
    static void hideHud(RenderGuiEvent.Pre event) {
        if (net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof RoadPlannerScreen) {
            event.setCanceled(true);
        }
    }

    // ---------------------------------------------------------------- layout

    @Override
    protected void init() {
        if (mapOpen && map == null) {
            map = new RoadMap(minecraft.player);
        }
        left = wide ? 0 : width < 400 ? 92 : 124;
        if (!wide) {
            presetPanel();
            tabs();
            switch (tab) {
                case ROAD -> roadTab();
                case LINES -> linesTab();
                case EDGE -> edgeTab();
                case DECO -> decoTab();
                case GROUND -> groundTab();
                case PIECES -> piecesTab();
            }
        }
        views();
        actions();
    }

    /** Switch between world and map, above the middle. */
    private void views() {
        int w = Math.min(46, (right() - left - 2 * PAD - 18) / 2);
        int x = (left + right()) / 2 - w - (mapOpen ? 9 : 0);
        for (boolean toMap : new boolean[] {false, true}) {
            add(x + (toMap ? w : 0), 4, w, 15, text(toMap ? "view_map" : "view_world"), () -> mapOpen == toMap, () -> {
                mapOpen = toMap;
                wide &= toMap;
                rebuildWidgets();
            }, RoadPlannerScreen.this::segment);
        }
        if (mapOpen) {
            add(x + 2 * w + 3, 4, 15, 15, text("wide"), () -> wide, () -> {
                wide = !wide;
                rebuildWidgets();
            }, (g, b, hot, on) -> {
                g.fill(b.getX(), b.getY(), b.getX() + 15, b.getY() + 15, on ? ACCENT : hot ? CARD_HOT : CARD);
                int c = on ? ON_ACCENT : TEXT;
                g.outline(b.getX() + 3, b.getY() + 4, 9, 7, c);
                g.fill(b.getX() + 5, b.getY() + 6, b.getX() + 10, b.getY() + 9, c);
            }).setTooltip(Tooltip.create(text("wide")));
        }
    }

    private int visiblePresets() {
        return Math.max(1, (height - listTop() - FOOT) / PRESET);
    }

    private static int listTop() {
        return HEADER + 24;
    }

    private void presetPanel() {
        presets.clear();
        if (own) {
            for (String n : RoadPresets.names()) {
                try {
                    presets.put(n, RoadPresets.load(n));
                } catch (IOException e) {
                    LOGGER.error("Cannot load road preset {}", n, e);
                }
            }
        } else {
            presets.putAll(RoadPreset.catalog());
        }
        int tabWidth = (left - 2 * PAD) / 2;
        for (boolean mine : new boolean[] {false, true}) {
            add(PAD + (mine ? tabWidth : 0), HEADER + 5, tabWidth, 14, text(mine ? "own" : "german"), () -> own == mine, () -> {
                own = mine;
                scroll = 0;
                rebuildWidgets();
            }, this::segment);
        }
        int shown = visiblePresets();
        scroll = Mth.clamp(scroll, 0, Math.max(0, presets.size() - shown));
        int y = listTop();
        for (Map.Entry<String, RoadPreset> e : presets.entrySet().stream().skip(scroll).limit(shown).toList()) {
            String n = e.getKey();
            String shownName = own ? n : Component.translatable(n).getString();
            add(PAD, y, left - 2 * PAD, PRESET - 4, Component.literal(shownName), () -> n.equals(own ? RoadPlannerClient.presetName : RoadPlannerClient.roadType), () -> load(n), (g, b, hot, on) -> {
                card(g, b, hot, on);
                label(g, shownName, b.getX() + 6, b.getY() + 4, b.getWidth() - 10, on ? ACCENT : TEXT);
                topView(g, e.getValue(), b.getX() + 6, b.getY() + 15, b.getWidth() - 12, 6);
            });
            y += PRESET;
        }

        int w = left - 2 * PAD;
        int foot = height - FOOT;
        name = new EditBox(font, PAD + 5, foot + 7, w - 10, 10, name, text("name"));
        name.setBordered(false);
        name.setTextShadow(false);
        name.setMaxLength(RoadPresets.MAX_NAME);
        name.setHint(text("name"));
        if (name.getValue().isEmpty()) {
            name.setValue(RoadPlannerClient.presetName);
        }
        addRenderableWidget(name);
        name.moveCursorToStart(false);
        boolean chosen = own && presets.containsKey(RoadPlannerClient.presetName);
        boolean sure = chosen && confirmDelete.equals(RoadPlannerClient.presetName);
        int half = (w - 4) * 57 / 100; // "Speichern" is the longer word
        flat("save", PAD, foot + 22, half, 15, TEXT, () -> file(() -> {
            RoadPresets.save(name.getValue().strip(), preset);
            RoadPlannerClient.presetName = name.getValue().strip();
            RoadPlannerClient.roadType = "";
            own = true;
        }, "saved"));
        flat(sure ? "delete_sure" : "delete", PAD + half + 4, foot + 22, w - half - 4, 15, DANGER, () -> {
            if (!sure) {
                confirmDelete = RoadPlannerClient.presetName;
                rebuildWidgets();
                return;
            }
            name.setValue(RoadPlannerClient.presetName); // whatever was typed there does not matter here
            file(() -> {
                RoadPresets.delete(RoadPlannerClient.presetName);
                RoadPlannerClient.presetName = "";
            }, "deleted");
        }).active = chosen;
        flat("rename", PAD, foot + 41, w, 15, TEXT, () -> file(() -> {
            RoadPresets.rename(RoadPlannerClient.presetName, name.getValue().strip());
            RoadPlannerClient.presetName = name.getValue().strip();
        }, "renamed")).active = chosen;
    }

    private void tabs() {
        int w = RIGHT / Tab.values().length;
        for (Tab t : Tab.values()) {
            ItemStack icon = new ItemStack(switch (t) {
                case ROAD -> ModRegistry.SURFACES.get(Surface.ASPHALT).get();
                case LINES -> ModRegistry.PAINT_ROLLER.get();
                case EDGE -> ModRegistry.CURBS.get(CurbBlock.Type.CONCRETE).get();
                case DECO -> ModRegistry.STREET_LAMP.get();
                case GROUND -> Blocks.GRASS_BLOCK;
                case PIECES -> ModRegistry.ROAD_PLANNER.get();
            });
            add(right() + 2 + t.ordinal() * w, 0, w, HEADER, text("tab." + t.name().toLowerCase(java.util.Locale.ROOT)), () -> tab == t, () -> {
                tab = t;
                rebuildWidgets();
            }, (g, b, hot, on) -> {
                if (hot || on) {
                    g.fill(b.getX(), 0, b.getX() + b.getWidth(), HEADER, on ? CARD_HOT : CARD);
                }
                g.item(icon, b.getX() + (b.getWidth() - 16) / 2, 4);
                if (on) {
                    g.fill(b.getX() + 4, HEADER - 2, b.getX() + b.getWidth() - 4, HEADER, ACCENT);
                }
            });
        }
    }

    private int right() {
        return wide ? width : width - RIGHT;
    }

    /** First row below the title of a tab. */
    private static int body() {
        return HEADER + 20;
    }

    private void roadTab() {
        int y = body();
        for (Surface s : Surface.values()) {
            tile(s.ordinal(), y, Component.translatable("block.avoraroads." + s.id), () -> preset.surface == s, () -> preset.surface = s,
                    (g, x, top) -> texture(g, s.topTexture(), x, top, 14, 14, tint(s)));
        }
        y += rows(Surface.values().length) * TILE + 8;
        slider("lanes", "", y, 1, RoadPreset.MAX_LANES, preset.lanes, v -> preset.lanes = v);
        slider("lane_width", " m", y + 22, Math.min(RoadPreset.CAR_LANE, preset.laneWidth), RoadPreset.MAX_LANE_WIDTH, preset.laneWidth, v -> preset.laneWidth = v);
        slider("hard_shoulder", " m", y + 44, 0, RoadPreset.MAX_HARD_SHOULDER, preset.hardShoulder, v -> preset.hardShoulder = v);
        slider("curve_smooth", "", y + 66, 0, RoadPreset.MAX_SMOOTH, preset.curveSmooth, v -> preset.curveSmooth = v);
        segments(roundingTop() + 11, RoadPreset.Rounding.values(), r -> text("rounding." + r.getSerializedName()), () -> preset.rounding, r -> preset.rounding = r);
    }

    private static int roundingTop() {
        return body() + rows(Surface.values().length) * TILE + 98;
    }

    private void linesTab() {
        int y = body();
        segments(y, Line.values(), l -> text("line." + l.name().toLowerCase(java.util.Locale.ROOT)), () -> line, l -> line = l);
        y += 19;
        int shown = lineRows();
        lineScroll = Mth.clamp(lineScroll, 0, rows(LINES.size() + 1) - shown);
        // Index 0 is "no line", the patterns follow.
        for (int i = lineScroll * TILES; i < Math.min(LINES.size() + 1, (lineScroll + shown) * TILES); i++) {
            int place = i - lineScroll * TILES;
            if (i == 0) {
                tile(place, y, text("none"), () -> lineSettings().isEmpty(), () -> setLine(Optional.empty()), RoadPlannerScreen::cross);
                continue;
            }
            Marking.Pattern p = LINES.get(i - 1);
            tile(place, y, Component.translatable("marking.avoraroads.pattern." + p.id), () -> lineSettings().filter(s -> s.pattern() == p).isPresent(),
                    () -> setLine(Optional.of(new Marking.RollerSettings(p, lineColor()))), (g, x, top) -> {
                        g.fill(x, top, x + 14, top + 14, 0xFF38383A);
                        marking(g, p, x, top, 14, lineColor().argb, false);
                    });
        }
        y += shown * TILE + 2;
        int w = (RIGHT - 2 * PAD - 8) / Marking.Color.values().length;
        for (Marking.Color c : Marking.Color.values()) {
            add(right() + PAD + c.ordinal() * (w + 4), y, w, 10, Component.translatable("marking.avoraroads.color." + c.id), () -> lineColor() == c, () -> {
                setLine(lineSettings().map(s -> new Marking.RollerSettings(s.pattern(), c)));
                RoadPlannerClient.changed();
            }, (g, b, hot, on) -> {
                box(g, b.getX(), b.getY(), b.getWidth(), b.getHeight(), on ? TEXT : hot ? DIM : EDGE);
                g.fill(b.getX() + 2, b.getY() + 2, b.getX() + b.getWidth() - 2, b.getY() + b.getHeight() - 2, 0xFF000000 | c.argb);
            });
        }
        // Stroke and gap of the German rules; the edge line has none.
        segments(dashTop(), DASHES, d -> d == 0 ? text("dash_none") : Component.literal(d + " / " + 2 * d + " m"), () -> preset.dash, d -> preset.dash = d);
    }

    /** Rows of line patterns that fit above colours and dashes. */
    private int lineRows() {
        return Mth.clamp((height - body() - 19 - 62) / TILE, 1, rows(LINES.size() + 1));
    }

    private int dashTop() {
        return body() + 19 + lineRows() * TILE + 30;
    }

    private Optional<Marking.RollerSettings> lineSettings() {
        return switch (line) {
            case CENTER -> preset.centerLine;
            case LANE -> preset.laneLine;
            case EDGE -> preset.edgeLine;
        };
    }

    private void setLine(Optional<Marking.RollerSettings> value) {
        switch (line) {
            case CENTER -> preset.centerLine = value;
            case LANE -> preset.laneLine = value;
            case EDGE -> preset.edgeLine = value;
        }
    }

    private Marking.Color lineColor() {
        return lineSettings().map(Marking.RollerSettings::color).orElse(Marking.Color.WHITE);
    }

    private void edgeTab() {
        int y = body() + 9;
        tile(0, y, text("none"), () -> preset.curb.isEmpty(), () -> preset.curb = Optional.empty(), RoadPlannerScreen::cross);
        for (CurbBlock.Type t : CurbBlock.Type.values()) {
            tile(t.ordinal() + 1, y, ModRegistry.CURBS.get(t).get().getName(), () -> preset.curb.filter(c -> c == t).isPresent(),
                    () -> preset.curb = Optional.of(t), (g, x, top) -> texture(g, t.texture, x, top, 14, 14, -1));
        }
        y += TILE + 11;
        for (SidewalkBlock.Type t : SidewalkBlock.Type.values()) {
            tile(t.ordinal(), y, ModRegistry.SIDEWALKS.get(t).get().getName(), () -> preset.sidewalk == t, () -> preset.sidewalk = t,
                    (g, x, top) -> texture(g, t.texture, x, top, 14, 14, -1));
        }
        slider("cycle_path", " m", y + TILE + 24, 0, RoadPreset.MAX_CYCLE_PATH, preset.cyclePath, v -> preset.cyclePath = v);
        slider("median", " m", y + TILE + 46, 0, RoadPreset.MAX_MEDIAN, preset.median, v -> preset.median = v);
        segments(y + TILE + 69, new Boolean[] {false, true}, r -> text(r ? "median_rail" : "median_plain"), () -> preset.medianRail, r -> preset.medianRail = r);
        slider("sidewalk_width", " m", y + TILE + 2, 0, RoadPreset.MAX_SIDEWALK, preset.sidewalkWidth, v -> preset.sidewalkWidth = v);
    }

    private void decoTab() {
        int y = body();
        tile(0, y, text("none"), () -> preset.deco.isEmpty(), () -> preset.deco = Optional.empty(), RoadPlannerScreen::cross);
        for (int i = 0; i < ModRegistry.DECO.size(); i++) {
            var block = ModRegistry.DECO.get(i).get();
            ItemStack icon = new ItemStack(block);
            tile(i + 1, y, block.getName(), () -> preset.deco.filter(d -> d == block).isPresent(), () -> preset.deco = Optional.of(block),
                    (g, x, top) -> icon(g, icon, x, top, 14));
        }
        y += rows(ModRegistry.DECO.size() + 1) * TILE + 2;
        segments(y, RoadPreset.DecoSide.values(), s -> text("side." + s.getSerializedName()), () -> preset.decoSide, s -> preset.decoSide = s);
        slider("deco_spacing", " m", y + 32, RoadPreset.MIN_SPACING, RoadPreset.MAX_SPACING, preset.decoSpacing, v -> preset.decoSpacing = v);
        slider("mast_height", "", y + 54, 0, RoadPreset.MAX_MAST, preset.mastHeight, v -> preset.mastHeight = v);
    }

    private void groundTab() {
        slider("fill", "", body(), 0, RoadPreset.MAX_FILL, preset.fill, v -> preset.fill = v);
        slider("max_grade", " %", body() + 48, 0, RoadPreset.MAX_GRADE, preset.maxGrade, v -> preset.maxGrade = v);
        slider("slope_smooth", "", body() + 72, 0, RoadPreset.MAX_SMOOTH, preset.slopeSmooth, v -> preset.slopeSmooth = v);
        segments(body() + 110, new Boolean[] {true, false}, b -> text(b ? "full_blocks_on" : "full_blocks_off"), () -> preset.fullBlocks, b -> preset.fullBlocks = b);
        slider("clear_above", "", body() + 24, 0, RoadPreset.MAX_CLEAR, preset.clear, v -> preset.clear = v);
    }

    /** Ready-made parts with the current cross-section. A click leads back into the world, where the part follows the crosshair. */
    private void piecesTab() {
        int y = body();
        RoadPiece.Kind[] kinds = RoadPiece.Kind.values();
        for (RoadPiece.Kind k : kinds) {
            Thumbnail picture = Thumbnail.of(k);
            Button b = add(right() + PAD + k.ordinal() % 3 * 43, y + k.ordinal() / 3 * PIECE, 42, PIECE - 1, text("piece." + k.getSerializedName()), () -> lastPiece == k, () -> {
                lastPiece = k;
                RoadPlannerClient.choose(k);
                onClose();
            }, (g, t, hot, on) -> {
                card(g, t, hot, on);
                picture.draw(g, t.getX() + t.getWidth() / 2, t.getY() + t.getHeight() / 2);
            });
            b.setTooltip(Tooltip.create(text("piece." + k.getSerializedName())));
        }
        y += Mth.positiveCeilDiv(kinds.length, 3) * PIECE + 16;
        slider("piece_size", " m", y, lastPiece.min, lastPiece.max, RoadPlannerClient.pieceSize(lastPiece), v -> RoadPlannerClient.pieceSize(lastPiece, v));
    }

    /** A part from above, drawn from its real blocks. Runs of one colour are x, y, length, colour. */
    private record Thumbnail(List<int[]> runs) {
        private static final int WIDTH = 36;
        private static final int HEIGHT = PIECE - 7;

        static Thumbnail of(RoadPiece.Kind kind) {
            RoadPlan plan = RoadPlannerClient.planOf(new RoadPiece(kind, Vec3.ZERO, Direction.NORTH, RoadPlannerClient.pieceSize(kind)), false);
            Map<Long, RoadPlan.Column> at = new java.util.HashMap<>();
            plan.columns().stream().filter(c -> c.part != RoadPlan.Part.SHOULDER).forEach(c -> at.put(ChunkPos.pack(c.x, c.z), c));
            java.util.IntSummaryStatistics x = plan.columns().stream().mapToInt(c -> c.x).summaryStatistics();
            java.util.IntSummaryStatistics z = plan.columns().stream().mapToInt(c -> c.z).summaryStatistics();
            double scale = Math.max((x.getMax() - x.getMin() + 1) / (double) WIDTH, (z.getMax() - z.getMin() + 1) / (double) HEIGHT);
            List<int[]> runs = new java.util.ArrayList<>();
            for (int py = 0; py < HEIGHT; py++) {
                int[] run = null;
                for (int px = 0; px < WIDTH; px++) {
                    RoadPlan.Column c = at.get(ChunkPos.pack(Mth.floor((x.getMin() + x.getMax() + 1) / 2.0 + (px + 0.5 - WIDTH / 2.0) * scale),
                            Mth.floor((z.getMin() + z.getMax() + 1) / 2.0 + (py + 0.5 - HEIGHT / 2.0) * scale)));
                    int color = c == null ? 0 : 0xFF000000 | RoadPlannerClient.color(c);
                    if (run == null || run[3] != color) {
                        run = new int[] {px - WIDTH / 2, py - HEIGHT / 2, 0, color};
                        if (color != 0) {
                            runs.add(run);
                        }
                    }
                    run[2]++;
                }
            }
            return new Thumbnail(runs);
        }

        void draw(GuiGraphicsExtractor g, int x, int y) {
            for (int[] r : runs) {
                g.fill(x + r[0], y + r[1], x + r[0] + r[2], y + r[1] + 1, r[3]);
            }
        }
    }

    private int middleWidth() {
        return Math.min(240, right() - left - 2 * PAD);
    }

    private int middleLeft() {
        return (left + right() - middleWidth()) / 2;
    }

    private int cardTop() {
        return mapOpen ? height - 66 : height - 48 - STRIP - 18;
    }

    /** Length of the whole road or of the section before the selected point. */
    private void lengthField(int x, int y, int w) {
        length = new EditBox(font, x + w - 64, y + 4, 26, 10, text("length"));
        length.setBordered(false);
        length.setTextShadow(false);
        length.setMaxLength(4);
        length.setValue(Long.toString(Math.round(RoadPlannerClient.length())));
        addRenderableWidget(length);
        flat("apply", x + w - 26, y, 26, 15, ACCENT, this::applyLength).active = RoadPlannerClient.canBuild();
    }

    private void applyLength() {
        // Digits only: everything else counts as a typing mistake.
        if (length == null || !length.getValue().strip().matches("[1-9][0-9]{0,3}")) {
            status = text("bad_length");
            return;
        }
        RoadPlannerClient.setLength(Integer.parseInt(length.getValue().strip()));
        status = Component.empty();
        rebuildWidgets();
    }

    private void actions() {
        int x = middleLeft();
        int w = middleWidth();
        length = null;
        if (mapOpen) {
            lengthField(x + 4, height - 62, w - 8);
        }
        int y = height - 44;
        Button build = add(x + 4, y, w - 8, 18, text("build"), () -> false, () -> {
            RoadPlannerClient.build();
            onClose();
        }, (g, b, hot, on) -> {
            box(g, b.getX(), b.getY(), b.getWidth(), b.getHeight(), !b.active ? CARD : hot ? 0xFFFFD877 : ACCENT);
            center(g, b.getMessage(), b, b.active ? ON_ACCENT : DIM);
        });
        build.active = RoadPlannerClient.canBuild();
        int half = (w - 12) / 2;
        flat("undo", x + 4, y + 21, half, 15, TEXT, () -> {
            RoadPlannerClient.undo();
            onClose(); // the answer of the server appears above the hotbar
        });
        flat("clear", x + 8 + half, y + 21, w - 12 - half, 15, TEXT, () -> {
            RoadPlannerClient.clear();
            rebuildWidgets();
        });
    }

    // ---------------------------------------------------------------- widgets

    private interface Paint {
        void draw(GuiGraphicsExtractor g, Button b, boolean hot, boolean on);
    }

    private interface Icon {
        void draw(GuiGraphicsExtractor g, int x, int y);
    }

    private Button add(int x, int y, int w, int h, Component label, BooleanSupplier on, Runnable press, Paint paint) {
        return addRenderableWidget(new Button(x, y, w, h, label, b -> press.run(), narration -> narration.get()) {
            @Override
            protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
                paint.draw(graphics, this, active && isHoveredOrFocused(), on.getAsBoolean());
            }
        });
    }

    private Button flat(String key, int x, int y, int w, int h, int color, Runnable press) {
        return add(x, y, w, h, text(key), () -> false, press, (g, b, hot, on) -> {
            card(g, b, hot, false);
            center(g, b.getMessage(), b, b.active ? color : 0xFF555B66);
        });
    }

    private void tile(int index, int y, Component label, BooleanSupplier on, Runnable choose, Icon icon) {
        Button b = add(right() + PAD + 1 + index % TILES * TILE, y + index / TILES * TILE, TILE - 1, TILE - 1, label, on, () -> {
            choose.run();
            RoadPlannerClient.changed();
        }, (g, t, hot, chosen) -> {
            box(g, t.getX(), t.getY(), TILE - 1, TILE - 1, chosen ? ACCENT : hot ? DIM : CARD);
            g.fill(t.getX() + 1, t.getY() + 1, t.getX() + TILE - 2, t.getY() + TILE - 2, CARD);
            icon.draw(g, t.getX() + 1, t.getY() + 1);
        });
        b.setTooltip(Tooltip.create(label));
    }

    private static int rows(int tiles) {
        return Mth.positiveCeilDiv(tiles, TILES);
    }

    private void segment(GuiGraphicsExtractor g, Button b, boolean hot, boolean on) {
        g.fill(b.getX(), b.getY(), b.getX() + b.getWidth(), b.getY() + b.getHeight(), on ? ACCENT : hot ? CARD_HOT : CARD);
        center(g, b.getMessage(), b, on ? ON_ACCENT : TEXT);
    }

    private <T> void segments(int y, T[] values, java.util.function.Function<T, Component> label, Supplier<T> current, Consumer<T> set) {
        int columns = values.length > 3 ? 2 : values.length;
        int w = (RIGHT - 2 * PAD) / columns;
        for (int i = 0; i < values.length; i++) {
            T value = values[i];
            add(right() + PAD + i % columns * w, y + i / columns * 14, w, 14, label.apply(value), () -> current.get().equals(value), () -> {
                set.accept(value);
                RoadPlannerClient.changed();
            }, this::segment);
        }
    }

    /** Name on the left, value on the right, a slim track below. */
    private void slider(String key, String unit, int y, int min, int max, int current, IntConsumer set) {
        addRenderableWidget(new AbstractSliderButton(right() + PAD, y, RIGHT - 2 * PAD, 20, text(key), (double) (current - min) / (max - min)) {
            private int shown = current;

            @Override
            protected void updateMessage() {
                setMessage(text(key).copy().append(" " + shown + unit)); // for the narrator
            }

            @Override
            protected void applyValue() {
                int v = min + (int) Math.round(value * (max - min));
                if (v != shown) {
                    shown = v;
                    set.accept(v);
                    RoadPlannerClient.changed();
                }
            }

            @Override
            public void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
                boolean hot = isHoveredOrFocused();
                String number = shown + unit;
                label(g, text(key).getString(), getX(), getY() + 1, width - font.width(number) - 6, hot ? TEXT : DIM);
                g.text(font, number, getX() + width - font.width(number), getY() + 1, TEXT, false);
                int knob = getX() + (int) Math.round((double) (shown - min) / (max - min) * (width - 6));
                g.fill(getX(), getY() + 14, getX() + width, getY() + 16, EDGE);
                g.fill(getX(), getY() + 14, knob + 3, getY() + 16, ACCENT);
                box(g, knob, getY() + 11, 6, 8, hot ? 0xFFFFFFFF : ACCENT);
                handleCursor(g);
            }
        });
    }

    // ---------------------------------------------------------------- drawing

    private static Component text(String key) {
        return Component.translatable("gui.avoraroads.planner." + key);
    }

    /** Filled box with clipped corners. */
    private static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        g.fill(x + 1, y, x + w - 1, y + 1, color);
        g.fill(x, y + 1, x + w, y + h - 1, color);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, color);
    }

    private static void card(GuiGraphicsExtractor g, Button b, boolean hot, boolean on) {
        box(g, b.getX(), b.getY(), b.getWidth(), b.getHeight(), on ? ACCENT : hot ? DIM : EDGE);
        box(g, b.getX() + 1, b.getY() + 1, b.getWidth() - 2, b.getHeight() - 2, hot || on ? CARD_HOT : CARD);
    }

    private void label(GuiGraphicsExtractor g, String s, int x, int y, int max, int color) {
        g.text(font, fit(font, s, max), x, y, color, false);
    }

    private void center(GuiGraphicsExtractor g, Component c, Button b, int color) {
        String s = fit(font, c.getString(), b.getWidth() - 2);
        g.text(font, s, b.getX() + (b.getWidth() - font.width(s) + 1) / 2, b.getY() + (b.getHeight() - 8 + 1) / 2, color, false);
    }

    private static String fit(Font font, String s, int max) {
        return font.width(s) <= max ? s : font.plainSubstrByWidth(s, max - font.width("…")) + "…";
    }

    private static int tint(Surface s) {
        return s == Surface.GRASS ? GRASS : -1;
    }

    private static void texture(GuiGraphicsExtractor g, String id, int x, int y, int w, int h, int color) {
        g.blit(RenderPipelines.GUI_TEXTURED, Identifier.parse(id).withPath(p -> "textures/" + p + ".png"), x, y, 0, 0, w, h, 1, 1, 1, 1, color);
    }

    /** A line as it lies on a road that runs upwards. */
    private static void marking(GuiGraphicsExtractor g, Marking.Pattern p, int x, int y, int size, int color, boolean mirrored) {
        String piece = p.id.startsWith("connecting_") ? Marking.Piece.STRAIGHT.suffix : "";
        g.blit(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath("avoraroads", "textures/block/marking/" + p.id + piece + "_white.png"),
                x, y, mirrored ? 1 : 0, 0, size, size, mirrored ? -1 : 1, 1, 1, 1, color);
    }

    private static void icon(GuiGraphicsExtractor g, ItemStack stack, int x, int y, int size) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(size / 16F, size / 16F);
        g.item(stack, 0, 0);
        g.pose().popMatrix();
    }

    private static void cross(GuiGraphicsExtractor g, int x, int y) {
        for (int i = 0; i < 8; i++) {
            g.fill(x + 3 + i, y + 3 + i, x + 4 + i, y + 4 + i, DIM);
            g.fill(x + 10 - i, y + 3 + i, x + 11 - i, y + 4 + i, DIM);
        }
    }

    /** The road from above with its real textures, centred in the given space. */
    private static void topView(GuiGraphicsExtractor g, RoadPreset p, int x, int y, int w, int h) {
        List<RoadPreset.Strip> section = p.section();
        int beside = p.deco.isPresent() && section.getFirst().part() == RoadPlan.Part.ROAD ? 1 : 0;
        int total = section.size() + 2 * beside;
        int size = Mth.clamp(w / total, 1, 15);
        int start = x + (w - total * size) / 2;
        g.enableScissor(start, y, start + total * size, y + h);
        for (int i = 0; i < total; i++) {
            RoadPreset.Strip strip = i < beside || i >= total - beside ? null : section.get(i - beside);
            int cx = start + i * size;
            for (int row = 0; row * size < h; row++) {
                int cy = y + row * size;
                switch (strip == null ? RoadPlan.Part.SHOULDER : strip.part()) {
                    case ROAD -> texture(g, p.surface.topTexture(), cx, cy, size, size, tint(p.surface));
                    case CURB -> texture(g, p.curb.orElseThrow().texture, cx, cy, size, size, -1);
                    case CYCLE_PATH -> texture(g, Surface.RED_ASPHALT.topTexture(), cx, cy, size, size, -1);
                    case SIDEWALK -> texture(g, p.sidewalk.texture, cx, cy, size, size, 0xFFD8D8D8);
                    case MEDIAN, SHOULDER, PAVING, RIM -> texture(g, Surface.GRASS.topTexture(), cx, cy, size, size, GRASS);
                }
                if (strip != null && strip.line().isPresent() && (!strip.dashed() || p.dashAt(row))) {
                    marking(g, strip.line().get().pattern(), cx, cy, size, strip.line().get().color().argb, strip.mirrored());
                }
            }
            boolean right = i == total - 1;
            if ((i == 0 || right) && size >= 5 && p.deco.isPresent() && p.decoSide != (right ? RoadPreset.DecoSide.LEFT : RoadPreset.DecoSide.RIGHT)) {
                ItemStack icon = new ItemStack((ItemLike) p.deco.get());
                int step = p.decoSpacing * size;
                int first = y + (p.decoSpacing == 1 ? 0 : p.decoSide != RoadPreset.DecoSide.ALTERNATE ? size * 2 : right ? size * 3 : 0);
                for (int cy = first; cy < y + h; cy += step) {
                    icon(g, icon, cx, cy, size);
                }
            }
        }
        g.disableScissor();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        // No blur: the preview in the world has to stay visible.
        if (map != null && mapOpen) {
            map.bounds(left, 0, right() - left, cardTop() - 4);
            g.fill(left, 0, right(), height, 0xFF0C0D10);
            map.draw(g, font, mouseX, mouseY);
        }
        if (!wide) {
            panels(g);
        }
        card(g);
    }

    private void panels(GuiGraphicsExtractor g) {
        g.fill(0, 0, left, height, PANEL);
        g.fill(right(), 0, width, height, PANEL);
        g.fill(left, 0, left + 1, height, EDGE);
        g.fill(right() - 1, 0, right(), height, EDGE);

        // Header: a piece of road with a dashed line.
        g.enableScissor(0, 0, left, HEADER);
        for (int x = 0; x < left; x += 24) {
            texture(g, Surface.DARK_ASPHALT.topTexture(), x, 0, 24, 24, -1);
        }
        g.disableScissor();
        for (int x = 0; x < left; x += 12) {
            g.fill(x, HEADER - 2, Math.min(left, x + 7), HEADER, ACCENT);
        }
        g.text(font, fit(font, title.getString(), left - 2 * PAD), PAD, 7, TEXT, true);

        if (presets.isEmpty()) {
            label(g, text("own_empty").getString(), PAD, listTop() + 4, left - 2 * PAD, DIM);
        }

        // Name field and scroll bar
        box(g, PAD, height - FOOT + 2, left - 2 * PAD, 17, name.isFocused() ? ACCENT : EDGE);
        box(g, PAD + 1, height - FOOT + 3, left - 2 * PAD - 2, 15, 0xFF0C0D10);
        scrollBar(g, left - 5, listTop(), visiblePresets() * PRESET - 4, scroll, visiblePresets(), presets.size());

        g.fill(right(), HEADER, width, HEADER + 1, EDGE);
        label(g, text("tab." + tab.name().toLowerCase(java.util.Locale.ROOT)).getString(), right() + PAD, HEADER + 7, RIGHT - 2 * PAD, TEXT);
        if (tab == Tab.LINES) {
            label(g, text("dash").getString(), right() + PAD, dashTop() - 11, RIGHT - 2 * PAD, DIM);
            scrollBar(g, width - 5, body() + 19, lineRows() * TILE, lineScroll, lineRows(), rows(LINES.size() + 1));
        }
        if (tab == Tab.ROAD) {
            label(g, text("rounding").getString(), right() + PAD, roundingTop(), RIGHT - 2 * PAD, DIM);
        }
        if (tab == Tab.GROUND) {
            label(g, text("full_blocks").getString(), right() + PAD, body() + 99, RIGHT - 2 * PAD, DIM);
        }
        if (tab == Tab.PIECES) {
            label(g, text("piece." + lastPiece.getSerializedName()).getString(), right() + PAD, body() + 4 * PIECE + 4, RIGHT - 2 * PAD, TEXT);
            int y = body() + 4 * PIECE + 42;
            for (net.minecraft.util.FormattedCharSequence s : font.split(text("piece_hint"), RIGHT - 2 * PAD)) {
                g.text(font, s, right() + PAD, y, DIM, false);
                y += 10;
            }
        }
        if (tab == Tab.EDGE) {
            label(g, text("curb").getString(), right() + PAD, body() - 1, RIGHT - 2 * PAD, DIM);
            label(g, text("sidewalk").getString(), right() + PAD, body() + TILE + 11, RIGHT - 2 * PAD, DIM);
        }

    }

    private static void scrollBar(GuiGraphicsExtractor g, int x, int y, int track, int first, int shown, int all) {
        if (all > shown) {
            int bar = Math.max(10, track * shown / all);
            int top = y + (track - bar) * first / (all - shown);
            g.fill(x, y, x + 2, y + track, CARD);
            g.fill(x, top, x + 2, top + bar, DIM);
        }
    }

    private void card(GuiGraphicsExtractor g) {
        int x = middleLeft();
        int w = middleWidth();
        int y = cardTop();
        box(g, x, y, w, height - 4 - y, EDGE);
        box(g, x + 1, y + 1, w - 2, height - 6 - y, PANEL);
        boolean message = !status.getString().isEmpty();
        String info = message ? status.getString() : RoadPlannerClient.info().getString();
        String fitted = fit(font, info, w - 8);
        if (!mapOpen) {
            topView(g, preset, x + 4, y + 4, w - 8, STRIP);
            g.text(font, fitted, x + (w - font.width(fitted)) / 2, y + STRIP + 8, message ? ACCENT : DIM, false);
            return;
        }
        int selected = RoadPlannerClient.selected;
        String what = selected > 0 ? Component.translatable("gui.avoraroads.planner.section", selected).getString() : text("total").getString();
        label(g, what, x + 4, y + 8, w - 78, TEXT);
        box(g, x + w - 72, y + 4, 42, 15, length != null && length.isFocused() ? ACCENT : EDGE);
        box(g, x + w - 71, y + 5, 40, 13, 0xFF0C0D10);
        g.text(font, "m", x + w - 39, y + 8, DIM, false);
        // How it works, until the first road is there; then what is going on.
        String hint = message || RoadPlannerClient.canBuild() ? info : text("map_hint").getString();
        List<net.minecraft.util.FormattedCharSequence> lines = font.split(Component.literal(hint), Math.min(220, right() - left - 20));
        int hintWidth = lines.stream().mapToInt(font::width).max().orElse(0);
        int hx = (left + right() - hintWidth) / 2;
        g.fill(hx - 4, 23, hx + hintWidth + 4, 27 + lines.size() * 10, 0xD0141519);
        for (int i = 0; i < lines.size(); i++) {
            g.text(font, lines.get(i), hx, 26 + i * 10, message ? ACCENT : TEXT, false);
        }
    }

    // ---------------------------------------------------------------- input and files

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (map != null && mapOpen && map.contains(x, y)) {
            map.zoom(x, y, scrollY);
            return true;
        }
        if (tab == Tab.LINES && x >= right() && scrollY != 0) {
            lineScroll -= (int) Math.signum(scrollY);
            rebuildWidgets();
            return true;
        }
        if (x < left && scrollY != 0) {
            scroll -= (int) Math.signum(scrollY);
            rebuildWidgets();
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (map == null || !mapOpen || !map.contains(event.x(), event.y())) {
            return false;
        }
        clearFocus();
        status = Component.empty();
        map.press(event.x(), event.y(), event.button());
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return map != null && map.drag(event.x(), event.y(), dx, dy) || super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (map != null && map.dragging()) {
            Component message = map.release();
            if (message != null) {
                status = message;
            }
            rebuildWidgets(); // length field and build button follow the road
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (length != null && length.isFocused() && event.isConfirmation()) {
            applyLength();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void tick() {
        if (map != null && mapOpen) {
            map.tick();
        }
    }

    @Override
    public void removed() {
        if (map != null) {
            map.close();
            map = null;
        }
    }

    private void load(String n) {
        preset = presets.get(n).copy();
        RoadPlannerClient.preset = preset;
        RoadPlannerClient.presetName = own ? n : "";
        RoadPlannerClient.roadType = own ? "" : n;
        RoadPlannerClient.changed();
        if (name != null) {
            name.setValue(own ? n : Component.translatable(n).getString());
        }
        status = Component.empty();
        confirmDelete = "";
        rebuildWidgets(); // all sliders show the new values
    }

    private interface FileAction {
        void run() throws IOException;
    }

    private void file(FileAction action, String done) {
        confirmDelete = "";
        String wanted = name.getValue().strip();
        if (!RoadPresets.validName(wanted)) {
            status = text("bad_name");
            return;
        }
        // Only the chosen preset may be overwritten, never another one by accident.
        if (!wanted.equalsIgnoreCase(RoadPlannerClient.presetName) && RoadPresets.names().stream().anyMatch(wanted::equalsIgnoreCase)) {
            status = text("name_taken");
            return;
        }
        try {
            action.run();
            status = text(done);
            int index = RoadPresets.names().indexOf(RoadPlannerClient.presetName);
            if (index >= 0 && (index < scroll || index >= scroll + visiblePresets())) {
                scroll = index;
            }
        } catch (IOException e) {
            LOGGER.error("Road preset not {}", done, e);
            status = text("file_failed");
        }
        rebuildWidgets();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
