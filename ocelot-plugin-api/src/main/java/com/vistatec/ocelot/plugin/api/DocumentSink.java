package com.vistatec.ocelot.plugin.api;

import java.nio.file.Path;
import java.util.concurrent.CompletionStage;

/**
 * Somewhere documents can be saved to: adds an entry to File &gt; Save To.
 * Replaces {@code SaveProviderPlugin} (e.g. Azure).
 * <p>
 * Ocelot saves a copy of the document to a temporary file first. Saving to a
 * sink doesn't change where Save writes the document, or whether it has unsaved
 * changes.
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
	 * Sends a saved copy of the document somewhere. Runs on the event thread;
	 * return the upload as {@link PluginContext#runInBackground}.
	 *
	 * @param savedCopy the document as just saved, in a temporary file that
	 *            Ocelot deletes when the returned stage completes
	 * @param document the document; {@code displayName()} is a good default
	 *            name for the uploaded file
	 * @return completes when the copy has been sent. If it fails with a
	 *         {@link PluginException}, Ocelot shows the message.
	 */
	CompletionStage<?> save(Path savedCopy, DocumentInfo document) throws PluginException;
}
