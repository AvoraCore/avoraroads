// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.block;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

/** Every road surface material. Registration, datagen and textures all iterate this list. */
public enum Surface implements net.minecraft.util.StringRepresentable {
    ASPHALT("asphalt", "Asphalt", "Asphalt", MapColor.COLOR_BLACK, true, null, null),
    WORN_ASPHALT("worn_asphalt", "Worn Asphalt", "Abgefahrener Asphalt", MapColor.COLOR_GRAY, true, null, null),
    DARK_ASPHALT("dark_asphalt", "Dark Asphalt", "Dunkler Asphalt", MapColor.COLOR_BLACK, true, null, null),
    RED_ASPHALT("red_asphalt", "Red Asphalt", "Roter Asphalt", MapColor.COLOR_RED, true, null, null),
    PATCHED_ASPHALT("patched_asphalt", "Patched Asphalt", "Geflickter Asphalt", MapColor.COLOR_GRAY, true, null, null),
    CONCRETE_SLAB("concrete_slab", "Concrete Slab", "Betonplatte", MapColor.STONE, true, null, null),
    ROUGH_CONCRETE("rough_concrete", "Rough Concrete", "Rauer Beton", MapColor.STONE, true, null, null),
    COBBLE_PAVING("cobble_paving", "Cobble Paving", "Kopfsteinpflaster", MapColor.STONE, true, null, null),
    CLINKER_PAVING("clinker_paving", "Clinker Paving", "Klinkerpflaster", MapColor.TERRACOTTA_RED, true, null, null),
    INTERLOCK_PAVING("interlock_paving", "Interlocking Paving", "Verbundpflaster", MapColor.STONE, true, null, null),
    CHIPPINGS("chippings", "Chippings", "Splitt", MapColor.STONE, false, null, null),
    RESIN_SURFACE("resin_surface", "Resin Surface", "Kunstharzbelag", MapColor.SAND, true, null, null),
    // Vanilla-material variants reference vanilla textures (no copies).
    STONE("stone_surface", "Stone Surface", "Steinbelag", MapColor.STONE, true, "minecraft:block/stone", "minecraft:block/stone"),
    GRAVEL("gravel_surface", "Gravel Surface", "Kiesbelag", MapColor.STONE, false, "minecraft:block/gravel", "minecraft:block/gravel"),
    DIRT("dirt_surface", "Dirt Surface", "Erdbelag", MapColor.DIRT, false, "minecraft:block/dirt", "minecraft:block/dirt"),
    SAND("sand_surface", "Sand Surface", "Sandbelag", MapColor.SAND, false, "minecraft:block/sand", "minecraft:block/sand"),
    // Flat curbs in every height, for roads without a kerb step.
    CURB_STONE("curb_surface", "Curb Stone Surface", "Bordsteinbelag", MapColor.STONE, true, "avoraroads:block/curb_stone", null),
    GRANITE("granite_surface", "Granite Surface", "Granitbelag", MapColor.DIRT, true, "minecraft:block/polished_granite", null),
    GRASS("grass_surface", "Grass Surface", "Grasbelag", MapColor.GRASS, false, "minecraft:block/grass_block_top", "minecraft:block/grass_block_side");

    public final String id;
    public final String nameEn;
    public final String nameDe;
    public final MapColor mapColor;
    /** true: pickaxe, stone sounds; false: shovel, loose-ground sounds. */
    public final boolean hard;
    private final String topTexture;
    private final String sideTexture;

    Surface(String id, String nameEn, String nameDe, MapColor mapColor, boolean hard, String topTexture, String sideTexture) {
        this.id = id;
        this.nameEn = nameEn;
        this.nameDe = nameDe;
        this.mapColor = mapColor;
        this.hard = hard;
        this.topTexture = topTexture;
        this.sideTexture = sideTexture;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    public String topTexture() {
        return topTexture != null ? topTexture : "avoraroads:block/" + id;
    }

    public String sideTexture() {
        return sideTexture != null ? sideTexture : topTexture();
    }

    /** Bottom face: dirt under grass, otherwise the top texture. */
    public String bottomTexture() {
        return this == GRASS ? "minecraft:block/dirt" : topTexture();
    }

    public SoundType sound() {
        return switch (this) {
            case GRAVEL, CHIPPINGS -> SoundType.GRAVEL;
            case DIRT -> SoundType.ROOTED_DIRT;
            case SAND -> SoundType.SAND;
            case GRASS -> SoundType.GRASS;
            default -> SoundType.STONE;
        };
    }
}
