package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmDisplayListCache;
import com.micatechnologies.minecraft.csm.codeutils.CsmRenderToggles;
import com.micatechnologies.minecraft.csm.codeutils.CsmSharedDisplayLists;
import com.micatechnologies.minecraft.csm.codeutils.RenderHelper;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignalHead;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractTileEntitySignalCabinet;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.BlankoutBoxVertexData;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.BlankoutBoxVisorType;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.CrosswalkMountType;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyColor;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyTilt;
import java.util.Collections;
import java.util.List;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/**
 * Draws a big square sign cabinet: the housing and visor, the mounting arms, and one lit face.
 * The blankout box and the lane control signal differ only in what that face shows.
 *
 * @param <T> the cabinet's tile entity
 * @since 2026.12
 */
public abstract class AbstractSignalCabinetRenderer<T extends AbstractTileEntitySignalCabinet>
        extends TileEntitySpecialRenderer<T> {

    /**
     * The body + visor geometry, one list for every cabinet that looks the same -- see
     * {@link #bodyKey}.
     */
    private static final CsmSharedDisplayLists BODY_LISTS =
            new CsmSharedDisplayLists( "signal_cabinet_body" );

    /**
     * The mounting arms and stubs (any mount but {@code BASE}). They depend on the mount, the
     * tilt, the facing, the body colour and the light, never on the position, so every cabinet
     * that looks the same replays one list -- see {@link #mountKey}.
     */
    private static final CsmSharedDisplayLists MOUNT_LISTS =
            new CsmSharedDisplayLists( "signal_cabinet_mount" );

    private final ResourceLocation faceAtlas;

    /** @param faceAtlas the texture holding this cabinet's faces */
    protected AbstractSignalCabinetRenderer( ResourceLocation faceAtlas ) {
        this.faceAtlas = faceAtlas;
    }

    /** The way the block faces, or null if the block there is not this cabinet. */
    protected abstract EnumFacing getFacing( IBlockState state );

    /** The face to show now, as its u1, v1, u2, v2 in the atlas. Asked every frame. */
    protected abstract float[] getFaceUv( T te, IBlockState state, float partialTicks );

    @Override
    public void render( T te, double x, double y, double z, float partialTicks, int destroyStage,
            float alpha ) {

        if ( te.getWorld() == null ) return;

        IBlockState blockState = te.getWorld().getBlockState( te.getPos() );
        EnumFacing facing = getFacing( blockState );
        if ( facing == null ) return;

        TrafficSignalBodyColor bodyColor = te.getBodyColor();
        TrafficSignalBodyColor visorColor = te.getVisorColor();
        BlankoutBoxVisorType visorType = te.getVisorType();
        CrosswalkMountType mountType = te.getMountType();
        TrafficSignalBodyTilt bodyTilt = te.getBodyTilt();

        float bodyRotation =
                AbstractBlockControllableSignalHead.getTiltedRotation( bodyTilt, facing );
        float baseRotation =
                AbstractBlockControllableSignalHead.getTiltedRotation(
                        TrafficSignalBodyTilt.NONE, facing );

        // GL state setup
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc( GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA );

        // The world's light is baked per vertex via the BLOCK vertex format, as the shader
        // pipeline does not honour OpenGlHelper.setLightmapTextureCoords.
        int combinedLight = te.getWorld().getCombinedLight( te.getPos(), 0 );

        GL11.glPushMatrix();
        GL11.glTranslated( x, y, z );
        GL11.glScaled( 0.0625, 0.0625, 0.0625 );

        float tiltOffset = bodyTilt.getLateralOffset();

        // Horizontal arms (BASE facing context)
        if ( mountType != CrosswalkMountType.BASE ) {
            GL11.glPushMatrix();
            GL11.glTranslated( 8, 8, 8 );
            GL11.glRotatef( baseRotation, 0, 1, 0 );
            GL11.glTranslated( -8, -8, -8 );

            renderMountPart( false, bodyColor, mountType, bodyTilt, facing, tiltOffset,
                    bodyRotation, baseRotation, combinedLight );

            GL11.glPopMatrix();
        }

        // Body + visor + stubs (TILTED facing context)
        GL11.glTranslated( 8, 8, 8 );
        GL11.glRotatef( bodyRotation, 0, 1, 0 );
        GL11.glTranslated( -8, -8, -8 );
        if ( tiltOffset != 0 ) {
            GL11.glTranslated( tiltOffset, 0, 0 );
        }

        if ( mountType != CrosswalkMountType.BASE ) {
            renderMountPart( true, bodyColor, mountType, bodyTilt, facing, tiltOffset,
                    bodyRotation, baseRotation, combinedLight );
        }
        // Push the body back onto a mount kit behind it. The tile entity caches what is behind it
        // rather than this reading the world per frame.
        else if ( te.isBehindMountKit( facing ) ) {
            GL11.glTranslated( 0, 0, 8 );
        }

        // The bind stays outside the list, every frame: see "Display lists: one texture, no
        // cached state" in TRAFFIC_SIGNAL_SYSTEM.md.
        bindTexture( SignalCabinetDrawing.WHITE_TEXTURE );
        long bodyKey = bodyKey( bodyColor, visorColor, visorType, combinedLight );
        if ( !BODY_LISTS.call( bodyKey ) ) {
            int list = BODY_LISTS.begin( bodyKey );
            drawBody( bodyColor, visorColor, visorType, combinedLight );
            BODY_LISTS.end( list );
        }

        bindTexture( faceAtlas );
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin( GL11.GL_QUADS, DefaultVertexFormats.BLOCK );
        SignalCabinetDrawing.addFace( buffer, getFaceUv( te, blockState, partialTicks ),
                BlankoutBoxVertexData.DISPLAY_X1, BlankoutBoxVertexData.DISPLAY_Y1,
                BlankoutBoxVertexData.DISPLAY_X2, BlankoutBoxVertexData.DISPLAY_Y2,
                BlankoutBoxVertexData.DISPLAY_FACE_Z );
        tessellator.draw();

        GL11.glPopMatrix();

        // Reset GL state
        GL11.glColor4f( 1.0f, 1.0f, 1.0f, 1.0f );
        GlStateManager.resetColor();
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
    }

    /**
     * Packs everything the body and visor geometry depends on into a shared-list key. The light is
     * baked into the vertices, so it is part of the key; the tilt and facing are the matrix's.
     *
     * <pre>
     *  bits  0-31  combinedLight, as getCombinedLight returns it
     *  bits 32-39  body colour ordinal
     *  bits 40-47  visor colour ordinal
     *  bits 48-51  visor type ordinal
     * </pre>
     */
    private static long bodyKey( TrafficSignalBodyColor bodyColor,
            TrafficSignalBodyColor visorColor, BlankoutBoxVisorType visorType,
            int combinedLight ) {
        return ( combinedLight & 0xFFFFFFFFL )
                | ( (long) ( bodyColor.ordinal() & 0xFF ) << 32 )
                | ( (long) ( visorColor.ordinal() & 0xFF ) << 40 )
                | ( (long) ( visorType.ordinal() & 0xF ) << 48 );
    }

    private static void drawBody( TrafficSignalBodyColor bodyColor,
            TrafficSignalBodyColor visorColor, BlankoutBoxVisorType visorType,
            int combinedLight ) {
        int skyLight = ( combinedLight >> 16 ) & 0xFFFF;
        int blockLight = combinedLight & 0xFFFF;
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin( GL11.GL_QUADS, DefaultVertexFormats.BLOCK );
        SignalCabinetDrawing.addBody( buffer, bodyColor, BlankoutBoxVertexData.BODY_VERTEX_DATA,
                skyLight, blockLight );
        SignalCabinetDrawing.addVisor( buffer, visorColor, getVisorData( visorType ),
                visorType != BlankoutBoxVisorType.NONE,
                BlankoutBoxVertexData.VISOR_CENTER_X, BlankoutBoxVertexData.VISOR_CENTER_Y,
                skyLight, blockLight );
        tessellator.draw();
    }

    private static List<RenderHelper.Box> getVisorData( BlankoutBoxVisorType visorType ) {
        switch ( visorType ) {
            case HOOD:
                return BlankoutBoxVertexData.VISOR_HOOD_VERTEX_DATA;
            case DEEP_HOOD:
                return BlankoutBoxVertexData.VISOR_DEEP_HOOD_VERTEX_DATA;
            case NONE:
            default:
                return Collections.emptyList();
        }
    }

    /**
     * Draws the arms ({@code stubs == false}, in the base-facing context) or the stubs (in the
     * tilted context) from a list shared by every cabinet that looks the same, compiling it the
     * first time that look is seen. The caller has already set up the matrix; a list does not
     * capture it, so one list serves every position.
     *
     * <p>{@link CsmRenderToggles#sharedBakesPerFrame} draws them per frame instead, as they were
     * drawn before they were baked.</p>
     */
    private void renderMountPart( boolean stubs, TrafficSignalBodyColor color,
            CrosswalkMountType mountType, TrafficSignalBodyTilt bodyTilt, EnumFacing facing,
            float tiltOffset, float bodyRotation, float baseRotation,
            int combinedLight ) {
        bindTexture( SignalCabinetDrawing.WHITE_TEXTURE );
        boolean bake = !CsmRenderToggles.sharedBakesPerFrame;
        long key = mountKey( stubs, color, mountType, bodyTilt, facing, combinedLight );
        if ( !bake || !MOUNT_LISTS.call( key ) ) {
            int list = bake ? MOUNT_LISTS.begin( key ) : CsmDisplayListCache.NO_LIST;
            SignalCabinetDrawing.drawBoxes( color, stubs
                            ? BlankoutBoxVertexData.getStubData( mountType )
                            : BlankoutBoxVertexData.getArmData( mountType, tiltOffset,
                                    bodyRotation, baseRotation ),
                    ( combinedLight >> 16 ) & 0xFFFF, combinedLight & 0xFFFF );
            MOUNT_LISTS.end( list );
        }
    }

    /**
     * Packs everything the arm or stub geometry depends on into a shared-list key. Never a
     * position: the lightmap is baked into the vertices, so the light is part of the key instead
     * (sky and block light are 0-15 each, so at most 256 lights per look).
     *
     * <pre>
     *  bits  0-31  combinedLight, as getCombinedLight returns it
     *  bits 32-39  body colour ordinal
     *  bits 40-43  mount type ordinal
     *  bits 48-51  body tilt ordinal   (arms only: they angle to meet the tilted stubs)
     *  bits 52-54  facing index        (arms only: the tilt is resolved against the facing)
     *  bit  60     1 = stubs, 0 = arms
     * </pre>
     */
    private static long mountKey( boolean stubs, TrafficSignalBodyColor color,
            CrosswalkMountType mountType, TrafficSignalBodyTilt bodyTilt, EnumFacing facing,
            int combinedLight ) {
        long key = ( combinedLight & 0xFFFFFFFFL )
                | ( (long) ( color.ordinal() & 0xFF ) << 32 )
                | ( (long) ( mountType.ordinal() & 0xF ) << 40 );
        if ( stubs ) {
            return key | ( 1L << 60 );
        }
        return key
                | ( (long) ( bodyTilt.ordinal() & 0xF ) << 48 )
                | ( (long) ( facing.getIndex() & 0x7 ) << 52 );
    }
}
