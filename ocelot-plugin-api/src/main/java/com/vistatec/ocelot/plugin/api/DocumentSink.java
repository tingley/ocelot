package com.vistatec.ocelot.plugin.api;

import java.nio.file.Path;

/**
 * Somewhere documents can be saved to: adds an entry to File &gt; Save To.
 * Replaces {@code SaveProviderPlugin} (e.g. Azure).
 * <p>
 * Ocelot saves the document to a temporary file first. The plugin no longer
 * needs {@code OcelotApp} to do that.
 */
public interface DocumentSink extends OcelotExtension {

	/**
	 * Whether the menu entry is enabled, e.g. false until the plugin is
	 * configured. Checked each time the menu is shown.
	 */
	default boolean isReady() {
		return true;
	}

	/**
	 * Sends a saved copy of the document somewhere.
	 *
	 * @param savedCopy the document as just saved, in a temporary file that
	 *            Ocelot deletes when this returns. To upload in the background
	 *            with {@link PluginContext#runInBackground}, copy it first.
	 * @param document the document; {@code displayName()} is a good default
	 *            name for the uploaded file
	 */
	void save(Path savedCopy, DocumentInfo document) throws PluginException;
}
