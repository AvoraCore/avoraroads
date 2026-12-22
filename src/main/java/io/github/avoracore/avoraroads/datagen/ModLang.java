// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.datagen;

import io.github.avoracore.avoraroads.AvoraRoads;
import io.github.avoracore.avoraroads.ModRegistry;
import io.github.avoracore.avoraroads.marking.Marking;
import io.github.avoracore.avoraroads.traffic.RoadSign;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.LanguageProvider;

/** en_us and de_de from one place, so both always have the same keys. */
public class ModLang extends LanguageProvider {
    private final boolean german;

    private ModLang(PackOutput output, String locale, boolean german) {
        super(output, AvoraRoads.MODID, locale);
        this.german = german;
    }

    public static ModLang english(PackOutput output) {
        return new ModLang(output, "en_us", false);
    }

    public static ModLang german(PackOutput output) {
        return new ModLang(output, "de_de", true);
    }

    @Override
    protected void addTranslations() {
        ModRegistry.SURFACES.forEach((s, block) -> add(block.get(), german ? s.nameDe : s.nameEn));
        add("itemGroup.avoraroads.surfaces", german ? "AvoraRoads: Beläge" : "AvoraRoads: Surfaces");
        add("tooltip.avoraroads.height", german ? "Höhe: %s px" : "Height: %s px");
        add(ModRegistry.PAINT_ROLLER.get(), german ? "Farbroller" : "Paint Roller");
        ModRegistry.SIDEWALKS.forEach((t, b) -> add(b.get(), german ? t.nameDe : t.nameEn));
        ModRegistry.CURBS.forEach((t, b) -> add(b.get(), german ? t.nameDe : t.nameEn));
        add(ModRegistry.DIAGONAL_ROAD.get(), german ? "Diagonale Straße" : "Diagonal Road");
        add(ModRegistry.BOLLARD.get(), german ? "Poller" : "Bollard");
        add(ModRegistry.DELINEATOR.get(), german ? "Leitpfosten" : "Delineator Post");
        add(ModRegistry.GUARD_RAIL.get(), german ? "Leitplanke" : "Guard Rail");
        add(ModRegistry.ROAD_FENCE.get(), german ? "Straßenzaun" : "Road Fence");
        add(ModRegistry.LAMP_POST.get(), german ? "Laternenmast" : "Lamp Post");
        add(ModRegistry.STREET_LAMP.get(), german ? "Straßenlaterne" : "Street Lamp");
        add(ModRegistry.MAST_BASE.get(), german ? "Mastsockel" : "Lamp Mast Base");
        add(ModRegistry.MAST_LAMP.get(), german ? "Mastleuchte" : "Mast Lamp");
        add(ModRegistry.DOUBLE_MAST_LAMP.get(), german ? "Doppelte Mastleuchte" : "Double Mast Lamp");
        add(ModRegistry.LIGHT_POOL.get(), german ? "Lichtkegel" : "Pool of Light");
        ModRegistry.PARTS.forEach((p, b) -> add(b.get(), german ? p.nameDe : p.nameEn));
        add("itemGroup.avoraroads.deco", german ? "AvoraRoads: Deko" : "AvoraRoads: Decoration");
        ModRegistry.MACHINES.forEach((k, b) -> add(b.get(), german ? k.nameDe : k.nameEn));
        add(ModRegistry.TAR_BLOCK.get(), german ? "Teer" : "Tar");
        add(ModRegistry.TAR_BUCKET.get(), german ? "Teereimer" : "Tar Bucket");
        add(ModRegistry.ROAD_FRAGMENT.get(), german ? "Straßenfragment" : "Road Fragment");
        add("itemGroup.avoraroads.machines", german ? "AvoraRoads: Maschinen" : "AvoraRoads: Machines");
        add("itemGroup.avoraroads.traffic", german ? "AvoraRoads: Verkehr" : "AvoraRoads: Traffic");
        add(ModRegistry.POLE.get(), german ? "Mast" : "Pole");
        add(ModRegistry.TRAFFIC_SIGNAL.get(), german ? "Ampel" : "Traffic Signal");
        add(ModRegistry.CROSSING_SIGNAL.get(), german ? "Fußgängerampel" : "Crossing Signal");
        add(ModRegistry.SIGNAL_CONTROLLER.get(), german ? "Ampelsteuerung" : "Signal Controller");
        ModRegistry.POLE_SIGNS.forEach((k, b) -> add(b.get(), german ? k.nameDe : k.nameEn));
        add(ModRegistry.ROAD_SIGN.get(), german ? "Verkehrsschild" : "Road Sign");
        add("itemGroup.avoraroads.signs", german ? "AvoraRoads: Schilder" : "AvoraRoads: Signs");
        add("gui.avoraroads.signs", german ? "Verkehrsschild wählen" : "Choose a road sign");
        add("sign.avoraroads.name", "%s %s");
        for (RoadSign.Category c : RoadSign.Category.values()) {
            add("sign.avoraroads.category." + c.id, german ? c.nameDe : c.nameEn);
        }
        for (RoadSign s : RoadSign.values()) {
            add("sign.avoraroads." + s.getSerializedName(), german ? s.nameDe : s.nameEn);
        }
        add("gui.avoraroads.controller.axis", german ? "Hauptrichtung: %s" : "Main axis: %s");
        add("gui.avoraroads.controller.axis_ns", german ? "Nord-Süd" : "North-South");
        add("gui.avoraroads.controller.axis_ew", german ? "Ost-West" : "East-West");
        add("gui.avoraroads.controller.mode", german ? "Modus: %s" : "Mode: %s");
        add("gui.avoraroads.controller.timed", german ? "Zeitgesteuert" : "Timed");
        add("gui.avoraroads.controller.triggered", german ? "Bei Verkehr" : "On demand");
        add("gui.avoraroads.controller.green", german ? "Grün: %s s" : "Green: %s s");
        add("gui.avoraroads.controller.caution", german ? "Gelb: %s s" : "Yellow: %s s");
        add("gui.avoraroads.controller.stop", german ? "Alle rot: %s s" : "All red: %s s");
        add("gui.avoraroads.controller.radius", german ? "Suchradius: %s" : "Scan radius: %s");
        add("gui.avoraroads.controller.scan", german ? "Ampeln suchen und verbinden" : "Scan and link signals");
        add("gui.avoraroads.controller.linked", german ? "Verbunden: %s Ampeln, Phase %s/6" : "Linked: %s signals, phase %s/6");
        add("gui.avoraroads.tank", german ? "Teer: %s / %s mB" : "Tar: %s / %s mB");
        add("gui.avoraroads.target_height", german ? "Zielhöhe: %s px" : "Target height: %s px");
        add("itemGroup.avoraroads.markings", german ? "AvoraRoads: Markierungen" : "AvoraRoads: Markings");
        add("tooltip.avoraroads.roller", german ? "%s, %s" : "%s, %s");
        add("tooltip.avoraroads.roller_help", german
                ? "Rechtsklick Luft: Auswahlmenü, Schleichen: Farbe. Auf Belag: malen/drehen, Schleichen: entfernen"
                : "Use in air: pattern menu, sneak: colour. On a surface: paint/rotate, sneak: erase");
        for (Marking.Category c : Marking.Category.values()) {
            add("marking.avoraroads.category." + c.id, german ? c.nameDe : c.nameEn);
        }
        for (Marking.Pattern p : Marking.Pattern.values()) {
            add("marking.avoraroads.pattern." + p.id, german ? p.nameDe : p.nameEn);
        }
        for (Marking.Color c : Marking.Color.values()) {
            add("marking.avoraroads.color." + c.id, german ? c.nameDe : c.nameEn);
        }
    }
}
