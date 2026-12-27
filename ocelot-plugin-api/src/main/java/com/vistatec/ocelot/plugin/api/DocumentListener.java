package com.vistatec.ocelot.plugin.api;

/**
 * Notified as the user works. Replaces {@code SegmentPlugin}, and the
 * {@code onOpenFile} parts of {@code ReportPlugin} and {@code QualityPlugin}.
 * All methods are optional.
 */
public interface DocumentListener extends OcelotExtension {

	default void documentOpened(DocumentAccess document) {
	}

	/** After the document has been written to {@code document.info().path()}. */
	default void documentSaved(DocumentAccess document) {
	}

	/** The document is about to close; it is still readable. */
	default void documentClosing(DocumentAccess document) {
	}

	/** The user started editing a segment's target. */
	default void segmentEntered(SegmentSnapshot segment) {
	}

	/** The user finished editing a segment's target; {@code segment} has the new text. */
	default void segmentExited(SegmentSnapshot segment) {
	}
}
