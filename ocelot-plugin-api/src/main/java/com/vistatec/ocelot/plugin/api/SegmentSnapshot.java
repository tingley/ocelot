package com.vistatec.ocelot.plugin.api;

import java.util.List;
import java.util.Optional;

/**
 * An immutable copy of one segment, taken when the plugin asked for it.
 * Replaces {@code OcelotSegment}, which is mutable and pulls in the editor and
 * Okapi.
 *
 * @param number Ocelot's 1-based segment number, used to address the segment
 *            in {@link DocumentAccess}
 * @param unitId XLIFF trans-unit / unit id
 * @param segmentId XLIFF segment id, if the format has one
 * @param source source text
 * @param target target text; empty if there is no target
 * @param originalTarget target as it was when the file was opened, if it has
 *            been edited since
 * @param translatable false for segments marked translate="no"
 * @param editable false for segments the user can't edit (e.g. locked by state)
 * @param issues ITS Localization Quality Issues on the segment
 * @param provenance ITS Provenance records on the segment
 */
public record SegmentSnapshot(int number, String unitId, Optional<String> segmentId,
		Text source, Optional<Text> target, Optional<Text> originalTarget,
		boolean translatable, boolean editable, List<IssueInfo> issues,
		List<ProvenanceInfo> provenance) {

	public SegmentSnapshot {
		issues = List.copyOf(issues);
		provenance = List.copyOf(provenance);
	}

	/** Which side of a segment something applies to. */
	public enum Side {
		SOURCE, TARGET
	}

	/**
	 * Segment text.
	 *
	 * @param plain text with inline codes removed. All offsets in the API
	 *            index into this.
	 * @param display text as the editor shows it, with inline codes as tag
	 *            placeholders like {@code <x1/>}. For showing to the user only;
	 *            the placeholder format may change.
	 */
	public record Text(String plain, String display) {
	}
}
