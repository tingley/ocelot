package com.vistatec.ocelot.plugin.api;

import java.util.List;
import java.util.Optional;

import com.vistatec.ocelot.plugin.api.SegmentSnapshot.Side;

/**
 * Read and change the open document. Writes go through Ocelot, which records
 * provenance, marks the document dirty, updates statistics, and refreshes the
 * view. Methods may be called from any thread.
 * <p>
 * A {@code DocumentAccess} belongs to one document: after the document is
 * closed, every method throws {@link IllegalStateException}. Get the current
 * document from {@link PluginContext#document()} rather than keeping one.
 */
public interface DocumentAccess {

	DocumentInfo info();

	/** All segments, in document order. */
	List<SegmentSnapshot> segments();

	Optional<SegmentSnapshot> segment(int number);

	// ---- Annotations (FREME-style enrichment, terminology, entity linking)

	/**
	 * Adds annotations to one side of a segment. They show in the editor and the
	 * enrichment views, are written to the file as ITS Text Analysis /
	 * Terminology markup (an entity's properties as linked data), and are
	 * recorded as coming from this plugin: their annotatorsRef is
	 * {@code urn:ocelot-plugin:<plugin id>}. The document then has changes to save.
	 *
	 * @throws IllegalArgumentException if there is no such segment, or an
	 *             annotation's offsets are outside its plain text; nothing is
	 *             added then
	 */
	void addAnnotations(int segmentNumber, Side side, List<Annotation> annotations);

	/**
	 * Removes the annotations this plugin added to one side of a segment while
	 * the document has been open. Annotations that were in the file, or that
	 * another plugin added, stay, even where they are equal to this plugin's.
	 */
	void clearAnnotations(int segmentNumber, Side side);

	/**
	 * Annotations on one side of a segment, from any source (the file, plugins,
	 * the user), ordered by offset. A file can hold several terms for one span,
	 * one per entry.
	 */
	List<Annotation> annotations(int segmentNumber, Side side);

	// ---- Translation

	/**
	 * Offers a translation for a segment. Ocelot shows it with the TM matches,
	 * labeled with {@code origin}; the user decides whether to use it. This is
	 * how machine translation (e.g. FREME e-Translation) should work, rather
	 * than overwriting the target.
	 * <p>
	 * <b>Not supported yet:</b> throws {@link UnsupportedOperationException}
	 * in this version of Ocelot.
	 */
	void proposeTranslation(int segmentNumber, String plainText, String origin);

	// ---- Quality

	/**
	 * Adds an ITS issue to a segment, as if the user had created it.
	 *
	 * @return the issue with its id assigned
	 */
	IssueInfo addIssue(int segmentNumber, IssueInfo issue);
}
