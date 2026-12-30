package com.vistatec.ocelot.lqi;

import java.util.Collections;
import java.util.Comparator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.common.eventbus.Subscribe;
import com.google.inject.Inject;
import com.vistatec.ocelot.config.LqiJsonConfigService;
import com.vistatec.ocelot.config.TransferException;
import com.vistatec.ocelot.events.LQIAdditionEvent;
import com.vistatec.ocelot.events.LQIConfigurationSelectionChangedEvent;
import com.vistatec.ocelot.events.LQIConfigurationsChangedEvent;
import com.vistatec.ocelot.events.OcelotEditingEvent;
import com.vistatec.ocelot.events.SegmentSelectionEvent;
import com.vistatec.ocelot.events.api.OcelotEventQueue;
import com.vistatec.ocelot.events.api.OcelotEventQueueListener;
import com.vistatec.ocelot.its.model.LanguageQualityIssue;
import com.vistatec.ocelot.lqi.constants.LQIConstants;
import com.vistatec.ocelot.lqi.model.LQIGridConfiguration;
import com.vistatec.ocelot.lqi.model.LQIGridConfigurations;
import com.vistatec.ocelot.segment.model.OcelotSegment;

/**
 * The LQI grids a reviewer files issues with: which there are, which one is
 * active, and filing an issue on the selected segment with the active one.
 * No Swing here: the grid window and its dialogs are
 * {@link LQIGridController}'s.
 */
public class LqiGrids implements OcelotEventQueueListener {

	private static final Logger LOG = LoggerFactory.getLogger(LqiGrids.class);

	private final LqiJsonConfigService configService;
	private final OcelotEventQueue eventQueue;
	/** Read the first time they're asked for. */
	private LQIGridConfigurations grids;
	private OcelotSegment selectedSegment;
	/** Whether a segment is being edited in the main table. */
	private boolean ocelotEditing;

	@Inject
	public LqiGrids(LqiJsonConfigService configService, OcelotEventQueue eventQueue) {
		this.configService = configService;
		this.eventQueue = eventQueue;
	}

	/**
	 * The grids, sorted by name: the configured ones, or the bundled default
	 * if there are none. The same object each time, until {@link #save}.
	 */
	public LQIGridConfigurations grids() throws TransferException {
		if (grids == null) {
			grids = configService.readLQIConfig();
			if (grids.isEmpty()) {
				grids = LQIConstants.getDefaultLQIGrid();
			}
			sortByName(grids);
		}
		return grids;
	}

	/** The active grid, or null if the grids can't be read. */
	public LQIGridConfiguration activeGrid() {
		try {
			return grids().getActiveConfiguration();
		} catch (TransferException e) {
			LOG.warn("Can't read the LQI grids", e);
			return null;
		}
	}

	/**
	 * Saves the grids and tells everyone.
	 *
	 * @param activeConfChanged whether the active grid is a different one
	 */
	public void save(LQIGridConfigurations newGrids, boolean activeConfChanged) throws TransferException {
		LOG.debug("Saving the LQI grid configuration...");
		configService.saveLQIConfig(newGrids);
		LQIGridConfiguration oldActive = activeConfChanged && grids != null ? grids.getActiveConfiguration() : null;
		grids = newGrids;
		sortByName(grids);
		eventQueue.post(new LQIConfigurationsChangedEvent(grids, oldActive));
	}

	/**
	 * Files an issue on the selected segment with the active grid (so under
	 * its quality model).
	 *
	 * @param comment the issue's comment, or null
	 * @return false if no segment is selected, so there's nothing to file it on
	 */
	public boolean fileIssue(String category, double severity, String severityName, String comment) {
		if (selectedSegment == null) {
			return false;
		}
		LOG.debug("Creating a new Language Quality Issue: {} - {} - {}", category, severityName, severity);
		LanguageQualityIssue lqi = new LanguageQualityIssue();
		lqi.setSeverity(severity);
		lqi.setType(category);
		lqi.setSeverityName(severityName);
		lqi.setComment(comment);
		LQIGridConfiguration active = activeGrid();
		if (active != null) {
			lqi.setProfileReference(active.getProfileReference());
		}
		eventQueue.post(new LQIAdditionEvent(lqi, selectedSegment));
		return true;
	}

	/** Whether a segment is being edited in the main table. */
	public boolean isOcelotEditing() {
		return ocelotEditing;
	}

	@Subscribe
	public void handleSegmentSelection(SegmentSelectionEvent event) {
		selectedSegment = event.getSegment();
	}

	@Subscribe
	public void handleOcelotEditingEvent(OcelotEditingEvent event) {
		ocelotEditing = event.getEventType() == OcelotEditingEvent.Type.START_EDITING;
	}

	/**
	 * Makes another grid the active one. Announced like a choice in the
	 * toolbar, so everyone follows; we record it in our own handler.
	 */
	public void activate(LQIGridConfiguration grid) {
		LQIGridConfiguration old = activeGrid();
		if (grid != null && !grid.equals(old)) {
			eventQueue.post(new LQIConfigurationSelectionChangedEvent(grid, old));
		}
	}

	/** Another grid was chosen: remember it as the active one. */
	@Subscribe
	public void handleLQIConfigSelected(LQIConfigurationSelectionChangedEvent event) {
		LQIGridConfiguration selected = event.getNewSelectedConfiguration();
		if (grids == null || selected == null || selected.equals(grids.getActiveConfiguration())) {
			return;
		}
		grids.setActiveConfiguration(selected);
		try {
			configService.setActiveConfiguration(selected.getName());
		} catch (Exception e) {
			// Not a problem for the user: it's only not remembered next time.
			LOG.warn("Error while saving the active configuration.", e);
		}
	}

	private static void sortByName(LQIGridConfigurations grids) {
		Collections.sort(grids.getConfigurations(), Comparator.comparing(LQIGridConfiguration::getName));
	}
}
