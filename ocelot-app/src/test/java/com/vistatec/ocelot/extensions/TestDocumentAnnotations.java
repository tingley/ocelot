package com.vistatec.ocelot.extensions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.Before;
import org.junit.Test;

import com.google.common.eventbus.EventBus;
import com.google.common.eventbus.Subscribe;
import com.vistatec.ocelot.config.OcelotJsonConfigService;
import com.vistatec.ocelot.config.OcelotJsonConfigTransferService;
import com.vistatec.ocelot.config.TestProvenanceConfig;
import com.vistatec.ocelot.events.EnrichmentsChangedEvent;
import com.vistatec.ocelot.events.api.EventBusWrapper;
import com.vistatec.ocelot.events.api.OcelotEventQueue;
import com.vistatec.ocelot.its.model.TextAnalysisMetaData;
import com.vistatec.ocelot.plugin.api.Annotation;
import com.vistatec.ocelot.plugin.api.SegmentSnapshot.Side;
import com.vistatec.ocelot.segment.model.BaseSegmentVariant;
import com.vistatec.ocelot.segment.model.OcelotSegment;
import com.vistatec.ocelot.segment.model.enrichment.Enrichment;
import com.vistatec.ocelot.services.OkapiXliffService;
import com.vistatec.ocelot.services.SegmentService;
import com.vistatec.ocelot.services.SegmentServiceImpl;
import com.vistatec.ocelot.services.XliffService;
import com.vistatec.ocelot.xliff.XLIFFDocument;
import com.vistatec.ocelot.xliff.freme.XliffFremeAnnotationWriter;

public class TestDocumentAnnotations {

	private static final String RDFS_LABEL = "http://www.w3.org/2000/01/rdf-schema#label";
	private static final String DBO_ABSTRACT = "http://dbpedia.org/ontology/abstract";
	private static final String FOAF_HOMEPAGE = "http://xmlns.com/foaf/0.1/homepage";

	private OcelotEventQueue eventQueue;
	private XliffService xliffService;
	private XLIFFDocument xliff;
	private OpenDocument document;
	private final List<EnrichmentsChangedEvent> changes = new ArrayList<>();

	/** "Pc element <pc id="pc1">Important</pc> #1." */
	private OcelotSegment segment;

	@Before
	public void open() throws Exception {
		open(new File(getClass().getResource("/com/vistatec/ocelot/xliff/okapi/xliff2.0.not-enriched-small.xlf").toURI()));
	}

	private void open(File file) throws Exception {
		File cfg = new File(TestProvenanceConfig.class.getResource("test_empty_provenance.json").toURI());
		eventQueue = new EventBusWrapper(new EventBus());
		xliffService = new OkapiXliffService(new OcelotJsonConfigService(new OcelotJsonConfigTransferService(cfg)),
				eventQueue);
		eventQueue.registerListener(xliffService);
		eventQueue.registerListener(new com.vistatec.ocelot.events.api.OcelotEventQueueListener() {
			@Subscribe
			public void changed(EnrichmentsChangedEvent e) {
				changes.add(e);
			}
		});
		xliff = xliffService.parse(file);
		document = new OpenDocument(xliff, file.toPath(), file.getName(), eventQueue, lqi -> "issue");
		segment = xliff.getSegments().stream()
				.filter(s -> ((BaseSegmentVariant) s.getSource()).getPlainText().startsWith("Pc element"))
				.findFirst().orElseThrow();
		assertEquals("Pc element Important #1.", source().getPlainText());
		assertTrue(source().getDisplayText().contains("<"));
	}

	private BaseSegmentVariant source() {
		return (BaseSegmentVariant) segment.getSource();
	}

	private static Annotation.Entity entity(int start, int end) {
		return new Annotation.Entity(start, end, "http://dbpedia.org/resource/Importance",
				List.of("http://ex.org/Concept"), Optional.of(0.9), List.of(
						new Annotation.Property(RDFS_LABEL, "Importance", false, Optional.of("en")),
						new Annotation.Property(DBO_ABSTRACT, "Being important.", false, Optional.of("en")),
						new Annotation.Property(FOAF_HOMEPAGE, "http://ex.org/importance", true, Optional.empty())));
	}

	private static Annotation.Term term(int start, int end) {
		return new Annotation.Term(start, end, "http://ex.org/terms/element", List.of("element"),
				List.of("élément"), Optional.of("chemistry"), Optional.of("A pure substance."));
	}

	/** The text an enrichment covers, by its offsets into the display text. */
	private String displayed(Enrichment e) {
		return source().getDisplayText().substring(e.getOffsetStartIdx(), e.getOffsetEndIdx());
	}

	@Test
	public void addedAnnotationsReadBack() {
		Annotation.Term elementTerm = term(3, 10); // before the tags
		Annotation.Entity important = entity(11, 20); // inside <pc>
		document.forPlugin("p1").addAnnotations(segment.getSegmentNumber(), Side.SOURCE,
				List.of(important, elementTerm));

		assertEquals(List.of(elementTerm, important),
				document.annotations(segment.getSegmentNumber(), Side.SOURCE));
		// The display offsets skip the tags, both ways.
		for (Enrichment e : source().getEnirchments()) {
			String expected = e.getOffsetNoTagsStartIdx() == 3 ? "element" : "Important";
			assertEquals(expected, displayed(e));
		}
		// ITS metadata, as the views and the writer use it.
		TextAnalysisMetaData ta = segment.getTextAnalysis().get(0);
		assertEquals("Important", ta.getEntity());
		assertEquals("http://dbpedia.org/resource/Importance", ta.getTaIdentRef());
		assertEquals("urn:ocelot-plugin:p1", ta.getTaAnnotatorsRef());
		assertEquals("element", segment.getTerms().get(0).getTerm());
		assertEquals(1, changes.size());
		assertEquals(segment, changes.get(0).getSegment());
	}

