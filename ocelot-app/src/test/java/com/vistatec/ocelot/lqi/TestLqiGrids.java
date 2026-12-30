package com.vistatec.ocelot.lqi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.io.FileUtils;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.google.common.eventbus.EventBus;
import com.google.common.eventbus.Subscribe;
import com.vistatec.ocelot.config.LqiJsonConfigService;
import com.vistatec.ocelot.config.LqiJsonConfigTransferService;
import com.vistatec.ocelot.events.LQIAdditionEvent;
import com.vistatec.ocelot.events.LQIConfigurationSelectionChangedEvent;
import com.vistatec.ocelot.events.LQIConfigurationsChangedEvent;
import com.vistatec.ocelot.events.SegmentSelectionEvent;
import com.vistatec.ocelot.events.api.EventBusWrapper;
import com.vistatec.ocelot.events.api.OcelotEventQueue;
import com.vistatec.ocelot.events.api.OcelotEventQueueListener;
import com.vistatec.ocelot.lqi.model.LQIGridConfiguration;
import com.vistatec.ocelot.lqi.model.LQIGridConfigurations;
import com.vistatec.ocelot.segment.model.OcelotSegment;
import com.vistatec.ocelot.segment.model.SimpleSegment;

/** The LQI grids, without their window. */
public class TestLqiGrids {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private File configFile;
	private OcelotEventQueue events;
	private final List<Object> posted = new ArrayList<>();
	private LqiGrids grids;

	public class Recorder implements OcelotEventQueueListener {
		@Subscribe
		public void added(LQIAdditionEvent e) {
			posted.add(e);
		}

		@Subscribe
		public void saved(LQIConfigurationsChangedEvent e) {
			posted.add(e);
		}
	}

	@Before
	public void setUp() throws Exception {
		configFile = folder.newFile("lqi_config.json");
		FileUtils.copyFile(new File(getClass().getResource("/com/vistatec/ocelot/config/lqi_config.json").toURI()),
				configFile);
		events = new EventBusWrapper(new EventBus());
		grids = new LqiGrids(new LqiJsonConfigService(new LqiJsonConfigTransferService(configFile)), events);
		events.registerListener(grids);
		events.registerListener(new Recorder());
	}

	@Test
	public void gridsAreReadOnceAndSortedByName() throws Exception {
		LQIGridConfigurations first = grids.grids();
		assertSame(first, grids.grids());
		assertEquals(List.of("Configuration A", "Configuration B"),
				first.getConfigurations().stream().map(LQIGridConfiguration::getName).toList());
		assertEquals("Configuration A", grids.activeGrid().getName());
	}

	@Test
	public void anIssueNeedsASelectedSegment() {
		assertFalse(grids.fileIssue("terminology", 1.0, "Minor", null));
		assertTrue(posted.isEmpty());
	}

	@Test
	public void anIssueIsFiledUnderTheActiveGridsQualityModel() throws Exception {
		grids.activeGrid().setProfileReference("urn:example:qa-model:v2");
		OcelotSegment seg = new SimpleSegment.Builder().segmentNumber(1).source("a").target("b").build();
		events.post(new SegmentSelectionEvent(null, seg));

		assertTrue(grids.fileIssue("terminology", 2.0, "Major", "a comment"));
		LQIAdditionEvent added = (LQIAdditionEvent) posted.get(0);
		assertSame(seg, added.getSegment());
		assertEquals("terminology", added.getLQI().getType());
		assertEquals("Major", added.getLQI().getSeverityName());
		assertEquals(2.0, added.getLQI().getSeverity(), 0);
		assertEquals("a comment", added.getLQI().getComment());
		assertEquals("urn:example:qa-model:v2", added.getLQI().getProfileReference());
	}

	@Test
	public void choosingAnotherGridMakesItActiveAndRemembersIt() throws Exception {
		LQIGridConfiguration b = grids.grids().getConfigurations().get(1);
		events.post(new LQIConfigurationSelectionChangedEvent(b, grids.activeGrid()));
		assertEquals("Configuration B", grids.activeGrid().getName());

		LqiGrids next = new LqiGrids(new LqiJsonConfigService(new LqiJsonConfigTransferService(configFile)), events);
		assertEquals("Configuration B", next.activeGrid().getName());
	}

	@Test
	public void savingTellsEveryoneWhatTheActiveGridWas() throws Exception {
		LQIGridConfiguration oldActive = grids.activeGrid();
		// A separate copy, with another grid active.
		LQIGridConfigurations changed = new LqiJsonConfigService(new LqiJsonConfigTransferService(configFile))
				.readLQIConfig();
		changed.setActiveConfiguration(changed.getConfigurations().get(1));
		grids.save(changed, oldActive);

		LQIConfigurationsChangedEvent saved = (LQIConfigurationsChangedEvent) posted.get(0);
		assertSame(oldActive, saved.getOldActiveConfiguration());
		assertSame(changed, grids.grids());
		assertEquals("Configuration B", grids.activeGrid().getName());

		posted.clear();
		grids.save(grids.grids(), null);
		assertNull(((LQIConfigurationsChangedEvent) posted.get(0)).getOldActiveConfiguration());
	}
}
