package com.vistatec.ocelot.xliff.okapi;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Duration;
import java.util.Optional;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.google.common.eventbus.EventBus;
import com.vistatec.ocelot.config.OcelotJsonConfigService;
import com.vistatec.ocelot.config.OcelotJsonConfigTransferService;
import com.vistatec.ocelot.config.TestProvenanceConfig;
import com.vistatec.ocelot.events.api.EventBusWrapper;
import com.vistatec.ocelot.events.api.OcelotEventQueue;
import com.vistatec.ocelot.services.OkapiXliffService;
import com.vistatec.ocelot.services.XliffService;
import com.vistatec.ocelot.xliff.XLIFFDocument;

/**
 * Review time is written to the XLIFF 1.2 header on save and read back on
 * open.
 */
public class TestReviewTimeRoundtrip {
	private final OcelotEventQueue eventQueue = new EventBusWrapper(new EventBus());
	private XliffService xliffService;
	private File first, second, third;

	@Before
	public void setUp() throws Exception {
		File cfg = new File(TestProvenanceConfig.class.getResource("test_load_provenance.json").toURI());
		OcelotJsonConfigService cfgService = new OcelotJsonConfigService(new OcelotJsonConfigTransferService(cfg));
		xliffService = new OkapiXliffService(cfgService, eventQueue);
		eventQueue.registerListener(xliffService);
		first = File.createTempFile("ocelot", ".xlf");
		second = File.createTempFile("ocelot", ".xlf");
		third = File.createTempFile("ocelot", ".xlf");
	}

	@After
	public void tearDown() {
		first.delete();
		second.delete();
		third.delete();
	}

	@Test
	public void timeIsSavedReplacedAndKept() throws Exception {
		XLIFFDocument doc = xliffService.parse(new File(getClass().getResource("/test.xlf").toURI()));
		assertEquals(Optional.empty(), doc.getRecordedReviewTime());

		// No header yet: one is added.
		xliffService.saveTime(125.0);
		xliffService.save(doc, first);
		doc = xliffService.parse(first);
		assertEquals(Optional.of(Duration.ofSeconds(125)), doc.getRecordedReviewTime());

		// Existing value is replaced, not duplicated.
		xliffService.saveTime(200.0);
		xliffService.save(doc, second);
		String xml = new String(Files.readAllBytes(second.toPath()), StandardCharsets.UTF_8);
		assertEquals(1, xml.split("review_time", -1).length - 1);
		doc = xliffService.parse(second);
		assertEquals(Optional.of(Duration.ofSeconds(200)), doc.getRecordedReviewTime());

		// Tracking off (null): the recorded value is left alone.
		xliffService.saveTime(null);
		xliffService.save(doc, third);
		doc = xliffService.parse(third);
		assertEquals(Optional.of(Duration.ofSeconds(200)), doc.getRecordedReviewTime());
	}
}
