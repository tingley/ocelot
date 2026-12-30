package com.vistatec.ocelot.xliff.okapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.google.common.eventbus.EventBus;
import com.vistatec.ocelot.config.OcelotJsonConfigService;
import com.vistatec.ocelot.config.OcelotJsonConfigTransferService;
import com.vistatec.ocelot.config.TestProvenanceConfig;
import com.vistatec.ocelot.events.SegmentEditEvent;
import com.vistatec.ocelot.events.api.EventBusWrapper;
import com.vistatec.ocelot.its.model.LanguageQualityIssue;
import com.vistatec.ocelot.segment.model.OcelotSegment;
import com.vistatec.ocelot.services.OkapiXliffService;
import com.vistatec.ocelot.xliff.XLIFFDocument;

/**
 * An issue's profile reference (locQualityIssueProfileRef) is read from XLIFF
 * 1.2 and 2.0, and written back when the segment's issues are saved. ITS
 * allows any IRI, so URNs must survive too.
 */
public class TestLqiProfileReference {

	private static final String PROFILE = "http://example.com/qa-profile";

	/** Not a java.net.URL: used to be dropped, and to stop XLIFF 2.0 files opening. */
	private static final String URN = "urn:example:qa-model:v2";

	private static final String XLIFF_12_TEMPLATE = """
			<?xml version="1.0" encoding="UTF-8"?>
			<xliff xmlns="urn:oasis:names:tc:xliff:document:1.2" xmlns:its="http://www.w3.org/2005/11/its" version="1.2" its:version="2.0">
			<file original="f.txt" source-language="en" target-language="fr" datatype="plaintext">
			<body>
			<trans-unit id="1" its:locQualityIssuesRef="#RW1">
			<source>Hello</source><target>Bonjour</target>
			</trans-unit>
			</body>
			</file>
			<its:locQualityIssues version="2.0" xml:id="RW1">
			<its:locQualityIssue locQualityIssueType="terminology" locQualityIssueSeverity="50" locQualityIssueComment="with"
			  locQualityIssueProfileRef="%s"/>
			<its:locQualityIssue locQualityIssueType="style" locQualityIssueSeverity="10" locQualityIssueComment="without"/>
			</its:locQualityIssues>
			</xliff>
			""";

	private static final String XLIFF_12 = XLIFF_12_TEMPLATE.formatted(PROFILE);

	private static final String XLIFF_20 = """
			<?xml version="1.0" encoding="UTF-8"?>
			<xliff xmlns="urn:oasis:names:tc:xliff:document:2.0" xmlns:its="http://www.w3.org/2005/11/its" srcLang="en" trgLang="fr" version="2.0">
			<file id="f1">
			<unit id="1">
			<its:locQualityIssues xml:id="lq1">
			 <its:locQualityIssue locQualityIssueType="terminology" locQualityIssueSeverity="50" locQualityIssueComment="with"
			   locQualityIssueProfileRef="%s"/>
			 <its:locQualityIssue locQualityIssueType="style" locQualityIssueSeverity="10" locQualityIssueComment="without"/>
			</its:locQualityIssues>
			<segment>
			<source>Hello <mrk id="m1" its:locQualityIssuesRef="#its=lq1" type="its:any">world</mrk></source>
			<target>Bonjour monde</target>
			</segment>
			</unit>
			</file>
			</xliff>
			""".formatted(URN);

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

	private static LanguageQualityIssue issue(OcelotSegment seg, String comment) {
		return seg.getLQI().stream().filter(l -> comment.equals(l.getComment())).findFirst().orElseThrow();
	}

	@Test
	public void profileReferenceIsRead() throws Exception {
		OcelotSegment seg = parse(XLIFF_12).getSegments().get(0);
		assertEquals(PROFILE, issue(seg, "with").getProfileReference());
		assertNull(issue(seg, "without").getProfileReference());
	}

	@Test
	public void aUrnIsRead() throws Exception {
		OcelotSegment seg = parse(XLIFF_12_TEMPLATE.formatted(URN)).getSegments().get(0);
		assertEquals(URN, issue(seg, "with").getProfileReference());
	}

	@Test
	public void xliff20WithAUrnOpensAndKeepsIt() throws Exception {
		OcelotSegment seg = parse(XLIFF_20).getSegments().get(0);
		assertEquals(URN, issue(seg, "with").getProfileReference());
		assertNull(issue(seg, "without").getProfileReference());
	}

	@Test
	public void aUrnSurvivesRewritingTheIssues() throws Exception {
		XLIFFDocument doc = parse(XLIFF_12_TEMPLATE.formatted(URN));
		OcelotSegment seg = doc.getSegments().get(0);
		seg.addLQI(added());
		xliffService.updateSegment(new SegmentEditEvent(doc, seg, SegmentEditEvent.LQI_ADDED));
		File saved = folder.newFile();
		xliffService.save(doc, saved);
		assertEquals(URN, issue(xliffService.parse(saved).getSegments().get(0), "with").getProfileReference());
	}

	private static LanguageQualityIssue added() {
		LanguageQualityIssue added = new LanguageQualityIssue();
		added.setType("omission");
		added.setSeverity(20);
		added.setComment("added");
		return added;
	}

	@Test
	public void profileReferenceSurvivesRewritingTheIssues() throws Exception {
		XLIFFDocument doc = parse(XLIFF_12);
		OcelotSegment seg = doc.getSegments().get(0);
		LanguageQualityIssue added = new LanguageQualityIssue();
		added.setType("omission");
		added.setSeverity(20);
		added.setComment("added");
		seg.addLQI(added);
		// What SegmentServiceImpl's LQI events lead to: the writer rewrites the segment's issues.
		xliffService.updateSegment(new SegmentEditEvent(doc, seg, SegmentEditEvent.LQI_ADDED));
		File saved = folder.newFile();
		xliffService.save(doc, saved);

		OcelotSegment reread = xliffService.parse(saved).getSegments().get(0);
		List<String> comments = reread.getLQI().stream().map(LanguageQualityIssue::getComment).sorted().toList();
		assertEquals(List.of("added", "with", "without"), comments);
		assertEquals(PROFILE, issue(reread, "with").getProfileReference());
		assertNull(issue(reread, "without").getProfileReference());
		assertTrue(Files.readString(saved.toPath()).contains("locQualityIssueProfileRef=\"" + PROFILE + "\""));
	}
}
