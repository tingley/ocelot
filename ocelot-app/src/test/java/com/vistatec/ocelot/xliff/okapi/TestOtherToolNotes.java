package com.vistatec.ocelot.xliff.okapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.google.common.eventbus.EventBus;
import com.vistatec.ocelot.config.OcelotJsonConfigService;
import com.vistatec.ocelot.config.OcelotJsonConfigTransferService;
import com.vistatec.ocelot.config.TestProvenanceConfig;
import com.vistatec.ocelot.events.SegmentNoteEditEvent;
import com.vistatec.ocelot.events.api.EventBusWrapper;
import com.vistatec.ocelot.segment.model.OcelotSegment;
import com.vistatec.ocelot.segment.model.okapi.Note;
import com.vistatec.ocelot.services.OkapiXliffService;
import com.vistatec.ocelot.xliff.XLIFFDocument;

/**
 * Notes from other tools are read, for display, but saving only ever changes
 * Ocelot's own note.
 */
public class TestOtherToolNotes {

	private static final String XLIFF_12 = """
			<?xml version="1.0" encoding="UTF-8"?>
			<xliff version="1.2" xmlns="urn:oasis:names:tc:xliff:document:1.2">
			<file original="f.txt" source-language="en" target-language="fr" datatype="plaintext">
			<body>
			<trans-unit id="1"><source>Hello</source><target>Bonjour</target>
			<note from="developer">Greeting on the home page</note>
			<note>Max 10 characters</note>
			</trans-unit>
			<trans-unit id="2"><source>Bye</source><target>Au revoir</target>
			<note from="developer">Footer</note>
			<note from="ocelot">Check this</note>
			</trans-unit>
			</body>
			</file>
			</xliff>
			""";

	private static final String XLIFF_20 = """
			<?xml version="1.0" encoding="UTF-8"?>
			<xliff xmlns="urn:oasis:names:tc:xliff:document:2.0" version="2.0" srcLang="en" trgLang="fr">
			<file id="f1">
			<unit id="u1">
			<notes>
			<note id="dev1" category="developer">About the first sentence</note>
			<note id="dev2">About the whole unit</note>
			</notes>
			<segment id="s1"><source><mrk id="m1" type="comment" ref="#n=dev1">One.</mrk></source><target>Un.</target></segment>
			<segment id="s2"><source>Two.</source><target>Deux.</target></segment>
			</unit>
			<unit id="u2">
			<notes><note category="context">Single</note></notes>
			<segment id="s3"><source>Three.</source><target>Trois.</target></segment>
			</unit>
			</file>
			</xliff>
			""";

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private OkapiXliffService xliffService;

	@Before
	public void setUp() throws Exception {
		File config = new File(TestProvenanceConfig.class.getResource("test_empty_provenance.json").toURI());
		xliffService = new OkapiXliffService(
				new OcelotJsonConfigService(new OcelotJsonConfigTransferService(config)),
				new EventBusWrapper(new EventBus()));
	}

	private XLIFFDocument parse(String content) throws Exception {
		File f = folder.newFile();
		Files.writeString(f.toPath(), content, StandardCharsets.UTF_8);
		return xliffService.parse(f);
	}

	private File save(XLIFFDocument doc) throws Exception {
		File f = folder.newFile();
		xliffService.save(doc, f);
		return f;
	}

	private void editOcelotNote(XLIFFDocument doc, OcelotSegment seg, String content) {
		seg.getNotes().editNote(content, String.valueOf(seg.getSegmentNumber()));
		xliffService.updateNotes(new SegmentNoteEditEvent(doc, seg));
	}

	private static List<String> others(OcelotSegment seg) {
		return seg.getNotes().getOtherNotes().stream()
				.map(n -> (n.getFrom() == null ? "" : n.getFrom() + ": ") + n.getContent()).toList();
	}

	private static String ocelotNote(OcelotSegment seg) {
		Note n = seg.getNotes() == null ? null : seg.getNotes().getOcelotNote();
		return n == null ? null : n.getContent();
	}

	private static int count(String haystack, String needle) {
		Matcher m = Pattern.compile(Pattern.quote(needle)).matcher(haystack);
		int n = 0;
		while (m.find()) {
			n++;
		}
		return n;
	}

	@Test
	public void xliff12ReadsOtherNotes() throws Exception {
		XLIFFDocument doc = parse(XLIFF_12);
		List<OcelotSegment> segs = doc.getSegments();
		assertEquals(List.of("developer: Greeting on the home page", "Max 10 characters"), others(segs.get(0)));
		assertNull(ocelotNote(segs.get(0)));
		assertEquals(List.of("developer: Footer"), others(segs.get(1)));
		assertEquals("Check this", ocelotNote(segs.get(1)));
	}

