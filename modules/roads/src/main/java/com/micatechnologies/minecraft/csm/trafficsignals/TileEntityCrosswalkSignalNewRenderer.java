package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmDisplayListCache;
import com.micatechnologies.minecraft.csm.codeutils.CsmRenderToggles;
import com.micatechnologies.minecraft.csm.codeutils.CsmRenderUtils;
import com.micatechnologies.minecraft.csm.codeutils.CsmSharedDisplayLists;
import com.micatechnologies.minecraft.csm.codeutils.RenderHelper;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableCrosswalkSignalNew;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignalHead;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.CrosswalkBulbType;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.CrosswalkDisplayType;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.CrosswalkMountType;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.CrosswalkSignalVertexData;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.CrosswalkTextureMap;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.CrosswalkVisorType;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyColor;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyTilt;
import java.util.List;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;
import org.lwjgl.opengl.GL11;

/**
 * TESR for the new custom-rendered crosswalk signals. The body and visor, the display face, the
 * countdown digits and the mount bracket are each a display list keyed on what it looks like, so
 * every crosswalk that looks the same replays the same few lists.
 */
public class TileEntityCrosswalkSignalNewRenderer
        extends TileEntitySpecialRenderer<TileEntityCrosswalkSignalNew> {

    /**
     * The body + visor geometry, keyed on the housing, its colours, the visor and the light -- see
     * {@link #bodyKey}.
     */
    private static final CsmSharedDisplayLists BODY_LISTS =
            new CsmSharedDisplayLists( "crosswalk_body" );

    /**
     * The display face quads, cached apart from the body because they draw against the crosswalk
     * atlas rather than the white pixel. A display list may hold geometry for exactly one texture,
     * with the bind done outside it -- see the replay site below.
     */
    private static final CsmSharedDisplayLists DISPLAY_FACE_LISTS =
            new CsmSharedDisplayLists( "crosswalk_display_face" );

    /**
     * The 7-segment countdown overlay, one list for each number in each of its two layouts. Every
     * countdown steps on the same tick, so a list per signal would compile one for each of them
     * once a second; shared, each number is compiled once.
     */
    private static final CsmSharedDisplayLists COUNTDOWN_LISTS =
            new CsmSharedDisplayLists( "crosswalk_countdown" );

    /**
     * The mounting arms and stubs (any mount but {@code BASE}). They depend on the mount, the
     * housing, the tilt, the facing, the body colour and the light, never on the position, so
     * every crosswalk that looks the same replays one list -- see {@link #mountKey}. Before, they
     * were emitted and drawn immediate-mode every frame, two Tessellator draws per signal.
     */
    private static final CsmSharedDisplayLists MOUNT_LISTS =
            new CsmSharedDisplayLists( "crosswalk_mount" );

    @Override
    public void render( TileEntityCrosswalkSignalNew te, double x, double y, double z,
            float partialTicks, int destroyStage, float alpha ) {

        if ( te.getWorld() == null ) return;

        // Gather block state
        IBlockState blockState = te.getWorld().getBlockState( te.getPos() );
        if ( !( blockState.getBlock() instanceof AbstractBlockControllableCrosswalkSignalNew ) ) {
            return;
        }
        AbstractBlockControllableCrosswalkSignalNew block =
                (AbstractBlockControllableCrosswalkSignalNew) blockState.getBlock();

        EnumFacing facing = blockState.getValue(
                AbstractBlockControllableCrosswalkSignalNew.FACING );
        int colorState = blockState.getValue(
                AbstractBlockControllableCrosswalkSignalNew.COLOR );
        CrosswalkDisplayType displayType = block.getDisplayType();

        // Gather TE properties
        TrafficSignalBodyColor bodyColor = te.getBodyColor();
        TrafficSignalBodyColor visorColor = te.getVisorColor();
        CrosswalkVisorType visorType = te.getVisorType();
        CrosswalkMountType mountType = te.getMountType();
        TrafficSignalBodyTilt bodyTilt = te.getBodyTilt();
        CrosswalkBulbType bulbType = te.getBulbType();

        // Compute facing directions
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

        // World lightmap is now baked per-vertex via the BLOCK vertex format. Housing/visor/
        // mount use world light; display face + countdown digits use fullbright (240, 240).
        int combinedLight = te.getWorld().getCombinedLight( te.getPos(), 0 );

        // Common base transform (block position + model unit scale)
        GL11.glPushMatrix();
        GL11.glTranslated( x, y, z );
        GL11.glScaled( 0.0625, 0.0625, 0.0625 );

        // Compute tilt offset for compensation
        float tiltOffset = bodyTilt.getLateralOffset();

        // =============================================
        // Horizontal arms: rendered with BASE facing only (no tilt) so pole-side
        // mount point stays stationary. Arms angle to meet the tilted stubs.
        // =============================================
        if ( mountType != CrosswalkMountType.BASE && !CsmRenderToggles.skipCrosswalkArms ) {
            GL11.glPushMatrix();
            GL11.glTranslated( 8, 8, 8 );
            GL11.glRotatef( baseRotation, 0, 1, 0 );
            GL11.glTranslated( -8, -8, -8 );

            renderMountPart( false, bodyColor, mountType, displayType, bodyTilt, facing,
                    tiltOffset, bodyRotation, baseRotation, combinedLight );

            GL11.glPopMatrix();
        }

        // =============================================
        // Body + visor + stubs: rendered with TILTED facing so stubs line up
        // perfectly with the housing at any tilt angle.
        // =============================================
        GL11.glTranslated( 8, 8, 8 );
        float rotationAngle = bodyRotation;
        GL11.glRotatef( rotationAngle, 0, 1, 0 );
        GL11.glTranslated( -8, -8, -8 );
        if ( tiltOffset != 0 ) {
            GL11.glTranslated( tiltOffset, 0, 0 );
        }

        // Render stubs in the tilted context (before display list)
        if ( mountType != CrosswalkMountType.BASE && !CsmRenderToggles.skipCrosswalkArms ) {
            renderMountPart( true, bodyColor, mountType, displayType, bodyTilt, facing,
                    tiltOffset, bodyRotation, baseRotation, combinedLight );
        }

        // Display list: body + visor only (no bracket)
        // See TileEntityTrafficSignalHeadRenderer for why this bind must be unconditional and
        // outside the list.
        bindTexture( SignalCabinetDrawing.WHITE_TEXTURE );
        long bodyKey = bodyKey( bodyColor, visorColor, visorType, displayType, combinedLight );
        if ( !BODY_LISTS.call( bodyKey ) ) {
            int list = BODY_LISTS.begin( bodyKey );
            renderStaticParts( bodyColor, visorColor, visorType, displayType, combinedLight );
            BODY_LISTS.end( list );
        }

        // Display face textures — compute flash state here from the once-per-frame cached
        // wall-clock flash timer rather than a JNI System.currentTimeMillis() call per signal.
        // On during the SECOND half of each second to match the vehicle signal flash phase:
        // a flashing vehicle bulb is blanked during the first half-second (see
        // TileEntityTrafficSignalHead's "flash flip" pass), so the ped clearance flash lights
        // in the same half so the two blink together rather than alternately.
        boolean flashOn = (CsmRenderUtils.gameMillis(te.getWorld(), partialTicks) % 1000L) >= 500L;

        // The face is a couple of textured quads whose geometry is fixed once the atlas tiles are
        // chosen, so it compiles into a list the same way the body does. Keying on the resolved
        // atlas indices rather than on (colorState, flashOn) means states that draw identically
        // share one list: the flash flag only changes the tiles during clearance, so a steady
        // signal holds a single cached list instead of alternating twice a second.
        //
        // The atlas bind stays OUTSIDE the list. A bind inside would be dropped at compile time
        // whenever TextureManager believed the atlas was already current, and at replay time
        // glCallList would move the real binding without GlStateManager seeing it -- leaving its
        // shadow state stale so the countdown pass's next bind is wrongly skipped. See
        // TileEntityTrafficSignalHeadRenderer for the full account.
        if ( !CsmRenderToggles.skipCrosswalkFace ) {
            bindTexture( CrosswalkTextureMap.ATLAS_TEXTURE );
            long faceKey = displayFaceKey( displayType, bulbType, colorState, flashOn );
            boolean bake = !CsmRenderToggles.crosswalkFacePerFrame;
            if ( !bake || !DISPLAY_FACE_LISTS.call( faceKey ) ) {
                int list = bake ? DISPLAY_FACE_LISTS.begin( faceKey )
                        : CsmDisplayListCache.NO_LIST;
                renderDisplayFaceQuads( displayType, bulbType, colorState, flashOn );
                DISPLAY_FACE_LISTS.end( list );
            }
        }

        // 7-segment countdown area:
        // - Single 16-inch: always renders on the signal face
        // - Double 12-inch HAND_MAN_COUNTDOWN: renders on the lower section
        if ( CsmRenderToggles.skipCrosswalkCountdown ) {
            // measurement only
        }
        else if ( displayType == CrosswalkDisplayType.SYMBOL ) {
            renderCountdown( te, colorState, false );
        }
        else if ( bulbType == CrosswalkBulbType.HAND_MAN_COUNTDOWN ) {
            renderCountdown( te, colorState, true );
        }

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
     *  bits 52-55  display type ordinal
     * </pre>
     */
    private static long bodyKey( TrafficSignalBodyColor bodyColor,
            TrafficSignalBodyColor visorColor, CrosswalkVisorType visorType,
            CrosswalkDisplayType displayType, int combinedLight ) {
        return ( combinedLight & 0xFFFFFFFFL )
                | ( (long) ( bodyColor.ordinal() & 0xFF ) << 32 )
                | ( (long) ( visorColor.ordinal() & 0xFF ) << 40 )
                | ( (long) ( visorType.ordinal() & 0xF ) << 48 )
                | ( (long) ( displayType.ordinal() & 0xF ) << 52 );
    }

    // =====================================================================================
    // Static parts: body, visor, bracket (compiled into display list)
    // =====================================================================================

    /**
     * Renders the body and visor geometry (no bracket). Compiled into a display list.
     * Hood visors use dual-color rendering: configured visor color on the outside,
     * flat black on the inside.
     */
    private static void renderStaticParts( TrafficSignalBodyColor bodyColor,
            TrafficSignalBodyColor visorColor, CrosswalkVisorType visorType,
            CrosswalkDisplayType displayType, int combinedLight ) {
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin( GL11.GL_QUADS, DefaultVertexFormats.BLOCK );

        if ( displayType == CrosswalkDisplayType.SYMBOL ) {
            addSection( buffer, bodyColor, visorColor, visorType, 8.0f, combinedLight,
                    CrosswalkSignalVertexData.SINGLE_BODY_VERTEX_DATA,
                    CrosswalkSignalVertexData.SINGLE_VISOR_CRATE_VERTEX_DATA,
                    CrosswalkSignalVertexData.SINGLE_VISOR_HOOD_VERTEX_DATA,
                    CrosswalkSignalVertexData.SINGLE_VISOR_DEEP_HOOD_VERTEX_DATA );
        }
        else if ( displayType == CrosswalkDisplayType.SYMBOL_12INCH ) {
            addSection( buffer, bodyColor, visorColor, visorType, 6.0f, combinedLight,
                    CrosswalkSignalVertexData.SINGLE_12INCH_BODY_VERTEX_DATA,
                    CrosswalkSignalVertexData.SINGLE_12INCH_VISOR_CRATE_VERTEX_DATA,
                    CrosswalkSignalVertexData.SINGLE_12INCH_VISOR_HOOD_VERTEX_DATA,
                    CrosswalkSignalVertexData.SINGLE_12INCH_VISOR_DEEP_HOOD_VERTEX_DATA );
        }
        else {
            addSection( buffer, bodyColor, visorColor, visorType, 18.0f, combinedLight,
                    CrosswalkSignalVertexData.DOUBLE_UPPER_BODY_VERTEX_DATA,
                    CrosswalkSignalVertexData.DOUBLE_UPPER_VISOR_CRATE_VERTEX_DATA,
                    CrosswalkSignalVertexData.DOUBLE_UPPER_VISOR_HOOD_VERTEX_DATA,
                    CrosswalkSignalVertexData.DOUBLE_UPPER_VISOR_DEEP_HOOD_VERTEX_DATA );
            addSection( buffer, bodyColor, visorColor, visorType, 6.0f, combinedLight,
                    CrosswalkSignalVertexData.DOUBLE_LOWER_BODY_VERTEX_DATA,
                    CrosswalkSignalVertexData.DOUBLE_LOWER_VISOR_CRATE_VERTEX_DATA,
                    CrosswalkSignalVertexData.DOUBLE_LOWER_VISOR_HOOD_VERTEX_DATA,
                    CrosswalkSignalVertexData.DOUBLE_LOWER_VISOR_DEEP_HOOD_VERTEX_DATA );
        }

        tessellator.draw();
    }

    /** Adds one section: its housing, and whichever of its visors is fitted. */
    private static void addSection( BufferBuilder buffer, TrafficSignalBodyColor bodyColor,
            TrafficSignalBodyColor visorColor, CrosswalkVisorType visorType, float centerY,
            int combinedLight, List<RenderHelper.Box> body, List<RenderHelper.Box> crate,
            List<RenderHelper.Box> hood, List<RenderHelper.Box> deepHood ) {
        int skyLight = ( combinedLight >> 16 ) & 0xFFFF;
        int blockLight = combinedLight & 0xFFFF;
        SignalCabinetDrawing.addBody( buffer, bodyColor, body, skyLight, blockLight );
        if ( visorType == CrosswalkVisorType.NONE ) return;

        SignalCabinetDrawing.addVisor( buffer, visorColor,
                visorType == CrosswalkVisorType.CRATE ? crate
                        : visorType == CrosswalkVisorType.HOOD ? hood : deepHood,
                visorType != CrosswalkVisorType.CRATE, 8.0f, centerY, skyLight, blockLight );
    }

    /**
     * Draws the arms ({@code stubs == false}, in the base-facing context) or the stubs (in the
     * tilted context) from a list shared by every crosswalk that looks the same, compiling it the
     * first time that look is seen. The caller has already set up the matrix; a list does not
     * capture it, so one list serves every position.
     *
     * <p>The white texture is bound here, outside the list, every frame -- see
     * "Display lists: one texture, no cached state" in {@code TRAFFIC_SIGNAL_SYSTEM.md}.
     * {@link CsmRenderToggles#sharedBakesPerFrame} draws them per frame instead, as they were
     * drawn before they were baked.</p>
     */
    private void renderMountPart( boolean stubs, TrafficSignalBodyColor color,
            CrosswalkMountType mountType, CrosswalkDisplayType displayType,
            TrafficSignalBodyTilt bodyTilt, EnumFacing facing, float tiltOffset,
            float bodyRotation, float baseRotation, int combinedLight ) {
        bindTexture( SignalCabinetDrawing.WHITE_TEXTURE );
        boolean bake = !CsmRenderToggles.sharedBakesPerFrame;
        long key = mountKey( stubs, color, mountType, displayType, bodyTilt, facing,
                combinedLight );
        if ( !bake || !MOUNT_LISTS.call( key ) ) {
            int list = bake ? MOUNT_LISTS.begin( key ) : CsmDisplayListCache.NO_LIST;
            SignalCabinetDrawing.drawBoxes( color, stubs
                            ? CrosswalkSignalVertexData.getStubData( mountType, displayType )
                            : CrosswalkSignalVertexData.getArmData( mountType, displayType,
                                    tiltOffset, bodyRotation, baseRotation ),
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
     *  bits 44-47  display type ordinal (arms and stubs are sized to the housing)
     *  bits 48-51  body tilt ordinal   (arms only: they angle to meet the tilted stubs)
     *  bits 52-54  facing index        (arms only: the tilt is resolved against the facing)
     *  bit  60     1 = stubs, 0 = arms
     * </pre>
     */
    private static long mountKey( boolean stubs, TrafficSignalBodyColor color,
            CrosswalkMountType mountType, CrosswalkDisplayType displayType,
            TrafficSignalBodyTilt bodyTilt, EnumFacing facing, int combinedLight ) {
        long key = ( combinedLight & 0xFFFFFFFFL )
                | ( (long) ( color.ordinal() & 0xFF ) << 32 )
                | ( (long) ( mountType.ordinal() & 0xF ) << 40 )
                | ( (long) ( displayType.ordinal() & 0xF ) << 44 );
        if ( stubs ) {
            return key | ( 1L << 60 );
        }
        return key
                | ( (long) ( bodyTilt.ordinal() & 0xF ) << 48 )
                | ( (long) ( facing.getIndex() & 0x7 ) << 52 );
    }

    // =====================================================================================
    // Dynamic: display face rendering
    // =====================================================================================

    /**
     * Identifies the face a given state draws, for use as a display list cache key. It resolves the
     * same branch and the same atlas tiles {@link #renderDisplayFaceQuads} does, so two states that
     * would draw an identical face produce an identical key and share one compiled list.
     *
     * @param displayType the display type
     * @param bulbType    the bulb type
     * @param colorState  the current signal colour state
     * @param flashOn     whether the clearance flash is currently lit
     *
     * @return a key identifying the face geometry this state draws
     */
    private static long displayFaceKey( CrosswalkDisplayType displayType,
            CrosswalkBulbType bulbType, int colorState, boolean flashOn ) {
        int branch;
        int upper;
        int lower = -1;
        if ( displayType == CrosswalkDisplayType.SYMBOL ) {
            branch = 0;
            upper = CrosswalkTextureMap.getSingleFaceAtlasIndex( colorState, flashOn );
        }
        else if ( displayType == CrosswalkDisplayType.SYMBOL_12INCH ) {
            branch = 1;
            upper = CrosswalkTextureMap.getSingle12InchFaceAtlasIndex( colorState, flashOn );
        }
        else if ( bulbType == CrosswalkBulbType.HAND_MAN_COUNTDOWN ) {
            branch = 2;
            upper = CrosswalkTextureMap.getHandManUpperAtlasIndex( colorState, flashOn );
            lower = CrosswalkTextureMap.getHandManLowerAtlasIndex();
        }
        else {
            branch = 3;
            upper = CrosswalkTextureMap.getWordedUpperAtlasIndex( colorState, flashOn );
            lower = CrosswalkTextureMap.getWordedLowerAtlasIndex( colorState, flashOn );
        }
        // Each field in its own bit range so none can alias another; lower is biased by one so its
        // "unused" sentinel stays non-negative.
        return ( branch & 0xFL )
                | ( ( upper & 0xFFFL ) << 4 )
                | ( ( (long) ( lower + 1 ) & 0xFFFL ) << 16 );
    }

    /**
     * Emits the display face quads and nothing else -- no texture bind and no GlStateManager call,
     * which is what makes the pass safe to compile into a display list. The atlas is bound by the
     * caller, outside the list.
     */
    private void renderDisplayFaceQuads( CrosswalkDisplayType displayType,
            CrosswalkBulbType bulbType, int colorState, boolean flashOn ) {
        // Flash timing (computed in render() from the wall-clock flash timer): 1Hz on/off
        // cycle during clearance (color=1)

        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();

        if ( displayType == CrosswalkDisplayType.SYMBOL ) {
            // Single 16-inch: atlas-based rendering
            int atlasIdx = CrosswalkTextureMap.getSingleFaceAtlasIndex( colorState, flashOn );
            buffer.begin( GL11.GL_QUADS, DefaultVertexFormats.BLOCK );
            SignalCabinetDrawing.addFace( buffer, CrosswalkTextureMap.getAtlasUV( atlasIdx ),
                    CrosswalkSignalVertexData.SINGLE_DISPLAY_X1,
                    CrosswalkSignalVertexData.SINGLE_DISPLAY_Y1,
                    CrosswalkSignalVertexData.SINGLE_DISPLAY_X2,
                    CrosswalkSignalVertexData.SINGLE_DISPLAY_Y2,
                    CrosswalkSignalVertexData.SINGLE_DISPLAY_FACE_Z );
            tessellator.draw();
        }
        else if ( displayType == CrosswalkDisplayType.SYMBOL_12INCH ) {
            // Single 12-inch: atlas-based rendering with 12-inch bimodal textures
            int atlasIdx = CrosswalkTextureMap.getSingle12InchFaceAtlasIndex(
                    colorState, flashOn );
            buffer.begin( GL11.GL_QUADS, DefaultVertexFormats.BLOCK );
            SignalCabinetDrawing.addFace( buffer, CrosswalkTextureMap.getAtlasUV( atlasIdx ),
                    CrosswalkSignalVertexData.SINGLE_12INCH_DISPLAY_X1,
                    CrosswalkSignalVertexData.SINGLE_12INCH_DISPLAY_Y1,
                    CrosswalkSignalVertexData.SINGLE_12INCH_DISPLAY_X2,
                    CrosswalkSignalVertexData.SINGLE_12INCH_DISPLAY_Y2,
                    CrosswalkSignalVertexData.SINGLE_12INCH_DISPLAY_FACE_Z );
            tessellator.draw();
        }
        else if ( bulbType == CrosswalkBulbType.HAND_MAN_COUNTDOWN ) {
            // Double 12-inch: atlas-based — upper = bimodal hand/man, lower = countdown base
            int upperIdx = CrosswalkTextureMap.getHandManUpperAtlasIndex(
                    colorState, flashOn );
            buffer.begin( GL11.GL_QUADS, DefaultVertexFormats.BLOCK );
            SignalCabinetDrawing.addFace( buffer, CrosswalkTextureMap.getAtlasUV( upperIdx ),
                    CrosswalkSignalVertexData.DOUBLE_DISPLAY_X1,
                    CrosswalkSignalVertexData.DOUBLE_UPPER_DISPLAY_Y1,
                    CrosswalkSignalVertexData.DOUBLE_DISPLAY_X2,
                    CrosswalkSignalVertexData.DOUBLE_UPPER_DISPLAY_Y2,
                    CrosswalkSignalVertexData.DOUBLE_DISPLAY_FACE_Z );
            // Lower section in same draw call (same atlas texture bound)
            int lowerIdx = CrosswalkTextureMap.getHandManLowerAtlasIndex();
            SignalCabinetDrawing.addFace( buffer, CrosswalkTextureMap.getAtlasUV( lowerIdx ),
                    CrosswalkSignalVertexData.DOUBLE_DISPLAY_X1,
                    CrosswalkSignalVertexData.DOUBLE_LOWER_DISPLAY_Y1,
                    CrosswalkSignalVertexData.DOUBLE_DISPLAY_X2,
                    CrosswalkSignalVertexData.DOUBLE_LOWER_DISPLAY_Y2,
                    CrosswalkSignalVertexData.DOUBLE_DISPLAY_FACE_Z );
            tessellator.draw();
        }
        else {
            // Double 12-inch WORDED: atlas-based
            int upperIdx = CrosswalkTextureMap.getWordedUpperAtlasIndex(
                    colorState, flashOn );
            buffer.begin( GL11.GL_QUADS, DefaultVertexFormats.BLOCK );
            SignalCabinetDrawing.addFace( buffer, CrosswalkTextureMap.getAtlasUV( upperIdx ),
                    CrosswalkSignalVertexData.DOUBLE_DISPLAY_X1,
                    CrosswalkSignalVertexData.DOUBLE_UPPER_DISPLAY_Y1,
                    CrosswalkSignalVertexData.DOUBLE_DISPLAY_X2,
                    CrosswalkSignalVertexData.DOUBLE_UPPER_DISPLAY_Y2,
                    CrosswalkSignalVertexData.DOUBLE_DISPLAY_FACE_Z );
            int lowerIdx = CrosswalkTextureMap.getWordedLowerAtlasIndex(
                    colorState, flashOn );
            SignalCabinetDrawing.addFace( buffer, CrosswalkTextureMap.getAtlasUV( lowerIdx ),
                    CrosswalkSignalVertexData.DOUBLE_DISPLAY_X1,
                    CrosswalkSignalVertexData.DOUBLE_LOWER_DISPLAY_Y1,
                    CrosswalkSignalVertexData.DOUBLE_DISPLAY_X2,
                    CrosswalkSignalVertexData.DOUBLE_LOWER_DISPLAY_Y2,
                    CrosswalkSignalVertexData.DOUBLE_DISPLAY_FACE_Z );
            tessellator.draw();
        }
    }

    // =====================================================================================
    // Dynamic: countdown overlay (7-segment display)
    // =====================================================================================

    /**
     * Renders the 7-segment countdown display (dim "88" background + lit digits).
     *
     * @param te           the tile entity
     * @param colorState   the current signal color state
     * @param isLowerSection true if rendering on the double signal's lower 12-inch section
     *                       (centered at Y=6, scaled to fit 12-unit section)
     */
    private void renderCountdown( TileEntityCrosswalkSignalNew te, int colorState,
            boolean isLowerSection ) {
        // The bind and the depth mask both stay OUTSIDE the list. The bind because a display list
        // may hold geometry for exactly one texture and a bind inside it is elided at compile time
        // and desynchronises GlStateManager at replay; the depth mask for the same caching reason
        // -- GlStateManager skips a depthMask call that matches what it believes is already set, so
        // one recorded during GL_COMPILE may simply be missing from the list.
        bindTexture( SignalCabinetDrawing.WHITE_TEXTURE );
        GlStateManager.depthMask( false );

        // Everything the segment quads depend on: which section they sit on, and the number shown
        // (-1 when no digits are lit). The dim "88" backing is the same in every state, so there
        // are about two hundred of these lists in the whole game at most.
        int countdownValue = te.getCurrentCountdown();
        int displayValue = ( countdownValue >= 0 && colorState == 1 )
                ? Math.min( countdownValue, 99 )
                : -1;
        long countdownKey = ( isLowerSection ? 1L : 0L )
                | ( (long) ( displayValue + 1 ) << 1 );
        boolean bake = !CsmRenderToggles.crosswalkCountdownPerFrame;
        if ( !bake || !COUNTDOWN_LISTS.call( countdownKey ) ) {
            int list = bake ? COUNTDOWN_LISTS.begin( countdownKey )
                    : CsmDisplayListCache.NO_LIST;
            renderCountdownQuads( displayValue, isLowerSection );
            COUNTDOWN_LISTS.end( list );
        }

        GlStateManager.depthMask( true );
    }

    /**
     * Emits the countdown's segment quads and nothing else -- no texture bind and no
     * GlStateManager call, which is what makes the pass safe to compile into a display list.
     *
     * @param displayValue   the number to light, or -1 for none
     * @param isLowerSection true when drawing on the double signal's lower 12-inch section
     */
    private void renderCountdownQuads( int displayValue, boolean isLowerSection ) {

        // Positioning: on single 16-inch face, digits are in the right half.
        // On double 12-inch lower section, digits are centered on the section.
        float scale;
        float centerModelX;
        float centerModelY;
        float faceZ;

        if ( isLowerSection ) {
            // Double 12-inch lower section: centered, scaled to fit 12-unit section
            scale = 12.0f;
            centerModelX = 8.0f;  // center of block
            centerModelY = 6.0f;  // center of lower section (Y=0-12)
            faceZ = CrosswalkSignalVertexData.DOUBLE_DISPLAY_FACE_Z - CountdownDigits.Z_EPSILON;
        }
        else {
            // Single 16-inch: countdown in the right half
            scale = 16.0f;
            centerModelX = 8.0f;
            centerModelY = 8.0f;
            faceZ = CrosswalkSignalVertexData.SINGLE_DISPLAY_FACE_Z - CountdownDigits.Z_EPSILON;
        }

        // Two-digit layout
        float twoDigitWidth = 2 * CountdownDigits.WIDTH + CountdownDigits.GAP;
        float centerX = isLowerSection ? 0.0f : ( CountdownDigits.AREA_CENTER_X - 0.03f );
        float startX = centerX - twoDigitWidth / 2;
        float tensX = centerModelX - ( startX + CountdownDigits.WIDTH ) * scale;
        float onesX = centerModelX - ( startX + ( CountdownDigits.WIDTH + CountdownDigits.GAP )
                + CountdownDigits.WIDTH ) * scale;
        float digitY = centerModelY - ( CountdownDigits.HEIGHT / 2 ) * scale;
        float digitW = CountdownDigits.WIDTH * scale;
        float digitH = CountdownDigits.HEIGHT * scale;

        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        // The model's X runs right to left for the viewer, so the digits are mirrored.

        // --- Background layer: dim "88" always visible ---
        buf.begin( GL11.GL_QUADS, DefaultVertexFormats.BLOCK );
        CountdownDigits.add( buf, 8, tensX, digitY, digitW, digitH, faceZ, true,
                CountdownDigits.UNLIT );
        CountdownDigits.add( buf, 8, onesX, digitY, digitW, digitH, faceZ, true,
                CountdownDigits.UNLIT );
        tess.draw();

        // --- Foreground layer: lit countdown digits (only during clearance) ---
        if ( displayValue >= 0 ) {
            float litZ = faceZ - CountdownDigits.Z_EPSILON;
            buf.begin( GL11.GL_QUADS, DefaultVertexFormats.BLOCK );
            if ( displayValue >= 10 ) {
                CountdownDigits.add( buf, displayValue / 10, tensX, digitY, digitW, digitH, litZ,
                        true, CountdownDigits.LIT );
            }
            CountdownDigits.add( buf, displayValue % 10, onesX, digitY, digitW, digitH, litZ,
                    true, CountdownDigits.LIT );
            tess.draw();
        }
    }
}