	@Test
	public void annotationAfterTheTagsMapsPastThem() {
		document.forPlugin("p1").addAnnotations(segment.getSegmentNumber(), Side.SOURCE, List.of(term(21, 24)));
		assertEquals("#1.", displayed(source().getEnirchments().iterator().next()));
		assertEquals(21, document.annotations(segment.getSegmentNumber(), Side.SOURCE).get(0).start());
	}

	@Test
	public void clearRemovesOnlyThatPluginsAnnotations() {
		int n = segment.getSegmentNumber();
		document.forPlugin("p1").addAnnotations(n, Side.SOURCE, List.of(entity(11, 20)));
		document.forPlugin("p2").addAnnotations(n, Side.SOURCE, List.of(term(3, 10)));

		document.forPlugin("p1").clearAnnotations(n, Side.SOURCE);
		assertEquals(List.of(term(3, 10)), document.annotations(n, Side.SOURCE));
		assertTrue(segment.getTextAnalysis().isEmpty());
		assertEquals(1, segment.getTerms().size());

		// A view made later (e.g. after a save) still knows what p2 added.
		document.withPath(new File("renamed.xlf").toPath(), "renamed.xlf").forPlugin("p2")
				.clearAnnotations(n, Side.SOURCE);
		assertEquals(List.of(), document.annotations(n, Side.SOURCE));
		assertTrue(segment.getTerms().isEmpty());
		assertEquals(4, changes.size());
	}

	@Test
	public void clearingDoesNotRemoveAnnotationsThatWereAlreadyThere() {
		int n = segment.getSegmentNumber();
		document.forPlugin("p1").addAnnotations(n, Side.SOURCE, List.of(term(3, 10)));
		document.forPlugin("p2").addAnnotations(n, Side.SOURCE, List.of(term(3, 10)));
		document.forPlugin("p2").clearAnnotations(n, Side.SOURCE);
		assertEquals(List.of(term(3, 10)), document.annotations(n, Side.SOURCE));
		assertEquals(1, segment.getTerms().size());
	}

	@Test
	public void badRequestsChangeNothing() {
		int n = segment.getSegmentNumber();
		OpenDocument p1 = document.forPlugin("p1");
		assertThrows(IllegalArgumentException.class,
				() -> p1.addAnnotations(n, Side.SOURCE, List.of(term(3, 10), term(20, 99))));
		assertThrows(IllegalArgumentException.class,
				() -> p1.addAnnotations(9999, Side.SOURCE, List.of(term(3, 10))));
		assertThrows(IllegalStateException.class,
				() -> document.addAnnotations(n, Side.SOURCE, List.of(term(3, 10))));
		assertEquals(List.of(), document.annotations(n, Side.SOURCE));
		assertTrue(changes.isEmpty());
	}

	@Test
	public void addedAnnotationsAreSavedAndReadBack() throws Exception {
		int n = segment.getSegmentNumber();
		document.forPlugin("p1").addAnnotations(n, Side.SOURCE, List.of(entity(11, 20), term(3, 10)));
		SegmentService segments = new SegmentServiceImpl(eventQueue);
		segments.setSegments(xliff);
		assertTrue(XliffFremeAnnotationWriter.hasEnrichments(segments));
		File saved = File.createTempFile("ocelot-annotations", ".xlf");
		saved.deleteOnExit();
		xliffService.save(xliff, saved);
		new XliffFremeAnnotationWriter(xliff.getSrcLocale().toString(), xliff.getTgtLocale().toString())
				.saveAnnotations(saved, segments);

		changes.clear();
		open(saved);
		List<Annotation> read = document.annotations(segment.getSegmentNumber(), Side.SOURCE);
		assertEquals(2, read.size());
		Annotation.Entity entity = (Annotation.Entity) read.stream()
				.filter(a -> a instanceof Annotation.Entity).findFirst().orElseThrow();
		assertEquals(11, entity.start());
		assertEquals(20, entity.end());
		assertEquals("http://dbpedia.org/resource/Importance", entity.entityUri());
		assertEquals(new java.util.HashSet<>(entity(11, 20).properties()),
				new java.util.HashSet<>(entity.properties()));
		Annotation.Term term = (Annotation.Term) read.stream()
				.filter(a -> a instanceof Annotation.Term).findFirst().orElseThrow();
		assertEquals(3, term.start());
		assertEquals("http://ex.org/terms/element", term.termInfoUri());
	}

	@Test
	public void readsAnnotationsFromAFile() throws Exception {
		File enriched = new File(getClass().getResource("/xliff20/xliff2.0.enriched.xlf").toURI());
		XLIFFDocument doc = xliffService.parse(enriched);
		OpenDocument opened = new OpenDocument(doc, enriched.toPath(), enriched.getName(), eventQueue, lqi -> "x");
		int entities = 0;
		int withProperties = 0;
		int terms = 0;
		for (OcelotSegment s : doc.getSegments()) {
			for (Side side : Side.values()) {
				for (Annotation a : opened.annotations(s.getSegmentNumber(), side)) {
					String plain = ((BaseSegmentVariant) (side == Side.SOURCE ? s.getSource() : s.getTarget()))
							.getPlainText();
					assertTrue(a.start() >= 0 && a.end() <= plain.length() && a.start() < a.end());
					if (a instanceof Annotation.Entity e) {
						entities++;
						withProperties += e.properties().isEmpty() ? 0 : 1;
					} else {
						terms++;
					}
				}
			}
		}
		// Three in sources and three in targets.
		assertEquals(6, entities);
		assertEquals(6, withProperties);
		assertTrue("terms: " + terms, terms > 10);
	}
}
