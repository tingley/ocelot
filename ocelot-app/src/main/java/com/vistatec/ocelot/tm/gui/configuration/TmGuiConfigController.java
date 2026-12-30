package com.vistatec.ocelot.tm.gui.configuration;

import java.awt.Window;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;

import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.vistatec.ocelot.config.JsonConfigService;
import com.vistatec.ocelot.config.TransferException;
import com.vistatec.ocelot.config.json.TmManagement;
import com.vistatec.ocelot.config.json.TmManagement.TmConfig;
import com.vistatec.ocelot.config.json.TmManagement.TmConfig.TmxFile;
import com.vistatec.ocelot.tm.TmImportProgress;
import com.vistatec.ocelot.tm.TmManager;
import com.vistatec.ocelot.tm.okapi.OkapiTmService;

/**
 * This class stands over all graphic processes pertaining the TM configuration.
 * It manages two dialogs: the <code>TmConfigDialog</code> letting the user set
 * the TM configuration and the
 * <code>TmAddingDialog</code> letting user add a new TM to the configuration.
 * It also manages the "Save as tmx" functionality.
 */
public class TmGuiConfigController {

	/** The logger for this class. */
	private static final Logger logger = LoggerFactory.getLogger(TmGuiConfigController.class);


	/** The object managing the TM Configuration in Ocelot. */
	private TmManager tmManager;

	/** The Ocelot configuration service. */
	private JsonConfigService cfgService;

	/** The TM configuration dialog. */
	private TmConfigDialog configDialog;

	/** The Adding TM dialog. */
	private TmAddingDialog addDialog;

	/** The TM Settings dialog. */
	private TmSettingsDialog settingDialog;

	/** Current opened dialog. */
	private JDialog currDialog;

	/**
	 * The TMs as the Configure TM dialog shows them: copies, so nothing changes
	 * until Save. Removals, folder changes, order, penalties and enabling all
	 * wait for Save; Cancel just forgets them.
	 */
	private List<TmConfig> tmOrderedList;

	/** The TMs as they were when the dialog opened, by name. */
	private Map<String, TmConfig> savedTms;

	/**
	 * TMs added while the dialog is open. Adding indexes at once (with
	 * progress), so Cancel deletes these.
	 */
	private List<String> addedTms;

	/**
	 * Constructor.
	 * 
	 * @param tmManager
	 *            the TM Manager.
	 * @param cfgService
	 *            the configuration service
	 */
	public TmGuiConfigController(final TmManager tmManager,
	        final JsonConfigService cfgService) {

		this.tmManager = tmManager;
		this.cfgService = cfgService;
		// Defaults for missing settings come from TmManagement. (This used to save
		// the defaults here, which reset the user's settings on every start.)
	}

	/**
	 * Whether a TM can be pointed at this folder: it must hold TMX files. The
	 * change itself (re-indexing) waits for Save.
	 */
	public boolean changeTmDirectory(final TmConfig tm, final File newRootDir) {
		File[] tmx = newRootDir.listFiles((d, name) -> name.toLowerCase(Locale.ROOT).endsWith(".tmx"));
		if (tmx == null || tmx.length == 0) {
			JOptionPane.showMessageDialog(configDialog, "There are no TMX files in " + newRootDir + ".",
			        "Change TM Directory", JOptionPane.WARNING_MESSAGE);
			return false;
		}
		return true;
	}

	//
	// /**
	// * Creates a new TM.
	// *
	// * @param tmName
	// * the TM name.
	// * @param tmDirPath
	// * the TM root directory.
	// * @throws IOException
	// * The IO exception
	// * @throws TransferException
	// * the transfer exception
	// */
	// public void createNewTm(final String tmName, final String tmDirPath)
	// throws IOException, TransferException {
	// tmManager.initializeNewTm(tmName, new File(tmDirPath));
	// TmConfig newTm = new TmConfig();
	// newTm.setTmName(tmName);
	// newTm.setTmDataDir(tmDirPath);
	// newTm.setEnabled(true);
	// configDialog.addNewTm(newTm);
	// }

