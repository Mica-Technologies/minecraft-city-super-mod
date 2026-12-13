package com.micatechnologies.minecraft.csm.codeutils;

/**
 * A block that is not a fence but that fences join, and that joins them back (#428): CSM's glazing
 * panes and windows, in any module. A fence beside one runs a panel to it, as it does to a vanilla
 * glass pane, and the pane or window frames its end against the fence.
 *
 * <p>Hedges join fences the other way, as {@link ICsmFence}s that accept the join.</p>
 *
 * @since 2026.12
 */
public interface ICsmJoinsFences {
}
