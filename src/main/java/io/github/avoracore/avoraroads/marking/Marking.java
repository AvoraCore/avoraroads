// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.marking;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/** One painted marking: pattern, colour and rotation in quarter turns (0..3, clockwise from north). */
public record Marking(Pattern pattern, Color color, int rotation) {
    public static final Codec<Marking> CODEC = RecordCodecBuilder.create(i -> i.group(
            Pattern.CODEC.fieldOf("pattern").forGetter(Marking::pattern),
            Color.CODEC.fieldOf("color").forGetter(Marking::color),
            Codec.intRange(0, 3).fieldOf("rotation").forGetter(Marking::rotation)).apply(i, Marking::new));

    public Marking rotated() {
        return new Marking(pattern, color, (rotation + 1) & 3);
    }

    /** Neighbour bits of a connecting line, clockwise: north 1, east 2, south 4, west 8. */
    public enum Piece {
        CROSS("", 15), STRAIGHT("_straight", 5), CORNER("_corner", 3), TEE("_tee", 14);

        public final String suffix;
        private final int arms;

        Piece(String suffix, int arms) {
            this.suffix = suffix;
            this.arms = arms;
        }
    }

    /** Piece and quarter turns that a connecting line shows. */
    public record Joint(Piece piece, int rotation) {
        /** Alone it lies as painted; with one neighbour it runs straight through. */
        public static Joint of(int neighbours, int painted) {
            if (Integer.bitCount(neighbours) < 2) {
                return new Joint(Piece.STRAIGHT, neighbours == 0 ? painted : (neighbours & 5) != 0 ? 0 : 1);
            }
            for (Piece p : Piece.values()) {
                for (int r = 0; r < 4; r++) {
                    if (((p.arms << r | p.arms >> 4 - r) & 15) == neighbours) {
                        return new Joint(p, r);
                    }
                }
            }
            throw new IllegalArgumentException("neighbours " + neighbours);
        }
    }

    /** Tab of the paint roller menu. */
    public enum Category {
        LINES("lines", "Lines", "Linien"),
        JOINTS("joints", "Joints", "Knoten"),
        AREAS("areas", "Areas", "Flächen"),
        SYMBOLS("symbols", "Symbols", "Symbole"),
        WORDS("words", "Words", "Wörter"),
        LETTERS("letters", "Letters", "Zeichen");

        public final String id;
        public final String nameEn;
        public final String nameDe;

        Category(String id, String nameEn, String nameDe) {
            this.id = id;
            this.nameEn = nameEn;
            this.nameDe = nameDe;
        }
    }

