// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Small street furniture without behaviour of its own; everything about it is generated from this list. */
public enum RoadPart {
    STEEL_BOLLARD("steel_bollard", "Steel Bollard", "Edelstahlpoller", Kind.FIXED, 5.5, 0, 5.5, 10.5, 14, 10.5),
    SAFETY_BOLLARD("safety_bollard", "Safety Bollard", "Rammschutzpoller", Kind.FIXED, 5, 0, 5, 11, 16, 11),
    STONE_BOLLARD("stone_bollard", "Stone Bollard", "Steinpoller", Kind.FIXED, 4, 0, 4, 12, 11, 12),
    CAST_IRON_BOLLARD("cast_iron_bollard", "Cast Iron Bollard", "Gusseisenpoller", Kind.FIXED, 5, 0, 5, 11, 15.5, 11),
    LANE_POST("lane_post", "Flexible Lane Post", "Leitzylinder", Kind.FIXED, 5, 0, 5, 11, 13, 11),
    ISLAND_BEACON("island_beacon", "Traffic Island Beacon", "Inselleuchte", Kind.FACING, 4, 0, 5, 12, 16, 11),
    TRAFFIC_CONE("traffic_cone", "Traffic Cone", "Leitkegel", Kind.FIXED, 3.5, 0, 3.5, 12.5, 12, 12.5),
    BARRICADE("barricade", "Barricade", "Absperrschranke", Kind.FACING, 0, 0, 5, 16, 15, 11),
    CONCRETE_BARRIER("concrete_barrier", "Concrete Barrier", "Betonschutzwand", Kind.FACING, 0, 0, 3, 16, 15, 13),
    WEATHERED_BARRIER("weathered_barrier", "Weathered Concrete Barrier", "Verwitterte Betonschutzwand", Kind.FACING, 0, 0, 3, 16, 15, 13),
    RED_WATER_BARRIER("red_water_barrier", "Red Water-Filled Barrier", "Rote Kunststoffschutzwand", Kind.FACING, 0, 0, 3.5, 16, 13, 12.5),
    WHITE_WATER_BARRIER("white_water_barrier", "White Water-Filled Barrier", "Weiße Kunststoffschutzwand", Kind.FACING, 0, 0, 3.5, 16, 13, 12.5),
    SPEED_BUMP("speed_bump", "Rubber Speed Bump", "Gummi-Bremsschwelle", Kind.FACING, 0, 0, 3, 16, 1.6, 13),
    CONCRETE_BUMP("concrete_bump", "Concrete Speed Bump", "Beton-Bremsschwelle", Kind.FACING, 0, 0, 1, 16, 2, 15),
    YELLOW_LANE_DIVIDER("yellow_lane_divider", "Yellow Lane Divider", "Gelbe Leitschwelle", Kind.FACING, 0, 0, 5.5, 16, 2.6, 10.5),
    WHITE_LANE_DIVIDER("white_lane_divider", "White Lane Divider", "Weiße Leitschwelle", Kind.FACING, 0, 0, 5.5, 16, 2.6, 10.5),
    WHITE_STUD("white_road_stud", "White Road Stud", "Weißer Markierungsknopf", Kind.FACING, 5.5, 0, 6, 10.5, 1, 10),
    YELLOW_STUD("yellow_road_stud", "Yellow Road Stud", "Gelber Markierungsknopf", Kind.FACING, 5.5, 0, 6, 10.5, 1, 10),
    RED_STUD("red_road_stud", "Red Road Stud", "Roter Markierungsknopf", Kind.FACING, 5.5, 0, 6, 10.5, 1, 10),
    GREEN_STUD("green_road_stud", "Green Road Stud", "Grüner Markierungsknopf", Kind.FACING, 5.5, 0, 6, 10.5, 1, 10),
    BLUE_STUD("blue_road_stud", "Blue Road Stud", "Blauer Markierungsknopf", Kind.FACING, 5.5, 0, 6, 10.5, 1, 10),
    MANHOLE("manhole_cover", "Manhole Cover", "Schachtdeckel", Kind.FACING, 1, 0, 1, 15, 1.5, 15),
    STORM_DRAIN("storm_drain", "Storm Drain", "Straßenablauf", Kind.FACING, 1, 0, 1, 15, 1.3, 15),
    CHANNEL_DRAIN("channel_drain", "Channel Drain", "Entwässerungsrinne", Kind.FACING, 0, 0, 4, 16, 1.3, 12),
    WALKWAY_GRATING("walkway_grating", "Walkway Grating", "Gitterrost", Kind.FACING, 0, 0, 0, 16, 1, 16),
    RAILING("railing", "Pedestrian Railing", "Absperrgeländer", Kind.FENCE, 0, 0, 0, 16, 16, 16),
    GLASS_NOISE_BARRIER("glass_noise_barrier", "Glass Noise Barrier", "Lärmschutzwand aus Glas", Kind.FENCE, 0, 0, 0, 16, 16, 16),
    NOISE_BARRIER("noise_barrier", "Noise Barrier", "Lärmschutzwand", Kind.FENCE, 0, 0, 0, 16, 16, 16);

    /** FIXED looks the same from all sides, FACING turns to the player, FENCE connects like a fence. */
    public enum Kind { FIXED, FACING, FENCE }

    public final String id;
    public final String nameEn;
    public final String nameDe;
    public final Kind kind;
    /** Hitbox in pixels for facing north; fences use their own. */
    public final VoxelShape shape;

    RoadPart(String id, String nameEn, String nameDe, Kind kind, double x0, double y0, double z0, double x1, double y1, double z1) {
        this.id = id;
        this.nameEn = nameEn;
        this.nameDe = nameDe;
        this.kind = kind;
        this.shape = Block.box(x0, y0, z0, x1, y1, z1);
    }
}
