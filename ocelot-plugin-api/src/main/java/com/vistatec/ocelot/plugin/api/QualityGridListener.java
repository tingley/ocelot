package com.vistatec.ocelot.plugin.api;

/**
 * Notified when the active LQI grid configuration changes: another one is
 * selected, or the configurations are edited. With {@link IssueListener} and
 * {@link PluginContext#qualityGrid()}, this is what a quality scorer needs.
 */
public interface QualityGridListener extends OcelotExtension {

	void qualityGridChanged(QualityGrid grid);
}
