/*
 * Copyright (C) 2013, VistaTEC or third-party contributors as indicated
 * by the @author tags or express copyright attribution statements applied by
 * the authors. All third-party contributions are distributed under license by
 * VistaTEC.
 *
 * This file is part of Ocelot.
 *
 * Ocelot is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Ocelot is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program. If not, write to:
 *
 *     Free Software Foundation, Inc.
 *     51 Franklin Street, Fifth Floor
 *     Boston, MA 02110-1301
 *     USA
 *
 * Also, see the full LGPL text here: <http://www.gnu.org/copyleft/lesser.html>
 */
package com.vistatec.ocelot;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.DefaultKeyboardFocusManager;
import java.awt.Dimension;
import java.awt.Event;
import java.awt.FileDialog;
import java.awt.FocusTraversalPolicy;
import java.awt.Font;
import java.awt.Frame;
import java.awt.Image;
import java.awt.KeyEventDispatcher;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.ContainerEvent;
import java.awt.event.ContainerListener;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.List;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Vector;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.JButton;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.MenuElement;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.text.JTextComponent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.common.eventbus.Subscribe;
import com.google.inject.Guice;
import com.google.inject.Inject;
import com.vistatec.ocelot.OcelotApp.ErrorAlertException;
import com.vistatec.ocelot.config.JsonConfigService;
import com.vistatec.ocelot.config.LqiJsonConfigService;
import com.vistatec.ocelot.config.TransferException;
import com.vistatec.ocelot.quality.QualityScoreController;
import com.vistatec.ocelot.timer.ReviewTimeController;
import com.vistatec.ocelot.extensions.ExtensionHost;
import com.vistatec.ocelot.extensions.ExtensionMenus;
import com.vistatec.ocelot.extensions.PluginSettingsDialog;
import com.vistatec.ocelot.di.OcelotModule;
import com.vistatec.ocelot.events.ConfigTmRequestEvent;
import com.vistatec.ocelot.events.LQIConfigurationSelectionChangedEvent;
import com.vistatec.ocelot.events.LQIConfigurationsChangedEvent;
import com.vistatec.ocelot.events.OcelotEditingEvent;
import com.vistatec.ocelot.events.OpenFileEvent;
import com.vistatec.ocelot.events.PluginAddedEvent;
import com.vistatec.ocelot.events.ProfileChangedEvent;
import com.vistatec.ocelot.events.api.OcelotEventQueue;
import com.vistatec.ocelot.events.api.OcelotEventQueueListener;
import com.vistatec.ocelot.findrep.FindAndReplaceController;
import com.vistatec.ocelot.its.view.ProvenanceProfileView;
import com.vistatec.ocelot.lqi.LQIGridController;
import com.vistatec.ocelot.lqi.LQIKeyEventHandler;
import com.vistatec.ocelot.lqi.LQIKeyEventManager;
import com.vistatec.ocelot.lqi.model.LQIGridConfiguration;
import com.vistatec.ocelot.lqi.model.LQIGridConfigurations;
import com.vistatec.ocelot.plugins.PluginManager;
import com.vistatec.ocelot.profile.ProfileManager;
import com.vistatec.ocelot.segment.view.SegmentAttributeView;
import com.vistatec.ocelot.segment.view.SegmentTextCell;
import com.vistatec.ocelot.segment.view.SegmentView;
import com.vistatec.ocelot.spellcheck.SpellcheckController;
import com.vistatec.ocelot.tm.gui.TmGuiManager;
import com.vistatec.ocelot.ui.Edt;
import com.vistatec.ocelot.ui.ODialogPanel;
import com.vistatec.ocelot.ui.OcelotToolBar;
import com.vistatec.ocelot.ui.WindowSizing;

/**
 * Main UI Thread class. Handles menu and file operations
 *
 */
