// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.avoracore.avoraroads.AvoraRoads;
import io.github.avoracore.avoraroads.planner.RoadHeights;
import io.github.avoracore.avoraroads.planner.RoadPlan;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Map of the loaded chunks, seen from above with north up, on which roads are drawn. */
final class RoadMap implements AutoCloseable {
    private static final Identifier GROUND = Identifier.fromNamespaceAndPath(AvoraRoads.MODID, "road_map_ground");
    private static final Identifier ROAD = Identifier.fromNamespaceAndPath(AvoraRoads.MODID, "road_map_road");
    private static final int MAX_RADIUS = 32;
    private static final int CHUNKS_PER_TICK = 24;
    private static final int UPLOAD_TICKS = 4;
    private static final double MIN_ZOOM = 0.2;
    private static final double MAX_ZOOM = 12;
    /** Mouse distance in GUI pixels that still hits a point. */
    private static final double HIT = 6;
    /** Freehand lines are reduced to points that stay this close to them, in blocks. */
    private static final double SMOOTH = 2.5;
    private static final int ACCENT = 0xFFFFC53D;
    private static final int LABEL = 0xE0141519;

    private final Minecraft minecraft = Minecraft.getInstance();
    private final ClientLevel level = minecraft.level;
    private final int size;
    private final int minX;
    private final int minZ;
    private final List<ChunkPos> chunks = new ArrayList<>();
    private final DynamicTexture ground;
    private final DynamicTexture road;
    private int nextChunk;
    private int ticks;
    private @Nullable RoadPlan drawn;

    private double centerX;
    private double centerZ;
    /** GUI pixels per block. */
    private double zoom = 1;
    private int x;
    private int y;
    private int w;
    private int h;

    private enum Drag { NONE, PAN, POINT, STROKE }

    private Drag drag = Drag.NONE;
    private final List<Vec3> stroke = new ArrayList<>();
    /** The grabbed point was selected before: a plain click lets go of it. */
    private boolean deselect;

    RoadMap(LocalPlayer player) {
        int radius = Math.min(MAX_RADIUS, minecraft.options.getEffectiveRenderDistance()) + 1;
        ChunkPos at = player.chunkPosition();
        size = (2 * radius + 1) * 16;
        minX = (at.x() - radius) * 16;
        minZ = (at.z() - radius) * 16;
        for (int cx = at.x() - radius; cx <= at.x() + radius; cx++) {
            for (int cz = at.z() - radius; cz <= at.z() + radius; cz++) {
                chunks.add(new ChunkPos(cx, cz));
            }
        }
        chunks.sort(Comparator.comparingInt(c -> Math.max(Math.abs(c.x() - at.x()), Math.abs(c.z() - at.z()))));
        centerX = player.getX();
        centerZ = player.getZ();
        ground = new DynamicTexture(() -> "road map ground", size, size, true);
        road = new DynamicTexture(() -> "road map road", size, size, true);
        // A new texture shows whatever was in the graphics memory until something is uploaded.
        ground.upload();
        road.upload();
        minecraft.getTextureManager().register(GROUND, ground);
        minecraft.getTextureManager().register(ROAD, road);
    }

    @Override
    public void close() {
        minecraft.getTextureManager().release(GROUND);
        minecraft.getTextureManager().release(ROAD);
    }

