package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import com.micatechnologies.minecraft.csm.codeutils.RenderHelper.Box;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Pre-computed vertex data for crosswalk signal custom rendering. All geometry is defined in
 * model units (1 model unit = 1/16 of a block). The signal faces north (toward Z=0) by default;
 * the renderer rotates for other facings.
 *
 * <p>Coordinate system: X=0-16 (left-right), Y=0-16 (bottom-top), Z=0-16 (back-front).
 * The display face is on the front (low Z side), and the back is at high Z.
 *
 * <p>Body is positioned at Z=4-12 so that left/right mount brackets (at Z=7-9) are centered
 * within the housing depth, matching the original JSON crosswalk signal models.
 */
public class CrosswalkSignalVertexData {

    private static final float BODY_FRONT_Z = SignalCabinetGeometry.BODY_FRONT_Z;

    // ========================================================================================
    // SINGLE-FACE BODY (16x18 inch crosswalk signal — wider than tall)
    // Real crosswalk signals are 16" tall x 18" wide. In model units: 16 tall, 18 wide.
    // Centered in the block: X = -1 to 17 (18 units), Y = 0 to 16 (16 units)
    // ========================================================================================

    public static final float SINGLE_WIDTH = 18.0f;
    public static final float SINGLE_X_MIN = -1.0f;
    public static final float SINGLE_X_MAX = 17.0f;

    public static final List<Box> SINGLE_BODY_VERTEX_DATA = Arrays.asList(
            new Box( new float[]{ SINGLE_X_MIN, 0.0f, BODY_FRONT_Z },
                    new float[]{ SINGLE_X_MAX, 16.0f, SignalCabinetGeometry.BODY_BACK_Z } )
    );

    // Display face position (just in front of body face)
    public static final float SINGLE_DISPLAY_FACE_Z = BODY_FRONT_Z - 0.05f;
    public static final float SINGLE_DISPLAY_X1 = SINGLE_X_MIN + 0.5f;
    public static final float SINGLE_DISPLAY_Y1 = 0.5f;
    public static final float SINGLE_DISPLAY_X2 = SINGLE_X_MAX - 0.5f;
    public static final float SINGLE_DISPLAY_Y2 = 15.5f;

    // ========================================================================================
    // DOUBLE-WORDED BODY (two stacked 12-inch sections with tapered backs)
    // Upper section (DON'T WALK): Y=12-24, Lower section (WALK): Y=0-12
    // Narrower (X=2-14), tapered back for visual style
    // ========================================================================================

    public static final List<Box> DOUBLE_UPPER_BODY_VERTEX_DATA = taperedBody( 12.0f, 24.0f );

    public static final List<Box> DOUBLE_LOWER_BODY_VERTEX_DATA = taperedBody( 0.0f, 12.0f );

    /** A 12-inch housing from {@code y1} to {@code y2}, narrowing toward the back. */
    private static List<Box> taperedBody( float y1, float y2 ) {
        float[] left = { 2.0f, 2.2f, 2.4f, 2.6f, 2.8f, 3.0f };
        float[] right = { 14.0f, 13.8f, 13.6f, 13.4f, 13.2f, 13.0f };
        List<Box> steps = new ArrayList<>();
        for ( int i = 0; i < left.length; i++ ) {
            steps.add( new Box( new float[]{ left[ i ], y1, BODY_FRONT_Z + i },
                    new float[]{ right[ i ], y2, BODY_FRONT_Z + i + 1.0f } ) );
        }
        return steps;
    }

    // Display face positions for double sections
    public static final float DOUBLE_DISPLAY_FACE_Z = BODY_FRONT_Z - 0.05f;
    public static final float DOUBLE_DISPLAY_X1 = 2.5f;
    public static final float DOUBLE_DISPLAY_X2 = 13.5f;
    public static final float DOUBLE_UPPER_DISPLAY_Y1 = 12.5f;
    public static final float DOUBLE_UPPER_DISPLAY_Y2 = 23.5f;
    public static final float DOUBLE_LOWER_DISPLAY_Y1 = 0.5f;
    public static final float DOUBLE_LOWER_DISPLAY_Y2 = 11.5f;

