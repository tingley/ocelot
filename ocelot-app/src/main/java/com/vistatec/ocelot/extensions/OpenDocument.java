package com.vistatec.ocelot.extensions;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.vistatec.ocelot.events.LQIAdditionEvent;
import com.vistatec.ocelot.events.api.OcelotEventQueue;
import com.vistatec.ocelot.its.model.LanguageQualityIssue;
import com.vistatec.ocelot.plugin.api.Annotation;
import com.vistatec.ocelot.plugin.api.DocumentAccess;
import com.vistatec.ocelot.plugin.api.DocumentInfo;
import com.vistatec.ocelot.plugin.api.IssueInfo;
import com.vistatec.ocelot.plugin.api.SegmentSnapshot;
import com.vistatec.ocelot.plugin.api.SegmentSnapshot.Side;
import com.vistatec.ocelot.segment.model.OcelotSegment;
import com.vistatec.ocelot.xliff.XLIFFDocument;

/**
 * The open document, as plugins see it. Reads and changes run on the event
 * thread, so plugins may call from any thread.
 */
class OpenDocument implements DocumentAccess {
	private final XLIFFDocument xliff;
	private final DocumentInfo info;
	private final OcelotEventQueue eventQueue;
	private final Function<LanguageQualityIssue, String> issueIds;

	OpenDocument(XLIFFDocument xliff, Path path, String displayName, OcelotEventQueue eventQueue,
			Function<LanguageQualityIssue, String> issueIds) {
		this.xliff = xliff;
		this.eventQueue = eventQueue;
		this.issueIds = issueIds;
		this.info = new DocumentInfo(path, displayName, xliff.getSrcLocale().toBCP47(),
				xliff.getTgtLocale().toBCP47(), xliff.getSegments().size());
	}

	XLIFFDocument xliff() {
		return xliff;
	}

	@Override
	public DocumentInfo info() {
		return info;
	}

	@Override
	public List<SegmentSnapshot> segments() {
		return Edt.call(() -> xliff.getSegments().stream()
				.map(s -> Snapshots.segment(s, issueIds))
				.collect(Collectors.toList()));
	}

	@Override
	public Optional<SegmentSnapshot> segment(int number) {
		return Edt.call(() -> find(number).map(s -> Snapshots.segment(s, issueIds)));
	}

	SegmentSnapshot snapshot(OcelotSegment segment) {
		return Snapshots.segment(segment, issueIds);
	}

	private Optional<OcelotSegment> find(int number) {
		List<OcelotSegment> segments = xliff.getSegments();
		// Segments are numbered from 1 in document order; check before trusting it.
		if (number >= 1 && number <= segments.size()
				&& segments.get(number - 1).getSegmentNumber() == number) {
			return Optional.of(segments.get(number - 1));
		}
		return segments.stream().filter(s -> s.getSegmentNumber() == number).findFirst();
	}

	@Override
	public IssueInfo addIssue(int segmentNumber, IssueInfo issue) {
		return Edt.call(() -> {
			OcelotSegment segment = find(segmentNumber).orElseThrow(
					() -> new IllegalArgumentException("No segment " + segmentNumber));
			LanguageQualityIssue lqi = Snapshots.toLqi(issue);
			eventQueue.post(new LQIAdditionEvent(lqi, segment));
			return Snapshots.issue(lqi, issueIds.apply(lqi));
		});
	}

	@Override
	public void addAnnotations(int segmentNumber, Side side, List<Annotation> annotations) {
		throw new UnsupportedOperationException("Annotations are not supported yet");
	}

	@Override
	public void clearAnnotations(int segmentNumber, Side side) {
		throw new UnsupportedOperationException("Annotations are not supported yet");
	}

	@Override
	public List<Annotation> annotations(int segmentNumber, Side side) {
		throw new UnsupportedOperationException("Annotations are not supported yet");
	}

	@Override
	public void proposeTranslation(int segmentNumber, String plainText, String origin) {
		throw new UnsupportedOperationException("Proposed translations are not supported yet");
	}
}