	@Test
	public void xliff12SaveLeavesOtherNotesAlone() throws Exception {
		XLIFFDocument doc = parse(XLIFF_12);
		List<OcelotSegment> segs = doc.getSegments();
		editOcelotNote(doc, segs.get(0), "Reviewed");
		editOcelotNote(doc, segs.get(1), "");
		String saved = Files.readString(save(doc).toPath());

		assertTrue(saved, saved.contains("<note from=\"developer\">Greeting on the home page</note>"));
		assertTrue(saved, saved.contains("<note>Max 10 characters</note>"));
		assertTrue(saved, saved.contains("<note from=\"developer\">Footer</note>"));
		assertTrue(saved, saved.contains("<note from=\"ocelot\">Reviewed</note>"));
		assertFalse(saved, saved.contains("Check this"));

		XLIFFDocument reread = parse(saved);
		assertEquals("Reviewed", ocelotNote(reread.getSegments().get(0)));
		assertEquals(2, others(reread.getSegments().get(0)).size());
		// A deleted 1.2 note is saved empty (<note from="ocelot"/>), not removed.
		String deleted = ocelotNote(reread.getSegments().get(1));
		assertTrue(deleted, deleted == null || deleted.isEmpty());
		assertEquals(List.of("developer: Footer"), others(reread.getSegments().get(1)));
	}

	@Test
	public void xliff20AssignsNotesToSegments() throws Exception {
		List<OcelotSegment> segs = parse(XLIFF_20).getSegments();
		// dev1 is s1's (its marker points at it); dev2 belongs to no segment, so the first shows it.
		assertEquals(List.of("developer: About the first sentence", "About the whole unit"), others(segs.get(0)));
		assertEquals(List.of(), others(segs.get(1)));
		assertEquals(List.of("context: Single"), others(segs.get(2)));
	}

	/** Ocelot's note is found by its own marker, whichever marker comes first. */
	@Test
	public void xliff20FindsOcelotNoteAfterAnotherMarker() throws Exception {
		String xliff = """
				<?xml version="1.0" encoding="UTF-8"?>
				<xliff xmlns="urn:oasis:names:tc:xliff:document:2.0" version="2.0" srcLang="en" trgLang="fr">
				<file id="f1">
				<unit id="u1">
				<notes>
				<note id="dev1" category="developer">Theirs</note>
				<note id="ocelot-1">Mine</note>
				</notes>
				<segment id="s1"><source><mrk id="m1" type="comment" ref="#n=dev1">One.</mrk> <mrk id="m2" type="comment" ref="#n=ocelot-1">More.</mrk></source><target>Un.</target></segment>
				<segment id="s2"><source>Two.</source><target>Deux.</target></segment>
				</unit>
				</file>
				</xliff>
				""";
		XLIFFDocument doc = parse(xliff);
		OcelotSegment s1 = doc.getSegments().get(0);
		assertEquals("Mine", ocelotNote(s1));
		assertEquals(List.of("developer: Theirs"), others(s1));
		assertNull(ocelotNote(doc.getSegments().get(1)));

		editOcelotNote(doc, s1, "Mine, edited");
		String saved = Files.readString(save(doc).toPath());
		assertEquals(saved, 0, count(saved, ">Mine<"));
		assertEquals(saved, 1, count(saved, "Mine, edited"));
		assertTrue(saved, saved.contains(">Theirs<"));
	}

	@Test
	public void xliff20SaveLeavesOtherNotesAlone() throws Exception {
		XLIFFDocument doc = parse(XLIFF_20);
		List<OcelotSegment> segs = doc.getSegments();
		editOcelotNote(doc, segs.get(0), "Mine on s1");
		editOcelotNote(doc, segs.get(1), "Mine on s2");
		editOcelotNote(doc, segs.get(2), "Mine on s3");
		String saved = Files.readString(save(doc).toPath());
		assertTrue(saved, saved.contains("About the first sentence"));
		assertTrue(saved, saved.contains("About the whole unit"));
		assertTrue(saved, saved.contains(">Single</note>"));

		XLIFFDocument reread = parse(saved);
		segs = reread.getSegments();
		assertEquals("Mine on s1", ocelotNote(segs.get(0)));
		assertEquals("Mine on s2", ocelotNote(segs.get(1)));
		assertEquals("Mine on s3", ocelotNote(segs.get(2)));
		assertEquals(List.of("developer: About the first sentence", "About the whole unit"), others(segs.get(0)));
		assertEquals(List.of(), others(segs.get(1)));
		assertEquals(List.of("context: Single"), others(segs.get(2)));

		// s1 has another tool's comment marker as well as Ocelot's: editing
		// Ocelot's note again must update it, not add a second one.
		editOcelotNote(reread, segs.get(0), "Mine on s1, edited");
		String resaved = Files.readString(save(reread).toPath());
		assertEquals(resaved, 1, count(resaved, "Mine on s1"));
		assertEquals("Mine on s1, edited", ocelotNote(parse(resaved).getSegments().get(0)));
	}
}