	/**
	 * Adds a new TM to the configuration table.
	 * 
	 * @param tmxFiles
	 *            the list of Translation Memory eXchange files.
	 * @throws TransferException 
	 * @throws IOException 
	 */
	public void createNewTm(final File[] tmxFiles) {

		if (tmxFiles != null && tmxFiles.length > 0) {
			String tmDataDir = tmxFiles[0].getParentFile().getAbsolutePath();
			String ext = ".tmx";
			int extIndex = -1;
			StringBuilder tmName = new StringBuilder();
//			List<TmManagement.TmConfig.TmxFile> tmxFilesList = new ArrayList<TmManagement.TmConfig.TmxFile>();
			List<String> tmxFileNames = new ArrayList<String>();
			for (File currFile : tmxFiles) {
				extIndex = currFile.getName().toLowerCase().indexOf(ext);
				if (tmName.length() > 0) {
					tmName.append(" - ");
				}
				tmName.append(currFile.getName().substring(0, extIndex));
//				TmManagement.TmConfig.TmxFile configFile = new TmManagement.TmConfig.TmxFile();
				tmxFileNames.add(currFile.getName());
//				configFile.setFileName(currFile.getName());
//				tmxFilesList.add(configFile);
			}
			TmConfig newTm = new TmConfig();
			newTm.setEnabled(true);
			newTm.setTmDataDir(tmDataDir);
			newTm.setTmName(tmName.toString());
			List<TmxFile> tmxFilesConf = new ArrayList<TmManagement.TmConfig.TmxFile>();
			if(tmxFileNames != null){
				for(String tmxFileName: tmxFileNames){
					tmxFilesConf.add(new TmxFile(tmxFileName));
				}
			}
			newTm.setTmxFiles(tmxFilesConf);
			importTm(newTm, tmxFiles);
		}
	}

	/** Indexes the TMX files into a new TM, showing progress; it can be cancelled. */
	private void importTm(TmConfig newTm, File[] tmxFiles) {
		String tmName = newTm.getTmName();
		Throwable failure = withProgress("Importing TMX", "Creating the TM \"" + tmName + "\"...", true,
		        progress -> tmManager.initializeNewTm(tmName, tmxFiles, progress));
		if (failure == null) {
			addedTms.add(tmName);
			configDialog.addNewTm(newTm);
		} else if (failure instanceof CancellationException) {
			logger.info("Import into the TM '{}' cancelled", tmName);
		} else {
			logger.error("Error while creating the TM '" + tmName + "'", failure);
			JOptionPane.showMessageDialog(configDialog,
			        "The TM \"" + tmName + "\" couldn't be created:\n" + failure.getMessage(),
			        "Add TM Error", JOptionPane.ERROR_MESSAGE);
		}
	}

	/** Indexing work, given something to report progress to. */
	private interface IndexingJob {
		void run(TmImportProgress progress) throws Exception;
	}

	/**
	 * Runs indexing off the event thread (a large TMX takes many seconds),
	 * behind a modal progress dialog. Returns once it's done: null if it
	 * worked, else what went wrong (a CancellationException if cancelled).
	 */
	private Throwable withProgress(String title, String message, boolean cancellable, IndexingJob job) {
		TmImportDialog progress = new TmImportDialog(configDialog, title, message, cancellable);
		Throwable[] failure = new Throwable[1];
		new SwingWorker<Void, Void>() {
			@Override
			protected Void doInBackground() throws Exception {
				job.run(progress);
				return null;
			}

			@Override
			protected void done() {
				try {
					get();
				} catch (ExecutionException e) {
					failure[0] = e.getCause();
				} catch (InterruptedException e) {
					failure[0] = e;
					Thread.currentThread().interrupt();
				}
				progress.dispose();
			}
		}.execute();
		progress.setVisible(true); // returns once done() has closed it
		return failure[0];
	}

	/** Removing a TM waits for Save: the dialog just drops its row. */
	public boolean deleteTm(String tmName) {
		return true;
	}

