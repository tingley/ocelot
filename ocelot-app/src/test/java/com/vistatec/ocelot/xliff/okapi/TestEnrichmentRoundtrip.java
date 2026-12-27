package com.vistatec.ocelot.xliff.okapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

import com.google.common.eventbus.EventBus;
import com.vistatec.ocelot.config.OcelotJsonConfigService;
import com.vistatec.ocelot.config.OcelotJsonConfigTransferService;
import com.vistatec.ocelot.config.TestProvenanceConfig;
import com.vistatec.ocelot.events.SegmentEditEvent;
import com.vistatec.ocelot.events.api.EventBusWrapper;
import com.vistatec.ocelot.events.api.OcelotEventQueue;
import com.vistatec.ocelot.jsonld.JsonLd;
import com.vistatec.ocelot.jsonld.Triple;
import com.vistatec.ocelot.segment.model.BaseSegmentVariant;
import com.vistatec.ocelot.segment.model.OcelotSegment;
import com.vistatec.ocelot.services.OkapiXliffService;
import com.vistatec.ocelot.services.SegmentService;
import com.vistatec.ocelot.services.SegmentServiceImpl;
import com.vistatec.ocelot.services.XliffService;
import com.vistatec.ocelot.xliff.XLIFFDocument;
import com.vistatec.ocelot.xliff.freme.XliffFremeAnnotationWriter;

/**
 * Opening and saving a file with enrichments keeps them: the inline markup and
 * the linked data. Saves the way {@code OcelotApp} does, with no FREME plugin.
 */
public class TestEnrichmentRoundtrip {

	private static final String ENRICHED_12 = "/com/vistatec/ocelot/xliff/okapi/xliff1.2.enriched.xlf";
	private static final String ENRICHED_20 = "/xliff20/xliff2.0.enriched.xlf";

	private XliffService xliffService;
	private SegmentService segmentService;
	private XLIFFDocument document;

	private void open(String resource) throws Exception {
		open(new File(getClass().getResource(resource).toURI()));
	}

	private void open(File file) throws Exception {
		File cfg = new File(TestProvenanceConfig.class.getResource("test_load_provenance.json").toURI());
		OcelotEventQueue queue = new EventBusWrapper(new EventBus());
		xliffService = new OkapiXliffService(
				new OcelotJsonConfigService(new OcelotJsonConfigTransferService(cfg)), queue);
		queue.registerListener(xliffService);
		document = xliffService.parse(file);
		segmentService = new SegmentServiceImpl(queue);
		queue.registerListener(segmentService);
		segmentService.setSegments(document);
	}

	private String save() throws Exception {
		File out = File.createTempFile("ocelot-enriched", ".xlf");
		out.deleteOnExit();
		xliffService.save(document, out);
		assertTrue(XliffFremeAnnotationWriter.hasEnrichments(segmentService));
		new XliffFremeAnnotationWriter(document.getSrcLocale().toString(),
				document.getTgtLocale().toString()).saveAnnotations(out, segmentService);
		return Files.readString(out.toPath());
	}

	private String original(String resource) throws Exception {
		return Files.readString(new File(getClass().getResource(resource).toURI()).toPath());
	}

	@Test
	public void unchangedFileKeepsItsEnrichments() throws Exception {
		open(ENRICHED_20);
		assertEquals(74, enrichmentCount());
		String before = original(ENRICHED_20);
		String after = save();
		assertEquals(markers(before), markers(after));
		assertEquals(triples(before), triples(after));
	}

	@Test
	public void unchangedXliff12FileKeepsItsEnrichments() throws Exception {
		open(ENRICHED_12);
		String before = original(ENRICHED_12);
		String after = save();
		assertEquals(8, count(after, "its:taIdentRef="));
		assertEquals(count(before, "mtype=\"term\""), count(after, "mtype=\"term\""));
		assertEquals(triples(before), triples(after));
		// The sample has the old "its:any"; a save writes valid XLIFF 1.2.
		assertEquals(8, count(before, "mtype=\"its:any\""));
		assertEquals(0, count(after, "mtype=\"its:any\""));
		assertEquals(8, count(after, "mtype=\"x-its\""));
		assertEquals(count(before, "<mrk "), count(after, "<mrk "));
	}