public class Ocelot extends JPanel
		implements Runnable, ActionListener, KeyEventDispatcher, ItemListener, OcelotEventQueueListener {
	/** Default serial ID */
	private static final long serialVersionUID = 1L;
	private static String APPNAME = "Ocelot";
	private Image icon;
	private static Logger LOG = LoggerFactory.getLogger(Ocelot.class);

	private JMenuBar menuBar;
	private JMenu menuFile, menuView, menuExtensions, menuHelp, mnuEdit;
	private JMenuItem menuOpenXLIFF, menuExit, menuAbout, menuRules, menuProv,
            menuSave, menuSaveAs, menuFindReplace, menuSpellcheck, menuWorkspace;
	private JMenuItem menuPlugins;
	private JCheckBoxMenuItem menuTgtDiff;
	private JCheckBoxMenuItem menuShowNotTrans;
	private JCheckBoxMenuItem menuTrackTime;
	private JCheckBoxMenuItem menuQualityScore;
	private JCheckBoxMenuItem menuShowWhitespace;
	private JCheckBoxMenuItem menuShowOtherNotes;
	private final ReviewTimeController reviewTime;
	private final QualityScoreController qualityScore;
	private JMenuItem menuColumns;
	private JMenuItem menuConfigTm;
	private JMenuItem menuSaveAsTmx;
	private JMenuItem menuLqiGrid;
	private JMenu menuSaveTo;
	private JMenu menuOpenFrom;
	private JMenuItem menuPluginSettings;
	private final ExtensionHost extensionHost;

	private OcelotToolBar toolBar;
	private JFrame mainframe;
	/** The main window's bounds when last neither maximized nor minimized. */
	private Rectangle normalBounds;
	private JSplitPane mainSplitPane;
	private JSplitPane segAttrSplitPane;
	private JSplitPane tmConcordanceSplitPane;
	private SegmentAttributeView segmentAttrView;
	private DetailView itsDetailView;
	private SegmentView segmentView;
	private TmGuiManager tmGuiManager;
	private FindAndReplaceController frController;
    private SpellcheckController scController;
	private final JsonConfigService configService;
	private ProfileManager profileManager;

	private final Color optionPaneBackgroundColor;

	private final OcelotViews views;
	private final OcelotEventQueue eventQueue;
	private final OcelotApp ocelotApp;
	private final LqiJsonConfigService lqiConfig;

	/** The LQI grid window; made with the other views. */
	private final LQIGridController lqiGridController;

	private PlatformSupport platformSupport;

	private PluginManager pluginManager;


	@Inject
	public Ocelot(OcelotEventQueue eventQueue, OcelotApp ocelotApp, TmGuiManager tmGuiManager,
			LqiJsonConfigService lqiConfig, FindAndReplaceController frController,
			SpellcheckController scController, ReviewTimeController reviewTime,
			QualityScoreController qualityScore, JsonConfigService configService, ExtensionHost extensionHost,
			ProfileManager profileManager, PlatformSupport platformSupport, PluginManager pluginManager,
			OcelotViews views)
			throws IOException, InstantiationException, IllegalAccessException, TransferException {
		super(new BorderLayout());
		this.eventQueue = eventQueue;
		this.ocelotApp = ocelotApp;
		this.tmGuiManager = tmGuiManager;
		this.lqiConfig = lqiConfig;
		this.frController = frController;
		this.scController = scController;
		this.reviewTime = reviewTime;
		this.qualityScore = qualityScore;
		this.configService = configService;
		this.extensionHost = extensionHost;
		this.profileManager = profileManager;
		this.platformSupport = platformSupport;
		this.pluginManager = pluginManager;
		this.views = views;
		this.lqiGridController = views.lqiGridController();
		platformSupport.init(this);

		optionPaneBackgroundColor = (Color) UIManager.get("OptionPane.background");

		add(setupMainPane(views.segmentView(), views.segmentAttributeView(), views.detailView()));
	}

	private Component setupMainPane(SegmentView segView, SegmentAttributeView segAttrView, DetailView detailView)
			throws IOException, InstantiationException, IllegalAccessException {

		segmentView = segView;
		segmentView.toggleNotTranslatableSegments(configService.isShowNotTranslatableRows());
		segmentView.setShowOtherNotes(configService.isShowOtherNotes());
		SegmentTextCell.setShowWhitespace(configService.isShowWhitespace());

		mainSplitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, setupSegAttrDetailPanes(segAttrView, detailView),
				setupSegmentTmPanes());
		mainSplitPane.setOneTouchExpandable(true);

		return mainSplitPane;
	}

	private Component setupSegAttrDetailPanes(SegmentAttributeView segAttrView, DetailView detailView) {
		Dimension segAttrSize = new Dimension(385, 280);
		itsDetailView = detailView;
		itsDetailView.setPreferredSize(segAttrSize);
		// No minimum, so the dividers can shrink or collapse the side panes.
		itsDetailView.setMinimumSize(new Dimension(0, 0));

		segmentAttrView = segAttrView;
		segmentAttrView.setMinimumSize(new Dimension(0, 0));
		segmentAttrView.setPreferredSize(segAttrSize);

		segAttrSplitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, segmentAttrView, itsDetailView);
		segAttrSplitPane.setOneTouchExpandable(true);

		return segAttrSplitPane;
	}

	private Component setupSegmentTmPanes() {

		tmConcordanceSplitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tmGuiManager.getTmPanel(), segmentView);
		tmConcordanceSplitPane.setOneTouchExpandable(true);

		return tmConcordanceSplitPane;
	}

	public void setMainTitle(String sourceTitle) {
		mainframe.setTitle(APPNAME + " - " + sourceTitle);
	}

	public void setMainTitle(String sourceTitle, String targetTitle) {
		mainframe.setTitle(APPNAME + " - " + sourceTitle + ", " + targetTitle);
	}

	@Override
	public void actionPerformed(ActionEvent e) {
		if (e.getSource() == this.menuAbout) {
			showAbout();

		} else if (e.getSource() == this.menuOpenXLIFF) {
			promptOpenXLIFFFile();
		} else if (e.getSource() == this.menuRules) {
			showModelessDialog(views.filterView(), "Filters");
		} else if (e.getSource() == this.menuPluginSettings) {
			PluginSettingsDialog.show(mainframe, extensionHost);
		} else if (e.getSource() == this.menuPlugins) {
			showModelessDialog(views.pluginManagerView(), "Plugin Manager");

		} else if (e.getSource() == this.menuProv) {
			ProvenanceProfileView userProfileView = views.provenanceProfileView();
			showModelessDialog(userProfileView, "Provenance");

		} else if (e.getSource().equals(menuWorkspace)) {
			profileManager.displayProfileDialog(mainframe);
		} else if (e.getSource() == this.menuExit) {
			handleApplicationExit();
		} else if (e.getSource() == this.menuSaveAs) {
			saveAs();
		} else if (e.getSource().equals(menuSaveAsTmx)) {
			tmGuiManager.saveAsTmx(mainframe);
		} else if (e.getSource() == this.menuSave) {
			saveFile();
		} else if (e.getSource() == this.menuTgtDiff) {
			this.segmentView.setEnabledTargetDiff(this.menuTgtDiff.isSelected());
		} else if (e.getSource() == this.menuColumns) {
			showModelessDialog(new ColumnSelector(segmentView.getTableModel()), "Configure Columns");
		} else if (e.getSource() == this.menuConfigTm) {
			eventQueue.post(new ConfigTmRequestEvent(mainframe));
		} else if (e.getSource() == this.menuLqiGrid) {
			lqiGridController.displayLQIGrid(mainframe);
		} else if (e.getSource() == this.menuFindReplace) {
			frController.displayDialog(mainframe);
		} else if (e.getSource() == this.menuSpellcheck) {
            scController.displayDialog(mainframe);
		} else if (e.getSource() == menuTrackTime) {
			try {
				reviewTime.setEnabled(menuTrackTime.isSelected());
			} catch (TransferException e1) {
				LOG.warn("Unable to save the \"Track Review Time\" setting", e1);
			}
		} else if (e.getSource() == menuShowWhitespace) {
			SegmentTextCell.setShowWhitespace(menuShowWhitespace.isSelected());
			mainframe.repaint();
			try {
				configService.saveShowWhitespace(menuShowWhitespace.isSelected());
			} catch (TransferException e1) {
				LOG.warn("Unable to save the \"Show Whitespace\" setting", e1);
			}
		} else if (e.getSource() == menuShowOtherNotes) {
			segmentView.setShowOtherNotes(menuShowOtherNotes.isSelected());
			try {
				configService.saveShowOtherNotes(menuShowOtherNotes.isSelected());
			} catch (TransferException e1) {
				LOG.warn("Unable to save the \"Show Other Tools' Notes\" setting", e1);
			}
		} else if (e.getSource() == menuQualityScore) {
			try {
				qualityScore.setEnabled(menuQualityScore.isSelected());
			} catch (TransferException e1) {
				LOG.warn("Unable to save the \"Show Quality Score\" setting", e1);
			}
		} else if (e.getSource().equals(menuShowNotTrans)) {
			try {
				segmentView.toggleNotTranslatableSegments(menuShowNotTrans.isSelected());
				configService.saveNotTransRowConfig(menuShowNotTrans.isSelected());
				frController.setShowNotTransSegments(menuShowNotTrans.isSelected());
			} catch (TransferException e1) {
				LOG.warn("Impossible to save the \"Show not traslatable segments\" configuration", e1);
			}
		}
	}

	private void promptOpenXLIFFFile() {
		// TODO check for dirty file
		FileDialog fd = new FileDialog(mainframe, "Open", FileDialog.LOAD);
		fd.setFilenameFilter(new XliffFileFilter());
		fd.setVisible(true);
		File sourceFile = getSelectedFile(fd);
		fd.dispose();
		openFile(sourceFile, false);
	}

	private void openFile(File file, boolean temporary) {
		if (file != null) {
			try {
				ocelotApp.openFile(file, temporary);
			} catch (FileNotFoundException ex) {
				LOG.error("Failed to parse file '" + file.getName() + "'", ex);
			} catch (Exception e) {
				String errorMsg = "Could not open " + file.getName();
				LOG.error(errorMsg, e);
				alertUser("XLIFF Parsing Error", errorMsg + ": " + e.getMessage());
			}
		}
	}

	@Subscribe
	public void handleFileOpenedEvent(final OpenFileEvent event) {

		SwingUtilities.invokeLater(new Runnable() {

			@Override
			public void run() {
				setMainTitle(event.getFilename());
				segmentView.reloadTable();

				menuSave.setEnabled(true);
				menuSaveAs.setEnabled(true);
				menuSaveAsTmx.setEnabled(true);
                menuFindReplace.setEnabled(true);
                menuSpellcheck.setEnabled(true);
				toolBar.loadFontsAndSizes(ocelotApp.getFileSourceLang(), ocelotApp.getFileTargetLang());
				toolBar.setSourceFont(segmentView.getSourceFont());
				toolBar.setTargetFont(segmentView.getTargetFont());

			}
		});
	}

	private File promptSaveAs(String defFileName) {
		FileDialog fd = new FileDialog(mainframe, "Save As...", FileDialog.SAVE);
		fd.setFile(defFileName);
		fd.setVisible(true);
		File f = getSelectedFile(fd);
		fd.dispose();
		return f;
	}

	private File getSelectedFile(FileDialog fd) {
		return (fd.getFile() == null) ? null : new File(fd.getDirectory(), fd.getFile());
	}

	private void saveAs() {
		if (ocelotApp.hasOpenFile()) {
			saveAs(ocelotApp.getDefaultFileName());
		}
	}

	private void saveAs(String defFileName) {

		File saveFile = promptSaveAs(defFileName);
		if (saveFile != null && save(saveFile)) {
			setMainTitle(saveFile.getName());
		}
	}

	private void saveFile() {
		if (ocelotApp.hasOpenFile()) {
			if (ocelotApp.isTemporaryFile()) {
				saveAs();
			} else {
				save(ocelotApp.getOpenFile());
			}
		}
	}

	private boolean save(File saveFile) {
		try {
			ocelotApp.saveFile(saveFile);

		} catch (OcelotApp.ErrorAlertException ex) {
			alertUser(ex.title, ex.body);
			return false;

		} catch (Exception e) {
			LOG.error("Failed to save file: '" + saveFile.getName() + "'", e);
			return false;
		}
		return true;
	}

	private void alertUser(String windowTitle, String message) {
		JTextArea textArea = new JTextArea(message);
		textArea.setColumns(30);
		textArea.setLineWrap(true);
		textArea.setWrapStyleWord(true);
		textArea.setEditable(false);
		// This is a hack for the mac, where textarea defaults to a white
		// background
		// but JOptionPane defaults to a non-white background.
		textArea.setBackground(optionPaneBackgroundColor);
		textArea.setSize(textArea.getPreferredSize().width, 1);
		JOptionPane.showMessageDialog(mainframe, textArea, windowTitle, JOptionPane.ERROR_MESSAGE);
	}

	/**
	 * Show the about dialog.
	 */
	public void showAbout() {
		showModelessDialog(new AboutDialog(icon), "About Ocelot");
	}

	/**
	 * Exit handler. This should prompt to save unsaved data.
	 */
	public void handleApplicationExit() {
		boolean canQuit = true;
		if (ocelotApp.isFileDirty()) {
			int rv = JOptionPane.showConfirmDialog(this,
					"You have unsaved changes. Would you like to save before exiting?", "Save Unsaved Changes",
					JOptionPane.YES_NO_CANCEL_OPTION);
			if (rv == JOptionPane.YES_OPTION) {
				canQuit = save(ocelotApp.getOpenFile());

			} else if (rv != JOptionPane.NO_OPTION) {
				canQuit = false;
			}
		}
		if (canQuit) {
			quitOcelot();
		}
	}

	private void initializeMenuBar() {
		menuBar = new JMenuBar();
		menuFile = new JMenu("File");
		menuBar.add(menuFile);

		menuOpenXLIFF = new JMenuItem("Open XLIFF");
		menuOpenXLIFF.addActionListener(this);
		menuOpenXLIFF.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_O, getPlatformKeyMask()));
		menuFile.add(menuOpenXLIFF);

		menuOpenFrom = ExtensionMenus.openFrom(extensionHost, path -> openFile(path.toFile(), true));
		menuFile.add(menuOpenFrom);

		menuSave = new JMenuItem("Save");
		menuSave.setEnabled(false);
		menuSave.addActionListener(this);
		menuSave.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_S, getPlatformKeyMask()));
		menuFile.add(menuSave);

		menuSaveAs = new JMenuItem("Save As...");
		menuSaveAs.setEnabled(false);
		menuSaveAs.addActionListener(this);
		menuSaveAs.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_S, Event.SHIFT_MASK | getPlatformKeyMask()));
		menuFile.add(menuSaveAs);

		menuSaveTo = ExtensionMenus.saveTo(extensionHost, ocelotApp::hasOpenFile, this::saveCopyForPlugin);
		menuFile.add(menuSaveTo);

		menuSaveAsTmx = new JMenuItem("Save As tmx");
		menuSaveAsTmx.setEnabled(false);
		menuSaveAsTmx.addActionListener(this);
		// TODO add accelerator
		menuFile.add(menuSaveAsTmx);

		menuProv = new JMenuItem("Provenance");
		menuProv.addActionListener(this);
		menuProv.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_P, getPlatformKeyMask()));
		menuFile.add(menuProv);

		menuWorkspace = new JMenuItem("Workspace");
		menuWorkspace.addActionListener(this);
		menuWorkspace.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_W, getPlatformKeyMask()));
		menuFile.add(menuWorkspace);

		menuExit = new JMenuItem("Exit");
		menuExit.addActionListener(this);
		menuFile.add(menuExit);

		mnuEdit = new JMenu("Edit");
		menuFindReplace = new JMenuItem("Find and Replace");
		menuFindReplace.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_F, getPlatformKeyMask()));
		menuFindReplace.setEnabled(false);
		menuFindReplace.addActionListener(this);
		mnuEdit.add(menuFindReplace);
        menuSpellcheck = new JMenuItem("Spellcheck");
        menuSpellcheck.setEnabled(false);
        menuSpellcheck.addActionListener(this);
        mnuEdit.add(menuSpellcheck);
		menuBar.add(mnuEdit);

		menuView = new JMenu("View");
		menuBar.add(menuView);

		menuTgtDiff = new JCheckBoxMenuItem("Show Target Differences");
		menuTgtDiff.addActionListener(this);
		menuTgtDiff.setSelected(segmentView.getEnabledTargetDiff());
		menuView.add(menuTgtDiff);

		menuShowNotTrans = new JCheckBoxMenuItem("Show Not Translatable Segments");
		menuShowNotTrans.addActionListener(this);
		menuShowNotTrans.setSelected(configService.isShowNotTranslatableRows());
		menuView.add(menuShowNotTrans);

		menuShowWhitespace = new JCheckBoxMenuItem("Show Whitespace");
		menuShowWhitespace.setToolTipText("Mark spaces, no-break spaces, tabs and line breaks in segment text");
		menuShowWhitespace.addActionListener(this);
		menuShowWhitespace.setSelected(configService.isShowWhitespace());
		menuView.add(menuShowWhitespace);

		menuShowOtherNotes = new JCheckBoxMenuItem("Show Other Tools' Notes");
		menuShowOtherNotes.setToolTipText("Show notes written by other tools in the Notes column. They can't be edited.");
		menuShowOtherNotes.addActionListener(this);
		menuShowOtherNotes.setSelected(configService.isShowOtherNotes());
		menuView.add(menuShowOtherNotes);

		menuTrackTime = new JCheckBoxMenuItem("Track Review Time");
		menuTrackTime.setToolTipText("Measure time spent reviewing and save it in XLIFF 1.2 files");
		menuTrackTime.addActionListener(this);
		menuTrackTime.setSelected(reviewTime.isEnabled());
		menuView.add(menuTrackTime);

		menuQualityScore = new JCheckBoxMenuItem("Show Quality Score");
		menuQualityScore.setToolTipText("Score the document's issues with the selected LQI grid's weights and threshold");
		menuQualityScore.addActionListener(this);
		menuQualityScore.setSelected(qualityScore.isEnabled());
		menuView.add(menuQualityScore);

		menuColumns = new JMenuItem("Configure Columns");
		menuColumns.addActionListener(this);
		menuView.add(menuColumns);

		menuConfigTm = new JMenuItem("Configure TM");
		menuConfigTm.addActionListener(this);
		menuView.add(menuConfigTm);

		menuLqiGrid = new JMenuItem("LQI Grid");
		menuLqiGrid.addActionListener(this);
		menuView.add(menuLqiGrid);

		menuRules = new JMenuItem("Filters");
		menuRules.addActionListener(this);
		menuRules.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_L, getPlatformKeyMask()));
		menuView.add(menuRules);

		SegmentMenu segmentMenu = new SegmentMenu(eventQueue, getPlatformKeyMask(),
				lqiConfig);
		menuBar.add(segmentMenu.getMenu());
		this.eventQueue.registerListener(segmentMenu);

		menuExtensions = new JMenu("Extensions");
		buildExtensionsMenu();
		menuBar.add(menuExtensions);

		menuHelp = new JMenu("Help");
		menuBar.add(menuHelp);

		menuAbout = new JMenuItem("About");
		menuAbout.addActionListener(this);
		menuHelp.add(menuAbout);

		platformSupport.setMenuMnemonics(menuFile, menuView, menuExtensions, menuHelp);
		mainframe.setJMenuBar(menuBar);
	}

	private void buildExtensionsMenu() {

		menuPlugins = new JMenuItem("Plugins");
		menuPlugins.addActionListener(this);
		menuExtensions.add(menuPlugins);
		menuPluginSettings = new JMenuItem("Plugin Settings...");
		menuPluginSettings.addActionListener(this);
		menuExtensions.add(menuPluginSettings);
		List<JMenu> pluginMenuList = pluginManager.getPluginMenuList(mainframe);
		for (JMenu menu : pluginMenuList) {
			menuExtensions.add(menu);
		}
		// PF4J plugin actions go after the fixed items, rebuilt on each opening.
		ExtensionMenus.addActions(extensionHost, menuExtensions, menuExtensions.getMenuComponentCount());
	}

	@Subscribe
	public void notifyPluginAdded(PluginAddedEvent event) {

		SwingUtilities.invokeLater(new Runnable() {

			@Override
			public void run() {
				menuExtensions.removeAll();
				buildExtensionsMenu();
				repaint();
			}
		});
	}

	public static int getPlatformKeyMask() {
		return Toolkit.getDefaultToolkit().getMenuShortcutKeyMask();
	}

	private boolean isPlatformKeyDown(KeyEvent ke) {
		// For reasons that are mysterious to me, the value of
		// platformKeyMask isn't the same as the modifiers to a KeyEvent.
		return platformSupport.isPlatformKeyDown(ke);
	}

	@Override
	public void run() {
		mainframe = new JFrame(APPNAME);
		extensionHost.setMainWindow(mainframe);
		mainframe.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
		mainframe.addWindowListener(new WindowAdapter() {
			public void windowClosing(WindowEvent e) {
				// TODO: cleanup
				handleApplicationExit();
			}
		});

		Toolkit kit = Toolkit.getDefaultToolkit();
		icon = kit.createImage(Ocelot.class.getResource("logo64.png"));
		mainframe.setIconImage(icon);

		initializeMenuBar();
		try {
			toolBar = new OcelotToolBar(this, lqiConfig.readLQIConfig(), eventQueue);
			toolBar.setWidgets(List.of(reviewTime.widget(), qualityScore.widget(),
					extensionHost.backgroundTasksWidget()));
		} catch (TransferException e1) {
			// TODO Auto-generated catch block
			e1.printStackTrace();
		}
		mainframe.getContentPane().add(toolBar, BorderLayout.NORTH);
		mainframe.getContentPane().add(this, BorderLayout.CENTER);

		// adding LQI Key listener
		LQIKeyEventHandler ocelotKeyEventHandler = new LQIKeyEventHandler(lqiGridController, mainframe.getRootPane());
		LQIKeyEventManager.getInstance().addKeyEventHandler(ocelotKeyEventHandler);
		LQIGridConfigurations lqiGrid = lqiGridController.readLQIGridConfiguration(mainframe);
		loadLQIKeyListener(null, lqiGrid.getActiveConfiguration());

		// Display the window
		Dimension userWindowSize = getUserDefinedWindowSize();
		if (userWindowSize != null) {
			mainframe.setMinimumSize(userWindowSize);
		}
		restoreWindowBounds();
		mainframe.setVisible(true);
		if (configService.isTmPanelVisible()) {
			tmConcordanceSplitPane.setDividerLocation(0.4);
		} else {
			tmConcordanceSplitPane.getLeftComponent().setMinimumSize(new Dimension());
			tmConcordanceSplitPane.setDividerLocation(0.0);
		}
		if (!configService.isAttributesViewVisible() && !configService.isDetailsViewVisible()) {
			mainSplitPane.getLeftComponent().setMinimumSize(new Dimension());
			mainSplitPane.setDividerLocation(0.0);
		} else if (!configService.isAttributesViewVisible() && configService.isDetailsViewVisible()) {
			segAttrSplitPane.getLeftComponent().setMinimumSize(new Dimension());
			segAttrSplitPane.setDividerLocation(0.0);
		} else if (configService.isAttributesViewVisible() && !configService.isDetailsViewVisible()) {
			segAttrSplitPane.getRightComponent().setMinimumSize(new Dimension());
			segAttrSplitPane.setDividerLocation(1.0);
		}
		addEditingListenerToTxtFields();
		profileManager.checkProfileAndPromptMessage(mainframe);
	}

	/**
	 * Puts the main window where it was when Ocelot last closed, fitted to
	 * the screens there are now, or packs it the first time. Keeps track of
	 * its bounds when not maximized, to save on close.
	 */
	private void restoreWindowBounds() {
		Rectangle saved = configService.getMainWindowBounds();
		Rectangle bounds = saved == null ? null : WindowSizing.placeOnScreens(saved, WindowSizing.usableScreenAreas());
		if (bounds == null) {
			mainframe.pack();
		} else {
			// Not packed: on X11, a packed window is packed again once shown.
			mainframe.setBounds(bounds);
			boolean maximize = configService.isMainWindowMaximized();
			mainframe.addWindowListener(new WindowAdapter() {
				@Override
				public void windowOpened(WindowEvent e) {
					// Some X11 window managers (WSLg's) place a window off from
					// where it was asked to go, by the size of their frame: put
					// it back, or it would creep further every time.
					Point actual = mainframe.getLocation();
					if (actual.x != bounds.x || actual.y != bounds.y) {
						mainframe.setLocation(2 * bounds.x - actual.x, 2 * bounds.y - actual.y);
					}
					normalBounds = new Rectangle(bounds);
					// Maximized only now, so that the window manager knows where
					// to put it back.
					if (maximize) {
						mainframe.setExtendedState(mainframe.getExtendedState() | Frame.MAXIMIZED_BOTH);
					}
					mainframe.removeWindowListener(this);
				}
			});
		}
		normalBounds = mainframe.getBounds();
		mainframe.addComponentListener(new ComponentAdapter() {
			@Override
			public void componentResized(ComponentEvent e) {
				rememberNormalBounds();
			}

			@Override
			public void componentMoved(ComponentEvent e) {
				rememberNormalBounds();
			}
		});
	}

	private void rememberNormalBounds() {
		if ((mainframe.getExtendedState() & (Frame.MAXIMIZED_BOTH | Frame.ICONIFIED)) == 0) {
			normalBounds = mainframe.getBounds();
		}
	}

	/** Saves where the main window is, for the next start. */
	private void saveWindowBounds() {
		if (mainframe == null || normalBounds == null) {
			return;
		}
		boolean maximized = (mainframe.getExtendedState() & Frame.MAXIMIZED_BOTH) == Frame.MAXIMIZED_BOTH;
		try {
			configService.saveMainWindow(normalBounds, maximized);
		} catch (TransferException e) {
			LOG.warn("Couldn't save the main window's size and position", e);
		}
	}

	private Dimension getUserDefinedWindowSize() {
		String val = System.getProperty("ocelot.windowSize");
		if (val == null) {
			return null;
		}
		Matcher m = Pattern.compile("(\\d+)x(\\d+)").matcher(val);
		if (m.matches()) {
			LOG.info("Using user-defined window size {}", val);
			return new Dimension(Integer.valueOf(m.group(1)), Integer.valueOf(m.group(2)));
		}
		LOG.warn("Ignoring unparsable ocelot.windowSize value '{}'", val);
		return null;
	}

	@Subscribe
	public void onProfileChanged(ProfileChangedEvent event) {
		restart();
	}

	@Subscribe
	public void handleLqiConfigSavedEvent(LQIConfigurationsChangedEvent event) {
		try {
			toolBar.setLQIConfigurations(event.getLqiGridSavedConfigurations());
			if (event.isActiveConfChanged()) {
				loadLQIKeyListener(event.getOldActiveConfiguration(),
						event.getLqiGridSavedConfigurations().getActiveConfiguration());
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	@Subscribe
	public void handleNewLqiConfigSelected(LQIConfigurationSelectionChangedEvent event) {
		// TODO
		try {
			loadLQIKeyListener(event.getOldSelectedConfiguration(), event.getNewSelectedConfiguration());
			ocelotApp.saveLqiConfiguration(event.getNewSelectedConfiguration().getName());
			// Chosen in Manage Configurations: show it in the toolbar too. (The
			// toolbar itself announces its first grid before it's set here.)
			if (toolBar != null) {
				toolBar.showSelectedLQIConfiguration(event.getNewSelectedConfiguration());
			}
		} catch (Exception e) {
			e.printStackTrace();
		}

	}

	private void loadLQIKeyListener(LQIGridConfiguration oldGridConfiguration,
			LQIGridConfiguration newLqiGridConfiguration) {
		if (oldGridConfiguration != null) {
			LQIKeyEventManager.getInstance().removeActions(oldGridConfiguration);
		}
		if (newLqiGridConfiguration != null) {
			LQIKeyEventManager.getInstance().load(newLqiGridConfiguration);
		}
	}

	private void restart() {

		try {
			close();
			startOcelot();
		} catch (Exception e) {
			LOG.error("Error while starting Ocelot.", e);
			e.printStackTrace();
		}
	}

	/**
	 * Builds the application and shows its window. Everything is built on the
	 * event thread, as Swing requires: Guice creates Swing components too
	 * (the views, and controllers that own panels). The look and feel is set
	 * first, so that every component picks it up.
	 */
	public static void startOcelot() {
		Ocelot ocelot = Edt.call(() -> {
			setLookAndFeel();
			Ocelot o = Guice.createInjector(new OcelotModule()).getInstance(Ocelot.class);
			DefaultKeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(o);
			return o;
		});
		SwingUtilities.invokeLater(ocelot);
	}

	private static void setLookAndFeel() {
		try {
			if (Boolean.getBoolean("ocelot.nativeUI")) {
				UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
			} else {
				UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
			}
		} catch (Exception e) {
			LOG.warn("Couldn't set the look and feel", e);
		}
	}

	public void close() {
		saveWindowBounds();
		LQIKeyEventManager.destroy();
		SwingUtilities.invokeLater(new Runnable() {

			@Override
			public void run() {
				mainframe.dispose();
				mainframe.setVisible(false);
			}
		});
	}

	private void quitOcelot() {
		extensionHost.documentClosing();
		extensionHost.shutdown();
		close();
		System.exit(0);
	}

	private void addEditingListenerToTxtFields() {

		final FocusListener focusListener = new FocusListener() {

			@Override
			public void focusLost(FocusEvent e) {
				eventQueue.post(new OcelotEditingEvent(OcelotEditingEvent.Type.STOP_EDITING));
			}

			@Override
			public void focusGained(FocusEvent e) {
				eventQueue.post(new OcelotEditingEvent(OcelotEditingEvent.Type.START_EDITING));
			}
		};

		final ContainerListener containerListener = new ContainerListener() {

			@Override
			public void componentRemoved(ContainerEvent e) {
				// TODO Auto-generated method stub

			}

			@Override
			public void componentAdded(ContainerEvent e) {
				addListenersToComponents(e.getChild(), focusListener, this);
			}
		};

		addListenersToComponents(mainframe.getContentPane(), focusListener, containerListener);

	}

	private void addListenersToComponents(Component component, FocusListener focusListener,
			ContainerListener containerListener) {
		if (component instanceof JTextComponent) {
			component.addFocusListener(focusListener);
		} else if (component instanceof Container) {
			Container container = (Container) component;
			container.addContainerListener(containerListener);
			if (container.getComponentCount() > 0) {
				for (int i = 0; i < container.getComponentCount(); i++) {
					addListenersToComponents(container.getComponent(i), focusListener, containerListener);
				}
			}
		}

	}

	public boolean isEditing() {

		return segmentView.getTable().getEditorComponent() != null;
	}

	void showModelessDialog(ODialogPanel panel, String title) {
		JDialog dialog = new JDialog(mainframe, title);
		panel.setDialog(dialog);
		JButton defaultButton = panel.getDefaultButton();
		if (defaultButton != null) {
			dialog.getRootPane().setDefaultButton(defaultButton);
		}
		dialog.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		dialog.pack();
		dialog.setIconImage(icon);
		panel.postInit();
		dialog.setVisible(true);
	}

	/**
	 * Logging is configured by logback.xml, or by the file the
	 * logback.configurationFile system property names.
	 */
	public static void main(String[] args) {
		startOcelot();
	}

	// TODO
	@Override
	public boolean dispatchKeyEvent(KeyEvent ke) {
		if (ke.getID() == KeyEvent.KEY_PRESSED) {
			if (isPlatformKeyDown(ke) && ke.isShiftDown() && ke.getKeyCode() == KeyEvent.VK_TAB) {
				segmentAttrView.focusNextTab();

			} else if (isPlatformKeyDown(ke) && !ke.isShiftDown() && ke.getKeyCode() == KeyEvent.VK_TAB) {
				segmentView.requestFocusTable();

			}
		}
		return false;
	}

	public static class MyOwnFocusTraversalPolicy extends FocusTraversalPolicy {
		Vector<Component> order;

		public MyOwnFocusTraversalPolicy(Vector<Component> order) {
			this.order = new Vector<Component>(order.size());
			this.order.addAll(order);
		}

		public Component getComponentAfter(Container focusCycleRoot, Component aComponent) {
			int idx = (order.indexOf(aComponent) + 1) % order.size();
			return order.get(idx);
		}

		public Component getComponentBefore(Container focusCycleRoot, Component aComponent) {
			int idx = order.indexOf(aComponent) - 1;
			if (idx < 0) {
				idx = order.size() - 1;
			}
			return order.get(idx);
		}

		public Component getDefaultComponent(Container focusCycleRoot) {
			return order.get(0);
		}

		public Component getLastComponent(Container focusCycleRoot) {
			return order.lastElement();
		}

		public Component getFirstComponent(Container focusCycleRoot) {
			return order.get(0);
		}
	}

	@Override
	public void itemStateChanged(ItemEvent e) {
		JComboBox<?> combo = (JComboBox<?>) e.getSource();
		if (combo != null) {
			if (combo.getName().equals(OcelotToolBar.SOURCE_FONT_TOOL_NAME)) {
				handleSourceFontChangedEvent();
			} else if (combo.getName().equals(OcelotToolBar.TARGET_FONT_TOOL_NAME)) {
				handleTargetFontChangedEvent();
			}
		}
	}

	/**
	 * Handles the event the selected target font changed. It applies the new
	 * selected font to both target columns.
	 */
	private void handleTargetFontChangedEvent() {

		final Font targetFont = toolBar.getSelectedTargetFont();
		if (targetFont != null) {
			segmentView.setTargetFont(targetFont);
		}
	}

	/**
	 * Handles the event the selected target font changed. It applies the new
	 * selected font to the source column.
	 */
	private void handleSourceFontChangedEvent() {

		final Font sourceFont = toolBar.getSelectedSourceFont();
		if (sourceFont != null) {
			segmentView.setSourceFont(sourceFont);
		}

	}


	/** Save To: checks edited segments, then saves a temporary copy for the plugin. */
	private Optional<Path> saveCopyForPlugin() {
		if (!ocelotApp.checkEditedSegments(mainframe)) {
			return Optional.empty();
		}
		try {
			return Optional.of(ocelotApp.saveCopy());
		} catch (ErrorAlertException ex) {
			alertUser(ex.title, ex.body);
		} catch (IOException ex) {
			LOG.error("Failed to save a copy of the document", ex);
			alertUser("Save Error", "Error saving file: " + ex.getMessage());
		}
		return Optional.empty();
	}

}