    // ========================================================================================
    // SINGLE 12-INCH BODY (single section, same 12-inch housing as double but at Y=0-12)
    // Uses the same tapered body style and narrower X range (2-14) as the double sections.
    // ========================================================================================

    public static final List<Box> SINGLE_12INCH_BODY_VERTEX_DATA =
            DOUBLE_LOWER_BODY_VERTEX_DATA;

    // Display face position for single 12-inch
    public static final float SINGLE_12INCH_DISPLAY_FACE_Z = BODY_FRONT_Z - 0.05f;
    public static final float SINGLE_12INCH_DISPLAY_X1 = 2.5f;
    public static final float SINGLE_12INCH_DISPLAY_Y1 = 0.5f;
    public static final float SINGLE_12INCH_DISPLAY_X2 = 13.5f;
    public static final float SINGLE_12INCH_DISPLAY_Y2 = 11.5f;

    // ========================================================================================
    // MOUNT BRACKETS — SINGLE (16-inch, Y=0-16)
    // Pattern from original JSON models: vertical stub connectors above/below body,
    // then horizontal arm extending in mount direction.
    // ========================================================================================

    /**
     * How far an arm's centre line runs past this block's face, in model units, when it
     * reaches for the pole in the neighbouring block. The neighbour's centre is 8 units past
     * the face, so 6 puts the arm's far cap (centre +
     * {@link SignalCabinetGeometry#ARM_HALF_THICKNESS}) 1 unit beyond that centre.
     *
     * <p>The point is to bite into the pole rather than stop at where its surface is guessed
     * to be. The family's poles are not one width: the thin pole is 8 units across, the
     * pedestal pole 6, so their surfaces sit 3.92 and 2.94 units out from the block centre
     * respectively. An arm tuned to touch the widest one falls visibly short of the
     * narrowest -- which is exactly what happened when the pedestal pole was added, with
     * LEFT and RIGHT ending 0.56 units shy of it while REAR, already using this reach, was
     * fine. Reaching past the centre instead clears every pole in the family, and the
     * overshoot is buried inside opaque geometry so it costs nothing to look at.
     *
     * <p>{@link #POLE_REACH_NEG} is the mirror of this for arms running toward -X, where the
     * block face is at 0 rather than 16.
     */
    private static final float POLE_REACH_POS = 22.0f;   // 16 (face) + 6
    private static final float POLE_REACH_NEG = -6.0f;   //  0 (face) - 6

    // Mount arm Y positions — extended vertical shafts for visible pole stubs.
    private static final float LOWER_ARM_Y = -3.0f;
    private static final float SINGLE_UPPER_ARM_Y = 18.0f;
    private static final float SINGLE_12INCH_UPPER_ARM_Y = 15.0f;
    private static final float DOUBLE_UPPER_ARM_Y = 27.0f;

    // ========================================================================================
    // VISORS — SINGLE FACE (16x16 signal)
    // Visor sits flush against body front face (Z=BODY_FRONT_Z) and protrudes forward.
    // ========================================================================================

    // Visor inset from body edge — shows a thin strip of body color around the visor
    // for a more realistic fit. Matches the display face border (0.5 model units).
    private static final float VISOR_INSET = 0.5f;

    // How far each hood stands out
    private static final float HOOD_DEPTH = 5.0f;
    private static final float DEEP_HOOD_DEPTH = 8.0f;

    /** A U-shaped hood wrapping top and sides of a section whose edges are given. */
    private static List<Box> hood( float x1, float bottom, float x2, float top, float depth ) {
        return SignalCabinetGeometry.hood( x1, bottom, x2, top, 0.5f, VISOR_INSET, depth );
    }

    // Matches the wider 18-unit body. No bottom gap on the 16-inch single signal.
    public static final List<Box> SINGLE_VISOR_HOOD_VERTEX_DATA =
            hood( SINGLE_X_MIN, 0.0f, SINGLE_X_MAX, 16.0f, HOOD_DEPTH );
    public static final List<Box> SINGLE_VISOR_DEEP_HOOD_VERTEX_DATA =
            hood( SINGLE_X_MIN, 0.0f, SINGLE_X_MAX, 16.0f, DEEP_HOOD_DEPTH );

