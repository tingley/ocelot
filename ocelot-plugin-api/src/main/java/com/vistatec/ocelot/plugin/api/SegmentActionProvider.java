package com.vistatec.ocelot.plugin.api;

import java.util.List;

import com.vistatec.ocelot.plugin.api.SegmentSnapshot.Side;

/**
 * Adds commands to the segment context menu, e.g. "Enrich this segment" or
 * "Show linked data graph" (which replaces {@code FremePlugin.getGraphComponent}:
 * the plugin opens its own window).
 */
public interface SegmentActionProvider extends OcelotExtension {

	/**
	 * @param segment the segment that was right-clicked
	 * @param side the side that was clicked
	 * @return actions for this segment; empty for none
	 */
	List<PluginAction> actionsFor(SegmentSnapshot segment, Side side);
}
