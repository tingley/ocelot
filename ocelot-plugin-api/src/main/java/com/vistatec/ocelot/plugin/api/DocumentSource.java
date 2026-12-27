package com.vistatec.ocelot.plugin.api;

import java.nio.file.Path;
import java.util.Optional;

/**
 * Somewhere documents can be opened from: adds an entry to File &gt; Open From.
 * Replaces {@code OpenProviderPlugin} (e.g. Lingotek).
 */
public interface DocumentSource extends OcelotExtension {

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
