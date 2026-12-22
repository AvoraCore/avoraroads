// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.machine;

/**
 * The four machines. All share one block, block entity, menu and screen class; this enum holds
 * what differs: slot layout, which slots are outputs, buttons and names.
 */
public enum MachineKind {
    /** Coal in, tar into the tank; empty bucket in, tar bucket out. */
    TAR_STILL("tar_still", "Tar Still", "Teerdestille", new int[][] {{44, 35}, {116, 20}, {116, 50}}, 2, true, new String[0]),
    /** Tar bucket fills the tank; gravel + tar or surface blocks become fragments. */
    ROAD_FACTORY("road_factory", "Road Factory", "Straßenfabrik", new int[][] {{26, 20}, {26, 50}, {62, 35}, {116, 35}}, 2, true, new String[0]),
    /** Fragments in, one surface of the chosen height out. */
    COMPACTOR("compactor", "Compactor", "Verdichter", new int[][] {{44, 35}, {116, 35}}, 1, false, new String[] {"-", "+"}),
    /** Iron in, the chosen decoration out on button press. */
    DECOR_WORKBENCH("decor_workbench", "Decor Workbench", "Deko-Werkbank", new int[][] {{44, 35}, {116, 35}}, 1, false, new String[] {"<", ">", "ok"});

    public final String id;
    public final String nameEn;
    public final String nameDe;
    /** Slot positions in the GUI, index = container slot. */
    public final int[][] slots;
    /** Slots from this index on are outputs (no insertion). */
    public final int firstOutput;
    public final boolean hasTank;
    /** Button labels; button id = index. */
    public final String[] buttons;

    MachineKind(String id, String nameEn, String nameDe, int[][] slots, int firstOutput, boolean hasTank, String[] buttons) {
        this.id = id;
        this.nameEn = nameEn;
        this.nameDe = nameDe;
        this.slots = slots;
        this.firstOutput = firstOutput;
        this.hasTank = hasTank;
        this.buttons = buttons;
    }
}
