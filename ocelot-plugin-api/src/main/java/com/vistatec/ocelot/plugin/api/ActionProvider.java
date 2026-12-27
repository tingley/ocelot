package com.vistatec.ocelot.plugin.api;

import java.util.List;

/**
 * Adds commands to a submenu of the Plugins menu named after
 * {@link #displayName()}. Covers what {@code ReportPlugin.generateReport},
 * {@code ITSPlugin} export, the {@code QualityPlugin} dialogs and the FREME
 * menu did.
 */
public interface ActionProvider extends OcelotExtension {

	/** Called each time the menu is built; may depend on plugin state. */
	List<PluginAction> actions();
}
