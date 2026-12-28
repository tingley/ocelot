package com.vistatec.ocelot.extensions;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.vistatec.ocelot.events.EnrichmentsChangedEvent;
import com.vistatec.ocelot.events.ItsDocStatsRecalculateEvent;
import com.vistatec.ocelot.events.LQIAdditionEvent;
import com.vistatec.ocelot.events.RefreshSegmentView;
import com.vistatec.ocelot.events.TextAnalysisAddedEvent;
import com.vistatec.ocelot.events.api.OcelotEventQueue;
import com.vistatec.ocelot.its.model.LanguageQualityIssue;
import com.vistatec.ocelot.plugin.api.Annotation;
import com.vistatec.ocelot.plugin.api.DocumentAccess;
import com.vistatec.ocelot.plugin.api.DocumentInfo;
import com.vistatec.ocelot.plugin.api.IssueInfo;
import com.vistatec.ocelot.plugin.api.SegmentSnapshot;
import com.vistatec.ocelot.plugin.api.SegmentSnapshot.Side;
import com.vistatec.ocelot.segment.model.BaseSegmentVariant;
import com.vistatec.ocelot.segment.model.OcelotSegment;
import com.vistatec.ocelot.segment.model.SegmentVariant;
import com.vistatec.ocelot.ui.Edt;
import com.vistatec.ocelot.xliff.XLIFFDocument;

/**
 * The open document, as plugins see it. Reads and changes run on the event
 * thread, so plugins may call from any thread.
 * <p>
 * Each plugin gets its own view ({@link #forPlugin}), so Ocelot knows which
 * plugin added which annotations. The views share one {@link State}, which
 * also outlives a save ({@link #withPath}).
 */
class OpenDocument implements DocumentAccess {
	private final XLIFFDocument xliff;
	private final DocumentInfo info;
	private final OcelotEventQueue eventQueue;
	private final Function<LanguageQualityIssue, String> issueIds;
	private final State state;
	/** The plugin this view belongs to, or null for Ocelot's own. */
	private final String pluginId;

	/** What each plugin's annotations added, by segment and side. */
	private static final class State {
		final Map<String, Map<Location, List<Annotations.Added>>> added = new HashMap<>();
	}

	private record Location(int segmentNumber, Side side) {
	}

	OpenDocument(XLIFFDocument xliff, Path path, String displayName, OcelotEventQueue eventQueue,
			Function<LanguageQualityIssue, String> issueIds) {
		this(xliff, new DocumentInfo(path, displayName, xliff.getSrcLocale().toBCP47(),
				xliff.getTgtLocale().toBCP47(), xliff.getSegments().size()),
				eventQueue, issueIds, new State(), null);
	}

	private OpenDocument(XLIFFDocument xliff, DocumentInfo info, OcelotEventQueue eventQueue,
			Function<LanguageQualityIssue, String> issueIds, State state, String pluginId) {
		this.xliff = xliff;
		this.info = info;
		this.eventQueue = eventQueue;
		this.issueIds = issueIds;
		this.state = state;
		this.pluginId = pluginId;
	}

	/** This document as one plugin sees it. */
	OpenDocument forPlugin(String pluginId) {
		return new OpenDocument(xliff, info, eventQueue, issueIds, state, pluginId);
	}

	/** The same document under a new path (after Save As), keeping what plugins added. */
	OpenDocument withPath(Path path, String displayName) {
		return new OpenDocument(xliff, new DocumentInfo(path, displayName, info.sourceLanguage(),
				info.targetLanguage(), info.segmentCount()), eventQueue, issueIds, state, pluginId);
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
		String plugin = requirePlugin();
		List<Annotation> toAdd = List.copyOf(annotations);
		Edt.call(() -> {
			OcelotSegment segment = requireSegment(segmentNumber);
			BaseSegmentVariant variant = variant(segment, side);
			String language = (side == Side.TARGET ? xliff.getTgtLocale() : xliff.getSrcLocale()).getLanguage();
			// Check every annotation before changing anything.
			int length = variant.getPlainText().length();
			for (Annotation a : toAdd) {
				if (a.start() < 0 || a.start() > a.end() || a.end() > length) {
					throw new IllegalArgumentException("Annotation " + a.start() + "-" + a.end()
							+ " is outside segment " + segmentNumber + " (plain text length " + length + ")");
				}
			}
			List<Annotations.Added> added = state.added
					.computeIfAbsent(plugin, p -> new HashMap<>())
					.computeIfAbsent(new Location(segmentNumber, side), l -> new ArrayList<>());
			for (Annotation a : toAdd) {
				added.add(Annotations.add(segment, side, variant, a, plugin, language));
			}
			changed(segment);
			return null;
		});
	}

	@Override
	public void clearAnnotations(int segmentNumber, Side side) {
		String plugin = requirePlugin();
		Edt.call(() -> {
			OcelotSegment segment = requireSegment(segmentNumber);
			BaseSegmentVariant variant = variant(segment, side);
			Map<Location, List<Annotations.Added>> mine = state.added.get(plugin);
			List<Annotations.Added> added = mine == null ? null : mine.remove(new Location(segmentNumber, side));
			if (added != null && !added.isEmpty()) {
				for (Annotations.Added a : added) {
					Annotations.remove(segment, variant, a);
				}
				changed(segment);
			}
			return null;
		});
	}

	@Override
	public List<Annotation> annotations(int segmentNumber, Side side) {
		return Edt.call(() -> {
			OcelotSegment segment = requireSegment(segmentNumber);
			return Annotations.read(segment, side, variant(segment, side));
		});
	}

	private String requirePlugin() {
		if (pluginId == null) {
			throw new IllegalStateException("Annotations need a plugin's view of the document");
		}
		return pluginId;
	}

	private OcelotSegment requireSegment(int segmentNumber) {
		return find(segmentNumber).orElseThrow(
				() -> new IllegalArgumentException("No segment " + segmentNumber));
	}

	private static BaseSegmentVariant variant(OcelotSegment segment, Side side) {
		SegmentVariant v = side == Side.TARGET ? segment.getTarget() : segment.getSource();
		if (v instanceof BaseSegmentVariant base) {
			return base;
		}
		throw new IllegalArgumentException("Segment " + segment.getSegmentNumber()
				+ " has no " + side.name().toLowerCase() + " text to annotate");
	}

	/** Refreshes the views and marks the document changed. */
	private void changed(OcelotSegment segment) {
		eventQueue.post(new TextAnalysisAddedEvent());
		eventQueue.post(new ItsDocStatsRecalculateEvent(List.of(segment)));
		eventQueue.post(new RefreshSegmentView(segment.getSegmentNumber()));
		eventQueue.post(new EnrichmentsChangedEvent(segment));
	}

	@Override
	public void proposeTranslation(int segmentNumber, String plainText, String origin) {
		throw new UnsupportedOperationException("Proposed translations are not supported yet");
	}
}