    public enum Pattern implements StringRepresentable {
        CONNECTING_LINE(Category.LINES, "connecting_line", "Line, Connects Itself", "Linie, verbindet sich"),
        CONNECTING_THIN(Category.LINES, "connecting_thin", "Thin Line, Connects Itself", "Dünne Linie, verbindet sich"),
        CONNECTING_THICK(Category.LINES, "connecting_thick", "Thick Line, Connects Itself", "Breite Linie, verbindet sich"),
        CONNECTING_DASHED(Category.LINES, "connecting_dashed", "Dashed Line, Connects Itself", "Gestrichelte Linie, verbindet sich"),
        CONNECTING_DOUBLE(Category.LINES, "connecting_double", "Double Line, Connects Itself", "Doppellinie, verbindet sich"),
        CENTER_LINE(Category.LINES, "center_line", "Center Line", "Mittellinie"),
        DASHED_LINE(Category.LINES, "dashed_line", "Dashed Line", "Gestrichelte Linie"),
        DASHED_LONG(Category.LINES, "dashed_long", "Long Dash", "Leitlinie, lang"),
        LINE_THIN(Category.LINES, "line_thin", "Thin Line", "Dünne Linie"),
        THIN_DASHED(Category.LINES, "thin_dashed", "Thin Dashed Line", "Dünne gestrichelte Linie"),
        THICK_LINE(Category.LINES, "thick_line", "Thick Line", "Breite Linie"),
        THICK_DASHED(Category.LINES, "thick_dashed", "Thick Dashed Line", "Breite gestrichelte Linie"),
        DOUBLE_LINE(Category.LINES, "double_line", "Double Line", "Doppellinie"),
        DOUBLE_DASHED(Category.LINES, "double_dashed", "Double Dashed Line", "Doppelte gestrichelte Linie"),
        DOUBLE_THIN(Category.LINES, "double_thin", "Thin Double Line", "Dünne Doppellinie"),
        DOUBLE_THICK(Category.LINES, "double_thick", "Thick Double Line", "Breite Doppellinie"),
        SOLID_DASHED(Category.LINES, "solid_dashed", "Solid and Dashed Line", "Einseitige Fahrstreifenbegrenzung"),
        SOLID_DASHED_THIN(Category.LINES, "solid_dashed_thin", "Thin Solid and Dashed Line", "Dünne einseitige Begrenzung"),
        EDGE_LINE(Category.LINES, "edge_line", "Edge Line", "Randlinie"),
        EDGE_DASHED(Category.LINES, "edge_dashed", "Dashed Edge Line", "Gestrichelte Randlinie"),
        EDGE_BOTH(Category.LINES, "edge_both", "Edge Line, Both Sides", "Randlinie beidseitig"),
        BORDER_THIN(Category.LINES, "border_thin", "Thin Border", "Dünner Rand"),
        BORDER_THICK(Category.LINES, "border_thick", "Thick Border", "Breiter Rand"),
        BORDER_DOUBLE(Category.LINES, "border_double", "Double Border", "Doppelter Rand"),
        LINE_TICKS(Category.LINES, "line_ticks", "Cross Ticks", "Querstriche"),
        ZIGZAG_LEFT(Category.LINES, "zigzag_left", "Zigzag Left", "Zickzack links"),
        ZIGZAG_RIGHT(Category.LINES, "zigzag_right", "Zigzag Right", "Zickzack rechts"),
        CONNECTING_THIN_DASHED(Category.LINES, "connecting_thin_dashed", "Thin Dashed Line, Connects Itself", "Dünne gestrichelte Linie, verbindet sich"),
        CONNECTING_THICK_DASHED(Category.LINES, "connecting_thick_dashed", "Thick Dashed Line, Connects Itself", "Breite gestrichelte Linie, verbindet sich"),
        CONNECTING_DOUBLE_THIN(Category.LINES, "connecting_double_thin", "Thin Double Line, Connects Itself", "Dünne Doppellinie, verbindet sich"),
        CONNECTING_DOUBLE_DASHED(Category.LINES, "connecting_double_dashed", "Double Dashed Line, Connects Itself", "Gestrichelte Doppellinie, verbindet sich"),
        LINE_HALF(Category.LINES, "line_half", "Half Line", "Halbe Linie"),
        THIN_HALF(Category.LINES, "thin_half", "Thin Half Line", "Dünne halbe Linie"),
        THICK_HALF(Category.LINES, "thick_half", "Thick Half Line", "Breite halbe Linie"),
        DOUBLE_HALF(Category.LINES, "double_half", "Double Half Line", "Halbe Doppellinie"),
        DOUBLE_THIN_DASHED(Category.LINES, "double_thin_dashed", "Thin Double Dashed Line", "Dünne gestrichelte Doppellinie"),
        DOUBLE_THICK_DASHED(Category.LINES, "double_thick_dashed", "Thick Double Dashed Line", "Breite gestrichelte Doppellinie"),
        SOLID_DASHED_THICK(Category.LINES, "solid_dashed_thick", "Thick Solid and Dashed Line", "Breite einseitige Begrenzung"),
        DASHED_SOLID(Category.LINES, "dashed_solid", "Dashed and Solid Line", "Einseitige Begrenzung, andere Seite"),
        DASHED_SOLID_THIN(Category.LINES, "dashed_solid_thin", "Thin Dashed and Solid Line", "Dünne einseitige Begrenzung, andere Seite"),
        BORDER_THIN_DASHED(Category.LINES, "border_thin_dashed", "Thin Dashed Border", "Dünner gestrichelter Rand"),
        BORDER_THICK_DASHED(Category.LINES, "border_thick_dashed", "Thick Dashed Border", "Breiter gestrichelter Rand"),
        LINE_BLOCKS(Category.LINES, "line_blocks", "Block Marking", "Blockmarkierung"),
        TRIPLE_LINE(Category.LINES, "triple_line", "Triple Line", "Dreifachlinie"),
        BORDER_BOTH_THICK(Category.LINES, "border_both_thick", "Thick Border, Both Sides", "Breiter Rand beidseitig"),
        LINE_END(Category.JOINTS, "line_end", "Line End", "Linienende"),
        CORNER(Category.JOINTS, "corner", "Corner", "Ecke"),
        T_JUNCTION(Category.JOINTS, "t_junction", "T-Junction", "Einmündung"),
        CROSSING(Category.JOINTS, "crossing", "Crossing", "Kreuzung"),
        CURVE(Category.JOINTS, "curve", "Curve", "Kurve"),
        CURVE_DASHED(Category.JOINTS, "curve_dashed", "Dashed Curve", "Gestrichelte Kurve"),
        THIN_CORNER(Category.JOINTS, "thin_corner", "Thin Line Corner", "Dünne Linie, Ecke"),
        THICK_CORNER(Category.JOINTS, "thick_corner", "Thick Line Corner", "Breite Linie, Ecke"),
        DOUBLE_CORNER(Category.JOINTS, "double_corner", "Double Line Corner", "Doppellinie, Ecke"),
        DOUBLE_THIN_CORNER(Category.JOINTS, "double_thin_corner", "Thin Double Line Corner", "Dünne Doppellinie, Ecke"),
        DOUBLE_THICK_CORNER(Category.JOINTS, "double_thick_corner", "Thick Double Line Corner", "Breite Doppellinie, Ecke"),
        DOUBLE_MERGE(Category.JOINTS, "double_merge", "Double to Single Line", "Doppellinie wird einfach"),
        EDGE_CORNER_OUTER(Category.JOINTS, "edge_corner_outer", "Edge Corner, Outer", "Randlinie Außenecke"),
        EDGE_CORNER_INNER(Category.JOINTS, "edge_corner_inner", "Edge Corner, Inner", "Randlinie Innenecke"),
        EDGE_CURVE(Category.JOINTS, "edge_curve", "Edge Line Curve", "Randlinie, Kurve"),
        BORDER_THIN_CORNER(Category.JOINTS, "border_thin_corner", "Thin Border Corner", "Dünner Rand, Ecke"),
        BORDER_THICK_CORNER(Category.JOINTS, "border_thick_corner", "Thick Border Corner", "Breiter Rand, Ecke"),
        BORDER_DOUBLE_CORNER(Category.JOINTS, "border_double_corner", "Double Border Corner", "Doppelter Rand, Ecke"),
        LINE_SHIFT_LEFT(Category.JOINTS, "line_shift_left", "Line Shift Left", "Linie nach links versetzt"),
        LINE_SHIFT_RIGHT(Category.JOINTS, "line_shift_right", "Line Shift Right", "Linie nach rechts versetzt"),
        LINE_FORK_LEFT(Category.JOINTS, "line_fork_left", "Line Fork Left", "Linie teilt sich links"),
        LINE_FORK_RIGHT(Category.JOINTS, "line_fork_right", "Line Fork Right", "Linie teilt sich rechts"),
        DIAGONAL_LINE(Category.JOINTS, "diagonal_line", "Diagonal Line", "Diagonale Linie"),
        THIN_T_JUNCTION(Category.JOINTS, "thin_t_junction", "Thin T-Junction", "Dünne Einmündung"),
        THIN_CROSSING(Category.JOINTS, "thin_crossing", "Thin Crossing", "Dünne Kreuzung"),
        THICK_T_JUNCTION(Category.JOINTS, "thick_t_junction", "Thick T-Junction", "Breite Einmündung"),
        THICK_CROSSING(Category.JOINTS, "thick_crossing", "Thick Crossing", "Breite Kreuzung"),
        DOUBLE_T_JUNCTION(Category.JOINTS, "double_t_junction", "Double Line T-Junction", "Doppellinie, Einmündung"),
        DOUBLE_CROSSING(Category.JOINTS, "double_crossing", "Double Line Crossing", "Doppellinie, Kreuzung"),
        THIN_CURVE(Category.JOINTS, "thin_curve", "Thin Curve", "Dünne Kurve"),
        THICK_CURVE(Category.JOINTS, "thick_curve", "Thick Curve", "Breite Kurve"),
        DOUBLE_CURVE(Category.JOINTS, "double_curve", "Double Line Curve", "Doppellinie, Kurve"),
        THIN_END(Category.JOINTS, "thin_end", "Thin Line End", "Dünnes Linienende"),
        THICK_END(Category.JOINTS, "thick_end", "Thick Line End", "Breites Linienende"),
        DOUBLE_END(Category.JOINTS, "double_end", "Double Line End", "Doppellinie, Ende"),
        THIN_TO_THICK(Category.JOINTS, "thin_to_thick", "Thin to Thick Line", "Dünne Linie wird breit"),
        FILTER_LEFT(Category.JOINTS, "filter_left", "Thin Line to Thick Turn Lane Left", "Dünn zu breiter Abbiegelinie links"),
        FILTER_RIGHT(Category.JOINTS, "filter_right", "Thin Line to Thick Turn Lane Right", "Dünn zu breiter Abbiegelinie rechts"),
        FILTER_THICK_LEFT(Category.JOINTS, "filter_thick_left", "Thick Line to Turn Lane Left", "Breit zu Abbiegelinie links"),
        FILTER_THICK_RIGHT(Category.JOINTS, "filter_thick_right", "Thick Line to Turn Lane Right", "Breit zu Abbiegelinie rechts"),
        FORK_BOTH(Category.JOINTS, "fork_both", "Line Fork, Both Sides", "Linie teilt sich beidseitig"),
        FORK_CHEVRON(Category.JOINTS, "fork_chevron", "Fork with Chevrons", "Gabelung mit Pfeilschraffur"),
        FORK_CHEVRON_THIN(Category.JOINTS, "fork_chevron_thin", "Fork with Thin Chevrons", "Gabelung mit dünner Pfeilschraffur"),
        DIAGONAL_THIN(Category.JOINTS, "diagonal_thin", "Thin Diagonal Line", "Dünne diagonale Linie"),
        DIAGONAL_THICK(Category.JOINTS, "diagonal_thick", "Thick Diagonal Line", "Breite diagonale Linie"),
        DIAGONAL_DASHED(Category.JOINTS, "diagonal_dashed", "Dashed Diagonal Line", "Gestrichelte diagonale Linie"),
        DIAGONAL_DOUBLE(Category.JOINTS, "diagonal_double", "Double Diagonal Line", "Diagonale Doppellinie"),
        EDGE_BRANCH_LEFT(Category.JOINTS, "edge_branch_left", "Edge Line with Branch, Left", "Randlinie mit Abzweig links"),
        EDGE_BRANCH_RIGHT(Category.JOINTS, "edge_branch_right", "Edge Line with Branch, Right", "Randlinie mit Abzweig rechts"),
        STOP_LINE(Category.AREAS, "stop_line", "Stop Line", "Haltelinie"),
        WAIT_LINE(Category.AREAS, "wait_line", "Wait Line", "Wartelinie"),
        GIVE_WAY(Category.AREAS, "give_way", "Give Way Triangles", "Haifischzähne"),
        ZEBRA(Category.AREAS, "zebra", "Zebra Crossing", "Zebrastreifen"),
        CROSSWALK(Category.AREAS, "crosswalk", "Crosswalk Lines", "Fußgängerfurt"),
        PARKING_BAY(Category.AREAS, "parking_bay", "Parking Bay", "Parkbucht"),
        DIAGONAL_HATCH(Category.AREAS, "diagonal_hatch", "Diagonal Hatching", "Sperrfläche"),
        BOX_JUNCTION(Category.AREAS, "box_junction", "Box Junction", "Kreuzungsraster"),
        CHEVRON(Category.AREAS, "chevron", "Chevrons", "Pfeilschraffur"),
        CHECKER(Category.AREAS, "checker", "Checkerboard", "Schachbrett"),
        HALF(Category.AREAS, "half", "Half Area", "Halbe Fläche"),
        FULL(Category.AREAS, "full", "Full Area", "Volle Fläche"),
        GIVE_WAY_SINGLE(Category.AREAS, "give_way_single", "Give Way Line", "Wartelinie einfach"),
        GIVE_WAY_DOUBLE(Category.AREAS, "give_way_double", "Double Give Way Line", "Wartelinie doppelt"),
        GIVE_WAY_END_LEFT(Category.AREAS, "give_way_end_left", "Give Way Line End Left", "Wartelinie, Ende links"),
        GIVE_WAY_END_RIGHT(Category.AREAS, "give_way_end_right", "Give Way Line End Right", "Wartelinie, Ende rechts"),
        ZEBRA_STUDS(Category.AREAS, "zebra_studs", "Zebra Crossing with Studs", "Zebrastreifen mit Punkten"),
        BOX_CELL(Category.AREAS, "box_cell", "Single Box", "Einzelnes Kreuzfeld"),
        BOX_EDGE(Category.AREAS, "box_edge", "Box Junction Edge", "Kreuzungsraster, Rand"),
        BOX_CORNER(Category.AREAS, "box_corner", "Box Junction Corner", "Kreuzungsraster, Ecke"),
        HATCH_RIGHT(Category.AREAS, "hatch_right", "Diagonal Hatching, Mirrored", "Sperrfläche gespiegelt"),
        HATCH_THIN(Category.AREAS, "hatch_thin", "Thin Hatching", "Dünne Sperrfläche"),
        HATCH_RIGHT_THIN(Category.AREAS, "hatch_right_thin", "Thin Hatching, Mirrored", "Dünne Sperrfläche gespiegelt"),
        HATCH_EDGE_LEFT(Category.AREAS, "hatch_edge_left", "Hatching, Left Edge", "Sperrfläche, Rand links"),
        HATCH_EDGE_RIGHT(Category.AREAS, "hatch_edge_right", "Hatching, Right Edge", "Sperrfläche, Rand rechts"),
        HATCH_EDGE_LEFT_THIN(Category.AREAS, "hatch_edge_left_thin", "Thin Hatching, Left Edge", "Dünne Sperrfläche, Rand links"),
        HATCH_EDGE_RIGHT_THIN(Category.AREAS, "hatch_edge_right_thin", "Thin Hatching, Right Edge", "Dünne Sperrfläche, Rand rechts"),
        HATCH_LANE(Category.AREAS, "hatch_lane", "Hatching, Both Edges", "Sperrfläche, beide Ränder"),
        HATCH_STRIP_LEFT(Category.AREAS, "hatch_strip_left", "Hatched Strip Left", "Schraffurstreifen links"),
        HATCH_STRIP_RIGHT(Category.AREAS, "hatch_strip_right", "Hatched Strip Right", "Schraffurstreifen rechts"),
        HATCH_STRIP_LEFT_THIN(Category.AREAS, "hatch_strip_left_thin", "Thin Hatched Strip Left", "Dünner Schraffurstreifen links"),
        HATCH_STRIP_RIGHT_THIN(Category.AREAS, "hatch_strip_right_thin", "Thin Hatched Strip Right", "Dünner Schraffurstreifen rechts"),
        HATCH_WEDGE_LEFT(Category.AREAS, "hatch_wedge_left", "Hatched Wedge Left", "Sperrflächenkeil links"),
        HATCH_WEDGE_RIGHT(Category.AREAS, "hatch_wedge_right", "Hatched Wedge Right", "Sperrflächenkeil rechts"),
        CHEVRON_THIN(Category.AREAS, "chevron_thin", "Thin Chevrons", "Dünne Pfeilschraffur"),
        CHEVRON_STRIP(Category.AREAS, "chevron_strip", "Chevron Strip", "Winkelstreifen"),
        CHEVRON_STRIP_THIN(Category.AREAS, "chevron_strip_thin", "Thin Chevron Strip", "Dünner Winkelstreifen"),
        ARROW_STRAIGHT(Category.SYMBOLS, "arrow_straight", "Arrow Straight", "Pfeil geradeaus"),
        ARROW_LEFT(Category.SYMBOLS, "arrow_left", "Arrow Left", "Pfeil links"),
        ARROW_RIGHT(Category.SYMBOLS, "arrow_right", "Arrow Right", "Pfeil rechts"),
        ARROW_STRAIGHT_LEFT(Category.SYMBOLS, "arrow_straight_left", "Arrow Straight and Left", "Pfeil geradeaus und links"),
        ARROW_STRAIGHT_RIGHT(Category.SYMBOLS, "arrow_straight_right", "Arrow Straight and Right", "Pfeil geradeaus und rechts"),
        ARROW_LEFT_RIGHT(Category.SYMBOLS, "arrow_left_right", "Arrow Left and Right", "Pfeil links und rechts"),
        ARROW_U_TURN(Category.SYMBOLS, "arrow_u_turn", "U-Turn Arrow", "Wendepfeil"),
        ARROW_MERGE_LEFT(Category.SYMBOLS, "arrow_merge_left", "Merge Left Arrow", "Vorankündigungspfeil links"),
        ARROW_MERGE_RIGHT(Category.SYMBOLS, "arrow_merge_right", "Merge Right Arrow", "Vorankündigungspfeil rechts"),
        SYMBOL_BICYCLE(Category.SYMBOLS, "symbol_bicycle", "Bicycle", "Fahrrad"),
        SYMBOL_DISABLED(Category.SYMBOLS, "symbol_disabled", "Wheelchair", "Rollstuhl"),
        SYMBOL_PEDESTRIAN(Category.SYMBOLS, "symbol_pedestrian", "Pedestrian", "Fußgänger"),
        ARROW_ALL(Category.SYMBOLS, "arrow_all", "Arrow All Directions", "Pfeil alle Richtungen"),
        ARROW_CURVED_LEFT(Category.SYMBOLS, "arrow_curved_left", "Curved Arrow Left", "Bogenpfeil links"),
        ARROW_CURVED_RIGHT(Category.SYMBOLS, "arrow_curved_right", "Curved Arrow Right", "Bogenpfeil rechts"),
        ARROW_FORK_LEFT(Category.SYMBOLS, "arrow_fork_left", "Fork Arrow Left", "Gabelpfeil links"),
        ARROW_FORK_RIGHT(Category.SYMBOLS, "arrow_fork_right", "Fork Arrow Right", "Gabelpfeil rechts"),
        ARROW_TIP(Category.SYMBOLS, "arrow_tip", "Arrow Tip", "Pfeilspitze"),
        YIELD_TRIANGLE(Category.SYMBOLS, "yield_triangle", "Give Way Triangle", "Vorfahrt-gewähren-Dreieck"),
        SPEARHEAD(Category.SYMBOLS, "spearhead", "Spearhead", "Keilspitze"),
        SPEARHEAD_THIN(Category.SYMBOLS, "spearhead_thin", "Thin Spearhead", "Dünne Keilspitze"),
        SPEARHEAD_FILLED(Category.SYMBOLS, "spearhead_filled", "Spearhead with Chevron", "Keilspitze mit Winkel"),
        SPEARHEAD_FILLED_THIN(Category.SYMBOLS, "spearhead_filled_thin", "Thin Spearhead with Chevron", "Dünne Keilspitze mit Winkel"),
        TEXT_SLOW(Category.WORDS, "text_slow", "Lettering SLOW", "Schriftzug SLOW"),
        TEXT_STOP(Category.WORDS, "text_stop", "Lettering STOP", "Schriftzug STOP"),
        TEXT_BIKE(Category.WORDS, "text_bike", "Lettering BIKE", "Schriftzug BIKE"),
        TEXT_BUS(Category.WORDS, "text_bus", "Lettering BUS", "Schriftzug BUS"),
        TEXT_TAXI(Category.WORDS, "text_taxi", "Lettering TAXI", "Schriftzug TAXI"),
        TEXT_LANE(Category.WORDS, "text_lane", "Lettering LANE", "Schriftzug LANE"),
        TEXT_KEEP(Category.WORDS, "text_keep", "Lettering KEEP", "Schriftzug KEEP"),
        TEXT_CLEAR(Category.WORDS, "text_clear", "Lettering CLEAR", "Schriftzug CLEAR"),
        TEXT_TURN(Category.WORDS, "text_turn", "Lettering TURN", "Schriftzug TURN"),
        TEXT_LEFT(Category.WORDS, "text_left", "Lettering LEFT", "Schriftzug LEFT"),
        TEXT_RIGHT(Category.WORDS, "text_right", "Lettering RIGHT", "Schriftzug RIGHT"),
        TEXT_ONLY(Category.WORDS, "text_only", "Lettering ONLY", "Schriftzug ONLY"),
        TEXT_NO(Category.WORDS, "text_no", "Lettering NO", "Schriftzug NO"),
        TEXT_ENTRY(Category.WORDS, "text_entry", "Lettering ENTRY", "Schriftzug ENTRY"),
        TEXT_TOWN(Category.WORDS, "text_town", "Lettering TOWN", "Schriftzug TOWN"),
        TEXT_CITY(Category.WORDS, "text_city", "Lettering CITY", "Schriftzug CITY"),
        TEXT_CTRE(Category.WORDS, "text_ctre", "Lettering C'TRE", "Schriftzug C'TRE"),
        TEXT_30(Category.WORDS, "text_30", "Number 30", "Zahl 30"),
        TEXT_50(Category.WORDS, "text_50", "Number 50", "Zahl 50"),
        TEXT_70(Category.WORDS, "text_70", "Number 70", "Zahl 70"),
        TEXT_100(Category.WORDS, "text_100", "Number 100", "Zahl 100"),
        TEXT_A(Category.LETTERS, "text_a", "Letter A", "Buchstabe A"),
        TEXT_B(Category.LETTERS, "text_b", "Letter B", "Buchstabe B"),
        TEXT_C(Category.LETTERS, "text_c", "Letter C", "Buchstabe C"),
        TEXT_D(Category.LETTERS, "text_d", "Letter D", "Buchstabe D"),
        TEXT_E(Category.LETTERS, "text_e", "Letter E", "Buchstabe E"),
        TEXT_F(Category.LETTERS, "text_f", "Letter F", "Buchstabe F"),
        TEXT_G(Category.LETTERS, "text_g", "Letter G", "Buchstabe G"),
        TEXT_H(Category.LETTERS, "text_h", "Letter H", "Buchstabe H"),
        TEXT_I(Category.LETTERS, "text_i", "Letter I", "Buchstabe I"),
        TEXT_J(Category.LETTERS, "text_j", "Letter J", "Buchstabe J"),
        TEXT_K(Category.LETTERS, "text_k", "Letter K", "Buchstabe K"),
        TEXT_L(Category.LETTERS, "text_l", "Letter L", "Buchstabe L"),
        TEXT_M(Category.LETTERS, "text_m", "Letter M", "Buchstabe M"),
        TEXT_N(Category.LETTERS, "text_n", "Letter N", "Buchstabe N"),
        TEXT_O(Category.LETTERS, "text_o", "Letter O", "Buchstabe O"),
        TEXT_P(Category.LETTERS, "text_p", "Letter P", "Buchstabe P"),
        TEXT_Q(Category.LETTERS, "text_q", "Letter Q", "Buchstabe Q"),
        TEXT_R(Category.LETTERS, "text_r", "Letter R", "Buchstabe R"),
        TEXT_S(Category.LETTERS, "text_s", "Letter S", "Buchstabe S"),
        TEXT_T(Category.LETTERS, "text_t", "Letter T", "Buchstabe T"),
        TEXT_U(Category.LETTERS, "text_u", "Letter U", "Buchstabe U"),
        TEXT_V(Category.LETTERS, "text_v", "Letter V", "Buchstabe V"),
        TEXT_W(Category.LETTERS, "text_w", "Letter W", "Buchstabe W"),
        TEXT_X(Category.LETTERS, "text_x", "Letter X", "Buchstabe X"),
        TEXT_Y(Category.LETTERS, "text_y", "Letter Y", "Buchstabe Y"),
        TEXT_Z(Category.LETTERS, "text_z", "Letter Z", "Buchstabe Z"),
        TEXT_0(Category.LETTERS, "text_0", "Digit 0", "Ziffer 0"),
        TEXT_1(Category.LETTERS, "text_1", "Digit 1", "Ziffer 1"),
        TEXT_2(Category.LETTERS, "text_2", "Digit 2", "Ziffer 2"),
        TEXT_3(Category.LETTERS, "text_3", "Digit 3", "Ziffer 3"),
        TEXT_4(Category.LETTERS, "text_4", "Digit 4", "Ziffer 4"),
        TEXT_5(Category.LETTERS, "text_5", "Digit 5", "Ziffer 5"),
        TEXT_6(Category.LETTERS, "text_6", "Digit 6", "Ziffer 6"),
        TEXT_7(Category.LETTERS, "text_7", "Digit 7", "Ziffer 7"),
        TEXT_8(Category.LETTERS, "text_8", "Digit 8", "Ziffer 8"),
        TEXT_9(Category.LETTERS, "text_9", "Digit 9", "Ziffer 9"),
        TEXT_EXCLAMATION(Category.LETTERS, "text_exclamation", "Exclamation Mark", "Ausrufezeichen"),
        TEXT_HASH(Category.LETTERS, "text_hash", "Hash", "Raute"),
        TEXT_QUESTION(Category.LETTERS, "text_question", "Question Mark", "Fragezeichen"),
        TEXT_SLASH(Category.LETTERS, "text_slash", "Slash", "Schrägstrich");

