package com.vistatec.ocelot.plugin.api;

import java.util.Optional;

import org.pf4j.ExtensionPoint;

/**
 * Base type of every Ocelot extension point.
 * <p>
 * The plugin's id and version come from its PF4J descriptor, so they aren't
 * repeated here. Enabling and disabling extensions is Ocelot's job; an extension
 * doesn't need to track whether it is enabled.
 */
public interface OcelotExtension extends ExtensionPoint {

	/** Name shown to the user, e.g. in the Plugin Manager and in menus. */
	String displayName();

	/**
	 * Called once, before any other method. Keep the context if you need it
	 * later.
	 */
	default void init(PluginContext context) throws PluginException {
	}

	/** Called when the extension is disabled or Ocelot shuts down. */
	default void dispose() {
	}

	/**
	 * Settings for this extension, shown as a page titled {@link #displayName()}
	 * in Ocelot's settings dialog and reachable from the Plugin Manager. Called
	 * each time the dialog opens.
	 * <p>
	 * Settings belong to the plugin, so a plugin with several extensions should
	 * return a page from only one of them.
	 *
	 * @return a new page, or empty if there is nothing to configure
	 */
	default Optional<SettingsPage> createSettingsPage() {
		return Optional.empty();
	}
}