	/**
	 * Saves current segments in the Ocelot main grid in a tmx file.
	 * 
	 * @param currentWindow
	 *            the current opened window.
	 */
	public void saveAsTmx(final Window currentWindow) {

		try {
			// Create a filter for the file chooser. Set "tmx" as the accepted
			// extension
			FileNameExtensionFilter filter = new FileNameExtensionFilter("tmx",
			        "tmx");
			// Create and configure the file chooser
			JFileChooser fileChooser = new JFileChooser();
			fileChooser.setFileFilter(filter);
			fileChooser.setAcceptAllFileFilterUsed(false);
			fileChooser.setDialogTitle("Save as tmx");
			fileChooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
			// open the file chooser in "Save" mode.
			int option = fileChooser.showSaveDialog(currentWindow);
			// if the user presses the "Save" button
			if (option == JFileChooser.APPROVE_OPTION) {
				File selectedFile = fileChooser.getSelectedFile();
				// check if the selected file can be accepted by the filter
				// (i.e. it has tmx extension)
				if (!filter.accept(selectedFile)) {
					// if the selected file has not the correct format, add .tmx
					// at the end of the file name
					selectedFile = new File(selectedFile.getAbsolutePath()
					        + "." + filter.getExtensions()[0]);
				}
				// save current segments into the selected file.
				tmManager.saveOpenFileAsTmx(selectedFile);
			}
		} catch (Exception e) {
			logger.trace("Error while saving the opened file as a tmx.", e);
			JOptionPane.showMessageDialog(currentWindow,
			        "An error occurred while saving the tmx file.",
			        "Save as tmx error", JOptionPane.ERROR_MESSAGE);
		}

	}

	/**
	 * Gets the TM ordered list (current configuration).
	 * 
	 * @return the TM ordered list.
	 */
	public List<TmConfig> getTmOrderedList() {
		return tmOrderedList;
	}

	/**
	 * Opens the TM Configuration dialog.
	 * 
	 * @param ownerFrame
	 *            the owener frame.
	 */
	public void openTmConfigDialog(final Window ownerFrame) {

		savedTms = new LinkedHashMap<>();
		tmOrderedList = new ArrayList<>();
		addedTms = new ArrayList<>();
		List<TmConfig> configuredTmList = tmManager.fetchTms();
		if (configuredTmList != null) {
			for (TmConfig tm : configuredTmList) {
				savedTms.put(tm.getTmName(), tm);
				tmOrderedList.add(copy(tm));
			}
		}
		configDialog = new TmConfigDialog(this, ownerFrame);
		currDialog = configDialog;
		SwingUtilities.invokeLater(configDialog);
	}

	/**
	 * Opens the Add TM dialog.
	 */
	public void opentAddTmDialog() {

		addDialog = new TmAddingDialog(this, configDialog);
		currDialog = addDialog;
		SwingUtilities.invokeLater(addDialog);
	}

	/**
	 * Closes the current opened dialog.
	 */
	public void closeDialog() {

		if (currDialog.equals(configDialog)) {
			currDialog = null;
			tmOrderedList = null;
			savedTms = null;
			addedTms = null;
			configDialog = null;
		} else if (currDialog.equals(addDialog)) {
			currDialog = configDialog;
			addDialog = null;
		} else if (currDialog.equals(settingDialog)) {
			currDialog = configDialog;
			settingDialog = null;
		}
	}

	private static TmConfig copy(TmConfig tm) {
		TmConfig copy = new TmConfig();
		copy.setTmName(tm.getTmName());
		copy.setEnabled(tm.isEnabled());
		copy.setPenalty(tm.getPenalty());
		copy.setTmDataDir(tm.getTmDataDir());
		if (tm.getTmxFiles() != null) {
			List<TmxFile> files = new ArrayList<>();
			for (TmxFile f : tm.getTmxFiles()) {
				files.add(new TmxFile(f.getName()));
			}
			copy.setTmxFiles(files);
		}
		return copy;
	}