	/** Entity markers as the W3C ITS mapping for XLIFF 1.2 writes them. */
	@Test
	public void xliff12FileWithXItsMarkersKeepsItsEnrichments() throws Exception {
		open(ENRICHED_12);
		List<String> expected = enrichmentDescriptions();
		String before = original(ENRICHED_12).replace("mtype=\"its:any\"", "mtype=\"x-its\"");
		File file = File.createTempFile("ocelot-x-its", ".xlf");
		file.deleteOnExit();
		Files.writeString(file.toPath(), before);

		open(file);
		// The same enrichments, at the same offsets, and no marker left as a code.
		assertEquals(expected, enrichmentDescriptions());
		String after = save();
		assertEquals(8, count(after, "mtype=\"x-its\""));
		assertEquals(count(before, "<mrk "), count(after, "<mrk "));
		assertEquals(triples(before), triples(after));
	}

	private List<String> enrichmentDescriptions() {
		List<String> out = new ArrayList<>();
		for (int i = 0; i < segmentService.getNumSegments(); i++) {
			OcelotSegment s = segmentService.getSegment(i);
			describe(out, i, "source", (BaseSegmentVariant) s.getSource());
			if (s.getTarget() instanceof BaseSegmentVariant t) {
				describe(out, i, "target", t);
			}
		}
		assertTrue(out.size() > 8);
		return out;
	}

	private static void describe(List<String> out, int segment, String side, BaseSegmentVariant v) {
		out.add(segment + " " + side + " " + v.getDisplayText());
		if (v.getEnirchments() != null) {
			v.getEnirchments().stream()
					.map(e -> segment + " " + side + " " + e.getType() + " " + e.getOffsetStartIdx() + "-"
							+ e.getOffsetEndIdx() + " " + e.getOffsetNoTagsStartIdx() + "-" + e.getOffsetNoTagsEndIdx())
					.sorted().forEach(out::add);
		}
	}

	@Test
	public void editedFileKeepsItsEnrichments() throws Exception {
		open(ENRICHED_20);
		for (int i = 0; i < segmentService.getNumSegments(); i++) {
			((OkapiXliffService) xliffService).updateSegment(new SegmentEditEvent(document,
					segmentService.getSegment(i), SegmentEditEvent.TARGET_CHANGED));
		}
		String before = original(ENRICHED_20);
		String after = save();
		// Editing adds provenance markers, so compare only the enrichment ones.
		assertEquals(6, count(after, "its:taIdentRef="));
		assertEquals(markers(before).get("<mrk id= ref= type=>"), markers(after).get("<mrk id= ref= type=>"));
		assertEquals(triples(before), triples(after));
	}

	private int enrichmentCount() {
		int n = 0;
		for (int i = 0; i < segmentService.getNumSegments(); i++) {
			OcelotSegment s = segmentService.getSegment(i);
			n += ((BaseSegmentVariant) s.getSource()).getEnirchments().size();
			if (s.getTarget() instanceof BaseSegmentVariant t && t.getEnirchments() != null) {
				n += t.getEnirchments().size();
			}
		}
		return n;
	}

	/** Each kind of {@code <mrk>} (its attribute names, sorted) and how many there are. */
	private static Map<String, Integer> markers(String xml) {
		Map<String, Integer> kinds = new TreeMap<>();
		Matcher m = Pattern.compile("<mrk\\b([^>]*)>").matcher(xml);
		while (m.find()) {
			List<String> names = new ArrayList<>();
			Matcher attr = Pattern.compile("([\\w:]+)=").matcher(m.group(1));
			while (attr.find()) {
				names.add(attr.group(1));
			}
			names.sort(null);
			kinds.merge("<mrk " + String.join("= ", names) + "=>", 1, Integer::sum);
		}
		return kinds;
	}

	private static Set<Triple> triples(String xml) throws Exception {
		Set<Triple> triples = new HashSet<>();
		Matcher m = Pattern.compile("<ex:json-ld[^>]*>(.*?)</ex:json-ld>", Pattern.DOTALL).matcher(xml);
		while (m.find()) {
			triples.addAll(JsonLd.read(m.group(1).replace("&quot;", "\"").replace("&lt;", "<")
					.replace("&gt;", ">").replace("&amp;", "&")));
		}
		assertTrue(triples.size() > 100);
		return triples;
	}

	private static int count(String s, String what) {
		int n = 0;
		for (int i = s.indexOf(what); i >= 0; i = s.indexOf(what, i + 1)) {
			n++;
		}
		return n;
	}
}
