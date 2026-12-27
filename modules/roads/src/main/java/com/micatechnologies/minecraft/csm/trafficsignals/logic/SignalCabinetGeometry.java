package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import com.micatechnologies.minecraft.csm.codeutils.RenderHelper.Box;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Geometry shared by the box-shaped signals: the crosswalk signals, the blankout box and the lane
 * control signal. In model units (16 to a block), for a signal facing north; the renderers rotate
 * it for the other facings.
 *
 * @since 2026.12
 */
final class SignalCabinetGeometry {

    /** The front and back of every body, set back so that the mounts are centred in its depth. */
    static final float BODY_FRONT_Z = 4.0f;
    static final float BODY_BACK_Z = 12.0f;

    // The mount pipe, centred in the block
    private static final float MOUNT_X1 = 7.0f;
    private static final float MOUNT_X2 = 9.0f;
    private static final float MOUNT_Z1 = 7.0f;
    private static final float MOUNT_Z2 = 9.0f;

    /** How far an arm to the back runs: 6 units into the block behind. */
    private static final float REAR_REACH = 22.0f;

    /**
     * Minimum arm cross-section half-width. Ensures arms always have visible thickness
     * in both X and Z, even when the arm runs primarily along one axis.
     */
    static final float ARM_HALF_THICKNESS = 1.0f;

    private SignalCabinetGeometry() {
    }

    /**
     * A U-shaped hood over the top and both sides of a face. The face's own edges are given; the
     * hood stands {@code inset} in from them, so a sliver of the body shows around it.
     *
     * @param bottom    where the sides end, before the inset
     * @param thickness how thick the hood's sheet is
     * @param depth     how far it stands out from the body
     */
    static List<Box> hood( float x1, float bottom, float x2, float top, float thickness,
            float inset, float depth ) {
        float front = BODY_FRONT_Z - depth;
        return Arrays.asList(
                // Top panel
                new Box( new float[]{ x1 + thickness + inset, top - thickness - inset, front },
                        new float[]{ x2 - thickness - inset, top - inset, BODY_FRONT_Z } ),
                // Left side panel
                new Box( new float[]{ x1 + inset, bottom + inset, front },
                        new float[]{ x1 + thickness + inset, top - inset, BODY_FRONT_Z } ),
                // Right side panel
                new Box( new float[]{ x2 - thickness - inset, bottom + inset, front },
                        new float[]{ x2 - inset, top - inset, BODY_FRONT_Z } )
        );
    }

    /**
     * The vertical stub geometry: straight pipes below and above the housing at the mount pipe's
     * position. Rendered in the TILTED context so they rotate with the housing and always line up
     * with it.
     *
     * @param lowerArmY  the bottom of the lower stub
     * @param bodyBottom the bottom of the housing
     * @param bodyTop    the top of the housing
     * @param upperArmY  the top of the upper stub
     */
    static List<Box> stubs( CrosswalkMountType mountType, float lowerArmY, float bodyBottom,
            float bodyTop, float upperArmY ) {
        if ( mountType == CrosswalkMountType.BASE ) {
            return Collections.emptyList();
        }
        return Arrays.asList(
                new Box( new float[]{ MOUNT_X1, lowerArmY, MOUNT_Z1 },
                        new float[]{ MOUNT_X2, bodyBottom, MOUNT_Z2 } ),
                new Box( new float[]{ MOUNT_X1, bodyTop, MOUNT_Z1 },
                        new float[]{ MOUNT_X2, upperArmY, MOUNT_Z2 } )
        );
    }

    /**
     * The horizontal arm geometry. Arms extend from the stub ends to the pole mount point.
     * Rendered in the BASE facing context so the pole side stays stationary.
     *
     * <p>The housing-side endpoint is computed by transforming the stub's model-space position
     * through the tilted context's rotation, then inverse-transforming through the base
     * context's rotation, to get the correct (X,Z) in base model space where the arm must
     * connect.
     *
     * @param mountType      the mount direction
     * @param lowerArmY      the bottom of the lower arm
     * @param upperArmY      the top of the upper arm
     * @param leftReachX     where an arm to the left (+X) ends
     * @param rightReachX    where an arm to the right (-X) ends
     * @param tiltOffset     the X offset applied by the tilt (0, +/-2, +/-4)
     * @param tiltedAngleDeg the full rotation angle of the tilted context (degrees)
     * @param baseAngleDeg   the rotation angle of the base context (degrees)
     */
    static List<Box> arms( CrosswalkMountType mountType, float lowerArmY, float upperArmY,
            float leftReachX, float rightReachX, float tiltOffset, float tiltedAngleDeg,
            float baseAngleDeg ) {
        if ( mountType == CrosswalkMountType.BASE ) {
            return Collections.emptyList();
        }
        // Where the stub's centre (8, 8 in model space) ends up in base-context model space.
        float[] stub = transformTiltedToBase( MOUNT_X1 + 1.0f, MOUNT_Z1 + 1.0f, tiltOffset,
                tiltedAngleDeg, baseAngleDeg );
        List<Box> boxes = new ArrayList<>();
        addArm( boxes, mountType, stub, leftReachX, rightReachX, lowerArmY, lowerArmY + 1.0f );
        addArm( boxes, mountType, stub, leftReachX, rightReachX, upperArmY - 1.0f, upperArmY );
        return boxes;
    }

