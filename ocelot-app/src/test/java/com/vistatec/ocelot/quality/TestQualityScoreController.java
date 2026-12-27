package com.vistatec.ocelot.quality;

import static com.vistatec.ocelot.quality.Grids.grid;
import static com.vistatec.ocelot.quality.Grids.issue;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.OptionalDouble;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.google.common.eventbus.EventBus;
import com.vistatec.ocelot.config.JsonConfigService;
import com.vistatec.ocelot.config.OcelotJsonConfigService;
import com.vistatec.ocelot.config.OcelotJsonConfigTransferService;
import com.vistatec.ocelot.config.TestProvenanceConfig;
import com.vistatec.ocelot.events.LQIAdditionEvent;
import com.vistatec.ocelot.events.LQIConfigurationSelectionChangedEvent;
import com.vistatec.ocelot.events.OpenFileEvent;
import com.vistatec.ocelot.events.api.EventBusWrapper;
import com.vistatec.ocelot.events.api.OcelotEventQueue;
import com.vistatec.ocelot.its.model.LanguageQualityIssue;
import com.vistatec.ocelot.lqi.model.LQIGridConfiguration;
import com.vistatec.ocelot.segment.model.OcelotSegment;
import com.vistatec.ocelot.services.OkapiXliffService;
import com.vistatec.ocelot.xliff.XLIFFDocument;

public class TestQualityScoreController {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private File configFile;
	private OcelotEventQueue eventQueue;
	private XLIFFDocument document;

	@Before
	public void setUp() throws Exception {
		configFile = folder.newFile("ocelot_cfg.json");
		Files.copy(new File(TestProvenanceConfig.class.getResource("test_empty_provenance.json").toURI()).toPath(),
				configFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
		eventQueue = new EventBusWrapper(new EventBus());
		OkapiXliffService xliffService = new OkapiXliffService(config(), eventQueue);
		document = xliffService.parse(new File(
				getClass().getResource("/com/vistatec/ocelot/xliff/okapi/xliff2.0.not-enriched-small.xlf").toURI()));
	}

	private JsonConfigService config() throws Exception {
		return new OcelotJsonConfigService(new OcelotJsonConfigTransferService(configFile));
	}

	private QualityScoreController controller(LQIGridConfiguration grid) throws Exception {
		QualityScoreController c = new QualityScoreController(config(), grid, new DefaultQualityScorer());
		eventQueue.registerListener(c);
		return c;
	}

	private OcelotSegment segment(int i) {
		return document.getSegments().get(i);
	}

	@Test
	public void offByDefault() throws Exception {
		QualityScoreController c = controller(grid(98, "terminology", 0));
		assertFalse(c.isEnabled());
		eventQueue.post(new OpenFileEvent("doc.xlf", document));
		LanguageQualityIssue lqi = issue("terminology", "Critical");
		segment(0).addLQI(lqi);
		eventQueue.post(new LQIAdditionEvent(lqi, segment(0)));
		// No score at all while off, however many issues there are.
		assertTrue(c.currentScore().isEmpty());
	}

	@Test
	public void scoresTheOpenDocumentWhenOn() throws Exception {
		QualityScoreController c = controller(grid(0, "terminology", 0));
		c.setEnabled(true);
		assertTrue("the setting is saved", controller(null).isEnabled());
		assertTrue("nothing to score before a document is open", c.currentScore().isEmpty());

		eventQueue.post(new OpenFileEvent("doc.xlf", document));
		int words = QualityScoreController.countSourceWords(document.getSegments());
		assertTrue(words > 5);
		assertEquals(OptionalDouble.of(100), c.currentScore().get().score());

		LanguageQualityIssue lqi = issue("terminology", "Major");
		segment(1).addLQI(lqi);
		eventQueue.post(new LQIAdditionEvent(lqi, segment(1)));
		assertEquals(100 * (1 - 2.0 / words), c.currentScore().get().score().getAsDouble(), 1e-9);

		// Selecting another grid rescores with it.
		eventQueue.post(new LQIConfigurationSelectionChangedEvent(grid(0, "terminology", 5), null));
		assertEquals(100 * (1 - 10.0 / words), c.currentScore().get().score().getAsDouble(), 1e-9);

		c.setEnabled(false);
		assertTrue(c.currentScore().isEmpty());
		assertFalse("the setting is saved", controller(null).isEnabled());
	}

	@Test
	public void widgetText() {
		QualityScore pass = new QualityScore("G", 100, 2, OptionalDouble.of(98), 95, List.of(), 0);
		assertEquals("Quality 98 (threshold 95)", QualityScoreController.text(pass));
		QualityScore below = new QualityScore("G", 100, 10, OptionalDouble.of(90), 95, List.of(), 0);
		assertEquals("Quality 90 (below threshold 95)", QualityScoreController.text(below));
		QualityScore noThreshold = new QualityScore("G", 100, 10, OptionalDouble.of(90), 0, List.of(), 0);
		assertEquals("Quality 90", QualityScoreController.text(noThreshold));
		assertEquals("Quality: no words to score", QualityScoreController.text(
				new QualityScore("G", 0, 0, OptionalDouble.empty(), 0, List.of(), 0)));

		String tooltip = QualityScoreController.tooltip(new QualityScore("A & B", 100, 3, OptionalDouble.of(97), 0,
				List.of(new QualityScore.Category("style", 1, 3)), 2));
		assertTrue(tooltip, tooltip.contains("\"A &amp; B\""));
		assertTrue(tooltip, tooltip.contains("style: 1 issue, 3 points"));
		assertTrue(tooltip, tooltip.contains("2 issues aren't scored"));
	}
}