    void bounds(int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    boolean contains(double mx, double my) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ---------------------------------------------------------------- map image

    /** Reads the chunks in turns, nearest first, so finished roads and new chunks appear while the map is open. */
    void tick() {
        for (int i = 0; i < CHUNKS_PER_TICK; i++) {
            scan(chunks.get(nextChunk));
            nextChunk = (nextChunk + 1) % chunks.size();
        }
        if (++ticks % UPLOAD_TICKS == 0) {
            ground.upload();
        }
    }

    private void scan(ChunkPos chunk) {
        if (!RoadHeights.loaded(level, chunk.x(), chunk.z())) {
            return;
        }
        NativeImage image = ground.getPixels();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int bx = chunk.getMinBlockX(); bx <= chunk.getMaxBlockX(); bx++) {
            for (int bz = chunk.getMinBlockZ(); bz <= chunk.getMaxBlockZ(); bz++) {
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz) - 1;
                MapColor color = MapColor.NONE;
                for (int by = top; color == MapColor.NONE && by >= level.getMinY() && by > top - 8; by--) {
                    pos.set(bx, by, bz);
                    color = level.getBlockState(pos).getMapColor(level, pos);
                }
                // Slopes look lighter from one side, like on a vanilla map.
                int north = RoadHeights.loaded(level, chunk.x(), bz - 1 >> 4) ? level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz - 1) - 1 : top;
                MapColor.Brightness light = top > north ? MapColor.Brightness.HIGH : top < north ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
                image.setPixel(bx - minX, bz - minZ, color.calculateARGBColor(light));
            }
        }
    }

    private void drawRoad() {
        RoadPlan plan = RoadPlannerClient.plan();
        if (plan == drawn) {
            return;
        }
        drawn = plan;
        NativeImage image = road.getPixels();
        image.fillRect(0, 0, size, size, 0);
        if (plan != null) {
            for (RoadPlan.Column c : plan.columns()) {
                int px = c.x - minX;
                int pz = c.z - minZ;
                if ((c.part != RoadPlan.Part.SHOULDER || c.deco != null) && px >= 0 && pz >= 0 && px < size && pz < size) {
                    image.setPixel(px, pz, 0xFF000000 | RoadPlannerClient.color(c));
                }
            }
        }
        road.upload();
    }

    // ---------------------------------------------------------------- drawing

    private double screenX(double worldX) {
        return x + w / 2.0 + (worldX - centerX) * zoom;
    }

    private double screenY(double worldZ) {
        return y + h / 2.0 + (worldZ - centerZ) * zoom;
    }

    private double worldX(double mx) {
        return centerX + (mx - x - w / 2.0) / zoom;
    }

    private double worldZ(double my) {
        return centerZ + (my - y - h / 2.0) / zoom;
    }

    void draw(GuiGraphicsExtractor g, Font font, int mouseX, int mouseY) {
        drawRoad();
        g.enableScissor(x, y, x + w, y + h);
        g.fill(x, y, x + w, y + h, 0xFF0C0D10);
        g.pose().pushMatrix();
        g.pose().translate((float) screenX(minX), (float) screenY(minZ));
        g.pose().scale((float) zoom, (float) zoom);
        g.blit(RenderPipelines.GUI_TEXTURED, GROUND, 0, 0, 0, 0, size, size, size, size);
        g.blit(RenderPipelines.GUI_TEXTURED, ROAD, 0, 0, 0, 0, size, size, size, size);
        g.pose().popMatrix();
        if (drawn != null) {
            beyond(g, drawn);
        }

        int grid = gridSize();
        for (int gx = Mth.ceil(worldX(x) / grid) * grid; screenX(gx) < x + w; gx += grid) {
            g.fill((int) screenX(gx), y, (int) screenX(gx) + 1, y + h, 0x28FFFFFF);
        }
        for (int gz = Mth.ceil(worldZ(y) / grid) * grid; screenY(gz) < y + h; gz += grid) {
            g.fill(x, (int) screenY(gz), x + w, (int) screenY(gz) + 1, 0x28FFFFFF);
        }

        for (Vec3 p : stroke) {
            dot(g, p, 1, ACCENT);
        }
        points(g, font, mouseX, mouseY);

        LocalPlayer player = minecraft.player;
        g.pose().pushMatrix();
        g.pose().translate((float) screenX(player.getX()), (float) screenY(player.getZ()));
        g.pose().rotate((float) Math.toRadians(player.getYRot() + 180));
        for (int i = 0; i < 6; i++) {
            g.fill(-i / 2 - 1, i - 4, i / 2 + 1, i - 3, 0xFFE5484D);
        }
        g.pose().popMatrix();

        // Scale: one grid square
        int bar = (int) (grid * zoom);
        String scale = grid + " m";
        g.fill(x + 6, y + h - 17, x + 12 + Math.max(bar, font.width(scale)), y + h - 3, LABEL);
        g.fill(x + 9, y + h - 6, x + 9 + bar, y + h - 5, 0xFFFFFFFF);
        g.text(font, scale, x + 9, y + h - 15, 0xFFFFFFFF, false);
        g.disableScissor();
    }

    /** The image ends with the view distance, the road may go on: a plain band shows where. */
    private void beyond(GuiGraphicsExtractor g, RoadPlan plan) {
        double half = RoadPlannerClient.preset.roadWidth() / 2.0;
        for (Vec3 p : plan.line(0)) {
            if (p.x < minX || p.z < minZ || p.x >= minX + size || p.z >= minZ + size) {
                int px = (int) Math.round(screenX(p.x - half));
                int py = (int) Math.round(screenY(p.z - half));
                int s = Math.max(2, (int) Math.round(2 * half * zoom));
                g.fill(px, py, px + s, py + s, 0xFF5A5D63);
            }
        }
    }

    /** Smallest round distance that is at least 24 pixels wide. */
    private int gridSize() {
        for (int grid : new int[] {5, 10, 20, 50, 100, 200}) {
            if (grid * zoom >= 24) {
                return grid;
            }
        }
        return 500;
    }

    private void points(GuiGraphicsExtractor g, Font font, int mouseX, int mouseY) {
        List<Vec3> points = RoadPlannerClient.points();
        List<Double> at = RoadPlannerClient.distances();
        int hovered = drag == Drag.NONE && contains(mouseX, mouseY) ? pointAt(mouseX, mouseY) : -1;
        for (int i = 0; i < points.size(); i++) {
            boolean selected = i == RoadPlannerClient.selected;
            dot(g, points.get(i), 4, 0xFF141519);
            dot(g, points.get(i), 3, selected ? ACCENT : i == hovered ? 0xFFFFFFFF : 0xFF4CAF50);
        }
        for (int i = 1; i < at.size(); i++) {
            Vec3 a = points.get(i - 1);
            Vec3 b = points.get(i);
            // Labels of sections that are tiny on the map would only pile up.
            if (Math.hypot(b.x - a.x, b.z - a.z) * zoom < 34) {
                continue;
            }
            String text = Math.round(at.get(i) - at.get(i - 1)) + " m";
            int lx = (int) screenX((a.x + b.x) / 2) - font.width(text) / 2;
            int ly = (int) screenY((a.z + b.z) / 2) - 4;
            g.fill(lx - 3, ly - 2, lx + font.width(text) + 2, ly + 9, LABEL);
            g.text(font, text, lx, ly, i == RoadPlannerClient.selected ? ACCENT : 0xFFFFFFFF, false);
        }
    }

    private void dot(GuiGraphicsExtractor g, Vec3 p, int r, int color) {
        int px = (int) Math.round(screenX(p.x));
        int py = (int) Math.round(screenY(p.z));
        g.fill(px - r, py - r, px + r, py + r, color);
    }

    // ---------------------------------------------------------------- mouse

    private int pointAt(double mx, double my) {
        List<Vec3> points = RoadPlannerClient.points();
        int best = -1;
        double nearest = HIT;
        for (int i = 0; i < points.size(); i++) {
            double d = Math.hypot(screenX(points.get(i).x) - mx, screenY(points.get(i).z) - my);
            if (d < nearest) {
                nearest = d;
                best = i;
            }
        }
        return best;
    }

    /** Where no chunk is loaded the height of the point before serves as a guess. */
    private Vec3 ground(double mx, double my) {
        List<Vec3> before = stroke.isEmpty() ? RoadPlannerClient.points() : stroke;
        double guess = drag == Drag.POINT ? RoadPlannerClient.points().get(RoadPlannerClient.selected).y : before.isEmpty() ? minecraft.player.getY() : before.getLast().y;
        return RoadPlannerClient.onGround(new Vec3(Mth.floor(worldX(mx)) + 0.5, guess, Mth.floor(worldZ(my)) + 0.5));
    }

    /** Left: set, grab or draw. Right: remove a point or move the map. Middle: move the map. */
    void press(double mx, double my, int button) {
        int hit = pointAt(mx, my);
        drag = Drag.NONE;
        if (button == 0 && hit >= 0) {
            deselect = RoadPlannerClient.selected == hit;
            RoadPlannerClient.selected = hit;
            drag = Drag.POINT;
        } else if (button == 0) {
            drag = Drag.STROKE;
            stroke.clear();
            extendStroke(mx, my);
        } else if (button == 1 && hit >= 0) {
            RoadPlannerClient.removePoint(hit);
        } else {
            drag = Drag.PAN;
        }
    }

    /** @return false if nothing that started on the map is being dragged */
    boolean drag(double mx, double my, double dx, double dy) {
        switch (drag) {
            case PAN -> {
                centerX = Mth.clamp(centerX - dx / zoom, minX - RoadPlan.MAX_LENGTH, minX + size + RoadPlan.MAX_LENGTH);
                centerZ = Mth.clamp(centerZ - dy / zoom, minZ - RoadPlan.MAX_LENGTH, minZ + size + RoadPlan.MAX_LENGTH);
            }
            case POINT -> {
                Vec3 to = ground(mx, my);
                if (!to.equals(RoadPlannerClient.points().get(RoadPlannerClient.selected))) {
                    deselect = false;
                    RoadPlannerClient.movePoint(RoadPlannerClient.selected, to);
                }
            }
            case STROKE -> extendStroke(mx, my);
            case NONE -> {
                return false;
            }
        }
        return true;
    }

    private void extendStroke(double mx, double my) {
        Vec3 p = ground(mx, my);
        if (stroke.isEmpty() || p.distanceTo(stroke.getLast()) >= 1) {
            stroke.add(p);
        }
    }

    boolean dragging() {
        return drag != Drag.NONE;
    }

    /** @return a message for the player, or null */
    @Nullable Component release() {
        Drag done = drag;
        drag = Drag.NONE;
        if (done == Drag.POINT && deselect) {
            RoadPlannerClient.selected = -1;
        }
        if (done != Drag.STROKE) {
            return null;
        }
        // A shaky click is still a click.
        boolean click = stroke.stream().allMatch(p -> p.distanceTo(stroke.getFirst()) * zoom < 4);
        List<Vec3> added = click ? List.of(stroke.getFirst()) : simplify(stroke);
        stroke.clear();
        return RoadPlannerClient.addPoints(added) ? null : Component.translatable("gui.avoraroads.planner.too_many", RoadPlan.MAX_POINTS);
    }

    /** Ramer-Douglas-Peucker: keeps only the points that shape the line. */
    private static List<Vec3> simplify(List<Vec3> line) {
        Vec3 a = line.getFirst();
        Vec3 b = line.getLast();
        double length = Math.hypot(b.x - a.x, b.z - a.z);
        int far = 0;
        double most = SMOOTH;
        for (int i = 1; i < line.size() - 1; i++) {
            Vec3 p = line.get(i);
            double d = length < 1 ? Math.hypot(p.x - a.x, p.z - a.z) : Math.abs((b.x - a.x) * (p.z - a.z) - (b.z - a.z) * (p.x - a.x)) / length;
            if (d > most) {
                most = d;
                far = i;
            }
        }
        if (far == 0) {
            return List.of(a, b);
        }
        List<Vec3> result = new ArrayList<>(simplify(line.subList(0, far + 1)));
        result.removeLast();
        result.addAll(simplify(line.subList(far, line.size())));
        return result;
    }

    /** Zooms towards the mouse. */
    void zoom(double mx, double my, double steps) {
        double wx = worldX(mx);
        double wz = worldZ(my);
        zoom = Mth.clamp(zoom * Math.pow(1.25, steps), MIN_ZOOM, MAX_ZOOM);
        centerX = wx - (mx - x - w / 2.0) / zoom;
        centerZ = wz - (my - y - h / 2.0) / zoom;
    }
}
