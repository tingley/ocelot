package com.vistatec.ocelot.tm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javax.swing.SwingUtilities;

import org.junit.Before;
import org.junit.Test;

import com.google.common.eventbus.EventBus;
import com.google.common.eventbus.Subscribe;
import com.vistatec.ocelot.events.RefreshSegmentView;
import com.vistatec.ocelot.events.SegmentSelectionEvent;
import com.vistatec.ocelot.events.SegmentTargetUpdateFromMatchEvent;
import com.vistatec.ocelot.events.api.EventBusWrapper;
import com.vistatec.ocelot.events.api.OcelotEventQueue;
import com.vistatec.ocelot.events.api.OcelotEventQueueListener;
import com.vistatec.ocelot.segment.model.OcelotSegment;
import com.vistatec.ocelot.segment.model.SegmentAtom;
import com.vistatec.ocelot.segment.model.SimpleSegment;
import com.vistatec.ocelot.segment.model.SimpleSegmentVariant;
import com.vistatec.ocelot.tm.okapi.PensieveTmMatch;

import net.sf.okapi.common.resource.TextFragment;
import net.sf.okapi.tm.pensieve.common.TmHit;
import net.sf.okapi.tm.pensieve.common.TranslationUnit;
import net.sf.okapi.tm.pensieve.common.TranslationUnitVariant;

/** Searching the TMs for the selected segment, without any panel. */
public class TestTmSearches {

	/** Matches whose target is the source text, scored 90 and 70; or it blocks first, or fails. */
	private class FakeTm implements TmService {
		volatile CountDownLatch gate;
		volatile boolean fail;
		final List<String> searched = Collections.synchronizedList(new ArrayList<>());

		@Override
		public List<TmMatch> getFuzzyTermMatches(List<SegmentAtom> segment) throws IOException {
			String text = segment.get(0).getData();
			searched.add(text);
			CountDownLatch g = gate;
			if (g != null) {
				try {
					g.await(5, TimeUnit.SECONDS);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			}
			if (fail) {
				throw new IOException("index gone");
			}
			return new ArrayList<>(List.of(match(text + " (70)", 70), match(text + " (90)", 90)));
		}

		@Override
		public List<TmMatch> getConcordanceMatches(List<SegmentAtom> segment) {
			return List.of();
		}
	}

	private static TmMatch match(String target, float score) {
		TmHit hit = new TmHit();
		TranslationUnit tu = new TranslationUnit();
		tu.setSource(new TranslationUnitVariant(null, new TextFragment("src")));
		tu.setTarget(new TranslationUnitVariant(null, new TextFragment(target)));
		hit.setTu(tu);
		hit.setScore(score);
		return new PensieveTmMatch("tm", hit);
	}

	/** What the panel would be told. */
	private class Recorder implements TmSearches.Listener {
		final List<String> calls = new ArrayList<>();
		final List<List<TmMatch>> results = new ArrayList<>();
		volatile CountDownLatch found = new CountDownLatch(1);

		@Override
		public void searching(OcelotSegment segment) {
			calls.add("searching " + segment.getSegmentNumber());
		}

		@Override
		public void found(OcelotSegment segment, List<TmMatch> matches) {
			assertTrue("delivered on the event thread", SwingUtilities.isEventDispatchThread());
			calls.add("found " + segment.getSegmentNumber());
			results.add(matches);
			found.countDown();
		}
	}

	private final FakeTm tm = new FakeTm();
	private final Recorder panel = new Recorder();
	private final List<SegmentTargetUpdateFromMatchEvent> updates = new ArrayList<>();
	private OcelotEventQueue events;
	private TmSearches searches;

	public class Updates implements OcelotEventQueueListener {
		@Subscribe
		public void updated(SegmentTargetUpdateFromMatchEvent e) {
			updates.add(e);
		}
	}

	@Before
	public void setUp() {
		events = new EventBusWrapper(new EventBus());
		searches = new TmSearches(tm, events);
		searches.setListener(panel);
		events.registerListener(searches);
		events.registerListener(new Updates());
	}

	private static OcelotSegment segment(int n) {
		return new SimpleSegment.Builder().segmentNumber(n).source("source " + n).target("").build();
	}

	private void select(OcelotSegment seg) throws Exception {
		SwingUtilities.invokeAndWait(() -> events.post(new SegmentSelectionEvent(null, seg)));
	}

	/** Waits for the search thread, then for what it handed to the event thread. */
	private void settle() throws Exception {
		assertTrue(panel.found.await(5, TimeUnit.SECONDS));
		Thread.sleep(100);
		SwingUtilities.invokeAndWait(() -> {
		});
	}

	@Test
	public void matchesForTheSelectedSegmentAreDeliveredBestFirst() throws Exception {
		select(segment(1));
		settle();
		assertEquals(List.of("searching 1", "found 1"), panel.calls);
		List<TmMatch> found = panel.results.get(0);
		assertEquals(90, found.get(0).getMatchScore(), 0);
		assertEquals(70, found.get(1).getMatchScore(), 0);
	}

	@Test
	public void onlyTheLatestSelectionsMatchesAreDelivered() throws Exception {
		tm.gate = new CountDownLatch(1); // the first search is slow
		select(segment(1));
		for (int i = 0; i < 100 && tm.searched.isEmpty(); i++) {
			Thread.sleep(20); // until segment 1's search is under way
		}
		select(segment(2));
		select(segment(3));
		tm.gate.countDown();
		settle();
		assertEquals(List.of("searching 1", "searching 2", "searching 3", "found 3"), panel.calls);
		// Segment 2's search never ran: it was stale before it started.
		assertEquals(List.of("source 1", "source 3"), tm.searched);
	}

	@Test
	public void selectingTheSameSegmentAgainDoesntSearchAgain() throws Exception {
		OcelotSegment one = segment(1);
		select(one);
		settle();
		select(one);
		Thread.sleep(200);
		assertEquals(1, tm.searched.size());
	}

	@Test
	public void aChangedSegmentIsSearchedAgain() throws Exception {
		select(segment(1));
		settle();
		panel.found = new CountDownLatch(1);
		SwingUtilities.invokeAndWait(() -> events.post(new RefreshSegmentView(2))); // not the selected one
		SwingUtilities.invokeAndWait(() -> events.post(new RefreshSegmentView(1)));
		settle();
		assertEquals(2, tm.searched.size());
	}

	@Test
	public void aFailedSearchDeliversNoMatches() throws Exception {
		tm.fail = true;
		select(segment(1));
		settle();
		assertTrue(panel.results.get(0).isEmpty());
	}

	@Test
	public void usingAMatchUpdatesTheSelectedSegmentsTarget() throws Exception {
		OcelotSegment one = segment(1);
		select(one);
		settle();
		searches.useMatch(new SimpleSegmentVariant("la cible"));
		assertEquals(1, updates.size());
		assertSame(one, updates.get(0).getSegment());
		assertEquals("la cible", updates.get(0).getUpdatedTarget().getDisplayText());
	}
}