        public static final Codec<Pattern> CODEC = StringRepresentable.fromEnum(Pattern::values);
        public static final StreamCodec<ByteBuf, Pattern> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(i -> values()[i], Enum::ordinal);

        public final Category category;
        public final String id;
        public final String nameEn;
        public final String nameDe;

        Pattern(Category category, String id, String nameEn, String nameDe) {
            this.category = category;
            this.id = id;
            this.nameEn = nameEn;
            this.nameDe = nameDe;
        }

        /** Shape follows the neighbours with the same pattern and colour. */
        public boolean connects() {
            return id.startsWith("connecting_");
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    public enum Color implements StringRepresentable {
        WHITE(0xFFFFFFFF, "white", "White", "Weiß"),
        YELLOW(0xFFFFCF2C, "yellow", "Yellow", "Gelb"),
        RED(0xFFD42B28, "red", "Red", "Rot");

        public static final Codec<Color> CODEC = StringRepresentable.fromEnum(Color::values);
        public static final StreamCodec<ByteBuf, Color> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(i -> values()[i], Enum::ordinal);

        /** Multiplied onto the white marking texture. */
        public final int argb;
        public final String id;
        public final String nameEn;
        public final String nameDe;

        Color(int argb, String id, String nameEn, String nameDe) {
            this.argb = argb;
            this.id = id;
            this.nameEn = nameEn;
            this.nameDe = nameDe;
        }

        @Override
        public String getSerializedName() {
            return id;
        }

        public Color next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    /** What a paint roller is set to paint. */
    public record RollerSettings(Pattern pattern, Color color) {
        public static final RollerSettings DEFAULT = new RollerSettings(Pattern.CENTER_LINE, Color.WHITE);
        public static final Codec<RollerSettings> CODEC = RecordCodecBuilder.create(i -> i.group(
                Pattern.CODEC.fieldOf("pattern").forGetter(RollerSettings::pattern),
                Color.CODEC.fieldOf("color").forGetter(RollerSettings::color)).apply(i, RollerSettings::new));
        public static final StreamCodec<ByteBuf, RollerSettings> STREAM_CODEC = StreamCodec.composite(
                Pattern.STREAM_CODEC, RollerSettings::pattern, Color.STREAM_CODEC, RollerSettings::color, RollerSettings::new);
    }
}