	/**
	 * Applies the dialog's changes: deletes removed TMs, re-indexes those whose
	 * folder changed (with progress), then saves the list, in its order, with
	 * penalties and enabling. Returns whether the dialog can close.
	 */
	public boolean save(List<TmConfig> tmList) {
		Set<String> kept = new HashSet<>();
		for (TmConfig tm : tmList) {
			kept.add(tm.getTmName());
		}
		for (String name : savedTms.keySet()) {
			if (!kept.contains(name)) {
				try {
					tmManager.deleteTm(name);
				} catch (Exception e) {
					logger.error("Error while deleting the TM " + name, e);
					JOptionPane.showMessageDialog(configDialog,
					        "An error occurred while deleting the TM '" + name + "'.", "Delete TM Error",
					        JOptionPane.ERROR_MESSAGE);
				}
			}
		}
		for (TmConfig tm : tmList) {
			TmConfig saved = savedTms.get(tm.getTmName());
			if (saved != null && !saved.getTmDataDir().equals(tm.getTmDataDir())) {
				String oldDir = saved.getTmDataDir();
				Throwable failure = withProgress("Changing TM Directory",
				        "Indexing the TM \"" + tm.getTmName() + "\" from its new folder...", false,
				        progress -> tmManager.changeTmDataDir(tm.getTmName(), new File(tm.getTmDataDir()), progress));
				if (failure != null) {
					logger.error("Error while changing the folder of the TM " + tm.getTmName(), failure);
					JOptionPane.showMessageDialog(configDialog,
					        "The TM \"" + tm.getTmName() + "\" couldn't be indexed from its new folder, so it keeps "
					                + oldDir + ":\n" + failure.getMessage(),
					        "TM Change Directory Error", JOptionPane.ERROR_MESSAGE);
					tm.setTmDataDir(oldDir);
				} else {
					TmConfig changed = tmManager.fetchTm(tm.getTmName());
					if (changed != null) {
						tm.setTmxFiles(changed.getTmxFiles());
					}
				}
			}
		}
		try {
			tmManager.saveTmOrdering(tmList);
			tmOrderedList = tmList;
			addedTms.clear();
			return true;
		} catch (Exception e) {
			logger.error("An error occurred while saving the TM ordering.", e);
			JOptionPane.showMessageDialog(configDialog,
			        "An error occurred while saving the TM ordering.",
			        "Save TM Ordering Error", JOptionPane.ERROR_MESSAGE);
			return false;
		}
	}

	/**
	 * Discards the dialog's changes. Only adding a TM changed anything (it's
	 * indexed at once), so the TMs added are deleted; nothing is re-indexed.
	 */
	public void cancel() {
		for (String name : addedTms) {
			try {
				tmManager.deleteTm(name);
			} catch (Exception e) {
				logger.warn("Couldn't delete the TM '" + name + "' added before Cancel", e);
			}
		}
		addedTms.clear();
	}

	/**
	 * Gets currently configured fuzzy threshold.
	 * 
	 * @return currently configured fuzzy threshold.
	 */
	public int getFuzzyThreshold() {

		return OkapiTmService.toPercent(cfgService.getFuzzyThreshold());
	}

	/**
	 * Gets currently configured max results.
	 * 
	 * @return currently configured max results
	 */
	public int getMaxResults() {
		return cfgService.getMaxResults();
	}

	/**
	 * Gets the default fuzzy threshold value.
	 * 
	 * @return the default fuzzy threshold value.
	 */
	public int getDefaultFuzzyThreshold() {

		return OkapiTmService.toPercent(TmManagement.DEFAULT_FUZZY_THRESHOLD);
	}

	/**
	 * Gets the default max results value.
	 * 
	 * @return the default max results value.
	 */
	public int getDefaultMaxResults() {

		return TmManagement.DEFAULT_MAX_RESULTS;
	}

	/**
	 * Saves the TM settings.
	 * 
	 * @param fuzzyThreshold
	 *            the fuzzy threshold value.
	 * @param maxResults
	 *            the max results value.
	 * @throws TransferException
	 *             the Transfer exception.
	 */
	public void saveTmSettings(float fuzzyThreshold, int maxResults)
	        throws TransferException {

		cfgService.saveFuzzyThreshold(fuzzyThreshold);
		cfgService.saveMaxResults(maxResults);
	}

	/**
	 * Opens the TM Settings dialog.
	 */
	public void openSettingsDialog() {

		settingDialog = new TmSettingsDialog(configDialog, this);
		currDialog = settingDialog;
		SwingUtilities.invokeLater(settingDialog);
	}
}
