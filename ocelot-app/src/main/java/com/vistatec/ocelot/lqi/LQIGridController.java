package com.vistatec.ocelot.lqi;

import java.awt.Window;

import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.common.eventbus.Subscribe;
import com.vistatec.ocelot.PlatformSupport;
import com.vistatec.ocelot.config.TransferException;
import com.vistatec.ocelot.events.LQIConfigurationSelectionChangedEvent;
import com.vistatec.ocelot.events.api.OcelotEventQueueListener;
import com.vistatec.ocelot.lqi.gui.window.LQIConfigurationsDialog;
import com.vistatec.ocelot.lqi.gui.window.LQIGridDialogView;
import com.vistatec.ocelot.lqi.model.LQIGridConfiguration;
import com.vistatec.ocelot.lqi.model.LQIGridConfigurations;

/**
 * The LQI grid window and the dialog for managing grid configurations. The
 * grids themselves, and filing issues, are {@link LqiGrids}'s. Made by
 * {@code OcelotViews}, not by Guice.
 */
public class LQIGridController implements OcelotEventQueueListener {

	private static final Logger LOG = LoggerFactory.getLogger(LQIGridController.class);

	private final LqiGrids grids;
	private final PlatformSupport platformSupport;
	/** Whether the grid window offers Manage Configurations. */
	private final boolean canManageConf;
	private LQIGridDialogView gridDialog;
	private LQIConfigurationsDialog configsDialog;

	public LQIGridController(LqiGrids grids, PlatformSupport platformSupport, boolean canManageConf) {
		this.grids = grids;
		this.platformSupport = platformSupport;
		this.canManageConf = canManageConf;
	}

	/**
	 * Opens the LQI grid window, or brings it to the front if it's open.
	 *
	 * @param owner the window it belongs to
	 */
	public void displayLQIGrid(Window owner) {
		LOG.debug("Displaying the LQI Grid.");
		if (!isDialogOpened(gridDialog)) {
			gridDialog = new LQIGridDialogView(owner, this, readLQIGridConfiguration(owner), canManageConf);
			SwingUtilities.invokeLater(gridDialog);
		} else {
			gridDialog.requestFocus();
		}
	}

	/**
	 * Saves the grids (from the configurations dialog), and shows the new
	 * active one in the grid window if it changed.
	 */
	/**
	 * Saves the grids. oldActive is the grid that was active, if the active
	 * grid was replaced (edited, or deleted); otherwise null.
	 */
	public void saveLQIGridConfiguration(LQIGridConfigurations lqiGrid, LQIGridConfiguration oldActive)
	        throws TransferException {
		grids.save(lqiGrid, oldActive);
		if (oldActive != null && gridDialog != null) {
			gridDialog.refresh();
		}
	}

	/**
	 * The grids, or null if they can't be read (after telling the user).
	 *
	 * @param activeWindow the window to put the error message over
	 */
	public LQIGridConfigurations readLQIGridConfiguration(Window activeWindow) {
		try {
			return grids.grids();
		} catch (TransferException e) {
			LOG.error("Error while reading the LQI grid configuration", e);
			JOptionPane.showMessageDialog(activeWindow,
					"An error has occurred while reading the LQI grid configuration", "LQI Grid Error",
					JOptionPane.ERROR_MESSAGE);
			return null;
		}
	}

	/** Makes another grid the active one. */
	public void makeActive(LQIGridConfiguration grid) {
		grids.activate(grid);
	}

	/** The active grid as it is now, or null if the grids can't be read. */
	public LQIGridConfiguration activeGrid() {
		return grids.activeGrid();
	}

	/** Another grid was chosen: show it in the grid window, if that's open. */
	@Subscribe
	public void handleLQIConfigSelected(LQIConfigurationSelectionChangedEvent event) {
		if (isDialogOpened(gridDialog) && event.getNewSelectedConfiguration() != null) {
			gridDialog.replaceActiveConfiguration(event.getNewSelectedConfiguration());
		}
	}

	private boolean isDialogOpened(JDialog dialog) {
		return dialog != null && dialog.isVisible();
	}

	/** Whether a segment is being edited in the main table. */
	public boolean isOcelotEditing() {
		return grids.isOcelotEditing();
	}

	/**
	 * Files an issue on the selected segment (from the grid window, or a
	 * grid shortcut), with any comment typed for its category in the grid
	 * window. Nothing happens while a segment or a comment is being edited.
	 */
	public void createNewLqi(String category, double severity, String severityName) {
		if (gridDialog != null && !gridDialog.canCreateIssue()) {
			return;
		}
		String comment = gridDialog != null ? gridDialog.getCommentForCategory(category) : null;
		if (grids.fileIssue(category, severity, severityName, comment) && comment != null) {
			gridDialog.clearCommentCellForCategory(category);
		}
	}

	/** Opens the dialog for managing grid configurations, over the grid window. */
	public void manageConfigurations() {
		configsDialog = new LQIConfigurationsDialog(gridDialog, this, readLQIGridConfiguration(gridDialog));
		SwingUtilities.invokeLater(configsDialog);
	}

	/** Closes the configurations dialog if it's open, or else the grid window. */
	public void closeActiveDialog() {
		if (isDialogOpened(configsDialog)) {
			configsDialog.setVisible(false);
			configsDialog.dispose();
			configsDialog = null;
		} else if (isDialogOpened(gridDialog)) {
			gridDialog.setVisible(false);
			gridDialog.dispose();
			gridDialog = null;
		}
	}

	public PlatformSupport getPlatformSupport() {
		return platformSupport;
	}
}
