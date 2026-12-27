package com.vistatec.ocelot.plugin.api;

import java.nio.file.Path;

/**
 * The open document.
 *
 * @param path where the document was opened from; for a document from a
 *            {@link DocumentSource}, the local copy
 * @param displayName file name shown to the user
 * @param sourceLanguage BCP 47
 * @param targetLanguage BCP 47
 * @param segmentCount number of segments
 */
public record DocumentInfo(Path path, String displayName, String sourceLanguage,
		String targetLanguage, int segmentCount) {
}
