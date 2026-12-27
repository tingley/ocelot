package com.vistatec.ocelot.plugin.api;

import java.nio.file.Path;
import java.util.Optional;

/**
 * Somewhere documents can be opened from: adds an entry to File &gt; Open From.
 * Replaces {@code OpenProviderPlugin} (e.g. Lingotek).
 */
public interface DocumentSource extends OcelotExtension {

	/**
	 * Whether the menu entry is enabled, e.g. false until the plugin is
	 * configured. Checked each time the menu is shown.
	 */
	default boolean isReady() {
		return true;
	}

	/**
	 * Lets the user pick a document and fetches it. Runs on the event thread,
	 * so it may show dialogs; use {@link PluginContext#runInBackground} for the
	 * download itself.
	 *
	 * @return a local XLIFF file for Ocelot to open, or empty if the user
	 *         cancelled
	 */
	Optional<Path> open() throws PluginException;
}
