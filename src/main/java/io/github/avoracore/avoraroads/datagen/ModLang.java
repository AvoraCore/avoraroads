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
        add(ModRegistry.ROAD_PLANNER.get(), german ? "Straßenplaner" : "Road Planner");
        add("tooltip.avoraroads.planner.use", german ? "Rechte Maustaste halten und ziehen: Straße legen. Kurz klicken: Punkt setzen oder verschieben" : "Hold use and drag: lay a road. Click: set or move a point");
        add("tooltip.avoraroads.planner.menu", german ? "Schleichen + Rechtsklick: Presets, Bauen, Rückgängig" : "Sneak + use: presets, build, undo");
        add("tooltip.avoraroads.planner.remove", german ? "Linksklick: anvisierten oder letzten Punkt entfernen" : "Attack: remove the aimed or last point");
        add("message.avoraroads.planner.points", german ? "Punkte: %s. Rechte Maustaste halten und ziehen oder den nächsten Punkt setzen" : "Points: %s. Hold use and drag, or set the next point");
        add("message.avoraroads.planner.length", german ? "%s Punkte, %s m lang" : "%s points, %s m long");
        add("message.avoraroads.planner.invalid", german ? "Die Straße braucht mindestens %s Punkte und darf höchstens %s Blöcke lang sein" : "The road needs at least %s points and may be at most %s blocks long");
        add("message.avoraroads.planner.loading", german ? "Gelände wird geladen: %s %%" : "Loading the terrain: %s %%");
        add("message.avoraroads.planner.building", german ? "Straße wird gebaut: %s Spalten" : "Building the road: %s columns");
        add("message.avoraroads.planner.done", german ? "Straße fertig: %s Blöcke lang, %s Blöcke geändert" : "Road finished: %s blocks long, %s blocks changed");
        add("message.avoraroads.planner.failed", german ? "Beim Bauen ist ein Fehler aufgetreten, Einzelheiten stehen im Server-Log" : "Something went wrong, see the server log");
        add("message.avoraroads.planner.busy", german ? "Dein letzter Auftrag läuft noch" : "Your last job is still running");
        add("message.avoraroads.planner.not_allowed", german ? "Nur im Kreativmodus oder als Operator" : "Only in creative mode or as an operator");
        add("message.avoraroads.planner.nothing_to_undo", german ? "Nichts zum Rückgängigmachen" : "Nothing to undo");
        add("message.avoraroads.planner.undone", german ? "Straße entfernt" : "Road removed");
        add("message.avoraroads.planner.undone_partly", german ? "Straße entfernt. %s Blöcke blieben, weil sie danach geändert wurden" : "Road removed. %s blocks stayed because they were changed afterwards");
        add("gui.avoraroads.planner.title", german ? "Straßenplaner" : "Road Planner");
        add("gui.avoraroads.planner.build", german ? "Straße bauen" : "Build road");
        add("gui.avoraroads.planner.undo", german ? "Rückgängig" : "Undo");
        add("gui.avoraroads.planner.clear", german ? "Leeren" : "Clear");
        add("gui.avoraroads.planner.name", german ? "Name des Presets" : "Preset name");
        add("gui.avoraroads.planner.save", german ? "Speichern" : "Save");
        add("gui.avoraroads.planner.rename", german ? "Umbenennen" : "Rename");
        add("gui.avoraroads.planner.delete", german ? "Löschen" : "Delete");
        add("gui.avoraroads.planner.delete_sure", german ? "Sicher?" : "Sure?");
        add("gui.avoraroads.planner.saved", german ? "Gespeichert" : "Saved");
        add("gui.avoraroads.planner.renamed", german ? "Umbenannt" : "Renamed");
        add("gui.avoraroads.planner.deleted", german ? "Gelöscht" : "Deleted");
        add("gui.avoraroads.planner.bad_name", german ? "Name ungültig" : "Invalid name");
        add("gui.avoraroads.planner.tab.road", german ? "Fahrbahn" : "Roadway");
        add("gui.avoraroads.planner.tab.lines", german ? "Linien" : "Lines");
        add("gui.avoraroads.planner.tab.edge", german ? "Straßenrand" : "Roadside");
        add("gui.avoraroads.planner.tab.deco", german ? "Deko" : "Decoration");
        add("gui.avoraroads.planner.tab.ground", german ? "Gelände" : "Terrain");
        add("gui.avoraroads.planner.line.center", german ? "Mitte" : "Centre");
        add("gui.avoraroads.planner.line.lane", german ? "Spur" : "Lane");
        add("gui.avoraroads.planner.line.edge", german ? "Rand" : "Edge");
        add("preset.avoraroads.motorway4", german ? "Autobahn 4-spurig" : "Motorway 4 Lanes");
        add("preset.avoraroads.motorway6", german ? "Autobahn 6-spurig" : "Motorway 6 Lanes");
        add("preset.avoraroads.federal4", german ? "Kraftfahrstraße" : "Expressway");
        add("preset.avoraroads.federal", german ? "Bundesstraße" : "Federal Road");
        add("preset.avoraroads.country", german ? "Landstraße" : "Country Road");
        add("preset.avoraroads.city", german ? "Hauptstraße" : "Main Street");
        add("preset.avoraroads.residential", german ? "Wohnstraße" : "Residential Street");
        add("preset.avoraroads.living", german ? "Spielstraße" : "Living Street");
        add("preset.avoraroads.cycle", german ? "Radweg" : "Cycle Path");
        add("preset.avoraroads.track", german ? "Feldweg" : "Farm Track");
        add("gui.avoraroads.planner.view_world", german ? "Welt" : "World");
        add("gui.avoraroads.planner.view_map", german ? "Karte" : "Map");
        add("gui.avoraroads.planner.wide", german ? "Karte groß" : "Large map");
        add("gui.avoraroads.planner.own", german ? "Eigene" : "Own");
        add("gui.avoraroads.planner.german", german ? "Deutsch" : "German");
        add("gui.avoraroads.planner.own_empty", german ? "Noch keine" : "None yet");
        add("gui.avoraroads.planner.hard_shoulder", german ? "Standstreifen" : "Hard shoulder");
        add("gui.avoraroads.planner.dash", german ? "Strich / Lücke" : "Dash / gap");
        add("gui.avoraroads.planner.dash_none", german ? "Durch" : "Solid");
        add("gui.avoraroads.planner.cycle_path", german ? "Radweg" : "Cycle path");
        add("gui.avoraroads.planner.median", german ? "Mittelstreifen" : "Median");
        add("gui.avoraroads.planner.median_rail", german ? "Planke" : "Rail");
        add("gui.avoraroads.planner.median_plain", german ? "Ohne" : "None");
        add("gui.avoraroads.planner.max_grade", german ? "Steigung bis" : "Slope up to");
        add("gui.avoraroads.planner.length", german ? "Länge in Metern" : "Length in metres");
        add("gui.avoraroads.planner.apply", german ? "OK" : "OK");
        add("gui.avoraroads.planner.bad_length", german ? "Länge: Zahl von 1 bis 9999" : "Length: number from 1 to 9999");
        add("gui.avoraroads.planner.section", german ? "Abschnitt %s" : "Section %s");
        add("gui.avoraroads.planner.total", german ? "Gesamt" : "Total");
        add("gui.avoraroads.planner.map_hint", german ? "Klicken oder Linie ziehen: Straße. Rechts ziehen: Karte schieben, Rad: Zoom" : "Click or draw a line: road. Drag right: move the map, wheel: zoom");
        add("gui.avoraroads.planner.too_many", german ? "Höchstens %s Punkte" : "At most %s points");
        add("gui.avoraroads.planner.name_taken", german ? "Name schon vergeben" : "Name already taken");
        add("gui.avoraroads.planner.file_failed", german ? "Datei nicht geändert" : "File not changed");
        add("gui.avoraroads.planner.load_failed", german ? "%s ist beschädigt" : "%s is damaged");
        add("gui.avoraroads.planner.none", german ? "Keine" : "None");
        add("gui.avoraroads.planner.lanes", german ? "Spuren" : "Lanes");
        add("gui.avoraroads.planner.lane_width", german ? "Spurbreite" : "Lane width");
        add("gui.avoraroads.planner.curve_smooth", german ? "Kurven glätten" : "Smooth curves");
        add("gui.avoraroads.planner.slope_smooth", german ? "Höhen glätten" : "Smooth slopes");
        add("gui.avoraroads.planner.piece.roundabout", german ? "Kreisverkehr, 4 Arme" : "Roundabout, 4 arms");
        add("gui.avoraroads.planner.piece.roundabout_tee", german ? "Kreisverkehr, 3 Arme" : "Roundabout, 3 arms");
        add("gui.avoraroads.planner.piece.crossing", german ? "Kreuzung" : "Crossing");
        add("gui.avoraroads.planner.piece.tee", german ? "Einmündung" : "T-junction");
        add("gui.avoraroads.planner.piece.turning_circle", german ? "Wendekreis" : "Turning circle");
        add("gui.avoraroads.planner.piece.s_curve", german ? "S-Kurve" : "S-curve");
        add("gui.avoraroads.planner.piece.curve_left", german ? "Kurve links, 90°" : "Left curve, 90°");
        add("gui.avoraroads.planner.piece.curve_right", german ? "Kurve rechts, 90°" : "Right curve, 90°");
        add("gui.avoraroads.planner.piece.hairpin_left", german ? "Kehre links, 180°" : "Left hairpin, 180°");
        add("gui.avoraroads.planner.piece.half_left", german ? "Kurve links, 45°" : "Left curve, 45°");
        add("gui.avoraroads.planner.piece.half_right", german ? "Kurve rechts, 45°" : "Right curve, 45°");
        add("gui.avoraroads.planner.piece.hairpin_right", german ? "Kehre rechts, 180°" : "Right hairpin, 180°");
        add("gui.avoraroads.planner.full_blocks", german ? "Ebene Strecken" : "Level stretches");
        add("gui.avoraroads.planner.full_blocks_on", german ? "Volle Blöcke" : "Full blocks");
        add("gui.avoraroads.planner.full_blocks_off", german ? "Genau" : "Exact");
        add("gui.avoraroads.planner.rounding", german ? "Rundung am Rand" : "Rounded edges");
        add("gui.avoraroads.planner.rounding.off", german ? "Aus" : "Off");
        add("gui.avoraroads.planner.rounding.slight", german ? "Leicht" : "Slight");
        add("gui.avoraroads.planner.rounding.full", german ? "Rund" : "Full");
        add("gui.avoraroads.planner.piece_size", german ? "Radius" : "Radius");
        add("gui.avoraroads.planner.piece_hint", german ? "Anklicken, dann in der Welt: Rechtsklick baut, Linksklick bricht ab. Dreht sich mit dir" : "Pick one, then in the world: use builds, attack cancels. It turns with you");
        add("gui.avoraroads.planner.tab.pieces", german ? "Fertige Teile" : "Ready-made parts");
        add("gui.avoraroads.planner.curb", german ? "Bordstein" : "Curb");
        add("gui.avoraroads.planner.sidewalk", german ? "Gehweg" : "Sidewalk");
        add("gui.avoraroads.planner.sidewalk_width", german ? "Gehwegbreite" : "Sidewalk width");
        add("gui.avoraroads.planner.deco_spacing", german ? "Abstand" : "Spacing");
        add("gui.avoraroads.planner.side.both", german ? "Beide" : "Both");
        add("gui.avoraroads.planner.side.left", german ? "Links" : "Left");
        add("gui.avoraroads.planner.side.right", german ? "Rechts" : "Right");
        add("gui.avoraroads.planner.side.alternate", german ? "Versetzt" : "Staggered");
        add("gui.avoraroads.planner.mast_height", german ? "Masthöhe" : "Mast height");
        add("gui.avoraroads.planner.fill", german ? "Auffüllen nach unten" : "Fill below");
        add("gui.avoraroads.planner.clear_above", german ? "Freiräumen nach oben" : "Clear above");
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