    // Crate style visor (matches wider 18-unit body)
    public static final List<Box> SINGLE_VISOR_CRATE_VERTEX_DATA = createCrateVisor(
            SINGLE_X_MIN, 0.0f, SINGLE_X_MAX, 16.0f, 0.2f );

    // ========================================================================================
    // VISORS — DOUBLE SECTIONS
    // ========================================================================================

    // The sides stop 20% of the section (2.4 units of 12) above its bottom.
    public static final List<Box> DOUBLE_UPPER_VISOR_HOOD_VERTEX_DATA =
            hood( 2.0f, 14.4f, 14.0f, 24.0f, HOOD_DEPTH );
    public static final List<Box> DOUBLE_LOWER_VISOR_HOOD_VERTEX_DATA =
            hood( 2.0f, 2.4f, 14.0f, 12.0f, HOOD_DEPTH );
    public static final List<Box> DOUBLE_UPPER_VISOR_DEEP_HOOD_VERTEX_DATA =
            hood( 2.0f, 14.4f, 14.0f, 24.0f, DEEP_HOOD_DEPTH );
    public static final List<Box> DOUBLE_LOWER_VISOR_DEEP_HOOD_VERTEX_DATA =
            hood( 2.0f, 2.4f, 14.0f, 12.0f, DEEP_HOOD_DEPTH );

    // Crate for upper double section
    public static final List<Box> DOUBLE_UPPER_VISOR_CRATE_VERTEX_DATA = createCrateVisor(
            2.0f, 12.0f, 14.0f, 24.0f, 0.15f );

    // Crate for lower double section
    public static final List<Box> DOUBLE_LOWER_VISOR_CRATE_VERTEX_DATA = createCrateVisor(
            2.0f, 0.0f, 14.0f, 12.0f, 0.15f );

    // ========================================================================================
    // VISORS — SINGLE 12-INCH (at the double lower section's position)
    // ========================================================================================

    // No bottom gap: a standalone section, so the sides reach its bottom.
    public static final List<Box> SINGLE_12INCH_VISOR_HOOD_VERTEX_DATA =
            hood( 2.0f, 0.0f, 14.0f, 12.0f, HOOD_DEPTH );
    public static final List<Box> SINGLE_12INCH_VISOR_DEEP_HOOD_VERTEX_DATA =
            hood( 2.0f, 0.0f, 14.0f, 12.0f, DEEP_HOOD_DEPTH );

    // Crate for single 12-inch
    public static final List<Box> SINGLE_12INCH_VISOR_CRATE_VERTEX_DATA =
            DOUBLE_LOWER_VISOR_CRATE_VERTEX_DATA;

    // ========================================================================================
    // HELPER: Generate crate-style visor
    // ========================================================================================

