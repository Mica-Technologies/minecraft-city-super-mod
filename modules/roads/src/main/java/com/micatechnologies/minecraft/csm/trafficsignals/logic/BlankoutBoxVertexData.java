package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import com.micatechnologies.minecraft.csm.codeutils.RenderHelper.Box;
import java.util.Arrays;
import java.util.List;

/**
 * Pre-computed vertex data for blankout box custom rendering. All geometry is defined in model
 * units (1 model unit = 1/16 of a block). The signal faces north (toward Z=0) by default; the
 * renderer rotates for other facings.
 *
 * <p>The blankout box is significantly larger than the crosswalk signal: 28 units wide x 28 units
 * tall (vs 18x16 for the single crosswalk), matching the height of an 8-8-12 signal head so it
 * can share mounting hardware. The bezel is thicker so the visor sits more inset.
 */
public class BlankoutBoxVertexData {

    private static final float BODY_FRONT_Z = SignalCabinetGeometry.BODY_FRONT_Z;

    // Body dimensions: X=-6 to 22 (28 wide), Y=-12 to 16 (28 tall)
    // Height matches 8-8-12 signal head; extra height added on top, extra width split evenly
    public static final float BODY_X_MIN = -6.0f;
    public static final float BODY_X_MAX = 22.0f;
    public static final float BODY_Y_MIN = -12.0f;
    public static final float BODY_Y_MAX = 16.0f;

    public static final List<Box> BODY_VERTEX_DATA = Arrays.asList(
            new Box( new float[]{ BODY_X_MIN, BODY_Y_MIN, BODY_FRONT_Z },
                    new float[]{ BODY_X_MAX, BODY_Y_MAX,
                            SignalCabinetGeometry.BODY_BACK_Z } )
    );

    // Display face — inset 1.0 unit from body edges (thicker bezel than crosswalk's 0.5)
    private static final float BEZEL_INSET = 1.0f;
    public static final float DISPLAY_FACE_Z = BODY_FRONT_Z - 0.05f;
    public static final float DISPLAY_X1 = BODY_X_MIN + BEZEL_INSET;
    public static final float DISPLAY_Y1 = BODY_Y_MIN + BEZEL_INSET;
    public static final float DISPLAY_X2 = BODY_X_MAX - BEZEL_INSET;
    public static final float DISPLAY_Y2 = BODY_Y_MAX - BEZEL_INSET;

    // ========================================================================================
    // MOUNT BRACKETS
    // ========================================================================================

    private static final float LOWER_ARM_Y = BODY_Y_MIN - 3.0f;  // -15
    private static final float UPPER_ARM_Y = BODY_Y_MAX + 3.0f;   // 19

    // Where an arm to the side ends: one block farther out than the crosswalk's, as the box is
    // wider than its own block.
    private static final float LEFT_REACH_X = 39.5f;
    private static final float RIGHT_REACH_X = -23.5f;

    // ========================================================================================
    // VISORS
    // ========================================================================================

    // Visor inset from body edge — thicker bezel means the visor is more inset
    private static final float VISOR_INSET = 1.0f;

    // Hood style: U-shaped hood wrapping top and sides, extending to bottom
    public static final List<Box> VISOR_HOOD_VERTEX_DATA = hood( 6.0f );

    // Deep hood: same shape, deeper protrusion
    public static final List<Box> VISOR_DEEP_HOOD_VERTEX_DATA = hood( 10.0f );

    private static List<Box> hood( float depth ) {
        return SignalCabinetGeometry.hood( BODY_X_MIN, BODY_Y_MIN, BODY_X_MAX, BODY_Y_MAX,
                BEZEL_INSET, VISOR_INSET, depth );
    }

    // Visor center for dual-color inside/outside rendering
    public static final float VISOR_CENTER_X = 8.0f;
    public static final float VISOR_CENTER_Y = 2.0f;

    // ========================================================================================
    // STUBS AND ARMS
    // ========================================================================================

    public static List<Box> getStubData( CrosswalkMountType mountType ) {
        return SignalCabinetGeometry.stubs( mountType, LOWER_ARM_Y, BODY_Y_MIN, BODY_Y_MAX,
                UPPER_ARM_Y );
    }

    public static List<Box> getArmData( CrosswalkMountType mountType, float tiltOffset,
            float tiltedAngleDeg, float baseAngleDeg ) {
        return SignalCabinetGeometry.arms( mountType, LOWER_ARM_Y, UPPER_ARM_Y, LEFT_REACH_X,
                RIGHT_REACH_X, tiltOffset, tiltedAngleDeg, baseAngleDeg );
    }
}
