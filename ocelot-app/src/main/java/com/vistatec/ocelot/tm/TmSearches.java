package com.vistatec.ocelot.tm;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.SwingUtilities;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.common.eventbus.Subscribe;
import com.google.inject.Inject;
import com.vistatec.ocelot.events.OpenFileEvent;
import com.vistatec.ocelot.events.RefreshSegmentView;
import com.vistatec.ocelot.events.SegmentSelectionEvent;
import com.vistatec.ocelot.events.SegmentTargetUpdateFromMatchEvent;
import com.vistatec.ocelot.events.api.OcelotEventQueue;
import com.vistatec.ocelot.events.api.OcelotEventQueueListener;
import com.vistatec.ocelot.segment.model.BaseSegmentVariant;
import com.vistatec.ocelot.segment.model.OcelotSegment;
import com.vistatec.ocelot.segment.model.SegmentAtom;
import com.vistatec.ocelot.segment.model.SegmentVariant;
import com.vistatec.ocelot.segment.model.enrichment.TranslationEnrichment;
import com.vistatec.ocelot.segment.model.okapi.TextContainerVariant;
import com.vistatec.ocelot.tm.okapi.PensieveTmMatch;
import com.vistatec.ocelot.xliff.XLIFFDocument;

import net.sf.okapi.common.LocaleId;
import net.sf.okapi.common.resource.TextContainer;
import net.sf.okapi.common.resource.TextFragment;
import net.sf.okapi.tm.pensieve.common.TmHit;
import net.sf.okapi.tm.pensieve.common.TranslationUnit;
import net.sf.okapi.tm.pensieve.common.TranslationUnitVariant;

/**
 * Finds TM matches for the selected segment, and applies a chosen one. No
 * Swing components: the Translations panel ({@code TmGuiMatchController})
 * listens, and only shows what it's told.
 * <p>
 * Searches run on one background thread (each takes tens of milliseconds with
 * a large TM), and only the latest selection's results are delivered, on the
 * event thread.
 */
public class TmSearches implements OcelotEventQueueListener {
	private static final Logger LOG = LoggerFactory.getLogger(TmSearches.class);

	/** Hears about searches for the selected segment, on the event thread. */
	public interface Listener {
		/** A search for this segment has started. */
		void searching(OcelotSegment segment);

		/** The matches for this segment, best first; empty if none. */
		void found(OcelotSegment segment, List<TmMatch> matches);
	}

	private static final Listener NOBODY = new Listener() {
		@Override
		public void searching(OcelotSegment segment) {
		}

		@Override
		public void found(OcelotSegment segment, List<TmMatch> matches) {
		}
	};

	private final TmService tmService;
	private final OcelotEventQueue eventQueue;

	private final ExecutorService searches = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "TM search");
		t.setDaemon(true);
		return t;
	});

	/** Counts searches, so only the latest one's results are delivered. */
	private final AtomicInteger latestSearch = new AtomicInteger();

	private volatile Listener listener = NOBODY;
	private XLIFFDocument xliff;
	private OcelotSegment selected;

	@Inject
	public TmSearches(TmService tmService, OcelotEventQueue eventQueue) {
		this.tmService = tmService;
		this.eventQueue = eventQueue;
	}

	/** Sets who hears about searches (the Translations panel). */
	public void setListener(Listener listener) {
		this.listener = listener != null ? listener : NOBODY;
	}

	@Subscribe
	public void openFile(OpenFileEvent e) {
		this.xliff = e.getDocument();
	}

	@Subscribe
	public void segmentSelected(SegmentSelectionEvent e) {
		OcelotSegment segment = e.getSegment();
		if (segment != null && !segment.equals(selected)) {
			selected = segment;
			search(segment);
		}
	}

	/** The selected segment changed: search again. */
	@Subscribe
	public void segmentRefreshed(RefreshSegmentView e) {
		if (selected != null && selected.getSegmentNumber() == e.getSegmentNumber()) {
			search(selected);
		}
	}

	/** The segment the matches are for, or null. */
	public OcelotSegment selectedSegment() {
		return selected;
	}

	/** Replaces the selected segment's target with a match's target. */
	public void useMatch(SegmentVariant matchTarget) {
		if (selected != null) {
			SegmentVariant target = new TextContainerVariant(new TextContainer(matchTarget.getDisplayText()));
			eventQueue.post(new SegmentTargetUpdateFromMatchEvent(xliff, selected, target));
		}
	}

	private void search(OcelotSegment segment) {
		listener.searching(segment);
		List<SegmentAtom> atoms = new ArrayList<>(segment.getSource().getAtoms());
		TmMatch fremeMatch = fremeMatch(segment);
		int search = latestSearch.incrementAndGet();
		searches.execute(() -> {
			if (search != latestSearch.get()) {
				return; // another segment was selected while this one waited
			}
			List<TmMatch> matches = fuzzyMatches(atoms);
			if (fremeMatch != null) {
				matches.add(0, fremeMatch);
			}
			SwingUtilities.invokeLater(() -> {
				if (search == latestSearch.get()) { // else too late: another is selected
					listener.found(segment, matches);
				}
			});
		});
	}

	/** Fuzzy matches, best first; none if the search fails. */
	List<TmMatch> fuzzyMatches(List<SegmentAtom> atoms) {
		List<TmMatch> matches = new ArrayList<>();
		try {
			matches.addAll(tmService.getFuzzyTermMatches(atoms));
		} catch (IOException | RuntimeException e) {
			LOG.warn("Error while retrieving fuzzy matches.", e);
		}
		// Equal scores in no particular order (the sort is stable).
		Collections.shuffle(matches);
		matches.sort(Comparator.comparingDouble(TmMatch::getMatchScore).reversed());
		return matches;
	}

	/** The segment's machine translation from enrichment, as a match, or null. */
	private static TmMatch fremeMatch(OcelotSegment segment) {
		if (!(segment.getSource() instanceof BaseSegmentVariant)) {
			return null;
		}
		TranslationEnrichment transEnrich = ((BaseSegmentVariant) segment.getSource()).getTranslationEnrichment();
		if (transEnrich == null) {
			return null;
		}
		TmHit hit = new TmHit();
		TranslationUnit tu = new TranslationUnit();
		tu.setTarget(new TranslationUnitVariant(new LocaleId(transEnrich.getLanguage()),
				new TextFragment(transEnrich.getTranslation())));
		tu.setSource(new TranslationUnitVariant(null, new TextFragment(segment.getSource().getDisplayText())));
		hit.setTu(tu);
		hit.setScore(100f);
		return new PensieveTmMatch("FREME e-Translation", hit);
	}
}
