package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.RenderHelper;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyColor;
import java.util.List;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/**
 * Drawing shared by the box-shaped signals: the crosswalk signals, the blankout box and the lane
 * control signal. Geometry only: the caller binds the texture and owns every GL state, so all of
 * it may be compiled into a display list.
 *
 * @since 2026.12
 */
final class SignalCabinetDrawing {

    /** Bound for the untextured parts, as shaders ignore disableTexture2D. */
    static final ResourceLocation WHITE_TEXTURE =
            new ResourceLocation( "csm", "textures/blocks/white1px.png" );

    private static final int LIGHTMAP_FULLBRIGHT = 240;

    // Visor tint parameters — proportional shift so dark colors get a gentler nudge while
    // lighter colors still have enough distinction.  Result: min(1, channel * SCALE + BASE).
    private static final float VISOR_TINT_SCALE = 1.04f;
    private static final float VISOR_TINT_BASE = 0.01f;

    private SignalCabinetDrawing() {
    }

    /** Draws a list of boxes in one colour. */
    static void drawBoxes( TrafficSignalBodyColor color, List<RenderHelper.Box> boxes,
            int skyLight, int blockLight ) {
        if ( boxes.isEmpty() ) return;

        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin( GL11.GL_QUADS, DefaultVertexFormats.BLOCK );
        addBody( buffer, color, boxes, skyLight, blockLight );
        tessellator.draw();
    }

    /** Adds a housing's boxes in its colour. */
    static void addBody( BufferBuilder buffer, TrafficSignalBodyColor color,
            List<RenderHelper.Box> boxes, int skyLight, int blockLight ) {
        RenderHelper.addBoxesToBufferLit( boxes, buffer,
                color.getRed(), color.getGreen(), color.getBlue(), 1.0f, 0, 0, 0,
                skyLight, blockLight );
    }

    /**
     * Adds a visor's boxes. A hood has the visor's colour outside and true black inside, which is
     * always darker than any exterior colour, glossy black with the tint included.
     *
     * @param hood    whether the visor is a hood
     * @param centerX the middle of the face, which tells a hood's inside from its outside
     * @param centerY as {@code centerX}
     */
    static void addVisor( BufferBuilder buffer, TrafficSignalBodyColor color,
            List<RenderHelper.Box> boxes, boolean hood, float centerX, float centerY,
            int skyLight, int blockLight ) {
        float r = Math.min( 1.0f, color.getRed() * VISOR_TINT_SCALE + VISOR_TINT_BASE );
        float g = Math.min( 1.0f, color.getGreen() * VISOR_TINT_SCALE + VISOR_TINT_BASE );
        float b = Math.min( 1.0f, color.getBlue() * VISOR_TINT_SCALE + VISOR_TINT_BASE );
        if ( hood ) {
            RenderHelper.addBoxesToBufferDualColorLit( boxes, buffer, r, g, b, 0.0f, 0.0f, 0.0f,
                    1.0f, 0, 0, 0, centerX, centerY, skyLight, blockLight );
        }
        else {
            RenderHelper.addBoxesToBufferLit( boxes, buffer, r, g, b, 1.0f, 0, 0, 0,
                    skyLight, blockLight );
        }
    }

    /**
     * Adds a lit face: a quad facing north, at full brightness whatever the light around it.
     *
     * @param uv the face's place in its atlas, as u1, v1, u2, v2
     */
    static void addFace( BufferBuilder buffer, float[] uv, float x1, float y1, float x2,
            float y2, float z ) {
        float u1 = uv[ 0 ], v1 = uv[ 1 ], u2 = uv[ 2 ], v2 = uv[ 3 ];
        // CCW winding, facing -Z (north). X is mirrored in model space.
        addFaceVertex( buffer, x2, y1, z, u1, v2 );
        addFaceVertex( buffer, x1, y1, z, u2, v2 );
        addFaceVertex( buffer, x1, y2, z, u2, v1 );
        addFaceVertex( buffer, x2, y2, z, u1, v1 );
    }

    private static void addFaceVertex( BufferBuilder buffer, float x, float y, float z,
            float u, float v ) {
        buffer.pos( x, y, z ).color( 1.0f, 1.0f, 1.0f, 1.0f ).tex( u, v )
                .lightmap( LIGHTMAP_FULLBRIGHT, LIGHTMAP_FULLBRIGHT ).endVertex();
    }
}