    /** One arm, from the stub's centre to the pole. */
    private static void addArm( List<Box> boxes, CrosswalkMountType mountType, float[] stub,
            float leftReachX, float rightReachX, float y1, float y2 ) {
        float hx1 = stub[ 0 ] - 1.0f;
        float hx2 = stub[ 0 ] + 1.0f;
        float hz1 = stub[ 1 ] - 1.0f;
        float hz2 = stub[ 1 ] + 1.0f;
        switch ( mountType ) {
            case REAR:
                addAngledArm2D( boxes, hx1, hx2, hz2, MOUNT_X1, MOUNT_X2, REAR_REACH, y1, y2 );
                break;
            // Only the midpoint of the pole end's pair of X values is used, so it is written as
            // the reach plus and minus a half unit.
            case LEFT:
                addAngledArm2D( boxes, hx2, hx2 + 0.01f, hz1,
                        leftReachX - 0.5f, leftReachX + 0.5f, MOUNT_Z1 + 1.0f, y1, y2 );
                break;
            case RIGHT:
                addAngledArm2D( boxes, rightReachX - 0.5f, rightReachX + 0.5f, MOUNT_Z1 + 1.0f,
                        hx1 - 0.01f, hx1, hz1, y1, y2 );
                break;
        }
    }

    /**
     * Transforms a point from tilted-context model space to base-context model space.
     * Both contexts share the same world space but apply different rotations around (8,8).
     *
     * <p>Tilted context: translate(tiltOffset,0) → translate(-8,-8) → rotate(tiltAngle)
     * → translate(8,8)
     * <p>Base context: translate(-8,-8) → rotate(baseAngle) → translate(8,8)
     *
     * <p>Returns the [x, z] position in base-context model space.
     */
    static float[] transformTiltedToBase( float modelX, float modelZ,
            float tiltOffset, float tiltedAngleDeg, float baseAngleDeg ) {
        double tiltRad = Math.toRadians( tiltedAngleDeg );
        double baseRad = Math.toRadians( baseAngleDeg );

        // Apply tilted context transform to get world position
        // Step 1: apply tiltOffset
        float px = modelX + tiltOffset;
        float pz = modelZ;
        // Step 2: translate to pivot (-8, -8)
        px -= 8.0f;
        pz -= 8.0f;
        // Step 3: rotate by tiltedAngle
        float wx = (float) ( px * Math.cos( tiltRad ) + pz * Math.sin( tiltRad ) );
        float wz = (float) ( -px * Math.sin( tiltRad ) + pz * Math.cos( tiltRad ) );
        // Step 4: translate back (+8, +8)
        wx += 8.0f;
        wz += 8.0f;

        // Now inverse-transform from world to base-context model space
        // Inverse of base context: translate(-8,-8) → rotate(-baseAngle) → translate(8,8)
        wx -= 8.0f;
        wz -= 8.0f;
        float bx = (float) ( wx * Math.cos( -baseRad ) + wz * Math.sin( -baseRad ) );
        float bz = (float) ( -wx * Math.sin( -baseRad ) + wz * Math.cos( -baseRad ) );
        bx += 8.0f;
        bz += 8.0f;

        return new float[]{ bx, bz };
    }

    /**
     * Builds an arm as stepped boxes that goes from (startX1..startX2, startZ) to
     * (endX1..endX2, endZ) in the X-Z plane, stepping diagonally. Handles any combination
     * of X and Z shifts.
     */
    private static void addAngledArm2D( List<Box> boxes,
            float startX1, float startX2, float startZ,
            float endX1, float endX2, float endZ,
            float y1, float y2 ) {
        float startCX = ( startX1 + startX2 ) / 2;
        float endCX = ( endX1 + endX2 ) / 2;
        float xShift = endCX - startCX;
        float zShift = endZ - startZ;
        float totalDist = (float) Math.sqrt( xShift * xShift + zShift * zShift );

        if ( totalDist < 0.5f ) {
            boxes.add( new Box(
                    new float[]{ Math.min( startX1, endX1 ) - ARM_HALF_THICKNESS, y1,
                            Math.min( startZ, endZ ) - ARM_HALF_THICKNESS },
                    new float[]{ Math.max( startX2, endX2 ) + ARM_HALF_THICKNESS, y2,
                            Math.max( startZ, endZ ) + ARM_HALF_THICKNESS } ) );
            return;
        }

        int steps = Math.max( 2, Math.round( totalDist / 2.0f ) );

        for ( int i = 0; i < steps; i++ ) {
            float t0 = (float) i / steps;
            float t1 = (float) ( i + 1 ) / steps;

            float cx0 = startCX + xShift * t0;
            float cz0 = startZ + zShift * t0;
            float cx1 = startCX + xShift * t1;
            float cz1 = startZ + zShift * t1;

            // Each step box has minimum ARM_HALF_THICKNESS in both X and Z
            boxes.add( new Box(
                    new float[]{ Math.min( cx0, cx1 ) - ARM_HALF_THICKNESS, y1,
                            Math.min( cz0, cz1 ) - ARM_HALF_THICKNESS },
                    new float[]{ Math.max( cx0, cx1 ) + ARM_HALF_THICKNESS, y2,
                            Math.max( cz0, cz1 ) + ARM_HALF_THICKNESS } ) );
        }
    }
}