    /**
     * Creates a diamond lattice crate visor using diagonal lines approximated by small
     * stepped boxes. Two sets of parallel diagonal lines (/ and \) cross to form a diamond
     * mesh, matching the real-world crate visor pattern visible in reference images.
     *
     * <p>Each diagonal "line" is a series of small square boxes placed along the diagonal
     * path in a staircase pattern. At Minecraft's scale, the steps blend into a convincing
     * diagonal line.
     */
    private static List<Box> createCrateVisor( float x1, float y1, float x2, float y2,
            float barThickness ) {
        List<Box> boxes = new ArrayList<>();
        float faceZ = BODY_FRONT_Z;
        float frontZ = faceZ - 0.8f;

        float width = x2 - x1;
        float height = y2 - y1;

        // Diagonal line spacing — tight for dense diamond mesh matching real crate visors
        float diagSpacing = 1.0f;
        // Step size for each box along the diagonal — must not exceed barThickness so
        // consecutive boxes touch/overlap, preventing visible gaps in the lattice lines.
        float step = barThickness;
        float halfBar = barThickness / 2.0f;

        // Generate / diagonals (lower-left to upper-right)
        // Each line: y = x + c, where c is the y-intercept offset
        float maxOffset = width + height;
        for ( float c = -maxOffset; c <= maxOffset; c += diagSpacing ) {
            // Walk along this diagonal
            for ( float t = 0; t <= maxOffset; t += step ) {
                float px = x1 + t;
                float py = y1 + t + c;
                // Clamp to face bounds
                if ( px - halfBar >= x2 || px + halfBar <= x1 ) continue;
                if ( py - halfBar >= y2 || py + halfBar <= y1 ) continue;

                float bx1 = Math.max( px - halfBar, x1 );
                float by1 = Math.max( py - halfBar, y1 );
                float bx2 = Math.min( px + halfBar, x2 );
                float by2 = Math.min( py + halfBar, y2 );

                boxes.add( new Box(
                        new float[]{ bx1, by1, frontZ },
                        new float[]{ bx2, by2, faceZ } ) );
            }
        }

        // Generate \ diagonals (upper-left to lower-right)
        // Each line: y = -x + c
        for ( float c = -maxOffset; c <= maxOffset; c += diagSpacing ) {
            for ( float t = 0; t <= maxOffset; t += step ) {
                float px = x1 + t;
                float py = y2 - t + c;
                if ( px - halfBar >= x2 || px + halfBar <= x1 ) continue;
                if ( py - halfBar >= y2 || py + halfBar <= y1 ) continue;

                float bx1 = Math.max( px - halfBar, x1 );
                float by1 = Math.max( py - halfBar, y1 );
                float bx2 = Math.min( px + halfBar, x2 );
                float by2 = Math.min( py + halfBar, y2 );

                boxes.add( new Box(
                        new float[]{ bx1, by1, frontZ },
                        new float[]{ bx2, by2, faceZ } ) );
            }
        }

        // Outer frame — solid border to prevent body color bleeding through at edges
        float frameThick = 0.6f;
        boxes.add( new Box( new float[]{ x1, y2 - frameThick, frontZ },
                new float[]{ x2, y2, faceZ } ) );
        boxes.add( new Box( new float[]{ x1, y1, frontZ },
                new float[]{ x2, y1 + frameThick, faceZ } ) );
        boxes.add( new Box( new float[]{ x1, y1, frontZ },
                new float[]{ x1 + frameThick, y2, faceZ } ) );
        boxes.add( new Box( new float[]{ x2 - frameThick, y1, frontZ },
                new float[]{ x2, y2, faceZ } ) );

        return boxes;
    }

    /** The vertical stub geometry for a given display type, rendered in the TILTED context. */
    public static List<Box> getStubData( CrosswalkMountType mountType,
            CrosswalkDisplayType displayType ) {
        float bodyTop;
        switch ( displayType ) {
            case TEXT:
                bodyTop = 24.0f;
                break;
            case SYMBOL_12INCH:
                bodyTop = 12.0f;
                break;
            case SYMBOL:
            default:
                bodyTop = 16.0f;
                break;
        }
        return SignalCabinetGeometry.stubs( mountType, LOWER_ARM_Y, 0.0f, bodyTop,
                upperArmY( displayType ) );
    }

    /** The horizontal arm geometry for a given display type, rendered in the BASE context. */
    public static List<Box> getArmData( CrosswalkMountType mountType,
            CrosswalkDisplayType displayType, float tiltOffset,
            float tiltedAngleDeg, float baseAngleDeg ) {
        return SignalCabinetGeometry.arms( mountType, LOWER_ARM_Y, upperArmY( displayType ),
                POLE_REACH_POS, POLE_REACH_NEG, tiltOffset, tiltedAngleDeg, baseAngleDeg );
    }

    private static float upperArmY( CrosswalkDisplayType displayType ) {
        switch ( displayType ) {
            case TEXT:
                return DOUBLE_UPPER_ARM_Y;
            case SYMBOL_12INCH:
                return SINGLE_12INCH_UPPER_ARM_Y;
            case SYMBOL:
            default:
                return SINGLE_UPPER_ARM_Y;
        }
    }
}
